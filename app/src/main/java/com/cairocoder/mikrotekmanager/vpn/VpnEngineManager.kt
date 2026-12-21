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
import java.util.concurrent.atomic.AtomicLong

object VpnEngineManager {
    private const val MAX_SESSIONS = 10
    private const val MAX_LINES_PER_SESSION = 200

    private val sessionCounter = AtomicInteger(0)
    private val generationCounter = AtomicLong(0L)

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

    fun currentGeneration(): Long = generationCounter.get()

    fun isCurrentGeneration(generation: Long): Boolean = generation == generationCounter.get()

    fun startNewSession(serverLabel: String): Pair<VpnConnectionSession, Long> {
        val gen = generationCounter.incrementAndGet()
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
        _assignedIp.value = null
        _logs.value = emptyList()
        return session to gen
    }

    fun startVpn(context: Context, config: VpnConfig, lanHost: String = "192.168.88.1") {
        val label = "${config.serverHost}:${config.serverPort} (${config.protocol.uppercase()})"
        val (_, gen) = startNewSession(label)

        val profile = config.effectiveProfileContent(lanHost)
        val validationError = OvpnProfileBuilder.validateProfile(profile)
        if (validationError != null) {
            recordFriendlyError(ConnectionErrorMapper.mapVpnError(validationError, "CONFIG_ERROR"), gen)
            return
        }

        _assignedIp.value = null
        updateState(VpnConnectionState.CONNECTING, gen)
        updateStep(1, gen)
        appendLog("Starting OpenVPN 3 (gen=#$gen) -> $label", gen)

        val intent = Intent(context, MikrotekVpnService::class.java).apply {
            action = MikrotekVpnService.ACTION_START
            putExtra(MikrotekVpnService.EXTRA_PROFILE, profile)
            putExtra(MikrotekVpnService.EXTRA_USERNAME, config.username)
            putExtra(MikrotekVpnService.EXTRA_PASSWORD, config.password)
            putExtra(MikrotekVpnService.EXTRA_SERVER_LABEL, "${config.serverHost}:${config.serverPort}")
            putExtra(MikrotekVpnService.EXTRA_GENERATION, gen)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopVpn(context: Context) {
        val gen = generationCounter.incrementAndGet()
        appendLog("Stopping VPN connection...", gen)
        val intent = Intent(context, MikrotekVpnService::class.java).apply {
            action = MikrotekVpnService.ACTION_STOP
        }
        runCatching { context.startService(intent) }
        _state.value = VpnConnectionState.DISCONNECTED
        _assignedIp.value = null
    }

    /**
     * Called when the device switches networks (e.g. Offline/Blocked Wi-Fi -> 4G/5G or working Wi-Fi).
     * Advances the generation so any stale callbacks from the old broken network are ignored,
     * and clears stuck ERROR / CONNECTING state so fresh connections work immediately without restarting the app.
     */
    fun resetStuckStateForNetworkChange(context: Context? = null) {
        val st = _state.value
        if (st == VpnConnectionState.ERROR || st == VpnConnectionState.CONNECTING) {
            generationCounter.incrementAndGet()
            context?.let {
                val intent = Intent(it, MikrotekVpnService::class.java).apply {
                    action = MikrotekVpnService.ACTION_STOP
                }
                runCatching { it.startService(intent) }
            }
            _state.value = VpnConnectionState.DISCONNECTED
            _assignedIp.value = null
            _friendlyError.value = null
            _lastError.value = null
        }
    }

    fun recordPermissionDenied() {
        val gen = if (_sessions.value.isEmpty() || _sessions.value.first().status != VpnConnectionState.CONNECTING) {
            startNewSession("VPN Permission").second
        } else {
            generationCounter.get()
        }
        recordFriendlyError(ConnectionErrorMapper.mapVpnError("Android VPN permission denied", "PERMISSION_DENIED"), gen)
    }

    internal fun updateStep(activeStepIndex: Int, generation: Long = currentGeneration()) {
        if (!isCurrentGeneration(generation)) return
        val nextSteps = ConnectionErrorMapper.advanceSteps(ConnectionErrorMapper.defaultVpnSteps(), activeStepIndex, failed = false)
        _steps.value = nextSteps
        mutateLatestSession { it.copy(steps = nextSteps) }
    }

    internal fun updateState(newState: VpnConnectionState, generation: Long = currentGeneration()) {
        if (!isCurrentGeneration(generation)) return
        _state.value = newState
        if (newState == VpnConnectionState.CONNECTED) {
            val doneSteps = ConnectionErrorMapper.markAllDone(ConnectionErrorMapper.defaultVpnSteps())
            _steps.value = doneSteps
            _friendlyError.value = null
            _lastError.value = null
            mutateLatestSession { it.copy(status = newState, steps = doneSteps, friendlyError = null) }
        } else if (newState == VpnConnectionState.DISCONNECTED) {
            _assignedIp.value = null
            mutateLatestSession {
                if (it.status == VpnConnectionState.ERROR) it else it.copy(status = newState)
            }
        } else {
            mutateLatestSession { it.copy(status = newState) }
        }
    }

    internal fun updateAssignedIp(ip: String?, generation: Long = currentGeneration()) {
        if (!isCurrentGeneration(generation)) return
        _assignedIp.value = ip
    }

    internal fun updateError(rawReason: String, eventName: String = "", generation: Long = currentGeneration()) {
        if (!isCurrentGeneration(generation)) return
        recordFriendlyError(ConnectionErrorMapper.mapVpnError(rawReason, eventName), generation)
    }

    internal fun recordFriendlyError(error: FriendlyConnectionError, generation: Long = currentGeneration()) {
        if (!isCurrentGeneration(generation)) return
        val failedSteps = ConnectionErrorMapper.advanceSteps(
            ConnectionErrorMapper.defaultVpnSteps(),
            error.failedStepIndex,
            failed = true
        )
        _steps.value = failedSteps
        _friendlyError.value = error
        _lastError.value = "[${error.code}] ${error.titleAr}"
        _state.value = VpnConnectionState.ERROR
        _assignedIp.value = null
        appendLog("ERROR [${error.code}]: ${error.rawDetail.ifBlank { error.messageEn }}", generation)
        mutateLatestSession {
            it.copy(
                status = VpnConnectionState.ERROR,
                steps = failedSteps,
                friendlyError = error
            )
        }
    }

    internal fun appendLog(line: String, generation: Long = currentGeneration()) {
        if (!isCurrentGeneration(generation)) return
        val entry = "[${timeFormat.format(Date())}] $line"
        val nextFlat = (_logs.value + entry).takeLast(MAX_LINES_PER_SESSION)
        _logs.value = nextFlat
        mutateLatestSession { session ->
            session.copy(lines = (session.lines + entry).takeLast(MAX_LINES_PER_SESSION))
        }
    }

    fun clearLogs() {
        _logs.value = emptyList()
        _sessions.value = emptyList()
        _friendlyError.value = null
        _lastError.value = null
    }

    private fun mutateLatestSession(transform: (VpnConnectionSession) -> VpnConnectionSession) {
        val current = _sessions.value
        if (current.isEmpty()) return
        val updated = listOf(transform(current.first())) + current.drop(1)
        _sessions.value = updated
    }
}
