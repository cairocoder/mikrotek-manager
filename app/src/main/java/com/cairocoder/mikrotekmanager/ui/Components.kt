package com.cairocoder.mikrotekmanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.Switch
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
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
    onRemoveBlockedWebsite: (String) -> Unit = {}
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(deviceTypeIcon(device.deviceType), contentDescription = null, tint = SkyBlue, modifier = Modifier.size(28.dp))
                Column {
                    Text(device.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LtrText(device.ip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, monospace = true)
                        LtrText(device.macAddress, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, monospace = true)
                    }
                    val metaParts = buildList {
                        if (device.vendorName.isNotBlank()) add(device.vendorName)
                        if (device.osHint.isNotBlank()) add(device.osHint)
                        if (device.isRandomizedMac) add(if (strings.isArabic) "MAC عشوائي (Private Wi-Fi)" else "Private Wi-Fi")
                    }
                    if (metaParts.isNotEmpty()) {
                        Text(metaParts.joinToString(" • "), style = MaterialTheme.typography.labelSmall, color = SkyBlue)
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
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp)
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
                            color = SkyBlue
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

            // 1. Device Type Icon Picker
            Text(strings.deviceTypeTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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

            // 2. Rename Device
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
                    enabled = nameInput.isNotBlank() && nameInput.trim() != device.displayName
                ) {
                    Text(strings.save)
                }
            }

            val suggestedName = device.recommendedName(strings.isArabic)
            if (!suggestedName.isNullOrBlank() && suggestedName != device.nickname) {
                AssistChip(
                    onClick = {
                        nameInput = suggestedName
                        onRename(suggestedName)
                    },
                    leadingIcon = {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = SkyBlue, modifier = Modifier.size(16.dp))
                    },
                    label = {
                        Text(
                            text = if (strings.isArabic) "اعتماد الاسم المقترح: $suggestedName" else "Use Suggested: $suggestedName",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }

            if (device.macAddress.isNotBlank()) {
                OutlinedButton(
                    onClick = onLookupOnline,
                    enabled = !isLookingUpOui && !device.isRandomizedMac,
                    modifier = Modifier.fillMaxWidth()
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
                            else -> if (strings.isArabic) "بحث أونلاين عن نوع الجهاز" else "Lookup Device Online"
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            HorizontalDivider()

            // 2b. Per-Device App & Category Blocker
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = RoseRed, modifier = Modifier.size(18.dp))
                Text(
                    text = if (strings.isArabic) "حظر التطبيقات والفئات" else "App & Category Blocker",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = if (strings.isArabic) "فئات سريعة" else "Quick Categories",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppBlockCatalog.categories.forEach { category ->
                    val isBlocked = AppBlockCatalog.isCategoryFullyBlocked(category, device.blockedApps)
                    FilterChip(
                        selected = isBlocked,
                        enabled = !isActionRunning,
                        onClick = { onToggleCategoryBlock(category.id, !isBlocked) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RoseRed.copy(alpha = 0.2f),
                            selectedLabelColor = RoseRed,
                            selectedLeadingIconColor = RoseRed
                        ),
                        label = {
                            Text(category.label(strings.language), style = MaterialTheme.typography.labelSmall)
                        }
                    )
                }
            }
            Text(
                text = if (strings.isArabic) "تطبيقات محددة" else "Individual Apps",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
                        leadingIcon = {
                            Icon(appBlockIcon(app.id), contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RoseRed.copy(alpha = 0.2f),
                            selectedLabelColor = RoseRed,
                            selectedLeadingIconColor = RoseRed
                        ),
                        label = {
                            Text(app.label(strings.language), style = MaterialTheme.typography.labelSmall)
                        }
                    )
                }
            }
            Text(
                text = if (strings.isArabic) {
                    "يتم حظر QUIC (UDP 443) تلقائياً لهذا الجهاز أثناء تفعيل حظر أي تطبيق لضمان عدم تجاوز الحظر."
                } else {
                    "QUIC (UDP 443) is automatically blocked for this device while any app block is active."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            // 3. Data Quota (100 MB, 500 MB, 1 GB, 2 GB, 3 GB, 10 GB, Unlimited)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.DataUsage, contentDescription = null, tint = SkyBlue, modifier = Modifier.size(18.dp))
                    Text(strings.dataQuotaTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
                if (device.quotaBytes > 0L) {
                    TextButton(onClick = onResetQuota) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.resetQuota, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (device.quotaBytes > 0L) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        LtrText(
                            "${Formatters.formatBytes(device.totalBytes)} / ${Formatters.formatBytes(device.quotaBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (device.isQuotaExceeded) RoseRed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "${(device.quotaProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (device.isQuotaExceeded) RoseRed else Emerald
                        )
                    }
                    LinearProgressIndicator(
                        progress = { device.quotaProgress },
                        color = if (device.isQuotaExceeded) RoseRed else SkyBlue,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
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

            // 4. Kids / Parental Control: Pause Internet
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.PauseCircle, contentDescription = null, tint = AmberWarn, modifier = Modifier.size(18.dp))
                Text(strings.pauseInternetTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onPauseDevice("1h") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(strings.pause1h)
                }
                OutlinedButton(
                    onClick = { onPauseDevice("2h") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(strings.pause2h)
                }
                if (device.isPaused) {
                    Button(
                        onClick = onResumeDevice,
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald, contentColor = Color.White),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(strings.resumeInternet)
                    }
                }
            }

            HorizontalDivider()

            // 4b. Device Group / Category Selector
            if (categories.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Group, contentDescription = null, tint = SkyBlue, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (strings.isArabic) "المجموعة (التصنيف)" else "Device Group / Category",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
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
                                selectedContainerColor = accent.copy(alpha = 0.22f),
                                selectedLabelColor = accent
                            )
                        )
                    }
                }
                HorizontalDivider()
            }

            // 4c. Adult / +18 Content Filter (Safe DNS)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (device.safeDnsEnabled) RoseRed.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Default.Security,
                            contentDescription = null,
                            tint = if (device.safeDnsEnabled) RoseRed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column {
                            Text(
                                text = if (strings.isArabic) "حظر المواقع الإباحية ومحتوى +18 (Safe DNS)" else "Block Adult & +18 Sites (Safe DNS)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (strings.isArabic) "تحويل DNS إجباري لـ Cloudflare Family (1.1.1.3) + قفل DoT" else "Forces Cloudflare Family 1.1.1.3 + blocks DoT bypass",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = device.safeDnsEnabled,
                        enabled = !isActionRunning,
                        onCheckedChange = onToggleSafeDns
                    )
                }
            }

            // 4d. Custom Blocked Websites
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Public, contentDescription = null, tint = SkyBlue, modifier = Modifier.size(18.dp))
                Text(
                    text = if (strings.isArabic) "حظر مواقع مخصصة" else "Custom Blocked Websites",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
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
                    enabled = !isActionRunning && SafeDnsAndWebBlock.normalizeDomain(customSiteInput) != null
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

            // 5. Daily Bedtime Schedule
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Bedtime, contentDescription = null, tint = SkyBlue, modifier = Modifier.size(18.dp))
                Text(strings.bedtimeTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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
                    modifier = Modifier.weight(1f)
                ) {
                    Text(strings.bedtimeEnable)
                }
                if (device.bedtimeSchedule != null) {
                    OutlinedButton(
                        onClick = onRemoveBedtime,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseRed),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(strings.bedtimeDisable)
                    }
                }
            }

            HorizontalDivider()

            OutlinedButton(
                onClick = onBlock,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseRed),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.blockDevice)
            }
        }
    }
}
