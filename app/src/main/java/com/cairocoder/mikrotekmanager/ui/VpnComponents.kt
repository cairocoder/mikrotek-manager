package com.cairocoder.mikrotekmanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import android.widget.Toast
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.material.icons.filled.ContentCopy
import com.cairocoder.mikrotekmanager.vpn.OvpnProfileBuilder
import com.cairocoder.mikrotekmanager.vpn.VpnConfig
import com.cairocoder.mikrotekmanager.vpn.VpnConnectionState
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
    val dotColor = when (vpnState) {
        VpnConnectionState.CONNECTED -> Emerald
        VpnConnectionState.CONNECTING -> AmberWarn
        VpnConnectionState.ERROR -> RoseRed
        VpnConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val statusText = when (vpnState) {
        VpnConnectionState.CONNECTED -> if (!assignedIp.isNullOrBlank()) "VPN متصل • $assignedIp" else "VPN متصل"
        VpnConnectionState.CONNECTING -> "جاري الاتصال بالـ VPN..."
        VpnConnectionState.ERROR -> "خطأ في VPN"
        VpnConnectionState.DISCONNECTED -> if (vpnConfig.isConfigured) "VPN غير متصل" else "VPN غير مُعد"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AssistChip(
                onClick = {
                    if (vpnConfig.isConfigured) onToggleVpn() else onOpenVpnSettings()
                },
                label = {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                leadingIcon = {
                    if (vpnState == VpnConnectionState.CONNECTING) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = AmberWarn
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = dotColor.copy(alpha = 0.14f),
                    labelColor = if (vpnState == VpnConnectionState.DISCONNECTED) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        dotColor
                    }
                )
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onOpenLogs) {
                    Icon(
                        Icons.Default.Description,
                        contentDescription = "سجل اتصال VPN",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("سجل VPN", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun VpnLogDialog(
    vpnState: VpnConnectionState,
    lastError: String?,
    logs: List<String>,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var copied by remember(logs) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("سجل اتصال VPN (OpenVPN)", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "الحالة الحالية: ${vpnState.labelAr}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (!lastError.isNullOrBlank()) {
                    Surface(
                        color = RoseRed.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = lastError,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = RoseRed
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 300.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (logs.isEmpty()) {
                            Text(
                                text = "لا توجد سجلات بعد — اضغط على زر VPN للاتصال.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            logs.forEach { line ->
                                LtrText(
                                    text = line,
                                    style = MaterialTheme.typography.labelSmall,
                                    monospace = true
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    enabled = logs.isNotEmpty(),
                    onClick = {
                        val logsText = buildString {
                            append("Mikrotek Manager — VPN Log (")
                            append(vpnState.labelAr)
                            append(")\n")
                            if (!lastError.isNullOrBlank()) {
                                append("Error: ")
                                append(lastError)
                                append("\n")
                            }
                            append(logs.joinToString("\n"))
                        }
                        clipboard.setText(AnnotatedString(logsText))
                        copied = true
                        Toast.makeText(context, "تم نسخ السجل", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (copied) "تم النسخ ✓" else "نسخ السجل", fontWeight = FontWeight.Bold)
                }
                if (logs.isNotEmpty()) {
                    TextButton(onClick = {
                        copied = false
                        onClear()
                    }) {
                        Text("مسح السجل")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("إغلاق")
                }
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

    // Manual form fields
    var manualHost by remember(cfg.serverHost) { mutableStateOf(cfg.serverHost) }
    var manualPort by remember(cfg.serverPort) { mutableStateOf(cfg.serverPort.toString()) }
    var manualProto by remember(cfg.protocol) { mutableStateOf(cfg.protocol.ifBlank { "tcp" }) }
    var manualUser by remember(cfg.username) { mutableStateOf(cfg.username) }
    var manualPass by remember(cfg.password) { mutableStateOf(cfg.password) }
    var manualCa by remember(cfg.caCertPem) { mutableStateOf(cfg.caCertPem) }
    var showManualPass by remember { mutableStateOf(false) }
    var showCaSection by remember { mutableStateOf(false) }

    // Import credentials fields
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
                    Text(
                        "VPN مدمج (OpenVPN)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(onClick = onOpenLogs) {
                    Text("السجل", style = MaterialTheme.typography.labelMedium)
                }
            }

            Text(
                "اتصل براوتر البيت من أي شبكة 4G/5G مباشرة من داخل التطبيق بدون الحاجة لتثبيت OpenVPN Connect.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Active Profile Summary Banner (when configured)
            if (cfg.isConfigured) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = Emerald.copy(alpha = 0.12f)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "مُفعّل (${cfg.setupMode.labelAr})",
                                style = MaterialTheme.typography.labelLarge,
                                color = Emerald,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = onClearVpn, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "مسح إعدادات VPN",
                                    tint = RoseRed,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        LtrText(
                            text = "${cfg.serverHost}:${cfg.serverPort} (${cfg.protocol.uppercase()})",
                            style = MaterialTheme.typography.bodySmall,
                            monospace = true
                        )
                        if (cfg.username.isNotBlank()) {
                            LtrText(
                                text = "User: ${cfg.username}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                monospace = true
                            )
                        }
                        if (cfg.wanIpHint.isNotBlank()) {
                            Text(
                                text = "تلميح راوتر الإنترنت (فودافون/WE): افتح Port Forward لبورت TCP 443 -> ${cfg.wanIpHint}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberWarn
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onToggleVpn,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (state.vpnState == VpnConnectionState.CONNECTED || state.vpnState == VpnConnectionState.CONNECTING) {
                                        RoseRed
                                    } else {
                                        Emerald
                                    },
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    when (state.vpnState) {
                                        VpnConnectionState.CONNECTED -> "قطع اتصال VPN"
                                        VpnConnectionState.CONNECTING -> "إلغاء الاتصال"
                                        else -> "تشغيل VPN الآن"
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Auto-Detect Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "اتصال تلقائي خارج البيت (Auto-Detect)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "يستخدم Wi-Fi البيت تلقائيًا، ويشغّل الـ VPN المدمج تلقائيًا على الـ 4G/5G",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = cfg.autoConnectOnRemote,
                    onCheckedChange = onToggleAutoConnect
                )
            }

            HorizontalDivider()

            // Once VPN is configured, keep setup options collapsed to keep Settings short
            if (cfg.isConfigured) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showSetupOptions = !showSetupOptions }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "تغيير إعدادات الـ VPN (خيارات إعداد أخرى)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        if (showSetupOptions) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null
                    )
                }
            }

            val showSetupSection = !cfg.isConfigured || showSetupOptions

            // 3 Clean Selectable Tabs: Auto-Setup / Manual / Import .ovpn
            if (showSetupSection) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("إعداد تلقائي", style = MaterialTheme.typography.labelMedium) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("إدخال يدوي", style = MaterialTheme.typography.labelMedium) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("استيراد .ovpn", style = MaterialTheme.typography.labelMedium) }
                )
            }

            when (selectedTab) {
                // TAB 1: 1-Tap In-App Auto-Setup via REST API
                0 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "وأنت متصل بـ Wi-Fi البيت، ضغطة واحدة تفعّل MikroTik Cloud DDNS وسيرفر OpenVPN على بورت TCP 443 وتنشئ حساب VPN مشفّر وتحفظ الإعدادات داخل التطبيق بدون أي ملف .ovpn.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (state.isProvisioningVpn) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text(
                                    text = state.vpnProvisionProgress ?: "جاري الإعداد التلقائي...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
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
                            Text("تفعيل الدخول عن بُعد (VPN) تلقائيًا")
                        }
                    }
                }

                // TAB 2: Minimal Manual Setup
                1 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = manualHost,
                            onValueChange = { manualHost = it },
                            label = { Text("عنوان السيرفر أو DDNS") },
                            placeholder = { LtrText("xxx.sn.mynetname.net") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = manualPort,
                                onValueChange = { manualPort = it.filter { ch -> ch.isDigit() } },
                                label = { Text("البورت") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = manualProto.lowercase() != "udp",
                                    onClick = { manualProto = "tcp" },
                                    label = { Text("TCP") }
                                )
                                FilterChip(
                                    selected = manualProto.lowercase() == "udp",
                                    onClick = { manualProto = "udp" },
                                    label = { Text("UDP") }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = manualUser,
                            onValueChange = { manualUser = it },
                            label = { Text("اسم مستخدم VPN") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = manualPass,
                            onValueChange = { manualPass = it },
                            label = { Text("كلمة مرور VPN") },
                            singleLine = true,
                            visualTransformation = if (showManualPass) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showManualPass = !showManualPass }) {
                                    Icon(
                                        if (showManualPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "إظهار/إخفاء"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Optional Collapsible CA PEM
                        TextButton(
                            onClick = { showCaSection = !showCaSection },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (showCaSection) "إخفاء شهادة CA (اختياري)" else "إضافة شهادة CA PEM (اختياري)",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                if (showCaSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (showCaSection) {
                            OutlinedTextField(
                                value = manualCa,
                                onValueChange = { manualCa = it },
                                label = { Text("شهادة CA (PEM)") },
                                placeholder = { LtrText("-----BEGIN CERTIFICATE-----") },
                                minLines = 3,
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Button(
                            onClick = {
                                onSaveManualVpn(
                                    manualHost,
                                    manualPort.toIntOrNull() ?: 443,
                                    manualProto,
                                    manualUser,
                                    manualPass,
                                    manualCa
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("حفظ إعدادات VPN اليدوية")
                        }
                    }
                }

                // TAB 3: Import .ovpn Profile
                2 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onPickOvpnFile,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (cfg.profileName.isNotBlank() && cfg.setupMode == VpnSetupMode.IMPORT_OVPN) "استبدال ملف .ovpn" else "اختيار ملف .ovpn من الهاتف")
                        }

                        if (parsedSummary != null && cfg.setupMode == VpnSetupMode.IMPORT_OVPN) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "الملف: ${cfg.profileName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    LtrText(
                                        text = "${parsedSummary.remoteHost}:${parsedSummary.remotePort} (${parsedSummary.protocol.uppercase()})",
                                        style = MaterialTheme.typography.bodySmall,
                                        monospace = true
                                    )
                                    Text(
                                        text = buildString {
                                            append(if (parsedSummary.hasInlineCa) "CA ✓  " else "CA ✗  ")
                                            append(if (parsedSummary.hasInlineCert && parsedSummary.hasInlineKey) "شهادة عميل ✓" else "دخول بالمستخدم وكلمة المرور")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = importUser,
                            onValueChange = { importUser = it },
                            label = { Text("اسم مستخدم VPN") },
                            placeholder = { LtrText("vpn_user") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = importPass,
                            onValueChange = { importPass = it },
                            label = { Text("كلمة مرور VPN") },
                            singleLine = true,
                            visualTransformation = if (showImportPass) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showImportPass = !showImportPass }) {
                                    Icon(
                                        if (showImportPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "إظهار/إخفاء"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = { onUpdateCredentials(importUser, importPass) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("حفظ بيانات الدخول")
                        }
                    }
                }
            }
            }
        }
    }
}
