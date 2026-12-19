package com.cairocoder.mikrotekmanager.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cairocoder.mikrotekmanager.data.MikroTikRepository
import com.cairocoder.mikrotekmanager.data.SettingsStore
import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.DeviceSortOption
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.model.RouterInfo
import com.cairocoder.mikrotekmanager.model.RouterSettings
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

    private val _uiState = MutableStateFlow(MainUiState(settings = settingsStore.load()))
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var autoRefreshJob: Job? = null

    init {
        refresh()
        restartAutoRefresh()
    }

    fun refresh(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            }
            try {
                val snapshot = repository.fetchSnapshot(_uiState.value.settings)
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
                if (!_uiState.value.isActionRunning) {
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
        if (triggerRefresh) refresh()
    }

    fun testConnection() {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true, testConnectionError = null, routerInfo = null) }
            try {
                val info = repository.testConnection(_uiState.value.settings)
                _uiState.update {
                    it.copy(
                        isTestingConnection = false,
                        routerInfo = info,
                        activeRoute = info.activeRoute,
                        connectedHost = info.connectedHost,
                        snackbarMessage = "تم الاتصال بنجاح: " + info.boardName.ifBlank { info.identity }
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

    fun approveDevice(device: NetworkDevice) {
        runAction("تم قبول الجهاز: " + device.displayName) {
            repository.approveDevice(_uiState.value.settings, device)
        }
    }

    fun rejectDevice(device: NetworkDevice) {
        runAction("تم رفض وحظر الجهاز: " + device.displayName) {
            repository.rejectDevice(_uiState.value.settings, device)
        }
    }

    fun renameDevice(device: NetworkDevice, newNickname: String) {
        if (newNickname.isBlank()) return
        runAction("تم تغيير اسم الجهاز إلى: " + newNickname.trim()) {
            repository.renameDevice(_uiState.value.settings, device, newNickname)
        }
    }

    fun setSpeedLimit(device: NetworkDevice, maxLimit: String) {
        val msg = if (maxLimit == "0/0") "تم إلغاء حد السرعة للجهاز" else "تم ضبط حد السرعة إلى $maxLimit"
        runAction(msg) {
            repository.setSpeedLimit(_uiState.value.settings, device, maxLimit)
        }
    }

    fun resetCounters(device: NetworkDevice) {
        runAction("تم تصفير عداد الاستهلاك لـ " + device.displayName) {
            repository.resetDeviceCounters(_uiState.value.settings, device)
        }
    }

    fun toggleDefaultBlock(enable: Boolean) {
        val ruleId = _uiState.value.defaultBlockRuleId
        if (ruleId.isNullOrBlank()) {
            _uiState.update {
                it.copy(snackbarMessage = "قاعدة MIKROTEK_DEFAULT_BLOCK غير موجودة على الراوتر — شغّل سكريبت الإعداد أولًا")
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
                val snapshot = repository.fetchSnapshot(_uiState.value.settings)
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
