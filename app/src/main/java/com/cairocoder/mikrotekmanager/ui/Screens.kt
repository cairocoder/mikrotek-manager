package com.cairocoder.mikrotekmanager.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import com.cairocoder.mikrotekmanager.vpn.VpnConnectionState
import com.cairocoder.mikrotekmanager.data.AdultBlockPolicy
import com.cairocoder.mikrotekmanager.data.RouterConnectionUiPolicy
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
import androidx.compose.material.icons.filled.Description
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
import androidx.compose.material.icons.filled.Info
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
    onToggleVpn: () -> Unit = {},
    onSelectDevice: (NetworkDevice) -> Unit = {},
    onSmartScan: () -> Unit = {},
    onCheckType: (NetworkDevice) -> Unit = {},
    onToggleHomeWideAdultBlock: (Boolean) -> Unit = {}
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
                        active = kidsSafeOn || state.homeWideSafeDnsEnabled,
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
                        icon = MikroGuardIcon.ActivityLog,
                        label = if (state.isScanningModels) {
                            if (strings.isArabic) "جاري الفحص…" else "Scanning…"
                        } else {
                            if (strings.isArabic) "فحص الموديلات" else "Smart Scan"
                        },
                        active = state.isScanningModels,
                        modifier = Modifier.weight(1f),
                        onClick = onSmartScan
                    )
                }
            }
        }

        // 2b. 1-tap Home-Wide Adult & Pornography (+18) block
        item {
            val approvedTotal = AdultBlockPolicy.approvedCount(state.devices)
            val protectedCount = AdultBlockPolicy.protectedCount(state.devices)
            val homeWideOn = AdultBlockPolicy.isHomeWideEnabled(state.devices, state.homeWideSafeDnsEnabled)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (homeWideOn) CoralBlocked.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, if (homeWideOn) CoralBlocked.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MikroGuardDuotoneIcon(MikroGuardIcon.SafePlus18, active = homeWideOn || protectedCount > 0, size = 26.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (strings.isArabic) "🔞 حظر المحتوى الإباحي (+18) للبيت كله" else "🔞 Block +18 Home-Wide",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                state.homeWideSafeDnsEnabled ->
                                    if (strings.isArabic) "مفعّل على الشبكة بالكامل • كل الأجهزة" else "Active network-wide • All devices"
                                protectedCount > 0 ->
                                    if (strings.isArabic) "مفعّل على " + protectedCount + " من " + approvedTotal + " جهاز"
                                    else "Active on " + protectedCount + " of " + approvedTotal + " devices"
                                else ->
                                    if (strings.isArabic) "يحظر المواقع الإباحية على كل الأجهزة" else "Blocks adult sites across all devices"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (homeWideOn || protectedCount > 0) CoralBlocked else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (homeWideOn || protectedCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    MikroGuardSwitch(
                        checked = homeWideOn,
                        checkedTrackColor = if (isSystemInDarkTheme()) null else CoralBlocked,
                        enabled = !state.isActionRunning,
                        onCheckedChange = { onToggleHomeWideAdultBlock(it) }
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
        if (state.pendingDevices.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (strings.isArabic) "أجهزة جديدة تنتظر موافقتك" else "New Devices Waiting for Approval",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onSmartScan,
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
                }
            }
        }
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
            items(state.pendingDevices, key = { it.macAddress.ifBlank { it.ip } }) { device ->
                PendingDeviceCard(
                    device = device,
                    isBusy = state.isActionRunning,
                    onApprove = { onApprove(device) },
                    onReject = { onReject(device) },
                    onOpenDetails = { onSelectDevice(device) },
                    isCheckingType = device.macAddress.uppercase() in state.checkingDeviceMacs,
                    onCheckType = { onCheckType(device) }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PendingDeviceCard(
    device: NetworkDevice,
    isBusy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onOpenDetails: () -> Unit = {},
    isCheckingType: Boolean = false,
    onCheckType: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val isArabic = strings.isArabic
    val isDark = isSystemInDarkTheme()
    val title = deviceLocalizedTitle(device, isArabic)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetails),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) MaterialTheme.colorScheme.surface else WarmGoldSoft.copy(alpha = 0.55f)
        ),
        border = BorderStroke(1.2.dp, WarmGold.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = WarmGold.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Box(modifier = Modifier.padding(9.dp)) {
                        Icon(
                            deviceTypeIcon(device.deviceType),
                            contentDescription = device.deviceType.label(strings.language),
                            tint = if (isDark) WarmGold else NavyPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "جهاز جديد عايز يدخل الواي فاي" else "New device wants to join Wi-Fi",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmGold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (device.osHint.isNotBlank()) {
                        Text(
                            text = device.osHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    Icons.Default.Info,
                    contentDescription = if (isArabic) "التفاصيل" else "Details",
                    tint = if (isDark) WarmGold else NavyPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DeviceTypePill(device, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                CheckTypeButton(device = device, isChecking = isCheckingType, onClick = onCheckType)
            }

            val sourceLabel = pendingSourceLabel(device, isArabic)
            val modelLine = device.exactModel.ifBlank {
                if (device.nickname.isBlank()) device.recommendedName(isArabic).orEmpty() else ""
            }
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    if (modelLine.isNotBlank() && !modelLine.equals(title, ignoreCase = true)) {
                        Text(
                            text = (if (isArabic) "💡 الموديل / الاسم المقترح: " else "💡 Model / Suggested: ") + modelLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else if (device.exactModel.isNotBlank()) {
                        Text(
                            text = (if (isArabic) "✅ الموديل المكتشف: " else "✅ Discovered model: ") + device.exactModel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = sourceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (device.ip.isNotBlank()) PendingMetaChip("IP", device.ip)
                if (device.macAddress.isNotBlank()) PendingMetaChip("MAC", device.macAddress)
                if (device.hostName.isNotBlank() && !device.hostName.equals(title, ignoreCase = true)) {
                    PendingMetaChip(if (isArabic) "اسم الشبكة" else "Hostname", device.hostName)
                }
                if (device.vendorName.isNotBlank()) PendingMetaChip(if (isArabic) "الشركة" else "Vendor", device.vendorName)
                if (device.dhcpClassId.isNotBlank()) PendingMetaChip("DHCP", device.dhcpClassId)
                if (device.dhcpServer.isNotBlank()) PendingMetaChip(if (isArabic) "سيرفر" else "Server", device.dhcpServer)
                if (device.isRandomizedMac) PendingMetaChip("", if (isArabic) "MAC عشوائي (Private Wi-Fi)" else "Private Wi-Fi MAC")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                device.requestedAtMillis?.let { ts ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = WarmGold, modifier = Modifier.size(14.dp))
                        Text(
                            text = (if (isArabic) "وصل الطلب: " else "Requested: ") + TimestampFormatter.formatTimestamp(ts, strings.language),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = onOpenDetails, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                    Text(
                        text = if (isArabic) "التفاصيل والفحص ›" else "Details & Scan ›",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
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
                    Text(if (isArabic) "سماح بالدخول" else "Allow")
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
                    Text(if (isArabic) "رفض وحظر" else "Block")
                }
            }
        }
    }
}

@Composable
private fun PendingMetaChip(label: String, value: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (label.isNotBlank()) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LtrText(value, style = MaterialTheme.typography.labelSmall, monospace = label == "IP" || label == "MAC")
        }
    }
}

private fun pendingSourceLabel(device: NetworkDevice, isArabic: Boolean): String {
    if (device.exactModel.isNotBlank()) {
        val src = device.discoverySource.ifBlank { "Model" }
        return if (isArabic) "مصدر التعرّف: $src" else "Identified via $src"
    }
    if (device.isRandomizedMac) {
        return if (isArabic) "الجهاز يستخدم MAC عشوائي — لا يمكن معرفة الشركة من الـ MAC"
        else "Private/randomized MAC — vendor can't be read from the MAC"
    }
    if (device.vendorName.isNotBlank()) {
        return if (isArabic) "OUI Only — معروف الشركة فقط، والجهاز لم يعلن عن موديله بعد. اضغط فحص الموديلات أو افتح التفاصيل."
        else "OUI Only — only the vendor is known; the device hasn't announced its model yet. Tap Smart Scan or open Details."
    }
    return if (isArabic) "لم يتم التعرّف على الجهاز بعد — اضغط فحص الموديلات" else "Not identified yet — tap Smart Scan"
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
    onAutoNameDevices: () -> Unit = {},
    onCheckType: (NetworkDevice) -> Unit = {}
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
                    },
                    isCheckingType = device.macAddress.uppercase() in state.checkingDeviceMacs,
                    onCheckType = { onCheckType(device) }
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
    onQuickTogglePause: () -> Unit = {},
    isCheckingType: Boolean = false,
    onCheckType: () -> Unit = {}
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

            // Prominent device type + per-device Check Type CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DeviceTypePill(device, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                CheckTypeButton(device = device, isChecking = isCheckingType, onClick = onCheckType)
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
    onUnblock: (NetworkDevice) -> Unit,
    onSelectDevice: (NetworkDevice) -> Unit = {},
    onCheckType: (NetworkDevice) -> Unit = {}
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectDevice(device) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = CoralBlocked.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Box(modifier = Modifier.padding(10.dp)) {
                                Icon(
                                    deviceTypeIcon(device.deviceType),
                                    contentDescription = null,
                                    tint = CoralBlocked,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = deviceLocalizedTitle(device, strings.isArabic),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val modelHint = device.exactModel.ifBlank {
                                if (device.nickname.isBlank()) device.recommendedName(strings.isArabic).orEmpty() else ""
                            }
                            if (modelHint.isNotBlank() && !modelHint.equals(deviceLocalizedTitle(device, strings.isArabic), ignoreCase = true)) {
                                val src = if (device.discoverySource.isNotBlank()) " • ${device.discoverySource}" else ""
                                Text(
                                    text = "$modelHint$src",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmGold,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LtrText(device.ip, style = MaterialTheme.typography.bodySmall, color = RoseRed, monospace = true)
                                if (device.macAddress.isNotBlank()) {
                                    LtrText(device.macAddress, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, monospace = true)
                                }
                            }
                            val badge = deviceSubtitleBadge(device, strings.isArabic)
                            if (badge.isNotBlank()) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SkyBlue,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            device.blockedAtMillis?.let { ts ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.Schedule, contentDescription = null, tint = RoseRed, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = (if (strings.isArabic) "تم الحظر: " else "Blocked: ") + TimestampFormatter.formatTimestamp(ts, strings.language),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RoseRed,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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
                        DeviceTypePill(device, modifier = Modifier.weight(1f, fill = false))
                        Spacer(Modifier.width(8.dp))
                        CheckTypeButton(
                            device = device,
                            isChecking = device.macAddress.uppercase() in state.checkingDeviceMacs,
                            onClick = { onCheckType(device) }
                        )
                    }
                    Button(
                        onClick = { onUnblock(device) },
                        enabled = !state.isActionRunning,
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.unblockAndApprove, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                  }
                }
            }
        }
    }
}

/**
 * Reusable collapsible accordion card for Settings (v2.0.3).
 * Keeps every Settings group clearly separated, scannable, and uncluttered.
 */
@Composable
private fun SettingsAccordionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    expanded: Boolean,
    onToggle: () -> Unit,
    badgeText: String? = null,
    badgeColor: Color = iconTint,
    content: @Composable () -> Unit
) {
    val dark = isSystemInDarkTheme()
    val borderColor = if (dark) Color.White.copy(alpha = 0.08f) else Color(0xFFE3E8F0)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = iconTint.copy(alpha = if (dark) 0.18f else 0.12f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!badgeText.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = badgeColor.copy(alpha = if (dark) 0.20f else 0.12f)
                            ) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = badgeColor,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = borderColor)
                    content()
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
    val isAr = strings.isArabic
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

    val routerConnected = RouterConnectionUiPolicy.isConnected(
        badgeStatus = state.routerBadgeStatus,
        activeRoute = state.activeRoute,
        routerInfo = state.routerInfo
    )

    // Accordion section states — clean & collapsed by default (Router Connection opens automatically only if genuinely disconnected)
    var showHealth by remember { mutableStateOf(false) }
    var showRouterConn by remember { mutableStateOf(!routerConnected) }
    LaunchedEffect(routerConnected) {
        if (routerConnected) showRouterConn = false
    }
    var showVpn by remember { mutableStateOf(false) }
    var showProtection by remember { mutableStateOf(false) }
    var showLanguage by remember { mutableStateOf(false) }
    var showTools by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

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

    // Live summary subtitles for each collapsed accordion card
    val healthSubtitle = state.routerInfo?.let { info ->
        val pingPart = state.routerPingMs?.let { " • ${it}ms" } ?: ""
        "${info.identity} • RouterOS ${info.version}$pingPart"
    } ?: if (isAr) "الحرارة، المعالج، الذاكرة وسجل الأحداث" else "CPU, RAM, ping & activity timeline"

    val routerBadge = if (routerConnected) {
        if (isAr) "متصل" else "Connected"
    } else {
        if (isAr) "غير متصل" else "Offline"
    }
    val routerSubtitle = "${state.connectedHost.ifBlank { s.localHost }} • ${s.username.ifBlank { "admin" }}"

    val vpnConnected = state.vpnState == VpnConnectionState.CONNECTED
    val vpnConfigured = state.vpnConfig.isConfigured
    val vpnBadge = when {
        vpnConnected -> if (isAr) "متصل" else "Connected"
        vpnConfigured -> if (isAr) "جاهز" else "Ready"
        else -> null
    }
    val vpnSubtitle = when {
        vpnConnected -> if (isAr) "الاتصال الآمن نشط الآن" else "Secure tunnel active"
        vpnConfigured -> if (isAr) "مُعد وجاهز للاتصال عن بُعد" else "Configured for remote access"
        else -> if (isAr) "إعداد VPN للتحكم في الراوتر من خارج البيت" else "Set up VPN to manage router remotely"
    }

    val protectionSubtitle = buildString {
        append(if (isAr) "حظر الجديد: " else "Default Block: ")
        append(if (state.defaultBlockEnabled) (if (isAr) "مفعّل" else "ON") else (if (isAr) "متوقف" else "OFF"))
        append(" • ")
        append(if (isAr) "الإشعارات: " else "Alerts: ")
        append(if (state.newDeviceNotificationsEnabled) (if (isAr) "مفعّلة" else "ON") else (if (isAr) "متوقفة" else "OFF"))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Router Health & Activity Timeline
        SettingsAccordionCard(
            title = if (isAr) "صحة الراوتر والنشاط" else "Router Health & Activity",
            subtitle = healthSubtitle,
            icon = Icons.Default.MonitorHeart,
            iconTint = Emerald,
            expanded = showHealth,
            onToggle = { showHealth = !showHealth }
        ) {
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
        }

        // 2. Router Connection (with exact equal-height Save & Test Connection buttons)
        SettingsAccordionCard(
            title = strings.basicRouterTitle,
            subtitle = routerSubtitle,
            icon = Icons.Default.Router,
            iconTint = SkyBlue,
            badgeText = routerBadge,
            badgeColor = if (routerConnected) Emerald else MaterialTheme.colorScheme.onSurfaceVariant,
            expanded = showRouterConn,
            onToggle = { showRouterConn = !showRouterConn }
        ) {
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
                        Icon(
                            if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { onSaveSettings(buildUpdatedSettings()) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = strings.saveSettings,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                OutlinedButton(
                    onClick = {
                        onSaveSettings(buildUpdatedSettings())
                        onTestConnection()
                    },
                    enabled = !state.isTestingConnection,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = strings.testConnection,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge
                    )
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

        // 3. Built-in VPN
        SettingsAccordionCard(
            title = if (isAr) "الـ VPN المدمج (التحكم عن بُعد)" else "Built-in VPN (Remote Access)",
            subtitle = vpnSubtitle,
            icon = Icons.Default.VpnKey,
            iconTint = if (vpnConnected) Emerald else SkyBlue,
            badgeText = vpnBadge,
            badgeColor = if (vpnConnected) Emerald else SkyBlue,
            expanded = showVpn,
            onToggle = { showVpn = !showVpn }
        ) {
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
        }

        // 4. Home Protection & Notifications
        SettingsAccordionCard(
            title = if (isAr) "الحماية والإشعارات" else "Protection & Notifications",
            subtitle = protectionSubtitle,
            icon = Icons.Default.Security,
            iconTint = Emerald,
            expanded = showProtection,
            onToggle = { showProtection = !showProtection }
        ) {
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
                MikroGuardSwitch(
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = Emerald, modifier = Modifier.size(20.dp))
                    Column {
                        Text(strings.notificationsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(strings.notificationsDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                MikroGuardSwitch(checked = state.newDeviceNotificationsEnabled, onCheckedChange = onToggleNotifications)
            }
        }

        // 5. Language
        SettingsAccordionCard(
            title = strings.languageTitle,
            subtitle = state.language.label,
            icon = Icons.Default.Language,
            iconTint = SkyBlue,
            expanded = showLanguage,
            onToggle = { showLanguage = !showLanguage }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = state.language == lang,
                        onClick = { onSelectLanguage(lang) },
                        label = { Text(lang.label) }
                    )
                }
            }
        }

        // 6. Quick Tools & Updates
        SettingsAccordionCard(
            title = if (isAr) "الأدوات والتحديثات" else "Tools & Updates",
            subtitle = if (isAr) "معالج الإعداد • QR • الإصدار v${BuildConfig.VERSION_NAME}" else "Setup Wizard • QR • v${BuildConfig.VERSION_NAME}",
            icon = Icons.Default.Build,
            iconTint = MaterialTheme.colorScheme.primary,
            expanded = showTools,
            onToggle = { showTools = !showTools }
        ) {
            OutlinedButton(
                onClick = onOpenSetupWizard,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.runWizardBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenQrShare,
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.shareQrBtn, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenQrImport,
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.importQrBtn, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            OutlinedButton(
                onClick = onCheckUpdates,
                enabled = !state.isCheckingUpdate,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("${strings.checkUpdatesBtn} (v${BuildConfig.VERSION_NAME})", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // 7. Advanced Settings
        SettingsAccordionCard(
            title = strings.advancedSettings,
            subtitle = strings.advancedSubtitle,
            icon = Icons.Default.Tune,
            iconTint = MaterialTheme.colorScheme.primary,
            expanded = showAdvanced,
            onToggle = { showAdvanced = !showAdvanced }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(if (isAr) "الوضع التجريبي (Demo)" else "Demo Mode", style = MaterialTheme.typography.bodyMedium)
                MikroGuardSwitch(checked = demoMode, onCheckedChange = { demoMode = it })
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
                MikroGuardSwitch(checked = useTls, onCheckedChange = { useTls = it })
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
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(strings.saveSettings)
            }

            OutlinedButton(
                onClick = onOpenTimeline,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isAr) "سجل الأحداث / App Logs" else "App Logs / Event Log",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // 8. About MikroGuard
        SettingsAccordionCard(
            title = if (isAr) "عن MikroGuard" else "About MikroGuard",
            subtitle = "v${BuildConfig.VERSION_NAME} • CairoCoder",
            icon = Icons.Default.Info,
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
            expanded = showAbout,
            onToggle = { showAbout = !showAbout }
        ) {
            AboutSection()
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
