package com.cairocoder.mikrotekmanager.vpn

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.cairocoder.mikrotekmanager.diagnostics.ConnectionErrorMapper
import com.cairocoder.mikrotekmanager.diagnostics.ConnectionStep
import com.cairocoder.mikrotekmanager.diagnostics.FriendlyConnectionError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

object VpnEngineManager {
    private const val MAX_SESSIONS = 10
    private const val MAX_LINES_PER_SESSION = 200

    private val sessionCounter = AtomicInteger(0)

    private val _state = MutableStateFlow(VpnConnectionState.DISCONNECTED)
    val state: StateFlow<VpnConnectionState> = _state.asStateFlow()

    private val _sessions = MutableStateFlow<List<VpnConnectionSession>>(emptyList())
    val sessions: StateFlow<List<VpnConnectionSession>> = _sessions.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    private val _steps = MutableStateFlow<List<ConnectionStep>>(ConnectionErrorMapper.defaultVpnSteps())
    val steps: StateFlow<List<ConnectionStep>> = _steps.asStateFlow()

    private val _friendlyError = MutableStateFlow<FriendlyConnectionError?>(null)
    val friendlyError: StateFlow<FriendlyConnectionError?> = _friendlyError.asStateFlow()

    private val _assignedIp = MutableStateFlow<String?>(null)
    val assignedIp: StateFlow<String?> = _assignedIp.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    fun startNewSession(serverLabel: String): VpnConnectionSession {
        val initialSteps = ConnectionErrorMapper.advanceSteps(ConnectionErrorMapper.defaultVpnSteps(), 0, failed = false)
        val session = VpnConnectionSession(
            id = sessionCounter.incrementAndGet(),
            startedAtMillis = System.currentTimeMillis(),
            serverLabel = serverLabel,
            status = VpnConnectionState.CONNECTING,
            steps = initialSteps
        )
        val updated = (listOf(session) + _sessions.value).take(MAX_SESSIONS)
        _sessions.value = updated
        _steps.value = initialSteps
        _friendlyError.value = null
        _lastError.value = null
        _logs.value = emptyList()
        return session
    }

    fun startVpn(context: Context, config: VpnConfig, lanHost: String = "192.168.88.1") {
        val label = "${config.serverHost}:${config.serverPort} (${config.protocol.uppercase()})"
        startNewSession(label)

        val profile = config.effectiveProfileContent(lanHost)
        val validationError = OvpnProfileBuilder.validateProfile(profile)
        if (validationError != null) {
            recordFriendlyError(ConnectionErrorMapper.mapVpnError(validationError, "CONFIG_ERROR"))
            return
        }

        _assignedIp.value = null
        updateState(VpnConnectionState.CONNECTING)
        updateStep(1)
        appendLog("Starting OpenVPN 3 -> $label")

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
        appendLog("Stopping VPN connection...")
        val intent = Intent(context, MikrotekVpnService::class.java).apply {
            action = MikrotekVpnService.ACTION_STOP
        }
        runCatching { context.startService(intent) }
        updateState(VpnConnectionState.DISCONNECTED)
        _assignedIp.value = null
    }

    fun recordPermissionDenied() {
        if (_sessions.value.isEmpty() || _sessions.value.first().status != VpnConnectionState.CONNECTING) {
            startNewSession("VPN Permission")
        }
        recordFriendlyError(ConnectionErrorMapper.mapVpnError("Android VPN permission denied", "PERMISSION_DENIED"))
    }

    internal fun updateStep(activeStepIndex: Int) {
        val nextSteps = ConnectionErrorMapper.advanceSteps(ConnectionErrorMapper.defaultVpnSteps(), activeStepIndex, failed = false)
        _steps.value = nextSteps
        mutateLatestSession { it.copy(steps = nextSteps) }
    }

    internal fun updateState(newState: VpnConnectionState) {
        _state.value = newState
        if (newState == VpnConnectionState.CONNECTED) {
            _lastError.value = null
            _friendlyError.value = null
            val doneSteps = ConnectionErrorMapper.markAllDone(ConnectionErrorMapper.defaultVpnSteps())
            _steps.value = doneSteps
            mutateLatestSession { it.copy(status = newState, steps = doneSteps, friendlyError = null) }
        } else {
            mutateLatestSession { it.copy(status = newState) }
        }
    }

    internal fun updateAssignedIp(ip: String?) {
        _assignedIp.value = ip
    }

    internal fun updateError(message: String, eventName: String = "") {
        val mapped = ConnectionErrorMapper.mapVpnError(message, eventName)
        recordFriendlyError(mapped)
    }

    internal fun recordFriendlyError(err: FriendlyConnectionError) {
        _friendlyError.value = err
        _lastError.value = "[${err.code}] ${err.titleAr}"
        _state.value = VpnConnectionState.ERROR
        val failedSteps = ConnectionErrorMapper.advanceSteps(
            ConnectionErrorMapper.defaultVpnSteps(),
            err.failedStepIndex,
            failed = true
        )
        _steps.value = failedSteps
        mutateLatestSession {
            it.copy(
                status = VpnConnectionState.ERROR,
                steps = failedSteps,
                friendlyError = err
            )
        }
        appendLog("ERROR [${err.code}]: ${err.rawDetail.ifBlank { err.titleEn }}")
    }

    internal fun appendLog(rawLine: String) {
        val clean = rawLine.trim()
        if (clean.isEmpty()) return
        val stamped = "[${timeFormat.format(Date())}] $clean"
        if (_sessions.value.isEmpty()) {
            startNewSession("VPN")
        }
        mutateLatestSession { session ->
            val updatedLines = if (session.lines.size >= MAX_LINES_PER_SESSION) {
                session.lines.drop(session.lines.size - MAX_LINES_PER_SESSION + 1) + stamped
            } else {
                session.lines + stamped
            }
            session.copy(lines = updatedLines)
        }
        _logs.value = _sessions.value.firstOrNull()?.lines ?: emptyList()
    }

    private fun mutateLatestSession(transform: (VpnConnectionSession) -> VpnConnectionSession) {
        val list = _sessions.value
        if (list.isEmpty()) return
        val updated = listOf(transform(list.first())) + list.drop(1)
        _sessions.value = updated
    }

    fun clearLogs() {
        _sessions.value = emptyList()
        _logs.value = emptyList()
        _friendlyError.value = null
        _lastError.value = null
        _steps.value = ConnectionErrorMapper.defaultVpnSteps()
    }
}
