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
import com.cairocoder.mikrotekmanager.data.ActivityEventType
import com.cairocoder.mikrotekmanager.data.ActivityLogEntry
import com.cairocoder.mikrotekmanager.data.ActivityLogStore
import com.cairocoder.mikrotekmanager.data.AdultBlockPolicy
import com.cairocoder.mikrotekmanager.data.AnalyticsAggregator
import com.cairocoder.mikrotekmanager.data.DeviceCategory
import com.cairocoder.mikrotekmanager.data.DeviceCategoryStore
import com.cairocoder.mikrotekmanager.data.DeviceKnowledgeStore
import com.cairocoder.mikrotekmanager.data.DeviceModelCatalog
import com.cairocoder.mikrotekmanager.data.ModelScanPolicy
import com.cairocoder.mikrotekmanager.network.LanModelDiscovery
import com.cairocoder.mikrotekmanager.network.ModelOnlineLookup
import com.cairocoder.mikrotekmanager.data.SafeDnsAndWebBlock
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
import com.cairocoder.mikrotekmanager.model.RouterApiBadgeStatus
import com.cairocoder.mikrotekmanager.model.ConnectionMode
import com.cairocoder.mikrotekmanager.model.DeviceSortOption
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.model.RouterInfo
import com.cairocoder.mikrotekmanager.data.DeviceAnalyticsRow
import com.cairocoder.mikrotekmanager.model.CollectorStatus
import com.cairocoder.mikrotekmanager.model.DeepDeviceSummary
import com.cairocoder.mikrotekmanager.model.DeepDrillDownState
import com.cairocoder.mikrotekmanager.model.DrillDownLevel
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.model.TrafficFlowStatus
import com.cairocoder.mikrotekmanager.network.DeepAnalyticsClient
import java.time.ZoneId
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
import com.cairocoder.mikrotekmanager.vpn.VpnAutoConnectPolicy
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
import kotlinx.coroutines.sync.withLock

data class MainUiState(
    val language: AppLanguage = AppLanguage.AR,
    val showSetupWizard: Boolean = false,
    val newDeviceNotificationsEnabled: Boolean = true,
    val settings: RouterSettings = RouterSettings(),
    val vpnConfig: VpnConfig = VpnConfig(),
    val vpnState: VpnConnectionState = VpnConnectionState.DISCONNECTED,
    val vpnManuallyDisconnected: Boolean = false,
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
    /** v1.9.4: true only while a pull-to-refresh gesture refresh is running. */
    val isPullRefreshing: Boolean = false,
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
    val isScanningModels: Boolean = false,
    val checkingDeviceMacs: Set<String> = emptySet(),
    val searchQuery: String = "",
    val selectedDeviceIp: String? = null,
    val consecutiveRefreshFailures: Int = 0,
    val categories: List<DeviceCategory> = DeviceCategoryStore.DEFAULT_CATEGORIES,
    val selectedCategoryFilterId: String? = null,
    val analyticsCategoryFilterId: String? = null,
    val activityLog: List<ActivityLogEntry> = emptyList(),
    val routerPingMs: Long? = null,
    val isCheckingHealth: Boolean = false,
    val isRebootingRouter: Boolean = false,
    val homeWideSafeDnsEnabled: Boolean = false,
    val cloudApiUrl: String = TrafficFlowStatus.DEFAULT_CLOUD_API_URL,
    val cloudApiToken: String = "",
    val trafficFlowStatus: TrafficFlowStatus? = null,
    val collectorStatus: CollectorStatus? = null,
    val isConfiguringTrafficFlow: Boolean = false,
    val deepDevicesByIp: Map<String, DeepDeviceSummary> = emptyMap(),
    val deepDevicesByMac: Map<String, DeepDeviceSummary> = emptyMap(),
    val deepDrillDown: DeepDrillDownState = DeepDrillDownState()
) {
    val displayRoute: ActiveRoute
        get() = displayActiveRoute(activeRoute, vpnState == VpnConnectionState.CONNECTED)

    val routerBadgeStatus: RouterApiBadgeStatus
        get() = computeRouterBadgeStatus(
            activeRoute = activeRoute,
            isLoading = isLoading,
            vpnConnected = vpnState == VpnConnectionState.CONNECTED,
            consecutiveFailures = consecutiveRefreshFailures
        )

    val pendingDevices: List<NetworkDevice>
        get() = devices.filter { it.status == DeviceStatus.PENDING }

    val approvedDevices: List<NetworkDevice>
        get() {
            val q = searchQuery.trim().lowercase()
            val catFilter = selectedCategoryFilterId
            val filtered = devices.filter { d ->
                d.status == DeviceStatus.APPROVED &&
                    (catFilter == null || d.categoryId == catFilter) && (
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

    val autoNameableDevices: List<NetworkDevice>
        get() = devices.filter { d ->
            d.nickname.isBlank() &&
                d.macAddress.isNotBlank() &&
                (d.exactModel.isNotBlank() || !d.recommendedName(language == AppLanguage.AR).isNullOrBlank())
        }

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
    private val knowledgeStore = DeviceKnowledgeStore(File(application.filesDir, "device_knowledge_v1.json"))
    private val categoryStore = DeviceCategoryStore(File(application.filesDir, "device_categories_v1.json"))
    private val activityLogStore = ActivityLogStore(File(application.filesDir, "activity_log_v1.json"))

    private val _uiState = MutableStateFlow(
        MainUiState(
            language = settingsStore.loadLanguage(),
            showSetupWizard = !settingsStore.hasCompletedSetupWizard(),
            newDeviceNotificationsEnabled = settingsStore.loadNewDeviceNotificationsEnabled(),
            settings = settingsStore.load(),
            vpnConfig = settingsStore.loadVpnConfig(),
            vpnManuallyDisconnected = settingsStore.loadVpnManuallyDisconnected(),
            categories = categoryStore.getAll(),
            activityLog = activityLogStore.getAll(),
            cloudApiUrl = settingsStore.loadCloudApiUrl(),
            cloudApiToken = settingsStore.loadCloudApiToken()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var autoRefreshJob: Job? = null
    private var networkChangeJob: Job? = null
    private var ouiLookupJob: Job? = null
    private var modelScanJob: Job? = null
    private val deepAnalyticsClient = DeepAnalyticsClient()
    private var lastDnsPushMillis: Long = 0L
    private val cloudRegisterMutex = kotlinx.coroutines.sync.Mutex()
    private var cloudRouterWanIp: String = settingsStore.loadCloudRouterWanIp()
    private var lastAutoLanScanMillis: Long = 0L
    private val scannedPendingMacs = java.util.Collections.synchronizedSet(HashSet<String>())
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
                val manuallyOff = settingsStore.loadVpnManuallyDisconnected() || _uiState.value.vpnManuallyDisconnected
                val cfg = _uiState.value.vpnConfig
                if (VpnAutoConnectPolicy.shouldAutoReconnectOnNetworkChange(manuallyOff, cfg.isConfigured, cfg.autoConnectOnRemote)) {
                    autoVpnAttemptedThisSession = false
                }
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
            val manuallyOff = settingsStore.loadVpnManuallyDisconnected() || _uiState.value.vpnManuallyDisconnected
            val cfg = _uiState.value.vpnConfig
            if (VpnAutoConnectPolicy.shouldAutoReconnectOnNetworkChange(manuallyOff, cfg.isConfigured, cfg.autoConnectOnRemote)) {
                autoVpnAttemptedThisSession = false
                VpnEngineManager.resetStuckStateForNetworkChange(getApplication())
            }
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
                    if (!settingsStore.loadVpnManuallyDisconnected() && !_uiState.value.vpnManuallyDisconnected) {
                        refresh(silent = true)
                    }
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
        knowledgeStore.recordDevice(
            mac = device.macAddress,
            name = device.displayName,
            vendor = device.vendorName,
            deviceType = type,
            osHint = device.osHint
        )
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

    private var pullRefreshJob: Job? = null

    /**
     * v1.9.4: Pull-to-refresh from any main tab. Runs the same refresh as the top-bar button and
     * keeps the dedicated pull indicator visible until it finishes. On the Analytics tab it also
     * syncs the router usage collector (silently, no snackbar).
     */
    fun pullToRefresh(includeAnalyticsSync: Boolean = false) {
        if (pullRefreshJob?.isActive == true) return
        pullRefreshJob = viewModelScope.launch {
            _uiState.update { it.copy(isPullRefreshing = true) }
            try {
                // v2.0.4: Check latest.json for app updates in parallel (non-blocking, silent on errors)
                checkForUpdates(silent = true)
                kotlinx.coroutines.withTimeoutOrNull(45_000L) {
                    refresh(silent = false).join()
                    if (includeAnalyticsSync) {
                        syncRouterAnalytics(silent = true).join()
                    }
                }
            } finally {
                _uiState.update { it.copy(isPullRefreshing = false) }
            }
        }
    }

    fun refresh(silent: Boolean = false): Job {
        return viewModelScope.launch {
            val current = _uiState.value
            val settings = current.settings
            val vpnCfg = current.vpnConfig

            if (!silent) {
                repository.evictConnectionPools()
                autoVpnAttemptedThisSession = false
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            }

            val vpnSt = VpnEngineManager.state.value
            val manuallyOff = settingsStore.loadVpnManuallyDisconnected() || current.vpnManuallyDisconnected
            if (VpnAutoConnectPolicy.shouldAutoStartVpn(
                    demoMode = settings.demoMode,
                    hasRouterPassword = settings.password.isNotBlank(),
                    isAutoConnectionMode = settings.connectionMode == ConnectionMode.AUTO,
                    vpnConfigured = vpnCfg.isConfigured,
                    autoConnectOnRemote = vpnCfg.autoConnectOnRemote,
                    vpnManuallyDisconnected = manuallyOff,
                    currentVpnState = vpnSt,
                    isSilentRefresh = silent,
                    alreadyAttemptedThisSession = autoVpnAttemptedThisSession
                )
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
                val mergedVendors = LinkedHashMap<String, String>().apply {
                    putAll(ouiCacheStore.getAllKnownVendors())
                    putAll(knowledgeStore.getAllKnownVendors())
                }
                val snapshot = repository.fetchSnapshot(
                    settings = settings,
                    preferVpn = builtInVpnConnected(),
                    deviceTypesByMac = settingsStore.loadDeviceTypes(),
                    pendingFirstSeenByMac = firstSeenMap,
                    onlineVendorsByOui = mergedVendors,
                    knownDevicesByMac = knowledgeStore.getAllKnownDevices(),
                    deviceCategoriesByMac = categoryStore.getDeviceCategoryMap()
                )
                val pending = snapshot.devices.filter { it.status == DeviceStatus.PENDING }
                val syncedFirstSeen = settingsStore.syncPendingFirstSeen(pending.map { it.macAddress })
                val devicesWithSyncedTs = snapshot.devices.map { d ->
                    if (d.status == DeviceStatus.PENDING && d.macAddress.isNotBlank()) {
                        d.copy(requestedAtMillis = syncedFirstSeen[d.macAddress.uppercase()] ?: d.requestedAtMillis)
                    } else d
                }
                knowledgeStore.learnFromDevices(devicesWithSyncedTs)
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
                        homeWideSafeDnsEnabled = snapshot.homeWideSafeDnsEnabled,
                        isLoading = false,
                        errorMessage = null,
                        apiFriendlyError = null,
                        consecutiveRefreshFailures = 0
                    )
                }
                recomputeAnalyticsReport()
                triggerOnlineOuiLookups(devicesWithSyncedTs)
                triggerAutomaticModelEnrichment(devicesWithSyncedTs, snapshot.activeRoute)
                triggerDnsCacheSync(devicesWithSyncedTs)
            } catch (t: Throwable) {
                val mapped = ConnectionErrorMapper.mapApiError(t)
                _uiState.update { state ->
                    val nextFailures = state.consecutiveRefreshFailures + 1
                    val keepTransientRoute = builtInVpnConnected() &&
                        nextFailures < 2 &&
                        state.activeRoute != ActiveRoute.DISCONNECTED &&
                        !state.settings.demoMode
                    state.copy(
                        isLoading = false,
                        consecutiveRefreshFailures = nextFailures,
                        activeRoute = when {
                            state.settings.demoMode -> ActiveRoute.DEMO
                            keepTransientRoute -> state.activeRoute
                            else -> ActiveRoute.DISCONNECTED
                        },
                        errorMessage = if (keepTransientRoute) null else "[${mapped.code}] ${mapped.title(state.language)}",
                        apiFriendlyError = if (keepTransientRoute) state.apiFriendlyError else mapped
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

    fun checkForUpdates(silent: Boolean = false): Job {
        return viewModelScope.launch {
            if (!silent) _uiState.update { it.copy(isCheckingUpdate = true) }
            val release = runCatching {
                OtaUpdateManager.checkLatestRelease(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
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
        _uiState.update { it.copy(vpnConfig = VpnConfig(), vpnManuallyDisconnected = false, snackbarMessage = if (it.language == AppLanguage.EN) "VPN config cleared" else "تم مسح إعدادات VPN") }
    }

    fun toggleVpn() {
        repository.evictConnectionPools()
        val currentState = _uiState.value.vpnState
        if (currentState == VpnConnectionState.CONNECTED || currentState == VpnConnectionState.CONNECTING) {
            // Persist manual disconnect IMMEDIATELY before stopping service so no callback or refresh revives VPN
            settingsStore.saveVpnManuallyDisconnected(true)
            _uiState.update { it.copy(vpnManuallyDisconnected = true) }
            networkChangeJob?.cancel()
            autoVpnAttemptedThisSession = true
            VpnEngineManager.stopVpn(getApplication())
        } else {
            settingsStore.saveVpnManuallyDisconnected(false)
            _uiState.update { it.copy(vpnManuallyDisconnected = false) }
            autoVpnAttemptedThisSession = false
            requestStartVpn(isAutoTrigger = false)
        }
    }

    fun requestStartVpn(isAutoTrigger: Boolean = false) {
        if (isAutoTrigger && (settingsStore.loadVpnManuallyDisconnected() || _uiState.value.vpnManuallyDisconnected)) {
            return
        }
        if (!isAutoTrigger) {
            settingsStore.saveVpnManuallyDisconnected(false)
            _uiState.update { it.copy(vpnManuallyDisconnected = false) }
        }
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
            recordActivity(
                ActivityEventType.DEVICE_APPROVED,
                "تم السماح للجهاز بالاتصال",
                "Allowed device onto network",
                device.displayName,
                device.macAddress
            )
        }
    }

    fun rejectDevice(device: NetworkDevice) {
        runAction(if (_uiState.value.language == AppLanguage.EN) "Blocked ${device.displayName}" else "تم حظر ${device.displayName} من الإنترنت") {
            repository.rejectDevice(_uiState.value.settings, device)
            recordActivity(
                ActivityEventType.DEVICE_BLOCKED,
                "تم حظر الجهاز من الإنترنت",
                "Blocked device from internet",
                device.displayName,
                device.macAddress
            )
        }
    }

    fun renameDevice(device: NetworkDevice, newName: String) {
        if (newName.isBlank()) return
        runAction(if (_uiState.value.language == AppLanguage.EN) "Renamed to $newName" else "تم تغيير اسم الجهاز إلى $newName") {
            repository.renameDevice(_uiState.value.settings, device, newName)
            knowledgeStore.recordDevice(
                mac = device.macAddress,
                name = newName.trim(),
                vendor = device.vendorName,
                deviceType = device.deviceType,
                osHint = device.osHint
            )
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
            recordActivity(
                ActivityEventType.DEVICE_PAUSED,
                "إيقاف مؤقت للإنترنت ($timeout)",
                "Paused internet ($timeout)",
                device.displayName,
                device.macAddress
            )
        }
    }

    fun resumeDevice(device: NetworkDevice) {
        runAction(if (_uiState.value.language == AppLanguage.EN) "Resumed ${device.displayName}" else "تم استئناف الإنترنت لـ ${device.displayName}") {
            repository.resumeDevice(_uiState.value.settings, device, builtInVpnConnected())
            recordActivity(
                ActivityEventType.DEVICE_UNPAUSED,
                "استئناف الإنترنت للجهاز",
                "Resumed internet for device",
                device.displayName,
                device.macAddress
            )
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
        val catsById = st.categories.associateBy { it.id }
        val report = AnalyticsAggregator.buildReport(
            records = records,
            fromDate = st.analyticsFromDate,
            toDate = st.analyticsToDate,
            sortOption = st.analyticsSort,
            searchQuery = st.analyticsSearchQuery,
            liveDevicesByKey = liveByKey,
            selectedCategoryId = st.analyticsCategoryFilterId,
            categoriesById = catsById,
            deviceCategoriesByMac = categoryStore.getDeviceCategoryMap()
        )
        _uiState.update { it.copy(analyticsReport = report) }
    }

    fun selectDeviceCategoryFilter(categoryId: String?) {
        _uiState.update { it.copy(selectedCategoryFilterId = categoryId) }
    }

    fun selectAnalyticsCategoryFilter(categoryId: String?) {
        _uiState.update { it.copy(analyticsCategoryFilterId = categoryId) }
        recomputeAnalyticsReport()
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
        viewModelScope.launch { refreshDeepDevicesForCurrentRange() }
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

    fun syncRouterAnalytics(silent: Boolean = true): Job {
        return viewModelScope.launch {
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
                refreshDeepAnalytics(silent = true)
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
            recordActivity(
                ActivityEventType.APP_BLOCK_CHANGED,
                if (block) "حظر تطبيق ${app.labelAr}" else "إلغاء حظر تطبيق ${app.labelAr}",
                if (block) "Blocked ${app.labelEn}" else "Unblocked ${app.labelEn}",
                device.displayName,
                device.macAddress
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
            .filter { d ->
                !d.isRandomizedMac &&
                    d.vendorName.isBlank() &&
                    d.macAddress.isNotBlank() &&
                    (OuiOnlineLookup.normalizeOui6(d.macAddress)?.let { knowledgeStore.getVendor(it) } == null)
            }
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
                val classifiedType = DeviceIdentifier.classifyVendor(vendor)?.defaultType ?: DeviceType.OTHER
                knowledgeStore.recordVendor(oui6, vendor, classifiedType, source = "online")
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
        for ((oui6, vendorName) in discovered) {
            val classified = DeviceIdentifier.classifyVendor(vendorName)
            knowledgeStore.recordVendor(
                oui6 = oui6,
                vendor = classified?.vendorName ?: vendorName,
                deviceType = classified?.defaultType ?: DeviceType.OTHER,
                source = "online"
            )
        }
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


    // --- Deep Model Discovery (LAN mDNS/SSDP/NetBIOS + Offline Catalog + Online Lookup across ALL tabs) ---

    private fun triggerAutomaticModelEnrichment(devices: List<NetworkDevice>, route: ActiveRoute) {
        if (modelScanJob?.isActive == true) return
        val now = System.currentTimeMillis()
        val newPending = ModelScanPolicy.newPendingMacs(devices, scannedPendingMacs.toSet())
        val shouldRunLan = ModelScanPolicy.shouldRunAutomaticLanScan(
            route = route,
            nowMillis = now,
            lastScanMillis = lastAutoLanScanMillis,
            hasNewPending = newPending.isNotEmpty()
        )
        val rawCodeTargets = devices.filter { d ->
            d.exactModel.isBlank() && DeviceModelCatalog.extractRawModelCode(d.hostName) != null
        }
        if (!shouldRunLan && rawCodeTargets.isEmpty()) return

        if (shouldRunLan) {
            lastAutoLanScanMillis = now
            scannedPendingMacs.addAll(newPending)
        }
        modelScanJob = viewModelScope.launch {
            runModelDiscoveryPass(
                targetDevices = devices,
                allowLanScan = shouldRunLan,
                showProgressAndToast = false,
                enableMulticast = route == ActiveRoute.LOCAL
            )
        }
    }

    fun scanDeviceModels() {
        if (_uiState.value.isScanningModels) return
        modelScanJob?.cancel()
        modelScanJob = viewModelScope.launch {
            runModelDiscoveryPass(
                targetDevices = _uiState.value.devices,
                allowLanScan = ModelScanPolicy.canProbeLan(_uiState.value.activeRoute) || _uiState.value.settings.demoMode,
                showProgressAndToast = true,
                enableMulticast = _uiState.value.activeRoute == ActiveRoute.LOCAL
            )
        }
    }

    private suspend fun runModelDiscoveryPass(
        targetDevices: List<NetworkDevice>,
        allowLanScan: Boolean,
        showProgressAndToast: Boolean,
        enableMulticast: Boolean = true
    ) {
        val lang = _uiState.value.language
        if (showProgressAndToast) {
            _uiState.update { it.copy(isScanningModels = true) }
        }
        var discoveredCount = 0
        try {
            val savedTypes = settingsStore.loadDeviceTypes()
            val byIp = targetDevices.associateBy { it.ip }
            val updatedByMac = LinkedHashMap<String, Triple<String, String, DeviceType>>() // mac -> (exactModel, source, type)
            val vendorByMac = LinkedHashMap<String, String>()

            // 1. Active LAN discovery (SSDP/UPnP + mDNS/Bonjour + NetBIOS + rDNS)
            if (allowLanScan) {
                val unnamedOnlineIps = ModelScanPolicy.prioritizeProbeIps(targetDevices)
                val lanResults = LanModelDiscovery.discoverOnLan(
                    targetIps = unnamedOnlineIps,
                    context = getApplication(),
                    enableMulticast = enableMulticast
                )
                for ((ip, found) in lanResults) {
                    val dev = byIp[ip] ?: continue
                    val macKey = dev.macAddress.uppercase()
                    if (macKey.isBlank()) continue
                    if (found.exactModel.isNotBlank()) {
                        updatedByMac[macKey] = Triple(found.exactModel, found.source, found.deviceType)
                        if (found.vendor.isNotBlank()) vendorByMac[macKey] = found.vendor
                    }
                }
            }

            // 2. Offline catalog + Online model code lookup for ALL unnamed devices (Approved, Pending, AND Blocked!)
            for (d in targetDevices) {
                val macKey = d.macAddress.uppercase()
                if (macKey.isBlank() || updatedByMac.containsKey(macKey)) continue

                // Offline catalog check on hostname / neighborHint
                val offlineMatch = DeviceModelCatalog.decodeAny(d.hostName)
                    ?: DeviceModelCatalog.decodeAny(d.neighborHint)
                if (offlineMatch != null && offlineMatch.isExactModel && d.exactModel.isBlank()) {
                    updatedByMac[macKey] = Triple(offlineMatch.marketingName, "DHCP Model", offlineMatch.deviceType)
                    if (offlineMatch.vendor.isNotBlank()) vendorByMac[macKey] = offlineMatch.vendor
                    continue
                }

                // Online lookup for uncatalogued raw model codes (SM-*, CPH*, RMX*, V2*, Xiaomi)
                val rawCode = DeviceModelCatalog.extractRawModelCode(d.hostName)
                if (rawCode != null && d.exactModel.isBlank()) {
                    val onlineMatch = ModelOnlineLookup.lookupModelOnline(rawCode)
                    if (onlineMatch != null) {
                        updatedByMac[macKey] = Triple(onlineMatch.marketingName, "Online Model", onlineMatch.deviceType)
                        if (onlineMatch.vendor.isNotBlank()) vendorByMac[macKey] = onlineMatch.vendor
                    }
                }
            }

            // 3. Online OUI vendor lookup for any remaining unknown-vendor MACs across ALL 3 tabs
            val unknownOuiMacs = targetDevices
                .filter { d ->
                    !d.isRandomizedMac &&
                        d.vendorName.isBlank() &&
                        d.macAddress.isNotBlank() &&
                        !vendorByMac.containsKey(d.macAddress.uppercase()) &&
                        (OuiOnlineLookup.normalizeOui6(d.macAddress)?.let { knowledgeStore.getVendor(it) } == null)
                }
                .map { it.macAddress }
            if (unknownOuiMacs.isNotEmpty()) {
                val ouiDiscovered = OuiOnlineLookup.lookupBatch(
                    macs = unknownOuiMacs,
                    cache = ouiCacheStore,
                    maxPerCycle = if (showProgressAndToast) 8 else 3,
                    delayMs = 250L
                )
                if (ouiDiscovered.isNotEmpty()) {
                    applyOnlineVendorsToUiState(ouiDiscovered)
                    discoveredCount += ouiDiscovered.size
                }
            }

            // 4. Persist discovered exact models permanently in DeviceKnowledgeStore & apply to UI state
            if (updatedByMac.isNotEmpty()) {
                discoveredCount += updatedByMac.size
                for ((macKey, info) in updatedByMac) {
                    val (model, source, type) = info
                    val vendor = vendorByMac[macKey].orEmpty()
                    knowledgeStore.recordDevice(
                        mac = macKey,
                        vendor = vendor.takeIf { it.isNotBlank() },
                        deviceType = type.takeIf { it != DeviceType.OTHER },
                        exactModel = model,
                        discoverySource = source
                    )
                }
                _uiState.update { state ->
                    state.copy(
                        devices = state.devices.map { d ->
                            val macKey = d.macAddress.uppercase()
                            val found = updatedByMac[macKey] ?: return@map d
                            val (model, source, type) = found
                            val foundVendor = vendorByMac[macKey].orEmpty()
                            val resolvedType = if (savedTypes[macKey] != null) d.deviceType
                            else if (type != DeviceType.OTHER) type else d.deviceType
                            d.copy(
                                exactModel = model,
                                discoverySource = source,
                                vendorName = d.vendorName.ifBlank { foundVendor },
                                deviceType = resolvedType,
                                resolvedName = if (d.nickname.isBlank()) model else d.resolvedName,
                                recommendedNameAr = model,
                                recommendedNameEn = model,
                                recommendationReason = source
                            )
                        }
                    )
                }
            }
        } finally {
            if (showProgressAndToast) {
                _uiState.update {
                    it.copy(
                        isScanningModels = false,
                        snackbarMessage = if (discoveredCount > 0) {
                            if (lang == AppLanguage.EN) "Discovered $discoveredCount device model(s)!"
                            else "تم التعرّف على $discoveredCount موديل جهاز بنجاح!"
                        } else {
                            if (lang == AppLanguage.EN) "Scan complete — all discoverable models are up to date"
                            else "انتهى الفحص — كل الموديلات القابلة للتعرّف محدّثة"
                        }
                    )
                }
            }
        }
    }

    /** Per-device "Check Type": targeted LAN probes + offline catalog + online model/OUI lookup for ONE device. */
    fun checkDeviceType(device: NetworkDevice) {
        val macKey = device.macAddress.trim().uppercase()
        if (macKey.isBlank()) return
        if (macKey in _uiState.value.checkingDeviceMacs) return
        _uiState.update { it.copy(checkingDeviceMacs = it.checkingDeviceMacs + macKey) }
        viewModelScope.launch {
            val lang = _uiState.value.language
            val isArabic = lang != AppLanguage.EN
            val route = _uiState.value.activeRoute
            var foundModel = ""
            var foundSource = ""
            var foundType = DeviceType.OTHER
            var foundVendor = ""
            var lanProbed = false
            try {
                // a) Targeted LAN probes for this IP (unicast SSDP, Samsung SmartView, mDNS, NetBIOS, rDNS)
                if (device.ip.isNotBlank() && (ModelScanPolicy.canProbeLan(route) || _uiState.value.settings.demoMode)) {
                    lanProbed = true
                    val lan = runCatching {
                        LanModelDiscovery.discoverOnLan(
                            targetIps = listOf(device.ip),
                            context = getApplication(),
                            enableMulticast = route == ActiveRoute.LOCAL
                        )
                    }.getOrDefault(emptyMap())
                    lan[device.ip]?.let { hit ->
                        if (hit.exactModel.isNotBlank()) {
                            foundModel = hit.exactModel
                            foundSource = hit.source
                            foundType = hit.deviceType
                            foundVendor = hit.vendor
                        }
                    }
                }

                // Offline catalog on hostname / neighbor hint
                if (foundModel.isBlank()) {
                    val offline = DeviceModelCatalog.decodeAny(device.hostName)
                        ?: DeviceModelCatalog.decodeAny(device.neighborHint)
                    if (offline != null && offline.isExactModel) {
                        foundModel = offline.marketingName
                        foundSource = "DHCP Model"
                        foundType = offline.deviceType
                        foundVendor = offline.vendor
                    }
                }

                // b) Online model-code lookup (raw code from hostname or neighbor hint)
                if (foundModel.isBlank()) {
                    val rawCode = DeviceModelCatalog.extractRawModelCode(device.hostName)
                        ?: DeviceModelCatalog.extractRawModelCode(device.neighborHint)
                    if (rawCode != null) {
                        val online = runCatching { ModelOnlineLookup.lookupModelOnline(rawCode) }.getOrNull()
                        if (online != null) {
                            foundModel = online.marketingName
                            foundSource = "Online Model"
                            foundType = online.deviceType
                            foundVendor = online.vendor
                        }
                    }
                }

                // b2) Online OUI vendor lookup, bypassing the negative cache (direct call)
                if (foundVendor.isBlank() && device.vendorName.isBlank() && !device.isRandomizedMac && device.macAddress.isNotBlank()) {
                    val oui6 = OuiOnlineLookup.normalizeOui6(device.macAddress)
                    if (oui6 != null) {
                        val v = runCatching { OuiOnlineLookup.lookupVendorOnline(device.macAddress) }.getOrNull()
                        ouiCacheStore.put(oui6, v)
                        if (!v.isNullOrBlank()) {
                            val classified = DeviceIdentifier.classifyVendor(v)
                            foundVendor = classified?.vendorName ?: v
                            if (foundType == DeviceType.OTHER) foundType = classified?.defaultType ?: DeviceType.OTHER
                            knowledgeStore.recordVendor(oui6, foundVendor, classified?.defaultType ?: DeviceType.OTHER, source = "online")
                        }
                    }
                }

                // c) Persist + update UI immediately
                if (foundModel.isNotBlank() || foundVendor.isNotBlank()) {
                    knowledgeStore.recordDevice(
                        mac = macKey,
                        vendor = foundVendor.takeIf { it.isNotBlank() },
                        deviceType = foundType.takeIf { it != DeviceType.OTHER },
                        exactModel = foundModel.takeIf { it.isNotBlank() },
                        discoverySource = foundSource.takeIf { it.isNotBlank() }
                    )
                    val savedType = settingsStore.loadDeviceTypes()[macKey]
                    _uiState.update { state ->
                        state.copy(
                            devices = state.devices.map { d ->
                                if (d.macAddress.uppercase() != macKey) return@map d
                                val newType = savedType ?: foundType.takeIf { it != DeviceType.OTHER } ?: d.deviceType
                                if (foundModel.isNotBlank()) {
                                    d.copy(
                                        exactModel = foundModel,
                                        discoverySource = foundSource,
                                        vendorName = d.vendorName.ifBlank { foundVendor },
                                        deviceType = newType,
                                        resolvedName = if (d.nickname.isBlank()) foundModel else d.resolvedName,
                                        recommendedNameAr = foundModel,
                                        recommendedNameEn = foundModel,
                                        recommendationReason = foundSource
                                    )
                                } else {
                                    d.copy(
                                        vendorName = d.vendorName.ifBlank { foundVendor },
                                        deviceType = newType
                                    )
                                }
                            }
                        )
                    }
                }

                val vendorLabel = foundVendor.ifBlank { device.vendorName }
                val effectiveModel = foundModel.ifBlank { device.exactModel }
                val message = when {
                    foundModel.isNotBlank() ->
                        if (isArabic) "تم التعرّف: " + foundModel + " (" + foundSource + ")" else "Identified: " + foundModel + " (" + foundSource + ")"
                    effectiveModel.isNotBlank() ->
                        if (isArabic) "الموديل معروف بالفعل: " + effectiveModel else "Model already known: " + effectiveModel
                    vendorLabel.isNotBlank() ->
                        if (isArabic) "الشركة فقط: " + vendorLabel + " — الجهاز لم يعلن اسمه أو خدماته، لذلك لا يمكن معرفة الموديل الدقيق حالياً"
                        else "Vendor only: " + vendorLabel + " — the device didn't announce its name or services, so the exact model can't be determined yet"
                    device.isRandomizedMac ->
                        if (isArabic) "الجهاز يستخدم MAC عشوائي (Private Wi-Fi) ولم يعلن عن نوعه"
                        else "Device uses a randomized MAC (Private Wi-Fi) and didn't announce its type"
                    !lanProbed ->
                        if (isArabic) "لا يوجد اتصال بالراوتر حالياً، ولم يتم العثور على بيانات أونلاين"
                        else "Router not reachable right now, and no online data found"
                    else ->
                        if (isArabic) "لم يتم العثور على نوع هذا الجهاز — لم يستجب لأي فحص"
                        else "Couldn't determine this device's type — it didn't respond to any probe"
                }
                _uiState.update { it.copy(snackbarMessage = message) }
            } finally {
                _uiState.update { it.copy(checkingDeviceMacs = it.checkingDeviceMacs - macKey) }
            }
        }
    }

    fun autoNameDiscoveredDevices() {
        val state = _uiState.value
        val lang = state.language
        val targets = state.autoNameableDevices
        if (targets.isEmpty()) return

        runAction(
            if (lang == AppLanguage.EN) "Auto-named ${targets.size} device(s)"
            else "تمت تسمية ${targets.size} أجهزة تلقائياً"
        ) {
            for (dev in targets) {
                val bestName = dev.exactModel.ifBlank {
                    dev.recommendedName(lang == AppLanguage.AR).orEmpty()
                }.trim()
                if (bestName.isBlank()) continue
                runCatching {
                    repository.renameDevice(_uiState.value.settings, dev, bestName)
                }
                knowledgeStore.recordDevice(
                    mac = dev.macAddress,
                    name = bestName,
                    vendor = dev.vendorName,
                    deviceType = dev.deviceType,
                    osHint = dev.osHint,
                    exactModel = dev.exactModel.takeIf { it.isNotBlank() },
                    discoverySource = dev.discoverySource.takeIf { it.isNotBlank() }
                )
            }
        }
    }

    // --- Categories, Safe DNS (+18), Custom Website Blocker, Router Health & Activity Log ---

    private fun recordActivity(
        type: ActivityEventType,
        detailAr: String,
        detailEn: String,
        deviceName: String = "",
        macAddress: String = ""
    ) {
        activityLogStore.log(type, detailAr, detailEn, deviceName, macAddress)
        _uiState.update { it.copy(activityLog = activityLogStore.getAll()) }
    }

    fun clearActivityLog() {
        activityLogStore.clear()
        _uiState.update { it.copy(activityLog = emptyList()) }
    }

    fun createCategory(nameAr: String, nameEn: String, colorHex: Long) {
        val created = categoryStore.createCategory(nameAr, nameEn, colorHex)
        _uiState.update {
            it.copy(
                categories = categoryStore.getAll(),
                snackbarMessage = if (it.language == AppLanguage.EN) "Created group ${created.nameEn}" else "تم إنشاء مجموعة ${created.nameAr}"
            )
        }
        recomputeAnalyticsReport()
    }

    fun updateCategory(category: DeviceCategory) {
        categoryStore.updateCategory(category)
        _uiState.update {
            it.copy(
                categories = categoryStore.getAll(),
                snackbarMessage = if (it.language == AppLanguage.EN) "Saved group ${category.nameEn}" else "تم حفظ إعدادات مجموعة ${category.nameAr}"
            )
        }
        recomputeAnalyticsReport()
    }

    fun deleteCategory(categoryId: String) {
        val deleted = categoryStore.deleteCategory(categoryId)
        if (deleted) {
            _uiState.update { st ->
                st.copy(
                    categories = categoryStore.getAll(),
                    selectedCategoryFilterId = if (st.selectedCategoryFilterId == categoryId) null else st.selectedCategoryFilterId,
                    analyticsCategoryFilterId = if (st.analyticsCategoryFilterId == categoryId) null else st.analyticsCategoryFilterId,
                    devices = st.devices.map { if (it.categoryId == categoryId) it.copy(categoryId = null) else it },
                    snackbarMessage = if (st.language == AppLanguage.EN) "Group deleted" else "تم حذف المجموعة"
                )
            }
            recomputeAnalyticsReport()
        }
    }

    fun assignDeviceCategory(device: NetworkDevice, categoryId: String?) {
        categoryStore.assignDeviceToCategory(device.macAddress, categoryId)
        knowledgeStore.recordDevice(
            mac = device.macAddress,
            name = device.displayName,
            vendor = device.vendorName,
            deviceType = device.deviceType,
            osHint = device.osHint,
            categoryId = categoryId,
            updateCategory = true
        )
        val cat = categoryId?.let { categoryStore.getById(it) }
        _uiState.update { st ->
            st.copy(
                devices = st.devices.map { d ->
                    if (d.macAddress.equals(device.macAddress, ignoreCase = true)) d.copy(categoryId = categoryId) else d
                }
            )
        }
        recomputeAnalyticsReport()
        recordActivity(
            ActivityEventType.CATEGORY_CHANGED,
            if (cat != null) "نقل الجهاز إلى مجموعة ${cat.nameAr}" else "إزالة الجهاز من المجموعة",
            if (cat != null) "Moved device to ${cat.nameEn}" else "Removed device from group",
            device.displayName,
            device.macAddress
        )
        if (cat != null && cat.hasAnyRestriction) {
            val lang = _uiState.value.language
            runAction(
                if (lang == AppLanguage.EN) "Assigned to ${cat.nameEn} & applied restrictions"
                else "تم نقل الجهاز لمجموعة ${cat.nameAr} وتطبيق قيودها"
            ) {
                repository.applyCategoryRestrictionsToDevice(
                    settings = _uiState.value.settings,
                    device = device,
                    category = cat,
                    preferVpn = builtInVpnConnected()
                )
            }
        } else {
            val lang = _uiState.value.language
            _uiState.update {
                it.copy(
                    snackbarMessage = if (cat != null) {
                        if (lang == AppLanguage.EN) "Assigned to ${cat.nameEn}" else "تم نقل الجهاز إلى ${cat.nameAr}"
                    } else {
                        if (lang == AppLanguage.EN) "Removed from group" else "تمت إزالة الجهاز من المجموعة"
                    }
                )
            }
        }
    }

    fun applyCategoryToAllDevices(category: DeviceCategory) {
        categoryStore.updateCategory(category)
        _uiState.update { it.copy(categories = categoryStore.getAll()) }
        val targets = _uiState.value.devices.filter {
            it.status == DeviceStatus.APPROVED && it.categoryId == category.id
        }
        val lang = _uiState.value.language
        if (targets.isEmpty()) {
            _uiState.update {
                it.copy(
                    snackbarMessage = if (lang == AppLanguage.EN) "No approved devices in ${category.nameEn}"
                    else "لا توجد أجهزة في مجموعة ${category.nameAr}"
                )
            }
            return
        }
        runAction(
            if (lang == AppLanguage.EN) "Applied ${category.nameEn} rules to ${targets.size} device(s)"
            else "تم تطبيق قيود ${category.nameAr} على ${targets.size} جهاز"
        ) {
            repository.applyCategoryRestrictionsToDevices(
                settings = _uiState.value.settings,
                devices = targets,
                category = category,
                preferVpn = builtInVpnConnected()
            )
            recordActivity(
                ActivityEventType.CATEGORY_RULES_APPLIED,
                "تطبيق قيود مجموعة ${category.nameAr} على ${targets.size} جهاز",
                "Applied ${category.nameEn} rules to ${targets.size} device(s)"
            )
        }
    }

    fun pauseCategoryDevices(category: DeviceCategory, pause: Boolean, timeout: String = "2h") {
        val targets = _uiState.value.devices.filter {
            it.status == DeviceStatus.APPROVED && it.categoryId == category.id
        }
        val lang = _uiState.value.language
        if (targets.isEmpty()) {
            _uiState.update {
                it.copy(
                    snackbarMessage = if (lang == AppLanguage.EN) "No devices in ${category.nameEn}"
                    else "لا توجد أجهزة في مجموعة ${category.nameAr}"
                )
            }
            return
        }
        val msg = if (pause) {
            if (lang == AppLanguage.EN) "Paused ${targets.size} device(s) in ${category.nameEn}"
            else "تم إيقاف الإنترنت عن ${targets.size} جهاز في ${category.nameAr}"
        } else {
            if (lang == AppLanguage.EN) "Resumed ${targets.size} device(s) in ${category.nameEn}"
            else "تم استئناف الإنترنت لـ ${targets.size} جهاز في ${category.nameAr}"
        }
        runAction(msg) {
            for (d in targets) {
                if (pause) {
                    repository.pauseDevice(_uiState.value.settings, d, timeout, builtInVpnConnected())
                } else {
                    repository.resumeDevice(_uiState.value.settings, d, builtInVpnConnected())
                }
            }
            recordActivity(
                if (pause) ActivityEventType.DEVICE_PAUSED else ActivityEventType.DEVICE_UNPAUSED,
                if (pause) "إيقاف مؤقت لكل أجهزة ${category.nameAr}" else "استئناف الإنترنت لكل أجهزة ${category.nameAr}",
                if (pause) "Paused all devices in ${category.nameEn}" else "Resumed all devices in ${category.nameEn}"
            )
        }
    }

    fun setDeviceSafeDns(device: NetworkDevice, enabled: Boolean) {
        val lang = _uiState.value.language
        val msg = if (enabled) {
            if (lang == AppLanguage.EN) "Enabled +18 Safe DNS filter for ${device.displayName}"
            else "تم تفعيل حظر المواقع الإباحية (+18) لـ ${device.displayName}"
        } else {
            if (lang == AppLanguage.EN) "Disabled +18 Safe DNS filter for ${device.displayName}"
            else "تم إيقاف حظر المواقع الإباحية (+18) لـ ${device.displayName}"
        }
        runAction(msg) {
            repository.setDeviceSafeDns(_uiState.value.settings, device, enabled, builtInVpnConnected())
            recordActivity(
                ActivityEventType.SAFE_DNS_CHANGED,
                if (enabled) "تفعيل حظر المواقع الإباحية (+18 Safe DNS)" else "إيقاف حظر المواقع الإباحية (+18)",
                if (enabled) "Enabled +18 Safe DNS filter" else "Disabled +18 Safe DNS filter",
                device.displayName,
                device.macAddress
            )
        }
    }

    /**
     * 1-tap home-wide Adult & Pornography (+18) Safe DNS.
     * v1.9.3: uses 3 router-wide MikroTik rules scoped to the LAN subnet (instant, independent of device count).
     */
    fun setHomeWideAdultBlock(enable: Boolean) {
        val state = _uiState.value
        val lang = state.language
        val currentlyOn = AdultBlockPolicy.isHomeWideEnabled(state.devices, state.homeWideSafeDnsEnabled)
        if (enable && state.homeWideSafeDnsEnabled) {
            _uiState.update {
                it.copy(
                    snackbarMessage = if (lang == AppLanguage.EN) "+18 block is already active network-wide"
                    else "حظر +18 مفعّل بالفعل على الشبكة بالكامل"
                )
            }
            return
        }
        if (!enable && !currentlyOn) {
            _uiState.update {
                it.copy(
                    snackbarMessage = if (lang == AppLanguage.EN) "+18 block is already off for all devices"
                    else "حظر +18 متوقف بالفعل على كل الأجهزة"
                )
            }
            return
        }
        val lanSubnet = SafeDnsAndWebBlock.deriveLanSubnet(
            state.settings.localHost,
            AdultBlockPolicy.approvedTargets(state.devices).map { it.ip }
        )
        // Optimistic UI: flip immediately; the refresh after the action confirms from the router.
        _uiState.update { it.copy(homeWideSafeDnsEnabled = enable) }
        runAction(
            if (enable) {
                if (lang == AppLanguage.EN) "Enabled +18 block home-wide (network-wide)"
                else "تم تفعيل حظر المحتوى الإباحي (+18) للبيت كله (على الشبكة بالكامل)"
            } else {
                if (lang == AppLanguage.EN) "Disabled +18 block home-wide"
                else "تم إيقاف حظر المحتوى الإباحي (+18) للبيت كله"
            }
        ) {
            try {
                val result = repository.setHomeWideSafeDns(_uiState.value.settings, enable, lanSubnet, builtInVpnConnected())
                _uiState.update { it.copy(homeWideSafeDnsEnabled = result) }
            } catch (t: Throwable) {
                _uiState.update { it.copy(homeWideSafeDnsEnabled = state.homeWideSafeDnsEnabled) }
                throw t
            }
            recordActivity(
                ActivityEventType.SAFE_DNS_CHANGED,
                if (enable) "تفعيل حظر +18 للبيت كله" else "إيقاف حظر +18 للبيت كله",
                if (enable) "Enabled home-wide +18 block" else "Disabled home-wide +18 block"
            )
        }
    }

    fun setDeviceCustomWebsiteBlock(device: NetworkDevice, rawDomain: String, block: Boolean) {
        val lang = _uiState.value.language
        val normalized = SafeDnsAndWebBlock.normalizeDomain(rawDomain)
        if (normalized == null) {
            _uiState.update {
                it.copy(
                    snackbarMessage = if (lang == AppLanguage.EN) "Enter a valid domain (e.g. reddit.com)"
                    else "أدخل اسم موقع صحيح (مثل reddit.com)"
                )
            }
            return
        }
        val msg = if (block) {
            if (lang == AppLanguage.EN) "Blocked $normalized on ${device.displayName}"
            else "تم حظر موقع $normalized عن ${device.displayName}"
        } else {
            if (lang == AppLanguage.EN) "Unblocked $normalized on ${device.displayName}"
            else "تم إلغاء حظر موقع $normalized عن ${device.displayName}"
        }
        runAction(msg) {
            repository.setDeviceCustomWebsiteBlock(_uiState.value.settings, device, normalized, block, builtInVpnConnected())
            recordActivity(
                ActivityEventType.WEB_BLOCK_CHANGED,
                if (block) "حظر موقع مخصص: $normalized" else "إلغاء حظر موقع: $normalized",
                if (block) "Blocked custom site: $normalized" else "Unblocked custom site: $normalized",
                device.displayName,
                device.macAddress
            )
        }
    }

    fun refreshRouterHealth() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingHealth = true) }
            try {
                val info = repository.fetchRouterHealth(_uiState.value.settings, builtInVpnConnected())
                _uiState.update { it.copy(routerInfo = info, isCheckingHealth = false) }
            } catch (_: Throwable) {
                _uiState.update { it.copy(isCheckingHealth = false) }
            }
        }
    }

    fun pingRouter() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingHealth = true) }
            try {
                val ms = repository.pingRouterLatencyMs(_uiState.value.settings, builtInVpnConnected())
                val info = runCatching { repository.fetchRouterHealth(_uiState.value.settings, builtInVpnConnected()) }.getOrNull()
                _uiState.update {
                    it.copy(
                        routerPingMs = ms,
                        routerInfo = info ?: it.routerInfo,
                        isCheckingHealth = false,
                        snackbarMessage = if (it.language == AppLanguage.EN) "Router ping: ${ms} ms" else "استجابة الراوتر: ${ms} مللي ثانية"
                    )
                }
            } catch (t: Throwable) {
                val mapped = ConnectionErrorMapper.mapApiError(t)
                _uiState.update {
                    it.copy(
                        isCheckingHealth = false,
                        routerPingMs = null,
                        snackbarMessage = "[${mapped.code}] ${mapped.title(it.language)}"
                    )
                }
            }
        }
    }

    fun rebootRouter() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRebootingRouter = true) }
            try {
                repository.rebootRouter(_uiState.value.settings, builtInVpnConnected())
                recordActivity(
                    ActivityEventType.ROUTER_REBOOTED,
                    "تم إرسال أمر إعادة تشغيل الراوتر",
                    "Sent reboot command to router"
                )
                _uiState.update {
                    it.copy(
                        isRebootingRouter = false,
                        snackbarMessage = if (it.language == AppLanguage.EN) "Router is rebooting… reconnect in ~45s"
                        else "جاري إعادة تشغيل الراوتر… سيعود للعمل خلال 45 ثانية"
                    )
                }
            } catch (t: Throwable) {
                val mapped = ConnectionErrorMapper.mapApiError(t)
                _uiState.update {
                    it.copy(
                        isRebootingRouter = false,
                        snackbarMessage = "[${mapped.code}] ${mapped.title(it.language)}"
                    )
                }
            }
        }
    }

    private fun runAction(successMessage: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true) }
            try {
                block()
                val mergedVendors = LinkedHashMap<String, String>().apply {
                    putAll(ouiCacheStore.getAllKnownVendors())
                    putAll(knowledgeStore.getAllKnownVendors())
                }
                val snapshot = repository.fetchSnapshot(
                    settings = _uiState.value.settings,
                    preferVpn = builtInVpnConnected(),
                    deviceTypesByMac = settingsStore.loadDeviceTypes(),
                    pendingFirstSeenByMac = settingsStore.loadPendingFirstSeenMap(),
                    onlineVendorsByOui = mergedVendors,
                    knownDevicesByMac = knowledgeStore.getAllKnownDevices(),
                    deviceCategoriesByMac = categoryStore.getDeviceCategoryMap()
                )
                knowledgeStore.learnFromDevices(snapshot.devices)
                _uiState.update {
                    it.copy(
                        devices = snapshot.devices,
                        activeRoute = snapshot.activeRoute,
                        connectedHost = snapshot.connectedHost,
                        defaultBlockRuleId = snapshot.defaultBlockRuleId,
                        defaultBlockEnabled = snapshot.defaultBlockEnabled,
                        homeWideSafeDnsEnabled = snapshot.homeWideSafeDnsEnabled,
                        isActionRunning = false,
                        consecutiveRefreshFailures = 0,
                        snackbarMessage = successMessage
                    )
                }
                recomputeAnalyticsReport()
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

    // ---------- v2.0.2: zero-config cloud auto-registration ----------

    private fun cloudUnreachableMessage(language: AppLanguage): String =
        if (language == AppLanguage.EN) "Could not reach the MikroGuard cloud server. Pull to refresh to retry."
        else "تعذّر الاتصال بسيرفر MikroGuard السحابي. اسحب للتحديث لإعادة المحاولة."

    /**
     * Returns a valid per-router cloud token, registering this router automatically when
     * no token is stored yet (or when [force] is true after a 401). Never asks the user.
     */
    private suspend fun ensureCloudRegistered(force: Boolean = false): String {
        val existing = _uiState.value.cloudApiToken
        if (!force && existing.isNotBlank()) return existing
        return cloudRegisterMutex.withLock {
            val current = _uiState.value.cloudApiToken
            // Another caller may have registered (or rotated) while we waited for the lock.
            if (current.isNotBlank() && (!force || current != existing)) return@withLock current
            val st = _uiState.value
            val preferVpn = builtInVpnConnected()
            val hwPair = if (st.settings.demoMode || st.settings.password.isNotBlank()) {
                runCatching { repository.getRouterHardwareIdentity(st.settings, preferVpn) }.getOrNull()
            } else null
            val hw = hwPair?.first
            val host = hwPair?.second ?: st.settings.localHost
            val routerId = com.cairocoder.mikrotekmanager.data.CloudRouterIdentity
                .deriveRouterId(hw, host, st.settings.localHost)
            val wan = com.cairocoder.mikrotekmanager.data.CloudRouterIdentity.publicIpv4OrEmpty(hw?.publicAddress)
            if (wan.isNotBlank()) {
                cloudRouterWanIp = wan
                settingsStore.saveCloudRouterWanIp(wan)
            }
            val name = hw?.identity?.takeIf { it.isNotBlank() } ?: st.routerInfo?.identity.orEmpty()
            val reg = runCatching {
                deepAnalyticsClient.registerRouter(st.cloudApiUrl, routerId, name, wan)
            }.getOrNull() ?: return@withLock ""
            settingsStore.saveCloudApiToken(reg.token)
            settingsStore.saveCloudRouterId(reg.routerId.ifBlank { routerId })
            _uiState.update { it.copy(cloudApiToken = reg.token) }
            reg.token
        }
    }

    /** Runs a cloud call; on HTTP 401 it re-registers automatically once and retries. */
    private suspend fun <T> cloudCall(block: suspend (url: String, token: String) -> T): T {
        val token = ensureCloudRegistered()
        val url = _uiState.value.cloudApiUrl
        if (token.isBlank()) throw java.io.IOException("Cloud registration unavailable")
        return try {
            block(url, token)
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            if (!com.cairocoder.mikrotekmanager.network.DeepAnalyticsClient.isUnauthorized(e)) throw e
            val fresh = ensureCloudRegistered(force = true)
            if (fresh.isBlank()) throw e
            block(_uiState.value.cloudApiUrl, fresh)
        }
    }

    // ---------- Deep Traffic Analytics (v2.0.0) ----------

    private fun currentRangeEpochSeconds(): Pair<Long, Long> {
        val st = _uiState.value
        val zone = ZoneId.systemDefault()
        val fromSec = st.analyticsFromDate.atStartOfDay(zone).toEpochSecond()
        val toSec = st.analyticsToDate.plusDays(1).atStartOfDay(zone).toEpochSecond() - 1L
        return fromSec to toSec
    }

    fun saveCloudAnalyticsConfig(url: String, token: String) {
        settingsStore.saveCloudApiUrl(url)
        settingsStore.saveCloudApiToken(token)
        val cleanUrl = settingsStore.loadCloudApiUrl()
        val cleanToken = settingsStore.loadCloudApiToken()
        _uiState.update { it.copy(cloudApiUrl = cleanUrl, cloudApiToken = cleanToken) }
        refreshDeepAnalytics(silent = false)
    }

    fun refreshDeepAnalytics(silent: Boolean = true) {
        viewModelScope.launch {
            val st = _uiState.value
            val preferVpn = builtInVpnConnected()
            if (st.settings.demoMode || st.settings.password.isNotBlank()) {
                val tf = runCatching { repository.getTrafficFlowStatus(st.settings, preferVpn) }.getOrNull()
                if (tf != null) {
                    _uiState.update { it.copy(trafficFlowStatus = tf) }
                }
            }
            val token = ensureCloudRegistered()
            val url = _uiState.value.cloudApiUrl
            if (token.isBlank()) return@launch

            val statusRes = runCatching {
                cloudCall { u, t -> deepAnalyticsClient.getCollectorStatus(u, t) }
            }
            statusRes.onSuccess { cs ->
                _uiState.update {
                    it.copy(
                        collectorStatus = cs,
                        snackbarMessage = if (!silent) {
                            if (it.language == AppLanguage.EN) {
                                "Cloud collector connected (${cs.totalSessions} sessions)"
                            } else {
                                "تم الاتصال بسيرفر التحليل العميق (${cs.totalSessions} جلسة)"
                            }
                        } else it.snackbarMessage
                    )
                }
            }.onFailure { err ->
                if (!silent) {
                    _uiState.update {
                        it.copy(
                            snackbarMessage = if (it.language == AppLanguage.EN) {
                                "Cloud analytics error: ${err.message}"
                            } else {
                                "تعذّر الاتصال بسيرفر التحليل: ${err.message}"
                            }
                        )
                    }
                }
            }
            refreshDeepDevicesForCurrentRange()
            triggerDnsCacheSync(st.devices, force = !silent)
        }
    }

    private suspend fun refreshDeepDevicesForCurrentRange() {
        val st = _uiState.value
        if (st.cloudApiToken.isBlank() && ensureCloudRegistered().isBlank()) return
        val (fromSec, toSec) = currentRangeEpochSeconds()
        runCatching {
            cloudCall { u, t -> deepAnalyticsClient.getDevices(u, t, fromSec, toSec) }
        }.onSuccess { list ->
            val byIp = list.filter { it.deviceIp.isNotBlank() }.associateBy { it.deviceIp }
            val byMac = list.filter { it.deviceMac.isNotBlank() }.associateBy { it.deviceMac.uppercase() }
            _uiState.update { it.copy(deepDevicesByIp = byIp, deepDevicesByMac = byMac) }
        }
    }

    private fun triggerDnsCacheSync(devices: List<NetworkDevice>, force: Boolean = false) {
        val st = _uiState.value
        if (!st.settings.demoMode && st.settings.password.isBlank()) return
        val now = System.currentTimeMillis()
        if (!force && now - lastDnsPushMillis < 120_000L) return
        lastDnsPushMillis = now
        viewModelScope.launch {
            if (ensureCloudRegistered().isBlank()) return@launch
            runCatching {
                val preferVpn = builtInVpnConnected()
                val dns = repository.fetchDnsCache(st.settings, preferVpn)
                if (dns.isNotEmpty() || devices.isNotEmpty()) {
                    cloudCall { u, t -> deepAnalyticsClient.pushDnsMap(u, t, dns, devices, cloudRouterWanIp) }
                }
            }
        }
    }

    fun toggleTrafficFlow(enabled: Boolean) {
        viewModelScope.launch {
            val st = _uiState.value
            _uiState.update { it.copy(isConfiguringTrafficFlow = true) }
            runCatching {
                val preferVpn = builtInVpnConnected()
                if (enabled) {
                    // Zero-config: make sure this router is registered with the cloud first.
                    ensureCloudRegistered()
                }
                val updated = repository.configureTrafficFlow(
                    settings = st.settings,
                    enabled = enabled,
                    preferVpn = preferVpn
                )
                _uiState.update {
                    it.copy(
                        trafficFlowStatus = updated,
                        isConfiguringTrafficFlow = false,
                        snackbarMessage = if (it.language == AppLanguage.EN) {
                            if (enabled) "Traffic Flow enabled on router" else "Traffic Flow disabled"
                        } else {
                            if (enabled) "تم تفعيل التحليل العميق (Traffic Flow) على الراوتر" else "تم إيقاف Traffic Flow على الراوتر"
                        }
                    )
                }
                if (enabled) {
                    triggerDnsCacheSync(st.devices, force = true)
                    refreshDeepAnalytics(silent = true)
                }
            }.onFailure { err ->
                val mapped = ConnectionErrorMapper.mapApiError(err)
                _uiState.update {
                    it.copy(
                        isConfiguringTrafficFlow = false,
                        snackbarMessage = "[${mapped.code}] ${mapped.title(it.language)}"
                    )
                }
            }
        }
    }

    fun openDeepDrillDown(row: DeviceAnalyticsRow) {
        val st = _uiState.value
        val (fromSec, toSec) = currentRangeEpochSeconds()
        val liveDevice = st.devices.firstOrNull {
            it.macAddress.equals(row.mac, ignoreCase = true) || (row.ip.isNotBlank() && it.ip == row.ip)
        }
        val initial = DeepDrillDownState(
            isOpen = true,
            deviceIp = row.ip.ifBlank { liveDevice?.ip.orEmpty() },
            deviceMac = row.mac,
            deviceName = row.displayName,
            exactModel = liveDevice?.exactModel.orEmpty(),
            fromEpoch = fromSec,
            toEpoch = toSec,
            level = DrillDownLevel.CATEGORIES,
            isLoading = true
        )
        _uiState.update { it.copy(deepDrillDown = initial) }
        loadDrillCategories(initial)
    }

    private fun loadDrillCategories(stateSnap: DeepDrillDownState) {
        viewModelScope.launch {
            _uiState.update { it.copy(deepDrillDown = it.deepDrillDown.copy(isLoading = true, error = null)) }
            if (ensureCloudRegistered().isBlank()) {
                _uiState.update {
                    it.copy(deepDrillDown = it.deepDrillDown.copy(isLoading = false, error = cloudUnreachableMessage(it.language)))
                }
                return@launch
            }
            val st = _uiState.value
            runCatching {
                cloudCall { u, t -> deepAnalyticsClient.getDeviceCategories(
                    baseUrl = u,
                    token = t,
                    device = stateSnap.deviceQueryKey,
                    fromEpoch = stateSnap.fromEpoch,
                    toEpoch = stateSnap.toEpoch
                ) }
            }.onSuccess { bd ->
                _uiState.update {
                    it.copy(
                        deepDrillDown = it.deepDrillDown.copy(
                            isLoading = false,
                            error = null,
                            categoryBreakdown = bd
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        deepDrillDown = it.deepDrillDown.copy(
                            isLoading = false,
                            error = err.message
                        )
                    )
                }
            }
        }
    }

    fun drillIntoCategory(category: String) {
        val st = _uiState.value
        val cur = st.deepDrillDown
        if (!cur.isOpen) return
        val next = cur.copy(
            level = DrillDownLevel.APPS,
            selectedCategory = category,
            selectedApp = null,
            apps = emptyList(),
            isLoading = true,
            error = null
        )
        _uiState.update { it.copy(deepDrillDown = next) }
        viewModelScope.launch {
            if (ensureCloudRegistered().isBlank()) {
                _uiState.update { it.copy(deepDrillDown = it.deepDrillDown.copy(isLoading = false, error = cloudUnreachableMessage(it.language))) }
                return@launch
            }
            runCatching {
                cloudCall { u, t -> deepAnalyticsClient.getDeviceApps(
                    baseUrl = u,
                    token = t,
                    device = cur.deviceQueryKey,
                    category = category,
                    fromEpoch = cur.fromEpoch,
                    toEpoch = cur.toEpoch
                ) }
            }.onSuccess { apps ->
                _uiState.update {
                    it.copy(deepDrillDown = it.deepDrillDown.copy(isLoading = false, apps = apps, error = null))
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(deepDrillDown = it.deepDrillDown.copy(isLoading = false, error = err.message))
                }
            }
        }
    }

    fun drillIntoApp(appName: String) {
        val st = _uiState.value
        val cur = st.deepDrillDown
        if (!cur.isOpen) return
        val next = cur.copy(
            level = DrillDownLevel.SESSIONS,
            selectedApp = appName,
            sessions = emptyList(),
            isLoading = true,
            error = null
        )
        _uiState.update { it.copy(deepDrillDown = next) }
        viewModelScope.launch {
            if (ensureCloudRegistered().isBlank()) {
                _uiState.update { it.copy(deepDrillDown = it.deepDrillDown.copy(isLoading = false, error = cloudUnreachableMessage(it.language))) }
                return@launch
            }
            runCatching {
                cloudCall { u, t -> deepAnalyticsClient.getDeviceSessions(
                    baseUrl = u,
                    token = t,
                    device = cur.deviceQueryKey,
                    appName = appName,
                    fromEpoch = cur.fromEpoch,
                    toEpoch = cur.toEpoch
                ) }
            }.onSuccess { sessions ->
                _uiState.update {
                    it.copy(deepDrillDown = it.deepDrillDown.copy(isLoading = false, sessions = sessions, error = null))
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(deepDrillDown = it.deepDrillDown.copy(isLoading = false, error = err.message))
                }
            }
        }
    }

    fun drillBack() {
        _uiState.update { it.copy(deepDrillDown = it.deepDrillDown.stepBack()) }
    }

    fun closeDeepDrillDown() {
        _uiState.update { it.copy(deepDrillDown = DeepDrillDownState()) }
    }

    fun retryDeepDrillDown() {
        val cur = _uiState.value.deepDrillDown
        if (!cur.isOpen) return
        when (cur.level) {
            DrillDownLevel.CATEGORIES -> loadDrillCategories(cur)
            DrillDownLevel.APPS -> cur.selectedCategory?.let { drillIntoCategory(it) }
            DrillDownLevel.SESSIONS -> cur.selectedApp?.let { drillIntoApp(it) }
        }
    }

}

fun computeRouterBadgeStatus(
    activeRoute: ActiveRoute,
    isLoading: Boolean,
    vpnConnected: Boolean,
    consecutiveFailures: Int
): RouterApiBadgeStatus {
    return when {
        activeRoute == ActiveRoute.DEMO -> RouterApiBadgeStatus.DEMO
        vpnConnected && consecutiveFailures == 1 -> RouterApiBadgeStatus.RETRYING
        isLoading && activeRoute == ActiveRoute.DISCONNECTED -> RouterApiBadgeStatus.SYNCING
        activeRoute == ActiveRoute.DISCONNECTED -> RouterApiBadgeStatus.OFFLINE
        else -> RouterApiBadgeStatus.READY
    }
}

fun displayActiveRoute(route: ActiveRoute, builtInVpnConnected: Boolean): ActiveRoute {
    return if (builtInVpnConnected && route != ActiveRoute.DEMO && route != ActiveRoute.DISCONNECTED) {
        ActiveRoute.WIREGUARD
    } else {
        route
    }

}
