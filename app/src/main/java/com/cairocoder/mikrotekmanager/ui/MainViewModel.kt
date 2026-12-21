package com.cairocoder.mikrotekmanager.ui

import android.app.Application
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cairocoder.mikrotekmanager.BuildConfig
import android.content.Context
import com.cairocoder.mikrotekmanager.data.AnalyticsAggregator
import com.cairocoder.mikrotekmanager.data.AppBlockCatalog
import com.cairocoder.mikrotekmanager.data.AnalyticsDatePreset
import com.cairocoder.mikrotekmanager.data.AnalyticsReport
import com.cairocoder.mikrotekmanager.data.AnalyticsSortOption
import com.cairocoder.mikrotekmanager.data.MikroTikRepository
import com.cairocoder.mikrotekmanager.data.UsageHistoryStore
import java.io.File
import java.time.LocalDate
import com.cairocoder.mikrotekmanager.data.SettingsStore
import com.cairocoder.mikrotekmanager.diagnostics.ConnectionErrorMapper
import com.cairocoder.mikrotekmanager.diagnostics.ConnectionStep
import com.cairocoder.mikrotekmanager.diagnostics.FriendlyConnectionError
import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.ConnectionMode
import com.cairocoder.mikrotekmanager.model.DeviceSortOption
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.model.RouterInfo
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.notifications.NewDeviceMonitorWorker
import com.cairocoder.mikrotekmanager.notifications.NewDeviceNotifier
import com.cairocoder.mikrotekmanager.util.AppLanguage
import com.cairocoder.mikrotekmanager.util.DeviceIdentifier
import com.cairocoder.mikrotekmanager.util.OuiCacheStore
import com.cairocoder.mikrotekmanager.util.OuiOnlineLookup
import com.cairocoder.mikrotekmanager.util.OtaReleaseInfo
import com.cairocoder.mikrotekmanager.util.OtaUpdateManager
import com.cairocoder.mikrotekmanager.util.QrCodeManager
import com.cairocoder.mikrotekmanager.vpn.MikroTikVpnProvisioner
import com.cairocoder.mikrotekmanager.vpn.OvpnProfileBuilder
import com.cairocoder.mikrotekmanager.vpn.VpnConfig
import com.cairocoder.mikrotekmanager.vpn.VpnConnectionSession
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
    val language: AppLanguage = AppLanguage.AR,
    val showSetupWizard: Boolean = false,
    val newDeviceNotificationsEnabled: Boolean = true,
    val settings: RouterSettings = RouterSettings(),
    val vpnConfig: VpnConfig = VpnConfig(),
    val vpnState: VpnConnectionState = VpnConnectionState.DISCONNECTED,
    val vpnAssignedIp: String? = null,
    val vpnLogs: List<String> = emptyList(),
    val vpnSessions: List<VpnConnectionSession> = emptyList(),
    val vpnSteps: List<ConnectionStep> = ConnectionErrorMapper.defaultVpnSteps(),
    val vpnFriendlyError: FriendlyConnectionError? = null,
    val vpnLastError: String? = null,
    val isProvisioningVpn: Boolean = false,
    val vpnProvisionProgress: String? = null,
    val pendingVpnPermissionIntent: Intent? = null,
    val apiTestSteps: List<ConnectionStep> = emptyList(),
    val apiFriendlyError: FriendlyConnectionError? = null,
    val availableUpdate: OtaReleaseInfo? = null,
    val isCheckingUpdate: Boolean = false,
    val otaDownloadProgress: Float? = null,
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
    val analyticsFromDate: LocalDate = LocalDate.now().minusDays(6),
    val analyticsToDate: LocalDate = LocalDate.now(),
    val analyticsPreset: AnalyticsDatePreset? = AnalyticsDatePreset.LAST_7_DAYS,
    val analyticsSort: AnalyticsSortOption = AnalyticsSortOption.TOP_USAGE,
    val analyticsSearchQuery: String = "",
    val analyticsReport: AnalyticsReport = AnalyticsReport.empty(LocalDate.now().minusDays(6), LocalDate.now()),
    val routerCollectorEnabled: Boolean? = null,
    val isSyncingAnalytics: Boolean = false,
    val isLookingUpOui: Boolean = false,
    val searchQuery: String = "",
    val selectedDeviceIp: String? = null
) {
    val displayRoute: ActiveRoute
        get() = displayActiveRoute(activeRoute, vpnState == VpnConnectionState.CONNECTED)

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
    private val usageHistoryStore = UsageHistoryStore(application)
    private val ouiCacheStore = OuiCacheStore(File(application.filesDir, "oui_cache_v1.json"))

    private val _uiState = MutableStateFlow(
        MainUiState(
            language = settingsStore.loadLanguage(),
            showSetupWizard = !settingsStore.hasCompletedSetupWizard(),
            newDeviceNotificationsEnabled = settingsStore.loadNewDeviceNotificationsEnabled(),
            settings = settingsStore.load(),
            vpnConfig = settingsStore.loadVpnConfig()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var autoRefreshJob: Job? = null
    private var networkChangeJob: Job? = null
    private var ouiLookupJob: Job? = null
    private var autoVpnAttemptedThisSession = false
    private var lastNetworkKey: String? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    init {
        recomputeAnalyticsReport()
        observeVpnEngine()
        registerNetworkCallback(application)
        NewDeviceMonitorWorker.schedule(application, _uiState.value.newDeviceNotificationsEnabled)
        refresh()
        restartAutoRefresh()
        checkForUpdates(silent = true)
    }

    private fun registerNetworkCallback(application: Application) {
        val cm = application.getSystemService(ConnectivityManager::class.java) ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                handleNetworkTransition(cm, network)
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                handleNetworkTransition(cm, network, caps)
            }

            override fun onLost(network: Network) {
                repository.evictConnectionPools()
                autoVpnAttemptedThisSession = false
            }
        }
        val req = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            cm.registerNetworkCallback(req, cb)
            networkCallback = cb
        }
    }

    private fun handleNetworkTransition(
        cm: ConnectivityManager,
        network: Network,
        capsOverride: NetworkCapabilities? = null
    ) {
        val caps = capsOverride ?: cm.getNetworkCapabilities(network) ?: return
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return
        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WIFI"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "CELL"
            else -> "OTHER"
        }
        val key = "${network.networkHandle}:$transport"
        if (key == lastNetworkKey) return
        val isFirst = (lastNetworkKey == null)
        lastNetworkKey = key
        if (isFirst) return

        networkChangeJob?.cancel()
        networkChangeJob = viewModelScope.launch {
            repository.evictConnectionPools()
            autoVpnAttemptedThisSession = false
            VpnEngineManager.resetStuckStateForNetworkChange(getApplication())
            _uiState.update { it.copy(errorMessage = null, apiFriendlyError = null) }
            delay(500L)
            refresh(silent = false)
        }
    }

    override fun onCleared() {
        super.onCleared()
        networkChangeJob?.cancel()
        val cm = getApplication<Application>().getSystemService(ConnectivityManager::class.java)
        networkCallback?.let { cb -> runCatching { cm?.unregisterNetworkCallback(cb) } }
        networkCallback = null
    }

    private fun builtInVpnConnected(): Boolean =
        VpnEngineManager.state.value == VpnConnectionState.CONNECTED

    private fun observeVpnEngine() {
        viewModelScope.launch {
            var previousState = VpnConnectionState.DISCONNECTED
            VpnEngineManager.state.collect { newState ->
                _uiState.update { it.copy(vpnState = newState) }
                if (previousState != VpnConnectionState.CONNECTED && newState == VpnConnectionState.CONNECTED) {
                    delay(600L)
                    refresh(silent = false)
                }
                val wasConnected = previousState == VpnConnectionState.CONNECTED
                previousState = newState
                if (wasConnected && newState != VpnConnectionState.CONNECTED && newState != VpnConnectionState.CONNECTING) {
                    refresh(silent = true)
                }
            }
        }
        viewModelScope.launch {
            VpnEngineManager.sessions.collect { sessions ->
                _uiState.update { it.copy(vpnSessions = sessions) }
            }
        }
        viewModelScope.launch {
            VpnEngineManager.steps.collect { steps ->
                _uiState.update { it.copy(vpnSteps = steps) }
            }
        }
        viewModelScope.launch {
            VpnEngineManager.friendlyError.collect { err ->
                _uiState.update { it.copy(vpnFriendlyError = err) }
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

    fun setLanguage(language: AppLanguage) {
        settingsStore.saveLanguage(language)
        _uiState.update { it.copy(language = language) }
    }

    fun openSetupWizard() {
        _uiState.update { it.copy(showSetupWizard = true) }
    }

    fun completeSetupWizard() {
        settingsStore.setSetupWizardCompleted(true)
        _uiState.update { it.copy(showSetupWizard = false) }
        refresh(silent = false)
    }

    fun setNewDeviceNotificationsEnabled(enabled: Boolean) {
        settingsStore.saveNewDeviceNotificationsEnabled(enabled)
        NewDeviceMonitorWorker.schedule(getApplication(), enabled)
        _uiState.update { it.copy(newDeviceNotificationsEnabled = enabled) }
    }

    fun setDeviceType(device: NetworkDevice, type: DeviceType) {
        settingsStore.saveDeviceType(device.macAddress, type)
        _uiState.update { state ->
            state.copy(
                devices = state.devices.map { d ->
                    if (d.macAddress.equals(device.macAddress, ignoreCase = true) && device.macAddress.isNotBlank()) {
                        d.copy(deviceType = type)
                    } else d
                }
            )
        }
    }

    fun refresh(silent: Boolean = false) {
        viewModelScope.launch {
            val current = _uiState.value
            val settings = current.settings
            val vpnCfg = current.vpnConfig

            if (!silent) {
                repository.evictConnectionPools()
                autoVpnAttemptedThisSession = false
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            }

            val vpnSt = VpnEngineManager.state.value
            if (!settings.demoMode &&
                settings.password.isNotBlank() &&
                settings.connectionMode == ConnectionMode.AUTO &&
                vpnCfg.isConfigured &&
                vpnCfg.autoConnectOnRemote &&
                (vpnSt == VpnConnectionState.DISCONNECTED || vpnSt == VpnConnectionState.ERROR) &&
                (!silent || !autoVpnAttemptedThisSession)
            ) {
                val lanReachable = repository.probeLocalReachable(settings)
                if (!lanReachable) {
                    autoVpnAttemptedThisSession = true
                    requestStartVpn(isAutoTrigger = true)
                    _uiState.update { it.copy(isLoading = false, errorMessage = null) }
                    return@launch
                }
            }

            try {
                val firstSeenMap = settingsStore.loadPendingFirstSeenMap()
                val snapshot = repository.fetchSnapshot(
                    settings = settings,
                    preferVpn = builtInVpnConnected(),
                    deviceTypesByMac = settingsStore.loadDeviceTypes(),
                    pendingFirstSeenByMac = firstSeenMap,
                    onlineVendorsByOui = ouiCacheStore.getAllKnownVendors()
                )
                val pending = snapshot.devices.filter { it.status == DeviceStatus.PENDING }
                val syncedFirstSeen = settingsStore.syncPendingFirstSeen(pending.map { it.macAddress })
                val devicesWithSyncedTs = snapshot.devices.map { d ->
                    if (d.status == DeviceStatus.PENDING && d.macAddress.isNotBlank()) {
                        d.copy(requestedAtMillis = syncedFirstSeen[d.macAddress.uppercase()] ?: d.requestedAtMillis)
                    } else d
                }
                usageHistoryStore.recordSnapshot(devicesWithSyncedTs)
                if (settings.demoMode) {
                    usageHistoryStore.seedDemoHistoryIfEmpty(devicesWithSyncedTs)
                }
                if (pending.isNotEmpty() && !settings.demoMode) {
                    NewDeviceNotifier.notifyNewPendingDevices(getApplication(), pending)
                }
                _uiState.update {
                    it.copy(
                        devices = devicesWithSyncedTs,
                        activeRoute = snapshot.activeRoute,
                        connectedHost = snapshot.connectedHost,
                        defaultBlockRuleId = snapshot.defaultBlockRuleId,
                        defaultBlockEnabled = snapshot.defaultBlockEnabled,
                        isLoading = false,
                        errorMessage = null,
                        apiFriendlyError = null
                    )
                }
                recomputeAnalyticsReport()
                triggerOnlineOuiLookups(devicesWithSyncedTs)
            } catch (t: Throwable) {
                val mapped = ConnectionErrorMapper.mapApiError(t)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        activeRoute = if (it.settings.demoMode) ActiveRoute.DEMO else ActiveRoute.DISCONNECTED,
                        errorMessage = "[${mapped.code}] ${mapped.title(it.language)}",
                        apiFriendlyError = mapped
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
                apiFriendlyError = null,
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
            val s = _uiState.value.settings
            val baseSteps = ConnectionErrorMapper.defaultApiSteps(s.localHost, s.wireguardHost)
            _uiState.update {
                it.copy(
                    isTestingConnection = true,
                    testConnectionError = null,
                    apiFriendlyError = null,
                    routerInfo = null,
                    apiTestSteps = ConnectionErrorMapper.advanceSteps(baseSteps, 0, failed = false)
                )
            }
            try {
                if (!builtInVpnConnected()) {
                    val lanOk = repository.probeLocalReachable(s)
                    if (!lanOk) {
                        _uiState.update {
                            it.copy(apiTestSteps = ConnectionErrorMapper.advanceSteps(baseSteps, 1, failed = false))
                        }
                    }
                } else {
                    _uiState.update {
                        it.copy(apiTestSteps = ConnectionErrorMapper.advanceSteps(baseSteps, 1, failed = false))
                    }
                }
                _uiState.update {
                    it.copy(apiTestSteps = ConnectionErrorMapper.advanceSteps(baseSteps, 2, failed = false))
                }
                val info = repository.testConnection(s, builtInVpnConnected())
                _uiState.update {
                    it.copy(
                        isTestingConnection = false,
                        routerInfo = info,
                        activeRoute = info.activeRoute,
                        connectedHost = info.connectedHost,
                        apiTestSteps = ConnectionErrorMapper.markAllDone(baseSteps),
                        apiFriendlyError = null,
                        snackbarMessage = if (it.language == AppLanguage.EN) "Connected to ${info.identity}" else "تم الاتصال بنجاح بـ ${info.identity}"
                    )
                }
            } catch (t: Throwable) {
                val mapped = ConnectionErrorMapper.mapApiError(t)
                _uiState.update {
                    it.copy(
                        isTestingConnection = false,
                        testConnectionError = mapped.title(it.language),
                        apiFriendlyError = mapped,
                        apiTestSteps = ConnectionErrorMapper.advanceSteps(baseSteps, mapped.failedStepIndex, failed = true)
                    )
                }
            }
        }
    }

    // --- OTA Updates ---

    fun checkForUpdates(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _uiState.update { it.copy(isCheckingUpdate = true) }
            val release = runCatching {
                OtaUpdateManager.checkLatestRelease(BuildConfig.VERSION_NAME)
            }.getOrNull()
            _uiState.update { state ->
                state.copy(
                    isCheckingUpdate = false,
                    availableUpdate = release ?: state.availableUpdate,
                    snackbarMessage = if (!silent && release == null) {
                        if (state.language == AppLanguage.EN) "You are already on the latest version (${BuildConfig.VERSION_NAME})"
                        else "لديك أحدث إصدار بالفعل (${BuildConfig.VERSION_NAME})"
                    } else state.snackbarMessage
                )
            }
        }
    }

    fun startOtaUpdate() {
        val release = _uiState.value.availableUpdate ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(otaDownloadProgress = 0.01f) }
            try {
                val apkFile = OtaUpdateManager.downloadApk(getApplication(), release) { p ->
                    _uiState.update { it.copy(otaDownloadProgress = p) }
                }
                _uiState.update { it.copy(otaDownloadProgress = null) }
                OtaUpdateManager.installApk(getApplication(), apkFile)
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        otaDownloadProgress = null,
                        snackbarMessage = "OTA Error: ${t.message ?: "Download failed"}"
                    )
                }
            }
        }
    }

    // --- QR Config Share & Import ---

    fun importQrConfig(rawPayload: String) {
        runCatching {
            val payload = QrCodeManager.decodeConfig(rawPayload)
            val newSettings = QrCodeManager.applyPayloadToSettings(_uiState.value.settings, payload)
            val newVpn = QrCodeManager.applyPayloadToVpn(_uiState.value.vpnConfig, payload)
            settingsStore.save(newSettings)
            settingsStore.saveVpnConfig(newVpn)
            _uiState.update {
                it.copy(
                    settings = newSettings,
                    vpnConfig = newVpn,
                    snackbarMessage = if (it.language == AppLanguage.EN) "Config imported successfully" else "تم استيراد الإعدادات بنجاح"
                )
            }
            refresh(silent = false)
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    snackbarMessage = if (it.language == AppLanguage.EN) "Invalid QR code: ${err.message}" else "كود QR غير صالح: ${err.message}"
                )
            }
        }
    }

    // --- Built-in OpenVPN Controls ---

    fun runAutoVpnSetup() {
        viewModelScope.launch {
            val settings = _uiState.value.settings
            if (settings.demoMode) {
                _uiState.update { it.copy(snackbarMessage = if (it.language == AppLanguage.EN) "Disable Demo Mode first" else "أوقف الوضع التجريبي أولاً لتفعيل VPN على الراوتر الحقيقي") }
                return@launch
            }
            _uiState.update {
                it.copy(
                    isProvisioningVpn = true,
                    vpnProvisionProgress = if (it.language == AppLanguage.EN) "Connecting to router on Home Wi-Fi..." else "جاري الاتصال بالراوتر على Wi-Fi البيت..."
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
                        snackbarMessage = if (it.language == AppLanguage.EN) "Built-in VPN configured on ${result.ddnsHost}" else "تم تفعيل الـ VPN المدمج تلقائيًا على ${result.ddnsHost}"
                    )
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isProvisioningVpn = false,
                        vpnProvisionProgress = null,
                        snackbarMessage = (if (it.language == AppLanguage.EN) "Auto-Setup failed: " else "تعذر التفعيل التلقائي: ") + (t.message ?: "")
                    )
                }
            }
        }
    }

    fun saveManualVpnConfig(serverHost: String, serverPort: Int, protocol: String, username: String, password: String, caCertPem: String) {
        val cleanHost = serverHost.trim()
        if (cleanHost.isBlank()) {
            _uiState.update { it.copy(snackbarMessage = if (it.language == AppLanguage.EN) "Enter Server Host / DDNS first" else "أدخل عنوان السيرفر أو DDNS أولاً") }
            return
        }
        val safePort = if (serverPort in 1..65535) serverPort else 443
        val cleanProto = if (protocol.lowercase().startsWith("udp")) "udp" else "tcp"
        val lanNet = OvpnProfileBuilder.deriveLanNetwork(_uiState.value.settings.localHost)
        val generated = OvpnProfileBuilder.buildClientProfile(cleanHost, safePort, cleanProto, lanNet, "10.10.20.0", caCertPem.trim().ifBlank { null })
        val config = _uiState.value.vpnConfig.copy(
            setupMode = VpnSetupMode.MANUAL,
            profileContent = generated,
            profileName = "Manual: $cleanHost:$safePort",
            serverHost = cleanHost,
            serverPort = safePort,
            protocol = cleanProto,
            username = username.trim(),
            password = password,
            caCertPem = caCertPem.trim(),
            configuredAtMillis = System.currentTimeMillis()
        )
        settingsStore.saveVpnConfig(config)
        _uiState.update { it.copy(vpnConfig = config, snackbarMessage = if (it.language == AppLanguage.EN) "Manual VPN settings saved" else "تم حفظ إعدادات الـ VPN اليدوية") }
    }

    fun importOvpnProfile(fileName: String, content: String, username: String, password: String) {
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
        _uiState.update { it.copy(vpnConfig = config, snackbarMessage = "Imported (${summary.remoteHost}:${summary.remotePort})") }
    }

    fun updateVpnCredentials(username: String, password: String) {
        val updated = _uiState.value.vpnConfig.copy(username = username.trim(), password = password)
        settingsStore.saveVpnConfig(updated)
        _uiState.update { it.copy(vpnConfig = updated, snackbarMessage = if (it.language == AppLanguage.EN) "VPN credentials saved" else "تم تحديث بيانات دخول VPN") }
    }

    fun setVpnAutoConnect(enabled: Boolean) {
        val updated = _uiState.value.vpnConfig.copy(autoConnectOnRemote = enabled)
        settingsStore.saveVpnConfig(updated)
        _uiState.update { it.copy(vpnConfig = updated) }
    }

    fun clearVpnConfig() {
        VpnEngineManager.stopVpn(getApplication())
        settingsStore.clearVpnConfig()
        _uiState.update { it.copy(vpnConfig = VpnConfig(), snackbarMessage = if (it.language == AppLanguage.EN) "VPN config cleared" else "تم مسح إعدادات VPN") }
    }

    fun toggleVpn() {
        repository.evictConnectionPools()
        autoVpnAttemptedThisSession = false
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
                _uiState.update { it.copy(snackbarMessage = if (it.language == AppLanguage.EN) "Configure Built-in VPN in Settings first" else "فعّل VPN المدمج من شاشة الإعدادات أولاً") }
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
            VpnEngineManager.recordPermissionDenied()
            _uiState.update { it.copy(snackbarMessage = if (it.language == AppLanguage.EN) "VPN permission is required" else "يلزم السماح بصلاحية VPN للاتصال عن بُعد") }
        }
    }

    fun clearVpnLogs() {
        VpnEngineManager.clearLogs()
    }

    // --- Device Management, Data Quotas & Parental Controls ---

    fun approveDevice(device: NetworkDevice) {
        runAction(if (_uiState.value.language == AppLanguage.EN) "Allowed ${device.displayName}" else "تم قبول ${device.displayName} وفتح الإنترنت له") {
            repository.approveDevice(_uiState.value.settings, device)
        }
    }

    fun rejectDevice(device: NetworkDevice) {
        runAction(if (_uiState.value.language == AppLanguage.EN) "Blocked ${device.displayName}" else "تم حظر ${device.displayName} من الإنترنت") {
            repository.rejectDevice(_uiState.value.settings, device)
        }
    }

    fun renameDevice(device: NetworkDevice, newName: String) {
        if (newName.isBlank()) return
        runAction(if (_uiState.value.language == AppLanguage.EN) "Renamed to $newName" else "تم تغيير اسم الجهاز إلى $newName") {
            repository.renameDevice(_uiState.value.settings, device, newName)
        }
    }

    fun setDataQuota(device: NetworkDevice, quotaBytes: Long) {
        runAction(if (_uiState.value.language == AppLanguage.EN) "Data quota updated" else "تم تحديث حصة البيانات للجهاز") {
            repository.setDataQuota(_uiState.value.settings, device, quotaBytes, builtInVpnConnected())
        }
    }

    fun resetDataQuota(device: NetworkDevice) {
        runAction(if (_uiState.value.language == AppLanguage.EN) "Data quota reset" else "تم تصفير حصة البيانات لـ ${device.displayName}") {
            repository.resetDataQuota(_uiState.value.settings, device, builtInVpnConnected())
        }
    }

    fun pauseDevice(device: NetworkDevice, timeout: String) {
        runAction(if (_uiState.value.language == AppLanguage.EN) "Paused ${device.displayName} for $timeout" else "تم إيقاف الإنترنت مؤقتًا لـ ${device.displayName} ($timeout)") {
            repository.pauseDevice(_uiState.value.settings, device, timeout, builtInVpnConnected())
        }
    }

    fun resumeDevice(device: NetworkDevice) {
        runAction(if (_uiState.value.language == AppLanguage.EN) "Resumed ${device.displayName}" else "تم استئناف الإنترنت لـ ${device.displayName}") {
            repository.resumeDevice(_uiState.value.settings, device, builtInVpnConnected())
        }
    }

    fun setBedtimeSchedule(device: NetworkDevice, startTime: String, endTime: String) {
        runAction(if (_uiState.value.language == AppLanguage.EN) "Bedtime schedule saved ($startTime – $endTime)" else "تم حفظ جدول النوم ($startTime – $endTime)") {
            repository.setBedtimeSchedule(_uiState.value.settings, device, startTime, endTime, builtInVpnConnected())
        }
    }

    fun removeBedtimeSchedule(device: NetworkDevice) {
        runAction(if (_uiState.value.language == AppLanguage.EN) "Bedtime schedule removed" else "تم إلغاء جدول النوم لـ ${device.displayName}") {
            repository.removeBedtimeSchedule(_uiState.value.settings, device, builtInVpnConnected())
        }
    }

    fun setSpeedLimit(device: NetworkDevice, maxLimit: String) {
        runAction(if (_uiState.value.language == AppLanguage.EN) "Speed limit updated" else "تم تحديث حد السرعة") {
            repository.setSpeedLimit(_uiState.value.settings, device, maxLimit)
        }
    }

    fun resetCounters(device: NetworkDevice) {
        runAction(if (_uiState.value.language == AppLanguage.EN) "Counters reset" else "تم تصفير عداد الاستهلاك لـ ${device.displayName}") {
            repository.resetDeviceCounters(_uiState.value.settings, device)
        }
    }

    fun toggleDefaultBlock(enable: Boolean) {
        val ruleId = _uiState.value.defaultBlockRuleId
        if (ruleId.isNullOrBlank()) {
            _uiState.update {
                it.copy(snackbarMessage = if (it.language == AppLanguage.EN) "Default Block rule not found — run setup script first" else "قاعدة القفل الافتراضي غير موجودة — شغّل سكريبت الإعداد على MikroTik أولاً")
            }
            return
        }
        val msg = if (_uiState.value.language == AppLanguage.EN) {
            if (enable) "Default Block enabled" else "Default Block paused"
        } else {
            if (enable) "تم تفعيل القفل الافتراضي للأجهزة الجديدة" else "تم إيقاف القفل الافتراضي مؤقتًا"
        }
        runAction(msg) {
            repository.setDefaultBlockEnabled(_uiState.value.settings, ruleId, enable)
        }
    }

    fun setSortOption(option: DeviceSortOption) { _uiState.update { it.copy(sortOption = option) } }
    fun setSearchQuery(query: String) { _uiState.update { it.copy(searchQuery = query) } }
    fun selectDevice(ip: String?) { _uiState.update { it.copy(selectedDeviceIp = ip) } }
    fun consumeSnackbar() { _uiState.update { it.copy(snackbarMessage = null) } }

    fun recomputeAnalyticsReport() {
        val st = _uiState.value
        val records = usageHistoryStore.loadRange(st.analyticsFromDate, st.analyticsToDate)
        val liveByKey = st.devices.associateBy { UsageHistoryStore.deviceKey(it.macAddress, it.ip) }
        val report = AnalyticsAggregator.buildReport(
            records = records,
            fromDate = st.analyticsFromDate,
            toDate = st.analyticsToDate,
            sortOption = st.analyticsSort,
            searchQuery = st.analyticsSearchQuery,
            liveDevicesByKey = liveByKey
        )
        _uiState.update { it.copy(analyticsReport = report) }
    }

    fun setAnalyticsDateRange(from: LocalDate, to: LocalDate, preset: AnalyticsDatePreset? = null) {
        val start = if (from <= to) from else to
        val end = if (from <= to) to else from
        _uiState.update {
            it.copy(
                analyticsFromDate = start,
                analyticsToDate = end,
                analyticsPreset = preset
            )
        }
        recomputeAnalyticsReport()
    }

    fun selectAnalyticsPreset(preset: AnalyticsDatePreset) {
        val (from, to) = preset.dateRange()
        setAnalyticsDateRange(from, to, preset)
    }

    fun setAnalyticsSort(sort: AnalyticsSortOption) {
        _uiState.update { it.copy(analyticsSort = sort) }
        recomputeAnalyticsReport()
    }

    fun setAnalyticsSearchQuery(query: String) {
        _uiState.update { it.copy(analyticsSearchQuery = query) }
        recomputeAnalyticsReport()
    }

    fun syncRouterAnalytics(silent: Boolean = true) {
        viewModelScope.launch {
            val st = _uiState.value
            if (!st.settings.demoMode && st.settings.password.isBlank()) {
                recomputeAnalyticsReport()
                return@launch
            }
            if (!silent) {
                _uiState.update { it.copy(isSyncingAnalytics = true) }
            }
            runCatching {
                val preferVpn = builtInVpnConnected()
                val enabled = repository.isRouterUsageCollectorEnabled(st.settings, preferVpn)
                var merged = 0
                if (enabled) {
                    val routerRecords = repository.fetchRouterUsageDb(st.settings, preferVpn)
                    val devicesByIp = _uiState.value.devices.associateBy { it.ip }
                    merged = usageHistoryStore.mergeRouterRecords(routerRecords, devicesByIp)
                }
                _uiState.update {
                    it.copy(
                        routerCollectorEnabled = enabled,
                        isSyncingAnalytics = false,
                        snackbarMessage = if (!silent) {
                            if (it.language == AppLanguage.EN) "Analytics synced ($merged records)" else "تمت مزامنة الإحصائيات ($merged سجل)"
                        } else it.snackbarMessage
                    )
                }
                recomputeAnalyticsReport()
            }.onFailure {
                _uiState.update {
                    it.copy(
                        isSyncingAnalytics = false,
                        snackbarMessage = if (!silent) {
                            if (it.language == AppLanguage.EN) "Showing offline cached history" else "يتم عرض السجل المحفوظ محلياً"
                        } else it.snackbarMessage
                    )
                }
                recomputeAnalyticsReport()
            }
        }
    }

    fun enableRouterUsageCollector() {
        viewModelScope.launch {
            val st = _uiState.value
            _uiState.update { it.copy(isSyncingAnalytics = true) }
            runCatching {
                val preferVpn = builtInVpnConnected()
                repository.installRouterUsageCollector(
                    settings = st.settings,
                    currentDevices = st.devices,
                    preferVpn = preferVpn
                )
                val routerRecords = repository.fetchRouterUsageDb(st.settings, preferVpn)
                val devicesByIp = _uiState.value.devices.associateBy { it.ip }
                usageHistoryStore.mergeRouterRecords(routerRecords, devicesByIp)
                _uiState.update {
                    it.copy(
                        routerCollectorEnabled = true,
                        isSyncingAnalytics = false,
                        snackbarMessage = if (it.language == AppLanguage.EN) {
                            "24/7 Router-Side Logging enabled"
                        } else {
                            "تم تفعيل التسجيل التلقائي 24/7 على الراوتر"
                        }
                    )
                }
                recomputeAnalyticsReport()
            }.onFailure { err ->
                val mapped = ConnectionErrorMapper.mapApiError(err)
                _uiState.update {
                    it.copy(
                        isSyncingAnalytics = false,
                        snackbarMessage = "[${mapped.code}] ${mapped.title(it.language)}"
                    )
                }
            }
        }
    }

    fun exportAnalyticsCsvFile(context: Context): File? {
        return runCatching {
            val report = _uiState.value.analyticsReport
            val csv = AnalyticsAggregator.exportCsv(report)
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val fileName = "mikrotek-usage-${report.fromDate}-to-${report.toDate}.csv"
            val outFile = File(dir, fileName)
            outFile.writeText(csv, Charsets.UTF_8)
            outFile
        }.getOrNull()
    }

    // --- Per-Device App & Category Blocker ---

    fun toggleAppBlock(device: NetworkDevice, appId: String, block: Boolean) {
        val app = AppBlockCatalog.appById(appId) ?: return
        val lang = _uiState.value.language
        val msg = if (block) {
            if (lang == AppLanguage.EN) "Blocked ${app.labelEn} on ${device.displayName}"
            else "تم حظر ${app.labelAr} عن ${device.displayName}"
        } else {
            if (lang == AppLanguage.EN) "Unblocked ${app.labelEn} on ${device.displayName}"
            else "تم إلغاء حظر ${app.labelAr} عن ${device.displayName}"
        }
        runAction(msg) {
            repository.toggleDeviceAppBlock(
                settings = _uiState.value.settings,
                device = device,
                appId = appId,
                block = block,
                preferVpn = builtInVpnConnected()
            )
        }
    }

    fun toggleCategoryBlock(device: NetworkDevice, categoryId: String, block: Boolean) {
        val cat = AppBlockCatalog.categoryById(categoryId) ?: return
        val lang = _uiState.value.language
        val msg = if (block) {
            if (lang == AppLanguage.EN) "Blocked ${cat.labelEn} on ${device.displayName}"
            else "تم حظر فئة ${cat.labelAr} عن ${device.displayName}"
        } else {
            if (lang == AppLanguage.EN) "Unblocked ${cat.labelEn} on ${device.displayName}"
            else "تم إلغاء حظر فئة ${cat.labelAr} عن ${device.displayName}"
        }
        runAction(msg) {
            repository.toggleDeviceCategoryBlock(
                settings = _uiState.value.settings,
                device = device,
                categoryId = categoryId,
                block = block,
                preferVpn = builtInVpnConnected()
            )
        }
    }

    // --- Online OUI Vendor Lookup ---

    private fun triggerOnlineOuiLookups(devices: List<NetworkDevice>) {
        if (ouiLookupJob?.isActive == true) return
        val unknownMacs = devices
            .filter { !it.isRandomizedMac && it.vendorName.isBlank() && it.macAddress.isNotBlank() }
            .map { it.macAddress }
        if (unknownMacs.isEmpty()) return

        ouiLookupJob = viewModelScope.launch {
            val discovered = OuiOnlineLookup.lookupBatch(
                macs = unknownMacs,
                cache = ouiCacheStore,
                maxPerCycle = 3,
                delayMs = 350L
            )
            if (discovered.isNotEmpty()) {
                applyOnlineVendorsToUiState(discovered)
            }
        }
    }

    fun lookupDeviceOnline(device: NetworkDevice) {
        val lang = _uiState.value.language
        if (device.macAddress.isBlank()) return
        if (device.isRandomizedMac) {
            _uiState.update {
                it.copy(
                    snackbarMessage = if (lang == AppLanguage.EN) {
                        "Private Wi-Fi uses a randomized MAC — online vendor lookup isn't available"
                    } else {
                        "الجهاز يستخدم MAC عشوائي (Private Wi-Fi) — لا يمكن البحث عن الشركة أونلاين"
                    }
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLookingUpOui = true) }
            val oui6 = OuiOnlineLookup.normalizeOui6(device.macAddress)
            val vendor = if (oui6 != null) {
                val found = OuiOnlineLookup.lookupVendorOnline(device.macAddress)
                ouiCacheStore.put(oui6, found)
                found
            } else null

            if (!vendor.isNullOrBlank() && oui6 != null) {
                applyOnlineVendorsToUiState(mapOf(oui6 to vendor))
                val classified = DeviceIdentifier.classifyVendor(vendor)?.vendorName ?: vendor
                _uiState.update {
                    it.copy(
                        isLookingUpOui = false,
                        snackbarMessage = if (lang == AppLanguage.EN) {
                            "Identified vendor: $classified"
                        } else {
                            "تم التعرف على الشركة: $classified"
                        }
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLookingUpOui = false,
                        snackbarMessage = if (lang == AppLanguage.EN) {
                            "No online vendor record found for this MAC"
                        } else {
                            "لم يتم العثور على اسم شركة لهذا الـ MAC أونلاين"
                        }
                    )
                }
            }
        }
    }

    private fun applyOnlineVendorsToUiState(discovered: Map<String, String>) {
        val savedTypes = settingsStore.loadDeviceTypes()
        _uiState.update { state ->
            state.copy(
                devices = state.devices.map { d ->
                    val oui6 = OuiOnlineLookup.normalizeOui6(d.macAddress)
                    val rawVendor = oui6?.let { discovered[it] } ?: return@map d
                    val id = DeviceIdentifier.identify(
                        mac = d.macAddress,
                        hostName = d.hostName,
                        classId = null,
                        nickname = d.nickname,
                        savedType = savedTypes[d.macAddress.uppercase()],
                        ip = d.ip,
                        onlineVendorName = rawVendor
                    )
                    d.copy(
                        vendorName = id.vendorName.ifBlank { d.vendorName },
                        deviceType = if (savedTypes[d.macAddress.uppercase()] != null) d.deviceType else id.deviceType,
                        resolvedName = if (d.nickname.isBlank()) id.displayName else d.resolvedName,
                        recommendedNameAr = id.recommendedNameAr ?: d.recommendedNameAr,
                        recommendedNameEn = id.recommendedNameEn ?: d.recommendedNameEn,
                        recommendationReason = id.recommendationReason ?: d.recommendationReason
                    )
                }
            )
        }
    }

    private fun runAction(successMessage: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true) }
            try {
                block()
                val snapshot = repository.fetchSnapshot(
                    settings = _uiState.value.settings,
                    preferVpn = builtInVpnConnected(),
                    deviceTypesByMac = settingsStore.loadDeviceTypes(),
                    pendingFirstSeenByMac = settingsStore.loadPendingFirstSeenMap(),
                    onlineVendorsByOui = ouiCacheStore.getAllKnownVendors()
                )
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
                val mapped = ConnectionErrorMapper.mapApiError(t)
                _uiState.update {
                    it.copy(
                        isActionRunning = false,
                        apiFriendlyError = mapped,
                        snackbarMessage = "[${mapped.code}] ${mapped.title(it.language)}"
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
