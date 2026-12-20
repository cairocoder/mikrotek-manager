package com.cairocoder.mikrotekmanager.ui

import android.app.Application
import android.content.Intent
import android.net.VpnService
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cairocoder.mikrotekmanager.data.MikroTikRepository
import com.cairocoder.mikrotekmanager.data.SettingsStore
import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.ConnectionMode
import com.cairocoder.mikrotekmanager.model.DeviceSortOption
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.model.RouterInfo
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.vpn.MikroTikVpnProvisioner
import com.cairocoder.mikrotekmanager.vpn.OvpnProfileBuilder
import com.cairocoder.mikrotekmanager.vpn.VpnConfig
import com.cairocoder.mikrotekmanager.vpn.VpnConnectionState
import com.cairocoder.mikrotekmanager.vpn.VpnEngineManager
import com.cairocoder.mikrotekmanager.vpn.VpnSetupMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MainUiState(
    val settings: RouterSettings = RouterSettings(),
    val vpnConfig: VpnConfig = VpnConfig(),
    val vpnState: VpnConnectionState = VpnConnectionState.DISCONNECTED,
    val vpnAssignedIp: String? = null,
    val vpnLogs: List<String> = emptyList(),
    val vpnLastError: String? = null,
    val isProvisioningVpn: Boolean = false,
    val vpnProvisionProgress: String? = null,
    val pendingVpnPermissionIntent: Intent? = null,
    val devices: List<NetworkDevice> = emptyList(),
    val activeRoute: ActiveRoute = ActiveRoute.DISCONNECTED,
    val connectedHost: String = "",
    val defaultBlockRuleId: String? = null,
    val defaultBlockEnabled: Boolean = false,
    val isLoading: Boolean = false,
    val isActionRunning: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val routerInfo: RouterInfo? = null,
    val isTestingConnection: Boolean = false,
    val testConnectionError: String? = null,
    val sortOption: DeviceSortOption = DeviceSortOption.TOTAL_USAGE,
    val searchQuery: String = "",
    val selectedDeviceIp: String? = null
) {
    val pendingDevices: List<NetworkDevice>
        get() = devices.filter { it.status == DeviceStatus.PENDING }

    val approvedDevices: List<NetworkDevice>
        get() {
            val q = searchQuery.trim().lowercase()
            val filtered = devices.filter { d ->
                d.status == DeviceStatus.APPROVED && (
                    q.isEmpty() ||
                        d.displayName.lowercase().contains(q) ||
                        d.ip.contains(q) ||
                        d.macAddress.lowercase().contains(q) ||
                        d.hostName.lowercase().contains(q)
                    )
            }
            return when (sortOption) {
                DeviceSortOption.TOTAL_USAGE -> filtered.sortedByDescending { it.totalBytes }
                DeviceSortOption.LIVE_SPEED -> filtered.sortedByDescending { it.totalRateBps }
                DeviceSortOption.NAME -> filtered.sortedBy { it.displayName.lowercase() }
            }
        }

    val blockedDevices: List<NetworkDevice>
        get() = devices.filter { it.status == DeviceStatus.BLOCKED }

    /**
     * Badge route shown in the top bar. When the built-in VPN is connected, the LAN IP
     * is reachable through the split tunnel, so the route is reported as VPN.
     */
    val displayRoute: ActiveRoute
        get() = displayActiveRoute(activeRoute, vpnState == VpnConnectionState.CONNECTED)

    val selectedDevice: NetworkDevice?
        get() = selectedDeviceIp?.let { ip -> devices.firstOrNull { it.ip == ip } }

    val totalDownloadBytes: Long
        get() = devices.filter { it.status == DeviceStatus.APPROVED }.sumOf { it.downloadBytes }

    val totalUploadBytes: Long
        get() = devices.filter { it.status == DeviceStatus.APPROVED }.sumOf { it.uploadBytes }

    val totalLiveDownloadBps: Long
        get() = devices.filter { it.status == DeviceStatus.APPROVED }.sumOf { it.downloadRateBps }

    val totalLiveUploadBps: Long
        get() = devices.filter { it.status == DeviceStatus.APPROVED }.sumOf { it.uploadRateBps }

    val onlineApprovedCount: Int
        get() = devices.count { it.status == DeviceStatus.APPROVED && it.isOnline }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = SettingsStore(application)
    private val repository = MikroTikRepository()

    private val _uiState = MutableStateFlow(
        MainUiState(
            settings = settingsStore.load(),
            vpnConfig = settingsStore.loadVpnConfig()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var autoRefreshJob: Job? = null
    private var autoVpnAttemptedThisSession = false

    init {
        observeVpnEngine()
        refresh()
        restartAutoRefresh()
    }

    private fun observeVpnEngine() {
        viewModelScope.launch {
            var previousState = VpnConnectionState.DISCONNECTED
            VpnEngineManager.state.collect { newState ->
                _uiState.update { it.copy(vpnState = newState) }
                if (previousState != VpnConnectionState.CONNECTED && newState == VpnConnectionState.CONNECTED) {
                    // Automatically refresh router devices/stats as soon as VPN connects!
                    delay(600L)
                    refresh(silent = false)
                }
                val wasConnected = previousState == VpnConnectionState.CONNECTED
                previousState = newState
                if (wasConnected && newState != VpnConnectionState.CONNECTED &&
                    newState != VpnConnectionState.CONNECTING
                ) {
                    // VPN dropped: re-evaluate the route so the badge reflects home Wi-Fi again
                    refresh(silent = true)
                }
            }
        }
        viewModelScope.launch {
            VpnEngineManager.logs.collect { logs ->
                _uiState.update { it.copy(vpnLogs = logs) }
            }
        }
        viewModelScope.launch {
            VpnEngineManager.assignedIp.collect { ip ->
                _uiState.update { it.copy(vpnAssignedIp = ip) }
            }
        }
        viewModelScope.launch {
            VpnEngineManager.lastError.collect { err ->
                _uiState.update { it.copy(vpnLastError = err) }
            }
        }
    }

    private fun builtInVpnConnected(): Boolean =
        VpnEngineManager.state.value == VpnConnectionState.CONNECTED

    fun refresh(silent: Boolean = false) {
        viewModelScope.launch {
            val current = _uiState.value
            val settings = current.settings
            val vpnCfg = current.vpnConfig

            if (!silent) {
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            }

            // Auto-Detect flow: on AUTO mode with configured VPN, probe LAN fast (2s) first.
            // If LAN is unreachable and VPN isn't connected yet, auto-connect built-in VPN!
            if (!settings.demoMode &&
                settings.password.isNotBlank() &&
                settings.connectionMode == ConnectionMode.AUTO &&
                vpnCfg.isConfigured &&
                vpnCfg.autoConnectOnRemote &&
                VpnEngineManager.state.value == VpnConnectionState.DISCONNECTED &&
                (!silent || !autoVpnAttemptedThisSession)
            ) {
                val lanReachable = repository.probeLocalReachable(settings)
                if (!lanReachable) {
                    autoVpnAttemptedThisSession = true
                    requestStartVpn(isAutoTrigger = true)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                    return@launch
                }
            }

            try {
                val snapshot = repository.fetchSnapshot(settings, builtInVpnConnected())
                _uiState.update {
                    it.copy(
                        devices = snapshot.devices,
                        activeRoute = snapshot.activeRoute,
                        connectedHost = snapshot.connectedHost,
                        defaultBlockRuleId = snapshot.defaultBlockRuleId,
                        defaultBlockEnabled = snapshot.defaultBlockEnabled,
                        isLoading = false,
                        errorMessage = null
                    )
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        activeRoute = if (it.settings.demoMode) ActiveRoute.DEMO else ActiveRoute.DISCONNECTED,
                        errorMessage = t.message ?: "تعذر الاتصال بالراوتر"
                    )
                }
            }
        }
    }

    private fun restartAutoRefresh() {
        autoRefreshJob?.cancel()
        val intervalSec = _uiState.value.settings.refreshInterval.seconds
        if (intervalSec <= 0) return
        autoRefreshJob = viewModelScope.launch {
            while (isActive) {
                delay(intervalSec * 1000L)
                if (!_uiState.value.isActionRunning && !_uiState.value.isProvisioningVpn) {
                    refresh(silent = true)
                }
            }
        }
    }

    fun updateSettings(newSettings: RouterSettings, triggerRefresh: Boolean = true) {
        settingsStore.save(newSettings)
        _uiState.update {
            it.copy(
                settings = newSettings,
                testConnectionError = null,
                routerInfo = null
            )
        }
        restartAutoRefresh()
        if (triggerRefresh) {
            autoVpnAttemptedThisSession = false
            refresh()
        }
    }

    fun testConnection() {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true, testConnectionError = null, routerInfo = null) }
            try {
                val info = repository.testConnection(_uiState.value.settings, builtInVpnConnected())
                _uiState.update {
                    it.copy(
                        isTestingConnection = false,
                        routerInfo = info,
                        activeRoute = info.activeRoute,
                        connectedHost = info.connectedHost,
                        snackbarMessage = "تم الاتصال بنجاح بـ ${info.identity}"
                    )
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isTestingConnection = false,
                        testConnectionError = t.message ?: "فشل الاتصال بالراوتر"
                    )
                }
            }
        }
    }

    // --- Built-in OpenVPN Controls & 3 Setup Modes ---

    fun runAutoVpnSetup() {
        viewModelScope.launch {
            val settings = _uiState.value.settings
            if (settings.demoMode) {
                _uiState.update { it.copy(snackbarMessage = "أوقف الوضع التجريبي أولاً لتفعيل VPN على الراوتر الحقيقي") }
                return@launch
            }
            _uiState.update {
                it.copy(
                    isProvisioningVpn = true,
                    vpnProvisionProgress = "جاري الاتصال بالراوتر على Wi-Fi البيت..."
                )
            }
            try {
                val provisioner = MikroTikVpnProvisioner(settings)
                val result = provisioner.provision { step ->
                    _uiState.update { it.copy(vpnProvisionProgress = step) }
                }
                settingsStore.saveVpnConfig(result.config)
                val updatedSettings = settings.copy(
                    wireguardHost = MikroTikVpnProvisioner.OVPN_LOCAL_IP,
                    connectionMode = ConnectionMode.AUTO
                )
                settingsStore.save(updatedSettings)
                _uiState.update {
                    it.copy(
                        settings = updatedSettings,
                        vpnConfig = result.config,
                        isProvisioningVpn = false,
                        vpnProvisionProgress = null,
                        snackbarMessage = "تم تفعيل الـ VPN المدمج تلقائيًا على ${result.ddnsHost}"
                    )
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isProvisioningVpn = false,
                        vpnProvisionProgress = null,
                        snackbarMessage = "تعذر التفعيل التلقائي: ${t.message ?: "تحقق من اتصال Wi-Fi البيت"}"
                    )
                }
            }
        }
    }

    fun saveManualVpnConfig(
        serverHost: String,
        serverPort: Int,
        protocol: String,
        username: String,
        password: String,
        caCertPem: String
    ) {
        val cleanHost = serverHost.trim()
        if (cleanHost.isBlank()) {
            _uiState.update { it.copy(snackbarMessage = "أدخل عنوان السيرفر أو DDNS أولاً") }
            return
        }
        val safePort = if (serverPort in 1..65535) serverPort else 443
        val cleanProto = if (protocol.lowercase().startsWith("udp")) "udp" else "tcp"
        val lanNet = OvpnProfileBuilder.deriveLanNetwork(_uiState.value.settings.localHost)
        val generated = OvpnProfileBuilder.buildClientProfile(
            host = cleanHost,
            port = safePort,
            protocol = cleanProto,
            lanSubnet = lanNet,
            vpnSubnet = "10.10.20.0",
            caPem = caCertPem.trim().ifBlank { null }
        )
        val config = _uiState.value.vpnConfig.copy(
            setupMode = VpnSetupMode.MANUAL,
            profileContent = generated,
            profileName = "يدوي: $cleanHost:$safePort",
            serverHost = cleanHost,
            serverPort = safePort,
            protocol = cleanProto,
            username = username.trim(),
            password = password,
            caCertPem = caCertPem.trim(),
            configuredAtMillis = System.currentTimeMillis()
        )
        settingsStore.saveVpnConfig(config)
        _uiState.update {
            it.copy(
                vpnConfig = config,
                snackbarMessage = "تم حفظ إعدادات الـ VPN اليدوية"
            )
        }
    }

    fun importOvpnProfile(
        fileName: String,
        content: String,
        username: String,
        password: String
    ) {
        val error = OvpnProfileBuilder.validateProfile(content)
        if (error != null) {
            _uiState.update { it.copy(snackbarMessage = error) }
            return
        }
        val summary = OvpnProfileBuilder.parseProfile(content)
        val config = _uiState.value.vpnConfig.copy(
            setupMode = VpnSetupMode.IMPORT_OVPN,
            profileContent = content,
            profileName = fileName.ifBlank { "${summary.remoteHost}.ovpn" },
            serverHost = summary.remoteHost,
            serverPort = summary.remotePort,
            protocol = summary.protocol,
            username = username.trim(),
            password = password,
            configuredAtMillis = System.currentTimeMillis()
        )
        settingsStore.saveVpnConfig(config)
        _uiState.update {
            it.copy(
                vpnConfig = config,
                snackbarMessage = "تم استيراد ملف VPN بنجاح (${summary.remoteHost}:${summary.remotePort})"
            )
        }
    }

    fun updateVpnCredentials(username: String, password: String) {
        val updated = _uiState.value.vpnConfig.copy(
            username = username.trim(),
            password = password
        )
        settingsStore.saveVpnConfig(updated)
        _uiState.update {
            it.copy(
                vpnConfig = updated,
                snackbarMessage = "تم تحديث بيانات دخول VPN"
            )
        }
    }

    fun setVpnAutoConnect(enabled: Boolean) {
        val updated = _uiState.value.vpnConfig.copy(autoConnectOnRemote = enabled)
        settingsStore.saveVpnConfig(updated)
        _uiState.update { it.copy(vpnConfig = updated) }
    }

    fun clearVpnConfig() {
        VpnEngineManager.stopVpn(getApplication())
        settingsStore.clearVpnConfig()
        _uiState.update {
            it.copy(
                vpnConfig = VpnConfig(),
                snackbarMessage = "تم مسح إعدادات VPN"
            )
        }
    }

    fun toggleVpn() {
        val currentState = _uiState.value.vpnState
        if (currentState == VpnConnectionState.CONNECTED || currentState == VpnConnectionState.CONNECTING) {
            VpnEngineManager.stopVpn(getApplication())
        } else {
            requestStartVpn(isAutoTrigger = false)
        }
    }

    fun requestStartVpn(isAutoTrigger: Boolean = false) {
        val cfg = _uiState.value.vpnConfig
        if (!cfg.isConfigured) {
            if (!isAutoTrigger) {
                _uiState.update { it.copy(snackbarMessage = "فعّل VPN المدمج من شاشة الإعدادات أولاً") }
            }
            return
        }
        val prepareIntent = VpnService.prepare(getApplication())
        if (prepareIntent != null) {
            _uiState.update { it.copy(pendingVpnPermissionIntent = prepareIntent) }
        } else {
            VpnEngineManager.startVpn(getApplication(), cfg, _uiState.value.settings.localHost)
        }
    }

    fun consumeVpnPermissionIntent() {
        _uiState.update { it.copy(pendingVpnPermissionIntent = null) }
    }

    fun onVpnPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(pendingVpnPermissionIntent = null) }
        if (granted) {
            val cfg = _uiState.value.vpnConfig
            if (cfg.isConfigured) {
                VpnEngineManager.startVpn(getApplication(), cfg, _uiState.value.settings.localHost)
            }
        } else {
            _uiState.update { it.copy(snackbarMessage = "يلزم السماح بصلاحية VPN للاتصال عن بُعد") }
        }
    }

    fun clearVpnLogs() {
        VpnEngineManager.clearLogs()
    }

    // --- Existing Device Management Actions ---

    fun approveDevice(device: NetworkDevice) {
        runAction("تم قبول ${device.displayName} وفتح الإنترنت له") {
            repository.approveDevice(_uiState.value.settings, device)
        }
    }

    fun rejectDevice(device: NetworkDevice) {
        runAction("تم حظر ${device.displayName} من الإنترنت") {
            repository.rejectDevice(_uiState.value.settings, device)
        }
    }

    fun renameDevice(device: NetworkDevice, newName: String) {
        if (newName.isBlank()) return
        runAction("تم تغيير اسم الجهاز إلى $newName") {
            repository.renameDevice(_uiState.value.settings, device, newName)
        }
    }

    fun setSpeedLimit(device: NetworkDevice, maxLimit: String) {
        val label = if (maxLimit == "0/0") "بدون حد" else maxLimit
        runAction("تم تحديث حد السرعة إلى $label") {
            repository.setSpeedLimit(_uiState.value.settings, device, maxLimit)
        }
    }

    fun resetCounters(device: NetworkDevice) {
        runAction("تم تصفير عداد الاستهلاك لـ ${device.displayName}") {
            repository.resetDeviceCounters(_uiState.value.settings, device)
        }
    }

    fun toggleDefaultBlock(enable: Boolean) {
        val ruleId = _uiState.value.defaultBlockRuleId
        if (ruleId.isNullOrBlank()) {
            _uiState.update {
                it.copy(snackbarMessage = "قاعدة القفل الافتراضي غير موجودة — شغّل سكريبت الإعداد على MikroTik أولاً")
            }
            return
        }
        val msg = if (enable) "تم تفعيل القفل الافتراضي للأجهزة الجديدة" else "تم إيقاف القفل الافتراضي مؤقتًا"
        runAction(msg) {
            repository.setDefaultBlockEnabled(_uiState.value.settings, ruleId, enable)
        }
    }

    fun setSortOption(option: DeviceSortOption) {
        _uiState.update { it.copy(sortOption = option) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectDevice(ip: String?) {
        _uiState.update { it.copy(selectedDeviceIp = ip) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun runAction(successMessage: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true) }
            try {
                block()
                val snapshot = repository.fetchSnapshot(_uiState.value.settings, builtInVpnConnected())
                _uiState.update {
                    it.copy(
                        devices = snapshot.devices,
                        activeRoute = snapshot.activeRoute,
                        connectedHost = snapshot.connectedHost,
                        defaultBlockRuleId = snapshot.defaultBlockRuleId,
                        defaultBlockEnabled = snapshot.defaultBlockEnabled,
                        isActionRunning = false,
                        snackbarMessage = successMessage
                    )
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        snackbarMessage = "خطأ: " + (t.message ?: "تعذر تنفيذ العملية")
                    )
                }
            }
        }
    }
}

fun displayActiveRoute(route: ActiveRoute, builtInVpnConnected: Boolean): ActiveRoute {
    return if (builtInVpnConnected && route != ActiveRoute.DEMO && route != ActiveRoute.DISCONNECTED) {
        ActiveRoute.WIREGUARD
    } else {
        route
    }
}
