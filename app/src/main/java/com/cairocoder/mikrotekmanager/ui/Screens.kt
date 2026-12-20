package com.cairocoder.mikrotekmanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.cairocoder.mikrotekmanager.model.ConnectionMode
import com.cairocoder.mikrotekmanager.model.DeviceSortOption
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.model.RefreshInterval
import com.cairocoder.mikrotekmanager.model.RouterProtocol
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.util.Formatters

@Composable
fun ErrorBanner(message: String, onRetry: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "تعذر الاتصال بالراوتر",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            OutlinedButton(onClick = onRetry) {
                Text("إعادة")
            }
        }
    }
}

@Composable
fun PendingScreen(
    state: MainUiState,
    onApprove: (NetworkDevice) -> Unit,
    onReject: (NetworkDevice) -> Unit,
    onRefresh: () -> Unit
) {
    val pending = state.pendingDevices

    Column(modifier = Modifier.fillMaxSize()) {
        if (state.errorMessage != null) {
            ErrorBanner(state.errorMessage, onRetry = onRefresh)
        }

        if (pending.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.Shield,
                        contentDescription = null,
                        tint = Emerald,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = "لا توجد طلبات جديدة حاليًا",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "أي جهاز جديد يحاول الاتصال بالشبكة سيظهر هنا فورًا لتضغط قبول أو رفض.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        color = AmberWarn.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = AmberWarn)
                            Text(
                                text = "يوجد ${pending.size} جهاز جديد بانتظار موافقتك للدخول على الإنترنت",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                items(pending, key = { it.ip }) { device ->
                    PendingDeviceCard(
                        device = device,
                        enabled = !state.isActionRunning,
                        onApprove = { onApprove(device) },
                        onReject = { onReject(device) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PendingDeviceCard(
    device: NetworkDevice,
    enabled: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.hostName.ifBlank { "جهاز جديد غير مسمى" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    LtrText(
                        text = device.ip + if (device.macAddress.isNotBlank()) "  •  " + device.macAddress else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        monospace = true
                    )
                }
                if (device.lastSeen.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        LtrText(
                            text = device.lastSeen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onApprove,
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("قبول (Approve)", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onReject,
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseRed),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("رفض (Reject)", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DevicesScreen(
    state: MainUiState,
    onSearchChange: (String) -> Unit,
    onSortChange: (DeviceSortOption) -> Unit,
    onDeviceClick: (NetworkDevice) -> Unit,
    onRefresh: () -> Unit
) {
    val approved = state.approvedDevices

    Column(modifier = Modifier.fillMaxSize()) {
        if (state.errorMessage != null) {
            ErrorBanner(state.errorMessage, onRetry = onRefresh)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SummaryStatsCard(
                    totalDownloadBytes = state.totalDownloadBytes,
                    totalUploadBytes = state.totalUploadBytes,
                    totalLiveDownloadBps = state.totalLiveDownloadBps,
                    totalLiveUploadBps = state.totalLiveUploadBps,
                    onlineCount = state.onlineApprovedCount,
                    approvedCount = state.devices.count { it.status == com.cairocoder.mikrotekmanager.model.DeviceStatus.APPROVED }
                )
            }

            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    placeholder = { Text("ابحث بالاسم أو IP أو MAC...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
                )
            }

            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DeviceSortOption.entries.forEach { opt ->
                        FilterChip(
                            selected = state.sortOption == opt,
                            onClick = { onSortChange(opt) },
                            label = { Text(opt.labelAr) }
                        )
                    }
                }
            }

            if (approved.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.Devices,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "لا توجد أجهزة مطابقة",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(approved, key = { it.ip }) { device ->
                    ApprovedDeviceCard(
                        device = device,
                        onClick = { onDeviceClick(device) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ApprovedDeviceCard(
    device: NetworkDevice,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (device.isOnline) Emerald else Color.Gray.copy(alpha = 0.5f))
                    )
                    Column {
                        Text(
                            text = device.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        LtrText(
                            text = device.ip + if (device.macAddress.isNotBlank()) " • " + device.macAddress else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            monospace = true
                        )
                    }
                }

                if (device.hasSpeedLimit) {
                    Surface(
                        color = AmberWarn.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Speed, contentDescription = null, tint = AmberWarn, modifier = Modifier.size(14.dp))
                            LtrText(
                                text = Formatters.formatMaxLimit(device.maxLimit),
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberWarn,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = Emerald, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        LtrText(
                            text = Formatters.formatBytes(device.downloadBytes),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    LtrText(
                        text = Formatters.formatRateBps(device.downloadRateBps),
                        style = MaterialTheme.typography.labelSmall,
                        color = Emerald
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Upload, contentDescription = null, tint = SkyBlue, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        LtrText(
                            text = Formatters.formatBytes(device.uploadBytes),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    LtrText(
                        text = Formatters.formatRateBps(device.uploadRateBps),
                        style = MaterialTheme.typography.labelSmall,
                        color = SkyBlue
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "الإجمالي",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LtrText(
                        text = Formatters.formatBytes(device.totalBytes),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun BlockedScreen(
    state: MainUiState,
    onUnblockAndApprove: (NetworkDevice) -> Unit,
    onRefresh: () -> Unit
) {
    val blocked = state.blockedDevices

    Column(modifier = Modifier.fillMaxSize()) {
        if (state.errorMessage != null) {
            ErrorBanner(state.errorMessage, onRetry = onRefresh)
        }

        if (blocked.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Block,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(52.dp)
                    )
                    Text(
                        text = "لا توجد أجهزة محظورة",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "الأجهزة التي تضغط لها (رفض) أو (حظر) تظهر هنا ويمكنك فك حظرها في أي وقت.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(blocked, key = { it.ip }) { device ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = device.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                LtrText(
                                    text = device.ip + if (device.macAddress.isNotBlank()) " • " + device.macAddress else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    monospace = true
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = { onUnblockAndApprove(device) },
                                enabled = !state.isActionRunning,
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("فك الحظر وقبول")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: MainUiState,
    onSaveSettings: (RouterSettings) -> Unit,
    onTestConnection: () -> Unit,
    onToggleDefaultBlock: (Boolean) -> Unit,
    onRunAutoVpnSetup: () -> Unit,
    onSaveManualVpn: (host: String, port: Int, proto: String, user: String, pass: String, caPem: String) -> Unit,
    onPickOvpnFile: () -> Unit,
    onUpdateVpnCredentials: (user: String, pass: String) -> Unit,
    onToggleVpnAutoConnect: (Boolean) -> Unit,
    onToggleVpn: () -> Unit,
    onClearVpn: () -> Unit,
    onOpenVpnLogs: () -> Unit
) {
    val s = state.settings
    var localHost by remember(s.localHost) { mutableStateOf(s.localHost) }
    var wgHost by remember(s.wireguardHost) { mutableStateOf(s.wireguardHost) }
    var portText by remember(s.port) { mutableStateOf(s.port.toString()) }
    var username by remember(s.username) { mutableStateOf(s.username) }
    var password by remember(s.password) { mutableStateOf(s.password) }
    var showPassword by remember { mutableStateOf(false) }
    var showDefaultBlockDialog by remember { mutableStateOf<Boolean?>(null) }
    var showAdvanced by remember { mutableStateOf(false) }

    showDefaultBlockDialog?.let { targetEnable ->
        ConfirmDefaultBlockDialog(
            enabling = targetEnable,
            approvedCount = state.devices.count { it.status == com.cairocoder.mikrotekmanager.model.DeviceStatus.APPROVED },
            onConfirm = {
                showDefaultBlockDialog = null
                onToggleDefaultBlock(targetEnable)
            },
            onDismiss = { showDefaultBlockDialog = null }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Default Block master switch card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = Emerald, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "قفل الأجهزة الجديدة افتراضيًا",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (state.defaultBlockRuleId != null) {
                            "قاعدة الفايروول: MIKROTEK_DEFAULT_BLOCK"
                        } else {
                            "شغّل سكريبت الإعداد على MikroTik لتفعيل هذه القاعدة"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.defaultBlockEnabled,
                    enabled = state.defaultBlockRuleId != null && !state.isActionRunning,
                    onCheckedChange = { target -> showDefaultBlockDialog = target }
                )
            }
        }

        // Built-in OpenVPN (3 modes: Auto-Setup / Manual / Import .ovpn)
        VpnSettingsCard(
            state = state,
            onRunAutoSetup = onRunAutoVpnSetup,
            onSaveManualVpn = onSaveManualVpn,
            onPickOvpnFile = onPickOvpnFile,
            onUpdateCredentials = onUpdateVpnCredentials,
            onToggleAutoConnect = onToggleVpnAutoConnect,
            onToggleVpn = onToggleVpn,
            onClearVpn = onClearVpn,
            onOpenLogs = onOpenVpnLogs
        )

        // Router connection settings card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Router, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "إعدادات الاتصال بالراوتر (الأساسية)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedTextField(
                    value = localHost,
                    onValueChange = { localHost = it },
                    label = { Text("عنوان الراوتر") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("اسم المستخدم (API User)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("كلمة المرور") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = null
                            )
                        }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val parsedPort = portText.toIntOrNull() ?: s.protocol.defaultPort
                            onSaveSettings(
                                s.copy(
                                    localHost = localHost.trim(),
                                    wireguardHost = wgHost.trim(),
                                    port = parsedPort,
                                    username = username.trim(),
                                    password = password
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("حفظ الإعدادات")
                    }

                    OutlinedButton(
                        onClick = {
                            val parsedPort = portText.toIntOrNull() ?: s.protocol.defaultPort
                            onSaveSettings(
                                s.copy(
                                    localHost = localHost.trim(),
                                    wireguardHost = wgHost.trim(),
                                    port = parsedPort,
                                    username = username.trim(),
                                    password = password
                                )
                            )
                            onTestConnection()
                        },
                        modifier = Modifier.weight(1f),
                        enabled = !state.isTestingConnection
                    ) {
                        if (state.isTestingConnection) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("اختبار الاتصال")
                    }
                }

                // Test Connection result
                state.routerInfo?.let { info ->
                    Surface(
                        color = Emerald.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "متصل بنجاح عبر " + info.activeRoute.badgeAr,
                                style = MaterialTheme.typography.labelLarge,
                                color = Emerald,
                                fontWeight = FontWeight.Bold
                            )
                            LtrText("Router: " + info.identity + " (" + info.boardName + ")", style = MaterialTheme.typography.bodySmall)
                            LtrText("RouterOS: " + info.version + "  •  CPU: " + info.cpuLoad + "%", style = MaterialTheme.typography.bodySmall)
                            LtrText("Uptime: " + info.uptime, style = MaterialTheme.typography.bodySmall)
                            if (info.totalMemoryBytes > 0) {
                                LtrText(
                                    "RAM Free: " + Formatters.formatBytes(info.freeMemoryBytes) + " / " + Formatters.formatBytes(info.totalMemoryBytes),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                state.testConnectionError?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "فشل الاتصال: $err",
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        // Collapsible Advanced Settings (collapsed by default)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAdvanced = !showAdvanced }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                "إعدادات متقدمة",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "البروتوكول، البورت، مسار الاتصال، معدل التحديث، والوضع التجريبي",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        if (showAdvanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (showAdvanced) "إخفاء الإعدادات المتقدمة" else "عرض الإعدادات المتقدمة"
                    )
                }

                if (showAdvanced) {
                    HorizontalDivider()
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
            Text("مسار الاتصال (LAN / VPN)", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ConnectionMode.entries.forEach { mode ->
                    FilterChip(
                        selected = s.connectionMode == mode,
                        onClick = { onSaveSettings(s.copy(connectionMode = mode)) },
                        label = { Text(mode.labelAr) }
                    )
                }
            }

            Text("بروتوكول الاتصال", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RouterProtocol.entries.forEach { proto ->
                    FilterChip(
                        selected = s.protocol == proto,
                        onClick = {
                            val newPort = if (s.useTls) proto.defaultTlsPort else proto.defaultPort
                            portText = newPort.toString()
                            onSaveSettings(s.copy(protocol = proto, port = newPort))
                        },
                        label = { Text(proto.labelAr) }
                    )
                }
            }

            OutlinedTextField(
                value = wgHost,
                onValueChange = { wgHost = it },
                label = { Text("IP الراوتر عبر OpenVPN") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = portText,
                    onValueChange = { portText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("المنفذ (Port)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("HTTPS / TLS", style = MaterialTheme.typography.labelMedium)
                    Switch(
                        checked = s.useTls,
                        onCheckedChange = { tls ->
                            val newPort = if (tls) s.protocol.defaultTlsPort else s.protocol.defaultPort
                            portText = newPort.toString()
                            onSaveSettings(s.copy(useTls = tls, port = newPort))
                        }
                    )
                }
            }

                        Button(
                            onClick = {
                                val parsedPort = portText.toIntOrNull() ?: s.protocol.defaultPort
                                onSaveSettings(
                                    s.copy(
                                        localHost = localHost.trim(),
                                        wireguardHost = wgHost.trim(),
                                        port = parsedPort,
                                        username = username.trim(),
                                        password = password
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("حفظ الإعدادات المتقدمة")
                        }
                    }

                    HorizontalDivider()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "معدل التحديث التلقائي",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RefreshInterval.entries.forEach { interval ->
                    FilterChip(
                        selected = s.refreshInterval == interval,
                        onClick = { onSaveSettings(s.copy(refreshInterval = interval)) },
                        label = { Text(interval.labelAr) }
                    )
                }
            }
        }
    }

                    HorizontalDivider()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (s.demoMode) AmberWarn.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "الوضع التجريبي (Demo Mode)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "جرّب كل الشاشات والقبول والرفض قبل ربط الراوتر الحقيقي",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = s.demoMode,
                onCheckedChange = { enabled ->
                    onSaveSettings(s.copy(demoMode = enabled))
                }
            )
        }
    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}
