package com.cairocoder.mikrotekmanager.vpn

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object VpnEngineManager {
    private const val MAX_LOG_LINES = 200

    private val _state = MutableStateFlow(VpnConnectionState.DISCONNECTED)
    val state: StateFlow<VpnConnectionState> = _state.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    private val _assignedIp = MutableStateFlow<String?>(null)
    val assignedIp: StateFlow<String?> = _assignedIp.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    fun startVpn(context: Context, config: VpnConfig, lanHost: String = "192.168.88.1") {
        val profile = config.effectiveProfileContent(lanHost)
        val validationError = OvpnProfileBuilder.validateProfile(profile)
        if (validationError != null) {
            updateError(validationError)
            return
        }

        _lastError.value = null
        _assignedIp.value = null
        updateState(VpnConnectionState.CONNECTING)
        appendLog("بدء الاتصال بـ ${config.serverHost}:${config.serverPort} (${config.protocol.uppercase()})...")

        val intent = Intent(context, MikrotekVpnService::class.java).apply {
            action = MikrotekVpnService.ACTION_START
            putExtra(MikrotekVpnService.EXTRA_PROFILE, profile)
            putExtra(MikrotekVpnService.EXTRA_USERNAME, config.username)
            putExtra(MikrotekVpnService.EXTRA_PASSWORD, config.password)
            putExtra(MikrotekVpnService.EXTRA_SERVER_LABEL, "${config.serverHost}:${config.serverPort}")
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopVpn(context: Context) {
        appendLog("إيقاف اتصال VPN...")
        val intent = Intent(context, MikrotekVpnService::class.java).apply {
            action = MikrotekVpnService.ACTION_STOP
        }
        runCatching { context.startService(intent) }
        updateState(VpnConnectionState.DISCONNECTED)
        _assignedIp.value = null
    }

    internal fun updateState(newState: VpnConnectionState) {
        _state.value = newState
        if (newState == VpnConnectionState.CONNECTED) {
            _lastError.value = null
        }
    }

    internal fun updateAssignedIp(ip: String?) {
        _assignedIp.value = ip
    }

    internal fun updateError(message: String) {
        _lastError.value = message
        _state.value = VpnConnectionState.ERROR
        appendLog("ERROR: $message")
    }

    internal fun appendLog(rawLine: String) {
        val clean = rawLine.trim()
        if (clean.isEmpty()) return
        val stamped = "[${timeFormat.format(Date())}] $clean"
        val current = _logs.value
        val updated = if (current.size >= MAX_LOG_LINES) {
            current.drop(current.size - MAX_LOG_LINES + 1) + stamped
        } else {
            current + stamped
        }
        _logs.value = updated
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }
}
