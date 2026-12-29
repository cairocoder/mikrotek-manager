package com.cairocoder.mikrotekmanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.DevicesOther
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.TabletMac
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cairocoder.mikrotekmanager.data.AppBlockCatalog
import com.cairocoder.mikrotekmanager.data.DeviceCategory
import com.cairocoder.mikrotekmanager.data.SafeDnsAndWebBlock
import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.RouterApiBadgeStatus
import com.cairocoder.mikrotekmanager.model.DataQuotaPreset
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.util.Formatters
import com.cairocoder.mikrotekmanager.util.TimestampFormatter
import com.cairocoder.mikrotekmanager.util.LocalAppStrings

@Composable
fun LtrText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    monospace: Boolean = false,
    maxLines: Int = 1
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text = text,
            modifier = modifier,
            style = if (monospace) style.copy(fontFamily = FontFamily.Monospace) else style,
            color = color,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun deviceTypeIcon(type: DeviceType): ImageVector = when (type) {
    DeviceType.PHONE -> Icons.Default.Smartphone
    DeviceType.TABLET -> Icons.Default.TabletMac
    DeviceType.LAPTOP -> Icons.Default.Laptop
    DeviceType.TV -> Icons.Default.Tv
    DeviceType.GAMING -> Icons.Default.SportsEsports
    DeviceType.IOT -> Icons.Default.Home
    DeviceType.OTHER -> Icons.Default.DevicesOther
}

fun appBlockIcon(appId: String): ImageVector = when (appId) {
    "youtube" -> Icons.Default.OndemandVideo
    "tiktok" -> Icons.Default.Movie
    "facebook" -> Icons.Default.Public
    "instagram" -> Icons.Default.PhotoCamera
    "whatsapp" -> Icons.Default.Chat
    "snapchat" -> Icons.Default.PhotoCamera
    "netflix" -> Icons.Default.Tv
    "roblox" -> Icons.Default.SportsEsports
    "gaming" -> Icons.Default.SportsEsports
    else -> Icons.Default.Apps
}

@Composable
fun ConnectionBadge(status: RouterApiBadgeStatus) {
    val strings = LocalAppStrings.current
    val (bg, dot, fg) = when (status) {
        RouterApiBadgeStatus.READY -> Triple(Emerald.copy(alpha = 0.16f), Emerald, Emerald)
        RouterApiBadgeStatus.SYNCING -> Triple(SkyBlue.copy(alpha = 0.18f), SkyBlue, SkyBlue)
        RouterApiBadgeStatus.RETRYING -> Triple(AmberWarn.copy(alpha = 0.18f), AmberWarn, AmberWarn)
        RouterApiBadgeStatus.DEMO -> Triple(AmberWarn.copy(alpha = 0.18f), AmberWarn, AmberWarn)
        RouterApiBadgeStatus.OFFLINE -> Triple(RoseRed.copy(alpha = 0.18f), RoseRed, RoseRed)
    }

    Surface(color = bg, shape = RoundedCornerShape(999.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dot)
            )
            Text(
                text = status.label(strings.language),
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun SummaryStatCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DeviceDetailSheet(
    device: NetworkDevice,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onChangeDeviceType: (DeviceType) -> Unit,
    onSetDataQuota: (DataQuotaPreset) -> Unit,
    onResetQuota: () -> Unit,
    onPauseDevice: (String) -> Unit,
    onResumeDevice: () -> Unit,
    onSetBedtime: (String, String) -> Unit,
    onRemoveBedtime: () -> Unit,
    onBlock: () -> Unit,
    isActionRunning: Boolean = false,
    isLookingUpOui: Boolean = false,
    onToggleAppBlock: (String, Boolean) -> Unit = { _, _ -> },
    onToggleCategoryBlock: (String, Boolean) -> Unit = { _, _ -> },
    onLookupOnline: () -> Unit = {},
    categories: List<DeviceCategory> = emptyList(),
    onAssignCategory: (String?) -> Unit = {},
    onToggleSafeDns: (Boolean) -> Unit = {},
    onAddBlockedWebsite: (String) -> Unit = {},
    onRemoveBlockedWebsite: (String) -> Unit = {},
    onApprovePending: (() -> Unit)? = null,
    onRejectPending: (() -> Unit)? = null,
    onScanModel: (() -> Unit)? = null,
    isScanningModels: Boolean = false,
    onCheckType: (() -> Unit)? = null,
    isCheckingType: Boolean = false,
    homeWideSafeDnsEnabled: Boolean = false
) {
    val strings = LocalAppStrings.current
    var nameInput by remember(device.macAddress) { mutableStateOf(device.displayName) }
    var bedtimeStart by remember(device.macAddress, device.bedtimeSchedule) {
        mutableStateOf(device.bedtimeSchedule?.startTime ?: "22:00")
    }
    var bedtimeEnd by remember(device.macAddress, device.bedtimeSchedule) {
        mutableStateOf(device.bedtimeSchedule?.endTime ?: "07:00")
    }
    var customSiteInput by remember(device.macAddress) { mutableStateOf("") }
    var showTechnicalDetails by remember(device.macAddress) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Friendly Header (no raw IP/MAC clutter)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = if (device.isPaused) CoralBlocked.copy(alpha = 0.14f) else MintSafe.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Box(modifier = Modifier.padding(10.dp)) {
                            Icon(
                                deviceTypeIcon(device.deviceType),
                                contentDescription = null,
                                tint = if (device.isPaused) CoralBlocked else MintSafe,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Column {
                        Text(device.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        val friendlySub = listOfNotNull(
                            device.vendorName.takeIf { it.isNotBlank() },
                            device.osHint.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (friendlySub.isNotBlank()) {
                            Text(friendlySub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Surface(
                    color = if (device.isOnline) MintSafe.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (device.isOnline) (if (strings.isArabic) "متصل" else "Online") else (if (strings.isArabic) "غير متصل" else "Offline"),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (device.isOnline) MintSafe else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DeviceTypePill(device, modifier = Modifier.weight(1f, fill = false))
                if (onCheckType != null) {
                    Spacer(Modifier.width(8.dp))
                    CheckTypeButton(device = device, isChecking = isCheckingType, onClick = onCheckType)
                }
            }

            // Device identity & discovery details (shown for Pending, Approved and Blocked alike)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = WarmGold.copy(alpha = 0.08f)),
                border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (strings.isArabic) "هوية الجهاز" else "Device Identity",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = when (device.status) {
                                DeviceStatus.PENDING -> WarmGold.copy(alpha = 0.2f)
                                DeviceStatus.BLOCKED -> CoralBlocked.copy(alpha = 0.16f)
                                else -> MintSafe.copy(alpha = 0.16f)
                            },
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = when (device.status) {
                                    DeviceStatus.PENDING -> if (strings.isArabic) "طلب جديد" else "Pending Request"
                                    DeviceStatus.BLOCKED -> if (strings.isArabic) "محظور" else "Blocked"
                                    else -> if (strings.isArabic) "مسموح" else "Approved"
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IdentityDetailRow(if (strings.isArabic) "الموديل الدقيق" else "Exact Model", device.exactModel.ifBlank { if (strings.isArabic) "غير معروف بعد" else "Not discovered yet" }, ltr = device.exactModel.isNotBlank())
                    IdentityDetailRow(
                        if (strings.isArabic) "مصدر التعرّف" else "Discovery Source",
                        device.discoverySource.ifBlank {
                            if (device.vendorName.isNotBlank()) (if (strings.isArabic) "OUI فقط (الشركة من MAC)" else "OUI Only (vendor from MAC)")
                            else if (device.osHint.isNotBlank()) "DHCP"
                            else "-"
                        }
                    )
                    IdentityDetailRow(if (strings.isArabic) "نوع الجهاز" else "Device Type", device.deviceType.label(strings.language))
                    IdentityDetailRow(if (strings.isArabic) "الشركة المصنّعة" else "Vendor", device.vendorName.ifBlank { "-" })
                    IdentityDetailRow(if (strings.isArabic) "اسم الشبكة (DHCP)" else "DHCP Hostname", device.hostName.ifBlank { "-" }, ltr = true)
                    if (device.dhcpClassId.isNotBlank()) IdentityDetailRow(if (strings.isArabic) "DHCP Class ID" else "DHCP Class ID", device.dhcpClassId, ltr = true)
                    if (device.dhcpClientId.isNotBlank()) IdentityDetailRow("DHCP Client ID", device.dhcpClientId, ltr = true)
                    IdentityDetailRow("IP", device.ip, ltr = true)
                    IdentityDetailRow("MAC", device.macAddress.ifBlank { "-" }, ltr = true)
                    if (device.isRandomizedMac) {
                        Text(
                            text = if (strings.isArabic) "MAC عشوائي (Private Wi-Fi) — الشركة لا يمكن معرفتها من الـ MAC" else "Randomized MAC (Private Wi-Fi) — vendor can't be read from the MAC",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmGold
                        )
                    }
                    if (device.dhcpServer.isNotBlank()) IdentityDetailRow(if (strings.isArabic) "سيرفر DHCP" else "DHCP Server", device.dhcpServer, ltr = true)
                    if (device.lastSeen.isNotBlank()) IdentityDetailRow(if (strings.isArabic) "آخر ظهور" else "Last Seen", device.lastSeen, ltr = true)
                    if (device.neighborHint.isNotBlank()) IdentityDetailRow(if (strings.isArabic) "معلومة الجوار" else "Neighbor Info", device.neighborHint, ltr = true)
                    if (onScanModel != null) {
                        OutlinedButton(
                            onClick = onScanModel,
                            enabled = !isScanningModels,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isScanningModels) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = WarmGold, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isScanningModels) (if (strings.isArabic) "جاري فحص الموديل…" else "Scanning model…")
                                else (if (strings.isArabic) "فحص موديل الجهاز" else "Scan Device Model"),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            if (device.status == DeviceStatus.PENDING && (onApprovePending != null || onRejectPending != null)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (onApprovePending != null) {
                        Button(
                            onClick = onApprovePending,
                            enabled = !isActionRunning,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MintSafe, contentColor = Color.White),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (strings.isArabic) "سماح بالدخول" else "Allow")
                        }
                    }
                    if (onRejectPending != null) {
                        OutlinedButton(
                            onClick = onRejectPending,
                            enabled = !isActionRunning,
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

            // Live Speed & Usage Summary
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(if (strings.isArabic) "السرعة الحالية" else "Live Speed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LtrText(
                            "↓ ${Formatters.formatRateBps(device.downloadRateBps)}  ↑ ${Formatters.formatRateBps(device.uploadRateBps)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(strings.totalUsage, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LtrText(
                            Formatters.formatBytes(device.totalBytes),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // 1. Primary Friendly Control: Pause / Resume Wi-Fi
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (device.isPaused) CoralBlocked.copy(alpha = 0.10f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ),
                border = BorderStroke(1.dp, if (device.isPaused) CoralBlocked.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MikroGuardDuotoneIcon(MikroGuardIcon.PauseWifi, active = device.isPaused, size = 22.dp)
                        Text(strings.pauseInternetTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (device.isPaused) {
                            Button(
                                onClick = onResumeDevice,
                                enabled = !isActionRunning,
                                colors = ButtonDefaults.buttonColors(containerColor = MintSafe, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.resumeInternet)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onPauseDevice("1h") },
                                enabled = !isActionRunning,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(strings.pause1h)
                            }
                            OutlinedButton(
                                onClick = { onPauseDevice("2h") },
                                enabled = !isActionRunning,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(strings.pause2h)
                            }
                        }
                    }
                }
            }

            // 2. Family Safe Filter +18 (Human-friendly copy)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (device.safeDnsEnabled) MintSafe.copy(alpha = 0.10f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ),
                border = BorderStroke(1.dp, if (device.safeDnsEnabled) MintSafe.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        MikroGuardDuotoneIcon(
                            icon = MikroGuardIcon.SafePlus18,
                            active = device.safeDnsEnabled,
                            size = 24.dp
                        )
                        Column {
                            Text(
                                text = if (strings.isArabic) "حماية العائلة +18" else "Family Safe Filter +18",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (strings.isArabic) "يمنع المواقع الإباحية والمحتوى غير المناسب تلقائياً" else "Automatically blocks adult & inappropriate websites",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (homeWideSafeDnsEnabled) {
                                Text(
                                    text = if (strings.isArabic) "🔞 حماية +18 مفعّلة بالفعل على الشبكة بالكامل (كل الأجهزة)"
                                    else "🔞 +18 protection is already active network-wide (all devices)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CoralBlocked,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    MikroGuardSwitch(
                        checked = device.safeDnsEnabled || homeWideSafeDnsEnabled,
                        checkedTrackColor = if (isSystemInDarkTheme()) null else MintSafe,
                        enabled = !isActionRunning && !homeWideSafeDnsEnabled,
                        onCheckedChange = onToggleSafeDns
                    )
                }
            }

            // 3. Family Group / Category Selector
            if (categories.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MikroGuardDuotoneIcon(MikroGuardIcon.FamilyGroups, active = device.categoryId != null, size = 20.dp)
                    Text(
                        text = if (strings.isArabic) "مجموعة العائلة" else "Family Group",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = device.categoryId == null,
                        onClick = { onAssignCategory(null) },
                        label = { Text(if (strings.isArabic) "بدون مجموعة" else "None", style = MaterialTheme.typography.labelSmall) }
                    )
                    categories.forEach { cat ->
                        val selected = device.categoryId == cat.id
                        val accent = Color(cat.colorHex)
                        FilterChip(
                            selected = selected,
                            onClick = { onAssignCategory(cat.id) },
                            label = { Text(cat.label(strings.language), style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.20f),
                                selectedLabelColor = accent
                            )
                        )
                    }
                }
                HorizontalDivider()
            }

            // 4. 1-Tap App Blocker
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MikroGuardDuotoneIcon(MikroGuardIcon.AppBlocker, active = device.blockedApps.isNotEmpty(), size = 20.dp)
                Text(
                    text = if (strings.isArabic) "حظر التطبيقات" else "App Blocker",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                run {
                    val adultOn = device.safeDnsEnabled || homeWideSafeDnsEnabled
                    FilterChip(
                        selected = adultOn,
                        enabled = !isActionRunning && !homeWideSafeDnsEnabled,
                        onClick = { onToggleSafeDns(!adultOn) },
                        leadingIcon = {
                            MikroGuardDuotoneIcon(MikroGuardIcon.SafePlus18, active = adultOn, size = 16.dp)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CoralBlocked.copy(alpha = 0.22f),
                            selectedLabelColor = CoralBlocked,
                            selectedLeadingIconColor = CoralBlocked
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = !isActionRunning,
                            selected = adultOn,
                            borderColor = CoralBlocked.copy(alpha = 0.55f),
                            selectedBorderColor = CoralBlocked
                        ),
                        label = {
                            Text(
                                if (strings.isArabic) "🔞 محتوى إباحي (+18)" else "🔞 Adult & Pornography (+18)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                }
                AppBlockCatalog.categories.forEach { category ->
                    val isBlocked = AppBlockCatalog.isCategoryFullyBlocked(category, device.blockedApps)
                    FilterChip(
                        selected = isBlocked,
                        enabled = !isActionRunning,
                        onClick = { onToggleCategoryBlock(category.id, !isBlocked) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CoralBlocked.copy(alpha = 0.18f),
                            selectedLabelColor = CoralBlocked,
                            selectedLeadingIconColor = CoralBlocked
                        ),
                        label = { Text(category.label(strings.language), style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppBlockCatalog.apps.forEach { app ->
                    val isBlocked = device.blockedApps.contains(app.id)
                    FilterChip(
                        selected = isBlocked,
                        enabled = !isActionRunning,
                        onClick = { onToggleAppBlock(app.id, !isBlocked) },
                        leadingIcon = { Icon(appBlockIcon(app.id), contentDescription = null, modifier = Modifier.size(15.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CoralBlocked.copy(alpha = 0.18f),
                            selectedLabelColor = CoralBlocked,
                            selectedLeadingIconColor = CoralBlocked
                        ),
                        label = { Text(app.label(strings.language), style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            HorizontalDivider()

            // 5. Daily Bedtime Schedule
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MikroGuardDuotoneIcon(MikroGuardIcon.Bedtime, active = device.bedtimeSchedule != null, size = 20.dp)
                Text(strings.bedtimeTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = bedtimeStart,
                    onValueChange = { bedtimeStart = it },
                    label = { Text(strings.bedtimeStart) },
                    placeholder = { LtrText("22:00") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = bedtimeEnd,
                    onValueChange = { bedtimeEnd = it },
                    label = { Text(strings.bedtimeEnd) },
                    placeholder = { LtrText("07:00") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onSetBedtime(bedtimeStart.trim(), bedtimeEnd.trim()) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(strings.bedtimeEnable)
                }
                if (device.bedtimeSchedule != null) {
                    OutlinedButton(
                        onClick = onRemoveBedtime,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralBlocked),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(strings.bedtimeDisable)
                    }
                }
            }

            HorizontalDivider()

            // 6. Custom Blocked Websites
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MikroGuardDuotoneIcon(MikroGuardIcon.BlockSites, active = device.customBlockedDomains.isNotEmpty(), size = 20.dp)
                Text(
                    text = if (strings.isArabic) "حظر مواقع مخصصة" else "Block Specific Websites",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customSiteInput,
                    onValueChange = { customSiteInput = it },
                    placeholder = { Text("reddit.com") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val normalized = SafeDnsAndWebBlock.normalizeDomain(customSiteInput)
                        if (normalized != null) {
                            onAddBlockedWebsite(normalized)
                            customSiteInput = ""
                        }
                    },
                    enabled = !isActionRunning && SafeDnsAndWebBlock.normalizeDomain(customSiteInput) != null,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (strings.isArabic) "حظر" else "Block")
                }
            }
            if (device.customBlockedDomains.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    device.customBlockedDomains.forEach { dom ->
                        InputChip(
                            selected = true,
                            onClick = { if (!isActionRunning) onRemoveBlockedWebsite(dom) },
                            label = { LtrText(dom, style = MaterialTheme.typography.labelSmall) },
                            trailingIcon = { Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        )
                    }
                }
            }

            HorizontalDivider()

            // 7. Data Quota
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MikroGuardDuotoneIcon(MikroGuardIcon.SpeedLimit, active = device.quotaBytes > 0L, size = 20.dp)
                    Text(strings.dataQuotaTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                if (device.quotaBytes > 0L) {
                    TextButton(onClick = onResetQuota) {
                        Text(strings.resetQuota, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DataQuotaPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = device.quotaBytes == preset.bytes,
                        onClick = { onSetDataQuota(preset) },
                        label = { Text(preset.label(strings.language), style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            HorizontalDivider()

            // 8. Rename & Device Icon
            Text(strings.deviceTypeTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DeviceType.entries.forEach { type ->
                    FilterChip(
                        selected = device.deviceType == type,
                        onClick = { onChangeDeviceType(type) },
                        leadingIcon = { Icon(deviceTypeIcon(type), contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(type.label(strings.language), style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text(strings.renameDevice) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { onRename(nameInput) },
                    enabled = nameInput.isNotBlank() && nameInput.trim() != device.displayName,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(strings.save)
                }
            }
            if (device.exactModel.isNotBlank() || device.discoverySource.isNotBlank()) {
                Surface(
                    color = WarmGold.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (strings.isArabic) "الموديل المكتشف" else "Discovered Model",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmGold,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = device.exactModel.ifBlank { device.recommendedName(strings.isArabic).orEmpty() },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (device.discoverySource.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = device.discoverySource,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            val suggestedName = device.exactModel.ifBlank { device.recommendedName(strings.isArabic).orEmpty() }
            if (suggestedName.isNotBlank() && suggestedName != device.nickname) {
                AssistChip(
                    onClick = {
                        nameInput = suggestedName
                        onRename(suggestedName)
                    },
                    leadingIcon = {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = WarmGold, modifier = Modifier.size(16.dp))
                    },
                    label = {
                        Text(
                            text = if (strings.isArabic) "تطبيق الاسم المقترح: $suggestedName" else "Apply Suggested Name: $suggestedName",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }

            // 9. Progressive Disclosure: Collapsible Technical Details (Collapsed by default)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showTechnicalDetails = !showTechnicalDetails }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (strings.isArabic) "التفاصيل التقنية (للمتقدمين)" else "Technical Details (Advanced)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = if (showTechnicalDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (showTechnicalDetails) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                                .padding(bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("IP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                LtrText(device.ip, style = MaterialTheme.typography.labelSmall, monospace = true)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("MAC", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                LtrText(device.macAddress.ifBlank { "-" }, style = MaterialTheme.typography.labelSmall, monospace = true)
                            }
                            if (device.isRandomizedMac) {
                                Text(
                                    text = if (strings.isArabic) "MAC عشوائي (Private Wi-Fi Address)" else "Randomized MAC (Private Wi-Fi Address)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmGold
                                )
                            }
                            device.approvedAtMillis?.let { ts ->
                                Text(
                                    text = (if (strings.isArabic) "تمت الموافقة: " else "Approved: ") + TimestampFormatter.formatTimestamp(ts, strings.language),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (strings.isArabic) {
                                    "Safe DNS يستخدم Cloudflare Family (1.1.1.3) مع حظر DoT (TCP 853). وحظر التطبيقات يقفل QUIC (UDP 443) تلقائياً."
                                } else {
                                    "Safe DNS routes via Cloudflare Family (1.1.1.3) + blocks DoT (TCP 853). App Blocker automatically blocks QUIC (UDP 443)."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (device.macAddress.isNotBlank()) {
                                OutlinedButton(
                                    onClick = onLookupOnline,
                                    enabled = !isLookingUpOui && !device.isRandomizedMac,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    if (isLookingUpOui) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = when {
                                            device.isRandomizedMac -> if (strings.isArabic) "MAC عشوائي (Private Wi-Fi)" else "Randomized MAC (Private Wi-Fi)"
                                            isLookingUpOui -> if (strings.isArabic) "جاري البحث أونلاين..." else "Looking up online..."
                                            else -> if (strings.isArabic) "بحث أونلاين عن الشركة المصنّعة (OUI)" else "Online OUI Vendor Lookup"
                                        },
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onBlock,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralBlocked),
                border = BorderStroke(1.dp, CoralBlocked.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.blockDevice)
            }
        }
    }
}

@Composable
private fun IdentityDetailRow(label: String, value: String, ltr: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (ltr) {
            LtrText(value, style = MaterialTheme.typography.labelSmall, monospace = true)
        } else {
            Text(value, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Large, bold, high-contrast device-type pill shown on every device card and in the detail sheet. */
@Composable
fun DeviceTypePill(
    device: NetworkDevice,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val strings = LocalAppStrings.current
    val isDark = isSystemInDarkTheme()
    val known = device.deviceType != DeviceType.OTHER
    val bg = if (known) {
        if (isDark) WarmGold.copy(alpha = 0.22f) else NavyPrimary
    } else {
        if (isDark) MaterialTheme.colorScheme.surfaceVariant else WarmGoldSoft
    }
    val fg = if (known) {
        if (isDark) WarmGold else Color.White
    } else {
        if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else NavyPrimary
    }
    val label = if (known) device.deviceType.label(strings.language)
    else if (strings.isArabic) "النوع غير محدد" else "Type unknown"
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        border = if (known) null else BorderStroke(1.dp, WarmGold.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 9.dp else 11.dp, vertical = if (compact) 4.dp else 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                deviceTypeIcon(device.deviceType),
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(if (compact) 15.dp else 17.dp)
            )
            Text(
                text = label,
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1
            )
            if (device.exactModel.isBlank() && device.vendorName.isNotBlank() && !device.isRandomizedMac) {
                Text(
                    text = "• " + device.vendorName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = fg.copy(alpha = 0.85f),
                    maxLines = 1
                )
            }
        }
    }
}

/** True when the device type/model is still missing or only known from the MAC vendor (OUI). */
fun deviceNeedsTypeCheck(device: NetworkDevice): Boolean =
    device.exactModel.isBlank() || device.deviceType == DeviceType.OTHER

/**
 * Per-device "فحص النوع" / "Check Type" CTA (v2.0.3).
 * Refined subtle tonal pill matching the card surface — clean, high-contrast,
 * no clashing gold-on-navy styling.
 */
@Composable
fun CheckTypeButton(
    device: NetworkDevice,
    isChecking: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val dark = isSystemInDarkTheme()
    val prominent = deviceNeedsTypeCheck(device)
    val label = if (isChecking) {
        if (strings.isArabic) "جاري الفحص…" else "Checking…"
    } else {
        if (strings.isArabic) "فحص النوع" else "Check Type"
    }
    val containerColor = when {
        dark && prominent -> Color.White.copy(alpha = 0.12f)
        dark -> Color.White.copy(alpha = 0.07f)
        prominent -> Color(0xFFE6EEF8)
        else -> Color(0xFFEEF1F6)
    }
    val contentColor = if (dark) Color(0xFFE8EDF5) else NavyPrimary
    val borderColor = when {
        dark && prominent -> Color.White.copy(alpha = 0.24f)
        dark -> Color.White.copy(alpha = 0.14f)
        prominent -> Color(0xFFB8C9E0)
        else -> Color(0xFFD5DCE6)
    }
    OutlinedButton(
        onClick = onClick,
        enabled = !isChecking,
        modifier = modifier.height(34.dp),
        shape = RoundedCornerShape(999.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.6f),
            disabledContentColor = contentColor.copy(alpha = 0.6f)
        )
    ) {
        if (isChecking) {
            CircularProgressIndicator(
                modifier = Modifier.size(13.dp),
                strokeWidth = 2.dp,
                color = contentColor
            )
        } else {
            Icon(
                Icons.Default.TravelExplore,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = contentColor
            )
        }
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (prominent) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * MikroGuard v1.9.2 — Unified luxury switch colors used by EVERY switch in the app.
 * Light: ON = Deep Navy track + white thumb; OFF = warm sand track + navy-slate thumb.
 * Dark:  ON = Warm Gold track + Deep Navy thumb; OFF = deep navy surface track + light slate thumb.
 */
@Composable
fun mikroGuardSwitchColors(
    checkedTrackColor: Color? = null,
    darkTheme: Boolean = isSystemInDarkTheme()
): SwitchColors {
    return if (darkTheme) {
        val onTrack = checkedTrackColor ?: WarmGold
        SwitchDefaults.colors(
            checkedThumbColor = NavyPrimary,
            checkedTrackColor = onTrack,
            checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = Color(0xFFCBD5E1),
            uncheckedTrackColor = Color(0xFF1B2D4B),
            uncheckedBorderColor = WarmGold.copy(alpha = 0.30f),
            disabledCheckedThumbColor = NavyPrimary.copy(alpha = 0.55f),
            disabledCheckedTrackColor = onTrack.copy(alpha = 0.35f),
            disabledCheckedBorderColor = Color.Transparent,
            disabledUncheckedThumbColor = Color(0xFFCBD5E1).copy(alpha = 0.38f),
            disabledUncheckedTrackColor = Color(0xFF1B2D4B).copy(alpha = 0.55f),
            disabledUncheckedBorderColor = WarmGold.copy(alpha = 0.14f)
        )
    } else {
        val onTrack = checkedTrackColor ?: NavyPrimary
        SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = onTrack,
            checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = Color(0xFF4A5D7A),
            uncheckedTrackColor = Color(0xFFEDE8DC),
            uncheckedBorderColor = NavyPrimary.copy(alpha = 0.22f),
            disabledCheckedThumbColor = Color.White.copy(alpha = 0.85f),
            disabledCheckedTrackColor = onTrack.copy(alpha = 0.30f),
            disabledCheckedBorderColor = Color.Transparent,
            disabledUncheckedThumbColor = Color(0xFF4A5D7A).copy(alpha = 0.35f),
            disabledUncheckedTrackColor = Color(0xFFF3F0E7),
            disabledUncheckedBorderColor = NavyPrimary.copy(alpha = 0.10f)
        )
    }
}

/**
 * The single switch component for MikroGuard. Pass [checkedTrackColor] only for a semantic ON color
 * (e.g. MintSafe for VPN connected, Warm Gold while connecting); otherwise it uses the brand palette.
 */
@Composable
fun MikroGuardSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    checkedTrackColor: Color? = null
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = mikroGuardSwitchColors(checkedTrackColor = checkedTrackColor)
    )
}

/**
 * v1.9.4: Reusable native pull-to-refresh wrapper (Material 3 PullToRefreshBox, BOM 2024.09.03 / M3 1.3.0).
 * The indicator only shows while the user is pulling or while a pull-triggered refresh is running
 * ([isRefreshing] must be the dedicated pull flag, not the general loading flag).
 * Light: Warm Cream container + Deep Navy spinner. Dark: Deep Navy container + Warm Gold spinner.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MikroGuardPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val pullState = rememberPullToRefreshState()
    val containerColor = if (isDark) NavyPrimary else Color(0xFFFAF9F5)
    val indicatorColor = if (isDark) WarmGold else NavyPrimary
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
        state = pullState,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = containerColor,
                color = indicatorColor
            )
        },
        content = content
    )
}
