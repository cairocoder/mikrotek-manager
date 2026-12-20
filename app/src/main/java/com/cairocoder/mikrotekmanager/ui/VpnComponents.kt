package com.cairocoder.mikrotekmanager.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.cairocoder.mikrotekmanager.util.LocalAppStrings
import com.cairocoder.mikrotekmanager.vpn.OvpnProfileBuilder
import com.cairocoder.mikrotekmanager.vpn.VpnConfig
import com.cairocoder.mikrotekmanager.vpn.VpnConnectionSession
import com.cairocoder.mikrotekmanager.vpn.VpnConnectionState
import com.cairocoder.mikrotekmanager.vpn.VpnSessionFormatter
import com.cairocoder.mikrotekmanager.vpn.VpnSetupMode

@Composable
fun VpnStatusBar(
    vpnConfig: VpnConfig,
    vpnState: VpnConnectionState,
    assignedIp: String?,
    onToggleVpn: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenVpnSettings: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isOn = vpnState == VpnConnectionState.CONNECTED || vpnState == VpnConnectionState.CONNECTING

    val accentColor = when (vpnState) {
        VpnConnectionState.CONNECTED -> Emerald
        VpnConnectionState.CONNECTING -> AmberWarn
        VpnConnectionState.ERROR -> RoseRed
        VpnConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val containerBg = when (vpnState) {
        VpnConnectionState.CONNECTED -> Emerald.copy(alpha = 0.18f)
        VpnConnectionState.CONNECTING -> AmberWarn.copy(alpha = 0.16f)
        VpnConnectionState.ERROR -> RoseRed.copy(alpha = 0.15f)
        VpnConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    }

    val statusText = when (vpnState) {
        VpnConnectionState.CONNECTED -> if (!assignedIp.isNullOrBlank()) "${strings.vpnOn} • $assignedIp" else strings.vpnOn
        VpnConnectionState.CONNECTING -> strings.vpnConnecting
        VpnConnectionState.ERROR -> strings.vpnError
        VpnConnectionState.DISCONNECTED -> if (vpnConfig.isConfigured) strings.vpnOff else strings.vpnNotConfigured
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        color = containerBg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        if (vpnConfig.isConfigured) onToggleVpn() else onOpenVpnSettings()
                    }
            ) {
                Switch(
                    checked = isOn,
                    onCheckedChange = {
                        if (vpnConfig.isConfigured) onToggleVpn() else onOpenVpnSettings()
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = if (vpnState == VpnConnectionState.CONNECTED) Emerald else AmberWarn,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                    )
                )
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (vpnState == VpnConnectionState.CONNECTING) {
                            CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp, color = AmberWarn)
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (vpnState == VpnConnectionState.DISCONNECTED) MaterialTheme.colorScheme.onSurface else accentColor
                        )
                    }
                }
            }

            TextButton(onClick = onOpenLogs) {
                Icon(Icons.Default.Description, contentDescription = strings.vpnLog, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.vpnLog, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VpnLogDialog(
    vpnState: VpnConnectionState,
    sessions: List<VpnConnectionSession>,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var selectedIndex by remember(sessions.size) { mutableIntStateOf(0) }
    val selectedSession = sessions.getOrNull(selectedIndex) ?: sessions.firstOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(strings.vpnLogTitle, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (sessions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        sessions.forEachIndexed { idx, session ->
                            val label = if (idx == 0) "#${session.id} (${strings.latestSession})" else "#${session.id}"
                            FilterChip(
                                selected = idx == selectedIndex,
                                onClick = { selectedIndex = idx },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                selectedSession?.let { session ->
                    ConnectionStepTracker(steps = session.steps, language = strings.language)
                    session.friendlyError?.let { err ->
                        FriendlyErrorCard(error = err, language = strings.language)
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 240.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val lines = selectedSession?.lines.orEmpty()
                        if (lines.isEmpty()) {
                            Text(
                                text = strings.noLogsYet,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            lines.forEach { line ->
                                LtrText(
                                    text = line,
                                    style = MaterialTheme.typography.labelSmall,
                                    monospace = true
                                )
                            }
                        }
                    }
                }

                // 3 Clear Copy Actions: Copy Error / Copy Connection Log / Copy All
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        enabled = selectedSession?.friendlyError != null,
                        onClick = {
                            selectedSession?.let {
                                val text = VpnSessionFormatter.formatErrorForCopy(it, strings.language)
                                clipboard.setText(AnnotatedString(text))
                                Toast.makeText(context, strings.copiedFeedback, Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.copyError, style = MaterialTheme.typography.labelSmall)
                    }

                    OutlinedButton(
                        enabled = selectedSession != null,
                        onClick = {
                            selectedSession?.let {
                                val text = VpnSessionFormatter.formatSessionForCopy(it, strings.language)
                                clipboard.setText(AnnotatedString(text))
                                Toast.makeText(context, strings.copiedFeedback, Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.copyConnectionLog, style = MaterialTheme.typography.labelSmall)
                    }

                    OutlinedButton(
                        enabled = sessions.isNotEmpty(),
                        onClick = {
                            val text = VpnSessionFormatter.formatAllSessionsForCopy(sessions, strings.language)
                            clipboard.setText(AnnotatedString(text))
                            Toast.makeText(context, strings.copiedFeedback, Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.copyAll, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            Row {
                if (sessions.isNotEmpty()) {
                    TextButton(onClick = onClear) { Text(strings.clearLog) }
                }
                TextButton(onClick = onDismiss) { Text(strings.close) }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VpnSettingsCard(
    state: MainUiState,
    onRunAutoSetup: () -> Unit,
    onSaveManualVpn: (host: String, port: Int, proto: String, user: String, pass: String, caPem: String) -> Unit,
    onPickOvpnFile: () -> Unit,
    onUpdateCredentials: (user: String, pass: String) -> Unit,
    onToggleAutoConnect: (Boolean) -> Unit,
    onToggleVpn: () -> Unit,
    onClearVpn: () -> Unit,
    onOpenLogs: () -> Unit
) {
    val strings = LocalAppStrings.current
    val cfg = state.vpnConfig
    var selectedTab by remember(cfg.setupMode) {
        mutableIntStateOf(
            when (cfg.setupMode) {
                VpnSetupMode.AUTO_SETUP -> 0
                VpnSetupMode.MANUAL -> 1
                VpnSetupMode.IMPORT_OVPN -> 2
            }
        )
    }

    var manualHost by remember(cfg.serverHost) { mutableStateOf(cfg.serverHost) }
    var manualPort by remember(cfg.serverPort) { mutableStateOf(cfg.serverPort.toString()) }
    var manualProto by remember(cfg.protocol) { mutableStateOf(cfg.protocol.ifBlank { "tcp" }) }
    var manualUser by remember(cfg.username) { mutableStateOf(cfg.username) }
    var manualPass by remember(cfg.password) { mutableStateOf(cfg.password) }
    var manualCa by remember(cfg.caCertPem) { mutableStateOf(cfg.caCertPem) }
    var showManualPass by remember { mutableStateOf(false) }
    var showCaSection by remember { mutableStateOf(false) }

    var importUser by remember(cfg.username) { mutableStateOf(cfg.username) }
    var importPass by remember(cfg.password) { mutableStateOf(cfg.password) }
    var showImportPass by remember { mutableStateOf(false) }
    var showSetupOptions by remember { mutableStateOf(false) }

    val parsedSummary = remember(cfg.profileContent) {
        if (cfg.profileContent.isNotBlank()) OvpnProfileBuilder.parseProfile(cfg.profileContent) else null
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VpnKey, contentDescription = null, tint = SkyBlue)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.vpnBuiltInTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onOpenLogs) {
                    Text(strings.vpnLog, style = MaterialTheme.typography.labelMedium)
                }
            }

            Text(strings.vpnBuiltInDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            // Live Step Progress & Friendly Error when connecting or failed
            if (state.vpnState == VpnConnectionState.CONNECTING || state.vpnState == VpnConnectionState.ERROR) {
                ConnectionStepTracker(steps = state.vpnSteps, language = state.language)
            }
            state.vpnFriendlyError?.let { err ->
                FriendlyErrorCard(error = err, language = state.language)
            }

            if (cfg.isConfigured) {
                val isOn = state.vpnState == VpnConnectionState.CONNECTED || state.vpnState == VpnConnectionState.CONNECTING
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = if (state.vpnState == VpnConnectionState.CONNECTED) Emerald.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (state.vpnState == VpnConnectionState.CONNECTED) strings.vpnOn else strings.vpnOff,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (state.vpnState == VpnConnectionState.CONNECTED) Emerald else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                LtrText(
                                    text = "${cfg.serverHost}:${cfg.serverPort} (${cfg.protocol.uppercase()})",
                                    style = MaterialTheme.typography.bodySmall,
                                    monospace = true
                                )
                            }
                            Switch(
                                checked = isOn,
                                onCheckedChange = { onToggleVpn() },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = if (state.vpnState == VpnConnectionState.CONNECTED) Emerald else AmberWarn
                                )
                            )
                            IconButton(onClick = onClearVpn, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = RoseRed, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (cfg.wanIpHint.isNotBlank()) {
                            Text(
                                text = "Port Forward: TCP 443 -> ${cfg.wanIpHint}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberWarn
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.vpnAutoConnectTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(strings.vpnAutoConnectDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = cfg.autoConnectOnRemote, onCheckedChange = onToggleAutoConnect)
            }

            HorizontalDivider()

            if (cfg.isConfigured) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showSetupOptions = !showSetupOptions }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.vpnChangeOptions, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Icon(if (showSetupOptions) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                }
            }

            if (!cfg.isConfigured || showSetupOptions) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(strings.vpnTabAuto, style = MaterialTheme.typography.labelMedium) })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(strings.vpnTabManual, style = MaterialTheme.typography.labelMedium) })
                    Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(strings.vpnTabImport, style = MaterialTheme.typography.labelMedium) })
                }

                when (selectedTab) {
                    0 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.vpnAutoSetupDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (state.isProvisioningVpn) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(state.vpnProvisionProgress ?: "...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Button(
                            onClick = onRunAutoSetup,
                            enabled = !state.isProvisioningVpn && !state.settings.demoMode,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = SkyBlue, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.vpnAutoSetupBtn)
                        }
                    }

                    1 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = manualHost,
                            onValueChange = { manualHost = it },
                            label = { Text(if (strings.isArabic) "عنوان السيرفر أو DDNS" else "Server Host / DDNS") },
                            placeholder = { LtrText("xxx.sn.mynetname.net") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = manualPort,
                                onValueChange = { manualPort = it.filter { ch -> ch.isDigit() } },
                                label = { Text(if (strings.isArabic) "البورت" else "Port") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = manualProto.lowercase() != "udp", onClick = { manualProto = "tcp" }, label = { Text("TCP") })
                                FilterChip(selected = manualProto.lowercase() == "udp", onClick = { manualProto = "udp" }, label = { Text("UDP") })
                            }
                        }
                        OutlinedTextField(
                            value = manualUser,
                            onValueChange = { manualUser = it },
                            label = { Text(if (strings.isArabic) "اسم مستخدم VPN" else "VPN Username") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = manualPass,
                            onValueChange = { manualPass = it },
                            label = { Text(if (strings.isArabic) "كلمة مرور VPN" else "VPN Password") },
                            singleLine = true,
                            visualTransformation = if (showManualPass) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showManualPass = !showManualPass }) {
                                    Icon(if (showManualPass) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = null)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        TextButton(onClick = { showCaSection = !showCaSection }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (strings.isArabic) "شهادة CA PEM (اختياري)" else "CA Certificate PEM (Optional)", style = MaterialTheme.typography.labelMedium)
                            Icon(if (showCaSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        if (showCaSection) {
                            OutlinedTextField(
                                value = manualCa,
                                onValueChange = { manualCa = it },
                                label = { Text("CA PEM") },
                                minLines = 3,
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Button(
                            onClick = { onSaveManualVpn(manualHost, manualPort.toIntOrNull() ?: 443, manualProto, manualUser, manualPass, manualCa) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(strings.save)
                        }
                    }

                    2 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onPickOvpnFile, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (strings.isArabic) "اختيار ملف .ovpn من الهاتف" else "Pick .ovpn Profile")
                        }
                        if (parsedSummary != null && cfg.setupMode == VpnSetupMode.IMPORT_OVPN) {
                            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(cfg.profileName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    LtrText("${parsedSummary.remoteHost}:${parsedSummary.remotePort} (${parsedSummary.protocol.uppercase()})", style = MaterialTheme.typography.bodySmall, monospace = true)
                                }
                            }
                        }
                        OutlinedTextField(
                            value = importUser,
                            onValueChange = { importUser = it },
                            label = { Text(if (strings.isArabic) "اسم مستخدم VPN" else "VPN Username") },
                            placeholder = { LtrText("vpn_user") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = importPass,
                            onValueChange = { importPass = it },
                            label = { Text(if (strings.isArabic) "كلمة مرور VPN" else "VPN Password") },
                            singleLine = true,
                            visualTransformation = if (showImportPass) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showImportPass = !showImportPass }) {
                                    Icon(if (showImportPass) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = null)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(onClick = { onUpdateCredentials(importUser, importPass) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                            Text(strings.save)
                        }
                    }
                }
            }
        }
    }
}
