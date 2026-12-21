package com.cairocoder.mikrotekmanager.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import com.cairocoder.mikrotekmanager.vpn.VpnConnectionState
import com.cairocoder.mikrotekmanager.model.ActiveRoute
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AutoAwesome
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
import androidx.compose.material3.CircularProgressIndicator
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
    onSwitchTab: (Int) -> Unit,
    onOpenCategoryManager: () -> Unit = {},
    onPauseCategory: (DeviceCategory, Boolean) -> Unit = { _, _ -> },
    onApplyCategory: (DeviceCategory) -> Unit = {},
    onToggleVpn: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val isDark = isSystemInDarkTheme()
    val onlineCount = remember(state.approvedDevices) { state.approvedDevices.count { it.isOnline } }
    val totalTodayBytes = remember(state.approvedDevices) { state.approvedDevices.sumOf { it.totalBytes } }
    val kidsCategory = remember(state.categories) {
        state.categories.firstOrNull {
            it.id.equals("kids", ignoreCase = true) ||
                it.nameEn.contains("kid", ignoreCase = true) ||
                it.nameAr.contains("أطفال")
        } ?: state.categories.firstOrNull()
    }
    val kidsPaused = remember(state.approvedDevices, kidsCategory) {
        val catId = kidsCategory?.id ?: return@remember false
        val kidsDevs = state.approvedDevices.filter { it.categoryId == catId }
        kidsDevs.isNotEmpty() && kidsDevs.all { it.isPaused }
    }
    val kidsSafeOn = remember(state.approvedDevices, kidsCategory) {
        val catId = kidsCategory?.id ?: return@remember false
        val kidsDevs = state.approvedDevices.filter { it.categoryId == catId }
        kidsDevs.isNotEmpty() && kidsDevs.all { it.safeDnsEnabled }
    }
    val vpnConnected = state.vpnState == VpnConnectionState.CONNECTED

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Calm Deep Navy Hero Status Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isDark) NavySurfaceDark else NavyPrimary
                ),
                border = if (isDark) BorderStroke(1.dp, WarmGold.copy(alpha = 0.35f)) else null
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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
                            Surface(
                                color = WarmGold.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Box(modifier = Modifier.padding(9.dp)) {
                                    MikroGuardDuotoneIcon(
                                        icon = MikroGuardIcon.SafePlus18,
                                        active = true,
                                        size = 24.dp,
                                        primaryColor = Color.White,
                                        accentColor = WarmGoldLight,
                                        cutoutColor = NavyPrimary
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = when {
                                        state.settings.demoMode ->
                                            if (strings.isArabic) "الوضع التجريبي شغّال" else "Demo Mode Active"
                                        state.activeRoute == ActiveRoute.DISCONNECTED ->
                                            if (strings.isArabic) "جاري الاتصال بشبكة البيت" else "Connecting to Home Wi-Fi"
                                        else ->
                                            if (strings.isArabic) "شبكة البيت شغّالة وآمنة" else "Home Wi-Fi Protected"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (strings.isArabic) {
                                        "$onlineCount جهاز متصل الآن • استهلاك اليوم ${Formatters.formatBytes(totalTodayBytes)}"
                                    } else {
                                        "$onlineCount devices online • Today ${Formatters.formatBytes(totalTodayBytes)}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSwitchTab(1) }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                Text(
                                    text = if (strings.isArabic) "الأجهزة المتصلة" else "Active Devices",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                                Text(
                                    text = "$onlineCount / ${state.approvedDevices.size}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSwitchTab(2) }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                Text(
                                    text = if (strings.isArabic) "استهلاك اليوم" else "Today's Usage",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                                LtrText(
                                    text = Formatters.formatBytes(totalTodayBytes),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = WarmGoldLight
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Quick Family Shortcuts (1-Tap Friendly Tiles)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (strings.isArabic) "اختصارات العائلة السريعة" else "Quick Family Shortcuts",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FamilyShortcutTile(
                        icon = MikroGuardIcon.PauseWifi,
                        label = if (strings.isArabic) (if (kidsPaused) "تشغيل الأطفال" else "وقت المذاكرة") else (if (kidsPaused) "Resume Kids" else "Study Mode"),
                        active = kidsPaused,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (kidsCategory != null) onPauseCategory(kidsCategory, !kidsPaused)
                            else onOpenCategoryManager()
                        }
                    )
                    FamilyShortcutTile(
                        icon = MikroGuardIcon.SafePlus18,
                        label = if (strings.isArabic) "حماية +18" else "Safe +18",
                        active = kidsSafeOn,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (kidsCategory != null) onApplyCategory(kidsCategory.copy(safeDnsAdultBlock = true))
                            else onOpenCategoryManager()
                        }
                    )
                    FamilyShortcutTile(
                        icon = MikroGuardIcon.FamilyGroups,
                        label = if (strings.isArabic) "المجموعات" else "Groups",
                        active = false,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenCategoryManager
                    )
                    FamilyShortcutTile(
                        icon = MikroGuardIcon.RemoteVpn,
                        label = if (strings.isArabic) (if (vpnConnected) "VPN شغّال" else "VPN مغلق") else (if (vpnConnected) "VPN On" else "VPN Off"),
                        active = vpnConnected,
                        modifier = Modifier.weight(1f),
                        onClick = onToggleVpn
                    )
                }
            }
        }

        // 3. Calm Summary Counters
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryStatCard(strings.tabRequests, state.pendingDevices.size.toString(), WarmGold, Modifier.weight(1f))
                SummaryStatCard(strings.tabDevices, state.approvedDevices.size.toString(), MintSafe, Modifier.weight(1f)) {
                    onSwitchTab(1)
                }
                SummaryStatCard(strings.tabBlocked, state.blockedDevices.size.toString(), CoralBlocked, Modifier.weight(1f)) {
                    onSwitchTab(3)
                }
            }
        }

        // 4. Pending New Device Requests
        if (state.pendingDevices.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MikroGuardDuotoneIcon(
                            icon = MikroGuardIcon.SafePlus18,
                            active = true,
                            size = 40.dp
                        )
                        Text(
                            text = strings.noPendingTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.noPendingDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item {
                Text(
                    text = if (strings.isArabic) "أجهزة جديدة تنتظر موافقتك" else "New Devices Waiting for Approval",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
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
private fun FamilyShortcutTile(
    icon: MikroGuardIcon,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val bg = when {
        active && !isDark -> WarmGoldSoft
        active && isDark -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = if (active) WarmGold else MaterialTheme.colorScheme.outlineVariant
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = bg),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MikroGuardDuotoneIcon(
                icon = icon,
                active = active,
                size = 24.dp,
                cutoutColor = bg
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                color = MaterialTheme.colorScheme.onSurface
            )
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
    val isDark = isSystemInDarkTheme()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) MaterialTheme.colorScheme.surface else WarmGoldSoft.copy(alpha = 0.55f)
        ),
        border = BorderStroke(1.2.dp, WarmGold.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                    Surface(
                        color = WarmGold.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Box(modifier = Modifier.padding(8.dp)) {
                            MikroGuardDuotoneIcon(
                                icon = MikroGuardIcon.NewAlerts,
                                active = true,
                                size = 22.dp
                            )
                        }
                    }
                    Column {
                        Text(
                            text = if (strings.isArabic) "جهاز جديد عايز يدخل الواي فاي" else "New device wants to join Wi-Fi",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmGold,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = deviceLocalizedTitle(device, strings.isArabic),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val badge = deviceSubtitleBadge(device, strings.isArabic)
                        if (badge.isNotBlank()) {
                            Text(badge, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            val modelOrSuggested = if (device.exactModel.isNotBlank()) device.exactModel
                else if (device.nickname.isBlank()) device.recommendedName(strings.isArabic)
                else null
            if (!modelOrSuggested.isNullOrBlank()) {
                val srcSuffix = if (device.discoverySource.isNotBlank()) " • ${device.discoverySource}" else ""
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = if (strings.isArabic) "💡 الموديل / الاسم المقترح: $modelOrSuggested$srcSuffix" else "💡 Model / Suggested: $modelOrSuggested$srcSuffix",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            device.requestedAtMillis?.let { ts ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.Schedule, contentDescription = null, tint = WarmGold, modifier = Modifier.size(14.dp))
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
                    colors = ButtonDefaults.buttonColors(containerColor = MintSafe, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (strings.isArabic) "سماح بالدخول" else "Allow")
                }
                OutlinedButton(
                    onClick = onReject,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralBlocked),
                    border = BorderStroke(1.dp, CoralBlocked.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (strings.isArabic) "رفض وحظر" else "Block")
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
    onOpenCategoryManager: () -> Unit = {},
    onQuickPauseDevice: (NetworkDevice) -> Unit = {},
    onQuickResumeDevice: (NetworkDevice) -> Unit = {},
    onScanModels: () -> Unit = {},
    onAutoNameDevices: () -> Unit = {}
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
                shape = RoundedCornerShape(16.dp),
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
                            selectedContainerColor = accent.copy(alpha = 0.20f),
                            selectedLabelColor = accent
                        )
                    )
                }
                OutlinedButton(
                    onClick = onScanModels,
                    enabled = !state.isScanningModels,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    if (state.isScanningModels) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = WarmGold, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (state.isScanningModels) {
                            if (strings.isArabic) "جاري الفحص…" else "Scanning…"
                        } else {
                            if (strings.isArabic) "فحص الموديلات" else "Smart Scan"
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                OutlinedButton(
                    onClick = onOpenCategoryManager,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    MikroGuardDuotoneIcon(MikroGuardIcon.FamilyGroups, active = false, size = 16.dp)
                    Spacer(Modifier.width(5.dp))
                    Text(if (strings.isArabic) "المجموعات" else "Groups", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (state.autoNameableDevices.isNotEmpty()) {
            item {
                val count = state.autoNameableDevices.size
                Surface(
                    color = WarmGoldSoft.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = WarmGold, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (strings.isArabic) "تم التعرّف على أسماء $count أجهزة غير مسماة" else "Identified names for $count unnamed devices",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onAutoNameDevices,
                            enabled = !state.isActionRunning,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (strings.isArabic) "تسمية $count أجهزة تلقائياً" else "Auto-name $count devices",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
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
                    isActionRunning = state.isActionRunning,
                    onClick = { onSelectDevice(device) },
                    onQuickTogglePause = {
                        if (device.isPaused) onQuickResumeDevice(device) else onQuickPauseDevice(device)
                    }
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
    isActionRunning: Boolean = false,
    onClick: () -> Unit,
    onQuickTogglePause: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (device.isPaused) CoralBlocked.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    Surface(
                        color = when {
                            device.isPaused -> CoralBlocked.copy(alpha = 0.12f)
                            device.isOnline -> MintSafe.copy(alpha = 0.12f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Box(modifier = Modifier.padding(9.dp)) {
                            Icon(
                                deviceTypeIcon(device.deviceType),
                                contentDescription = null,
                                tint = when {
                                    device.isPaused -> CoralBlocked
                                    device.isOnline -> MintSafe
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = deviceLocalizedTitle(device, strings.isArabic),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                color = if (device.isOnline) MintSafe else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                shape = CircleShape,
                                modifier = Modifier.size(7.dp)
                            ) {}
                        }
                        val friendlyMeta = buildList {
                            if (device.exactModel.isNotBlank() && device.nickname.isNotBlank() && !device.nickname.equals(device.exactModel, ignoreCase = true)) {
                                add(device.exactModel)
                            }
                            val badge = deviceSubtitleBadge(device, strings.isArabic)
                            if (badge.isNotBlank()) add(badge)
                            add(Formatters.formatBytes(device.totalBytes))
                        }.joinToString(" • ")
                        Text(
                            text = friendlyMeta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Single crisp 1-tap Pause / Resume button
                Surface(
                    color = if (device.isPaused) MintSafe else CoralBlocked.copy(alpha = 0.11f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.clickable(enabled = !isActionRunning, onClick = onQuickTogglePause)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (device.isPaused) Icons.Default.PlayArrow else Icons.Default.PauseCircle,
                            contentDescription = null,
                            tint = if (device.isPaused) Color.White else CoralBlocked,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (device.isPaused) (if (strings.isArabic) "تشغيل" else "Resume") else (if (strings.isArabic) "إيقاف" else "Pause"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (device.isPaused) Color.White else CoralBlocked
                        )
                    }
                }
            }

            // Friendly Group & Protection Pills
            if (category != null || device.isPaused || device.safeDnsEnabled || device.bedtimeSchedule != null || device.isQuotaExceeded || device.blockedApps.isNotEmpty() || device.customBlockedDomains.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    category?.let { cat ->
                        val cColor = Color(cat.colorHex)
                        Surface(color = cColor.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = cat.label(strings.language),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = cColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (device.isPaused) {
                        Surface(color = CoralBlocked.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = strings.pausedBadge + (if (device.pauseTimeout.isNotBlank()) " (${device.pauseTimeout})" else ""),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = CoralBlocked,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (device.safeDnsEnabled) {
                        Surface(color = MintSafe.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = if (strings.isArabic) "حماية +18" else "Safe +18",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MintSafe,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    device.bedtimeSchedule?.let { sched ->
                        Surface(color = WarmGold.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                            LtrText(
                                text = "🌙 ${sched.startTime}-${sched.endTime}",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmGold,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (device.blockedApps.isNotEmpty()) {
                        Surface(color = CoralBlocked.copy(alpha = 0.13f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = AppBlockCatalog.formatBlockedSummary(device.blockedApps, strings.isArabic),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = CoralBlocked,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (device.customBlockedDomains.isNotEmpty()) {
                        Surface(color = WarmGold.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = if (strings.isArabic) "${device.customBlockedDomains.size} موقع محظور" else "${device.customBlockedDomains.size} blocked site(s)",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmGold
                            )
                        }
                    }
                    if (device.isQuotaExceeded) {
                        Surface(color = CoralBlocked.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = strings.quotaExceededBadge,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = CoralBlocked,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (device.quotaBytes > 0L) {
                LinearProgressIndicator(
                    progress = { device.quotaProgress },
                    color = if (device.isQuotaExceeded) CoralBlocked else WarmGold,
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
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = CoralBlocked.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Box(modifier = Modifier.padding(8.dp)) {
                                    Icon(
                                        deviceTypeIcon(device.deviceType),
                                        contentDescription = null,
                                        tint = CoralBlocked,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(deviceLocalizedTitle(device, strings.isArabic), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                val modelHint = device.exactModel.ifBlank {
                                    if (device.nickname.isBlank()) device.recommendedName(strings.isArabic).orEmpty() else ""
                                }
                                if (modelHint.isNotBlank() && !modelHint.equals(deviceLocalizedTitle(device, strings.isArabic), ignoreCase = true)) {
                                    val src = if (device.discoverySource.isNotBlank()) " • ${device.discoverySource}" else ""
                                    Text("$modelHint$src", style = MaterialTheme.typography.labelSmall, color = WarmGold, fontWeight = FontWeight.SemiBold)
                                }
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
    if (device.exactModel.isNotBlank() && device.discoverySource.isNotBlank()) {
        parts.add(device.discoverySource)
    }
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
