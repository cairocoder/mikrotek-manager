package com.cairocoder.mikrotekmanager.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import com.cairocoder.mikrotekmanager.BuildConfig
import com.cairocoder.mikrotekmanager.data.AppBlockCatalog
import com.cairocoder.mikrotekmanager.data.DeviceCategory
import com.cairocoder.mikrotekmanager.model.ConnectionMode
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.model.RefreshInterval
import com.cairocoder.mikrotekmanager.model.RouterProtocol
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.util.AppLanguage
import com.cairocoder.mikrotekmanager.util.Formatters
import com.cairocoder.mikrotekmanager.util.TimestampFormatter
import com.cairocoder.mikrotekmanager.util.LocalAppStrings

@Composable
fun PendingScreen(
    state: MainUiState,
    onApprove: (NetworkDevice) -> Unit,
    onReject: (NetworkDevice) -> Unit,
    onSwitchTab: (Int) -> Unit
) {
    val strings = LocalAppStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryStatCard(strings.tabRequests, state.pendingDevices.size.toString(), AmberWarn, Modifier.weight(1f))
                SummaryStatCard(strings.tabDevices, state.approvedDevices.size.toString(), Emerald, Modifier.weight(1f)) {
                    onSwitchTab(1)
                }
                SummaryStatCard(strings.tabBlocked, state.blockedDevices.size.toString(), RoseRed, Modifier.weight(1f)) {
                    onSwitchTab(3)
                }
            }
        }

        if (state.pendingDevices.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.CheckCircle,
                    title = strings.noPendingTitle,
                    subtitle = strings.noPendingDesc
                )
            }
        } else {
            items(state.pendingDevices, key = { it.macAddress.ifBlank { it.ip } }) { device ->
                PendingDeviceCard(
                    device = device,
                    isBusy = state.isActionRunning,
                    onApprove = { onApprove(device) },
                    onReject = { onReject(device) }
                )
            }
        }
    }
}

@Composable
private fun PendingDeviceCard(
    device: NetworkDevice,
    isBusy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val strings = LocalAppStrings.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(deviceTypeIcon(device.deviceType), contentDescription = null, tint = AmberWarn, modifier = Modifier.size(24.dp))
                    Column {
                        Text(deviceLocalizedTitle(device, strings.isArabic), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        LtrText(device.ip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, monospace = true)
                        val badge = deviceSubtitleBadge(device, strings.isArabic)
                        if (badge.isNotBlank()) {
                            Text(badge, style = MaterialTheme.typography.labelSmall, color = SkyBlue)
                        }
                    }
                }
                Surface(color = AmberWarn.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = if (strings.isArabic) "جديد" else "NEW",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberWarn,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            LtrText(device.macAddress, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, monospace = true)
            val suggested = if (device.nickname.isBlank()) device.recommendedName(strings.isArabic) else null
            if (!suggested.isNullOrBlank()) {
                Surface(
                    color = SkyBlue.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (strings.isArabic) "💡 اقتراح: $suggested" else "💡 Suggested: $suggested",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = SkyBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            device.requestedAtMillis?.let { ts ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.Schedule, contentDescription = null, tint = AmberWarn, modifier = Modifier.size(14.dp))
                    Text(
                        text = (if (strings.isArabic) "وصل الطلب: " else "Requested: ") + TimestampFormatter.formatTimestamp(ts, strings.language),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onApprove,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.approve)
                }
                OutlinedButton(
                    onClick = onReject,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseRed),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.reject)
                }
            }
        }
    }
}

@Composable
fun DevicesScreen(
    state: MainUiState,
    onSearchChange: (String) -> Unit,
    onSelectDevice: (NetworkDevice) -> Unit,
    onSelectCategoryFilter: (String?) -> Unit = {},
    onOpenCategoryManager: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val categoriesById = remember(state.categories) { state.categories.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(strings.searchDevices) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = state.selectedCategoryFilterId == null,
                    onClick = { onSelectCategoryFilter(null) },
                    label = { Text(if (strings.isArabic) "الكل" else "All") }
                )
                state.categories.forEach { cat ->
                    val selected = state.selectedCategoryFilterId == cat.id
                    val accent = Color(cat.colorHex)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategoryFilter(if (selected) null else cat.id) },
                        label = { Text(cat.label(strings.language)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.22f),
                            selectedLabelColor = accent
                        )
                    )
                }
                OutlinedButton(
                    onClick = onOpenCategoryManager,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (strings.isArabic) "+ إدارة" else "+ Manage", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (state.approvedDevices.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Devices,
                    title = strings.noDevicesYet,
                    subtitle = ""
                )
            }
        } else {
            items(state.approvedDevices, key = { it.macAddress.ifBlank { it.ip } }) { device ->
                ApprovedDeviceCard(
                    device = device,
                    category = device.categoryId?.let { categoriesById[it] },
                    onClick = { onSelectDevice(device) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ApprovedDeviceCard(
    device: NetworkDevice,
    category: DeviceCategory? = null,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        deviceTypeIcon(device.deviceType),
                        contentDescription = null,
                        tint = if (device.isOnline) Emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(deviceLocalizedTitle(device, strings.isArabic), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        LtrText(
                            "${device.ip}  •  ${device.macAddress}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            monospace = true
                        )
                        val badge = deviceSubtitleBadge(device, strings.isArabic)
                        if (badge.isNotBlank()) {
                            Text(badge, style = MaterialTheme.typography.labelSmall, color = SkyBlue)
                        }
                        if (category != null || device.safeDnsEnabled || device.customBlockedDomains.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                category?.let { cat ->
                                    val cColor = Color(cat.colorHex)
                                    Surface(color = cColor.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = cat.label(strings.language),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cColor,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                if (device.safeDnsEnabled) {
                                    Surface(color = RoseRed.copy(alpha = 0.14f), shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = if (strings.isArabic) "🛡️ +18" else "🛡️ Safe DNS",
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RoseRed,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                if (device.customBlockedDomains.isNotEmpty()) {
                                    Surface(color = AmberWarn.copy(alpha = 0.15f), shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = if (strings.isArabic) "🌐 ${device.customBlockedDomains.size} موقع" else "🌐 ${device.customBlockedDomains.size} site(s)",
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AmberWarn
                                        )
                                    }
                                }
                            }
                        }
                        device.approvedAtMillis?.let { ts ->
                            Text(
                                text = (if (strings.isArabic) "تمت الموافقة: " else "Approved: ") + TimestampFormatter.formatTimestamp(ts, strings.language),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Surface(
                    color = if (device.isOnline) Emerald.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (device.isOnline) (if (strings.isArabic) "متصل" else "Online") else (if (strings.isArabic) "غير متصل" else "Offline"),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (device.isOnline) Emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (device.isPaused || device.bedtimeSchedule != null || device.isQuotaExceeded || device.blockedApps.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (device.isPaused) {
                        Surface(color = AmberWarn.copy(alpha = 0.18f), shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = strings.pausedBadge + (if (device.pauseTimeout.isNotBlank()) " (${device.pauseTimeout})" else ""),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberWarn,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    device.bedtimeSchedule?.let { sched ->
                        Surface(color = SkyBlue.copy(alpha = 0.18f), shape = RoundedCornerShape(6.dp)) {
                            LtrText(
                                text = "${sched.startTime}-${sched.endTime}",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyBlue,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (device.isQuotaExceeded) {
                        Surface(color = RoseRed.copy(alpha = 0.18f), shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = strings.quotaExceededBadge,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = RoseRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (device.blockedApps.isNotEmpty()) {
                        Surface(color = RoseRed.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = AppBlockCatalog.formatBlockedSummary(device.blockedApps, strings.isArabic),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = RoseRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LtrText(
                    text = "↓ ${Formatters.formatRateBps(device.downloadRateBps)}  ↑ ${Formatters.formatRateBps(device.uploadRateBps)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SkyBlue
                )
                LtrText(
                    text = if (device.quotaBytes > 0L) {
                        "${Formatters.formatBytes(device.totalBytes)} / ${Formatters.formatBytes(device.quotaBytes)}"
                    } else {
                        Formatters.formatBytes(device.totalBytes)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (device.quotaBytes > 0L) {
                LinearProgressIndicator(
                    progress = { device.quotaProgress },
                    color = if (device.isQuotaExceeded) RoseRed else SkyBlue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                )
            }
        }
    }
}

@Composable
fun BlockedScreen(
    state: MainUiState,
    onUnblock: (NetworkDevice) -> Unit
) {
    val strings = LocalAppStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (state.blockedDevices.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Security,
                    title = strings.noBlockedTitle,
                    subtitle = strings.noBlockedDesc
                )
            }
        } else {
            items(state.blockedDevices, key = { it.macAddress.ifBlank { it.ip } }) { device ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(deviceLocalizedTitle(device, strings.isArabic), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            LtrText(device.ip, style = MaterialTheme.typography.bodySmall, color = RoseRed, monospace = true)
                            if (device.macAddress.isNotBlank()) {
                                LtrText(device.macAddress, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, monospace = true)
                            }
                            val badge = deviceSubtitleBadge(device, strings.isArabic)
                            if (badge.isNotBlank()) {
                                Text(badge, style = MaterialTheme.typography.labelSmall, color = SkyBlue)
                            }
                            device.blockedAtMillis?.let { ts ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.Schedule, contentDescription = null, tint = RoseRed, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = (if (strings.isArabic) "تم الحظر: " else "Blocked: ") + TimestampFormatter.formatTimestamp(ts, strings.language),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RoseRed
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = { onUnblock(device) },
                            enabled = !state.isActionRunning,
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.unblockAndApprove)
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
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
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
    onOpenVpnLogs: () -> Unit,
    onOpenSetupWizard: () -> Unit,
    onOpenQrShare: () -> Unit,
    onOpenQrImport: () -> Unit,
    onCheckUpdates: () -> Unit,
    onRefreshHealth: () -> Unit = {},
    onPingRouter: () -> Unit = {},
    onRebootRouter: () -> Unit = {},
    onOpenTimeline: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val s = state.settings
    var localHost by remember(s.localHost) { mutableStateOf(s.localHost) }
    var vpnHost by remember(s.wireguardHost) { mutableStateOf(s.wireguardHost) }
    var port by remember(s.port) { mutableStateOf(s.port.toString()) }
    var useTls by remember(s.useTls) { mutableStateOf(s.useTls) }
    var protocol by remember(s.protocol) { mutableStateOf(s.protocol) }
    var connectionMode by remember(s.connectionMode) { mutableStateOf(s.connectionMode) }
    var refreshInterval by remember(s.refreshInterval) { mutableStateOf(s.refreshInterval) }
    var username by remember(s.username) { mutableStateOf(s.username) }
    var password by remember(s.password) { mutableStateOf(s.password) }
    var showPassword by remember { mutableStateOf(false) }
    var demoMode by remember(s.demoMode) { mutableStateOf(s.demoMode) }
    var showAdvanced by remember { mutableStateOf(false) }

    fun buildUpdatedSettings(): RouterSettings = s.copy(
        localHost = localHost.trim().ifBlank { "192.168.88.1" },
        wireguardHost = vpnHost.trim().ifBlank { "10.10.20.1" },
        port = port.toIntOrNull() ?: protocol.defaultPort,
        useTls = useTls,
        protocol = protocol,
        connectionMode = connectionMode,
        refreshInterval = refreshInterval,
        username = username.trim(),
        password = password,
        demoMode = demoMode
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 0. Router Health & Activity Timeline Card
        RouterHealthCard(
            routerInfo = state.routerInfo,
            pingMs = state.routerPingMs,
            isChecking = state.isCheckingHealth,
            isRebooting = state.isRebootingRouter,
            onRefreshHealth = onRefreshHealth,
            onPing = onPingRouter,
            onReboot = onRebootRouter,
            onOpenTimeline = onOpenTimeline
        )

        // 1. Language Switch (AR / EN)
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Language, contentDescription = null, tint = SkyBlue)
                    Text(strings.languageTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = state.language == lang,
                            onClick = { onSelectLanguage(lang) },
                            label = { Text(lang.label) }
                        )
                    }
                }
            }
        }

        // 2. Home Protection + New Device Notifications
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.defaultBlockTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (state.defaultBlockRuleId != null) strings.defaultBlockActiveHint else strings.defaultBlockMissingHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.defaultBlockEnabled,
                        enabled = state.defaultBlockRuleId != null,
                        onCheckedChange = onToggleDefaultBlock
                    )
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = Emerald, modifier = Modifier.size(20.dp))
                        Column {
                            Text(strings.notificationsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(strings.notificationsDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(checked = state.newDeviceNotificationsEnabled, onCheckedChange = onToggleNotifications)
                }
            }
        }

        // 3. Built-in VPN Card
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

        // 4. Basic Router Settings + Step-by-Step Test Connection
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(strings.basicRouterTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                OutlinedTextField(
                    value = localHost,
                    onValueChange = { localHost = it },
                    label = { Text(strings.routerAddress) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(strings.apiUsername) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(strings.password) },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = null)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onSaveSettings(buildUpdatedSettings()) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(strings.saveSettings)
                    }
                    OutlinedButton(
                        onClick = {
                            onSaveSettings(buildUpdatedSettings())
                            onTestConnection()
                        },
                        enabled = !state.isTestingConnection,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.testConnection)
                    }
                }

                if (state.apiTestSteps.isNotEmpty()) {
                    ConnectionStepTracker(steps = state.apiTestSteps, language = state.language)
                }
                state.apiFriendlyError?.let { err ->
                    FriendlyErrorCard(error = err, language = state.language)
                }
                state.routerInfo?.let { info ->
                    Surface(color = Emerald.copy(alpha = 0.14f), shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = "✓ ${info.identity}  •  RouterOS ${info.version} (${info.boardName})",
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = Emerald,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // 5. Quick Tools: Setup Wizard, QR Share/Import, OTA Updates
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onOpenSetupWizard,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.runWizardBtn)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenQrShare,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.shareQrBtn, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onOpenQrImport,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.importQrBtn, style = MaterialTheme.typography.labelMedium)
                    }
                }
                OutlinedButton(
                    onClick = onCheckUpdates,
                    enabled = !state.isCheckingUpdate,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("${strings.checkUpdatesBtn} (v${BuildConfig.VERSION_NAME})")
                }
            }
        }

        // 6. About MikroGuard (developer credit & links)
        AboutSection()

        // 7. Collapsible Advanced Settings (Hidden by Default)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAdvanced = !showAdvanced }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(strings.advancedSettings, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(strings.advancedSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Icon(if (showAdvanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                }

                if (showAdvanced) {
                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(if (strings.isArabic) "الوضع التجريبي (Demo)" else "Demo Mode", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = demoMode, onCheckedChange = { demoMode = it })
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RouterProtocol.entries.forEach { p ->
                            FilterChip(
                                selected = protocol == p,
                                onClick = {
                                    protocol = p
                                    port = (if (useTls) p.defaultTlsPort else p.defaultPort).toString()
                                },
                                label = { Text(p.label(strings.language)) }
                            )
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ConnectionMode.entries.forEach { m ->
                            FilterChip(
                                selected = connectionMode == m,
                                onClick = { connectionMode = m },
                                label = { Text(m.label(strings.language)) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = vpnHost,
                        onValueChange = { vpnHost = it },
                        label = { Text("VPN Router IP") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = port,
                        onValueChange = { port = it.filter { ch -> ch.isDigit() } },
                        label = { Text("API Port") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("HTTPS / TLS", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = useTls, onCheckedChange = { useTls = it })
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RefreshInterval.entries.forEach { interval ->
                            FilterChip(
                                selected = refreshInterval == interval,
                                onClick = { refreshInterval = interval },
                                label = { Text(interval.label(strings.language)) }
                            )
                        }
                    }

                    Button(
                        onClick = { onSaveSettings(buildUpdatedSettings()) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(strings.saveAdvanced)
                    }
                }
            }
        }
    }
}


private fun deviceSubtitleBadge(device: NetworkDevice, isArabic: Boolean): String {
    val parts = mutableListOf<String>()
    if (device.vendorName.isNotBlank()) parts.add(device.vendorName)
    if (device.osHint.isNotBlank()) parts.add(device.osHint)
    if (device.isRandomizedMac) {
        parts.add(if (isArabic) "MAC عشوائي (Private Wi-Fi)" else "Private Wi-Fi")
    }
    return parts.joinToString(" • ")
}

private val RAW_MAC_REGEX = Regex("^([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}$")

private fun deviceLocalizedTitle(device: NetworkDevice, isArabic: Boolean): String {
    if (device.nickname.isNotBlank()) return device.nickname
    if (device.isRandomizedMac && device.resolvedName == "Private Wi-Fi Mobile") {
        return if (isArabic) "موبايل بـ MAC عشوائي (Private Wi-Fi)" else "Mobile (Private Wi-Fi)"
    }
    val candidate = device.displayName.trim()
    val isRawMacOrIp = candidate.equals(device.macAddress, ignoreCase = true) ||
        RAW_MAC_REGEX.matches(candidate) ||
        candidate.equals(device.ip, ignoreCase = true)
    if (isRawMacOrIp) {
        val rec = device.recommendedName(isArabic)
        if (!rec.isNullOrBlank()) return rec
        if (device.vendorName.isNotBlank()) {
            return if (isArabic) "جهاز ${device.vendorName}" else "${device.vendorName} Device"
        }
    }
    return candidate
}
