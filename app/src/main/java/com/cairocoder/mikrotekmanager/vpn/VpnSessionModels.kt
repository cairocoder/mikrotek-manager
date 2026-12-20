package com.cairocoder.mikrotekmanager.vpn

import com.cairocoder.mikrotekmanager.diagnostics.ConnectionErrorMapper
import com.cairocoder.mikrotekmanager.diagnostics.ConnectionStep
import com.cairocoder.mikrotekmanager.diagnostics.FriendlyConnectionError
import com.cairocoder.mikrotekmanager.util.AppLanguage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class VpnConnectionSession(
    val id: Int,
    val startedAtMillis: Long,
    val serverLabel: String,
    val status: VpnConnectionState = VpnConnectionState.CONNECTING,
    val steps: List<ConnectionStep> = ConnectionErrorMapper.defaultVpnSteps(),
    val friendlyError: FriendlyConnectionError? = null,
    val lines: List<String> = emptyList()
)

object VpnSessionFormatter {
    private val headerFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    fun formatErrorForCopy(session: VpnConnectionSession, lang: AppLanguage): String {
        val err = session.friendlyError ?: return ""
        return buildString {
            appendLine("Mikrotek Manager — VPN Error (Attempt #${session.id})")
            appendLine("Server: ${session.serverLabel.ifBlank { "N/A" }}")
            appendLine("Time: ${headerFormat.format(Date(session.startedAtMillis))}")
            appendLine(err.formatForCopy(lang))
        }.trim()
    }

    fun formatSessionForCopy(session: VpnConnectionSession, lang: AppLanguage): String = buildString {
        appendLine("=== Mikrotek Manager — VPN Attempt #${session.id} (${session.status.name}) ===")
        appendLine("Server: ${session.serverLabel.ifBlank { "N/A" }} | Started: ${headerFormat.format(Date(session.startedAtMillis))}")
        session.friendlyError?.let { err ->
            appendLine(err.formatForCopy(lang))
        }
        if (session.lines.isNotEmpty()) {
            appendLine("--- Log ---")
            appendLine(session.lines.joinToString("\n"))
        }
    }.trim()

    fun formatAllSessionsForCopy(sessions: List<VpnConnectionSession>, lang: AppLanguage): String {
        if (sessions.isEmpty()) return ""
        return sessions.joinToString("\n\n") { formatSessionForCopy(it, lang) }
    }
}
