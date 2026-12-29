package com.cairocoder.mikrotekmanager.ui

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.cairocoder.mikrotekmanager.data.AnalyticsDatePreset
import com.cairocoder.mikrotekmanager.data.AnalyticsReport
import com.cairocoder.mikrotekmanager.data.AnalyticsSortOption
import com.cairocoder.mikrotekmanager.data.DailyUsagePoint
import com.cairocoder.mikrotekmanager.data.CategoryUsageSummary
import com.cairocoder.mikrotekmanager.data.DeviceAnalyticsRow
import com.cairocoder.mikrotekmanager.data.UsageHistoryStore
import com.cairocoder.mikrotekmanager.model.DeepAnalyticsFormatter
import com.cairocoder.mikrotekmanager.model.DeepDeviceSummary
import com.cairocoder.mikrotekmanager.util.AppLanguage
import com.cairocoder.mikrotekmanager.util.Formatters
import com.cairocoder.mikrotekmanager.util.LocalAppStrings
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    state: MainUiState,
    onSelectDateRange: (LocalDate, LocalDate) -> Unit,
    onSelectPreset: (AnalyticsDatePreset) -> Unit,
    onSelectSort: (AnalyticsSortOption) -> Unit,
    onSelectCategoryFilter: (String?) -> Unit = {},
    onSearchChange: (String) -> Unit,
    onSyncRouter: () -> Unit,
    onEnableRouterCollector: () -> Unit,
    onExportCsvFile: () -> File?,
    onToggleTrafficFlow: (Boolean) -> Unit = {},
    onRefreshDeepAnalytics: () -> Unit = {},
    onOpenDeepDrillDown: (DeviceAnalyticsRow) -> Unit = {},
    onDrillIntoCategory: (String) -> Unit = {},
    onDrillIntoApp: (String) -> Unit = {},
    onDrillBack: () -> Unit = {},
    onCloseDeepDrillDown: () -> Unit = {},
    onRetryDeepDrillDown: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val report = state.analyticsReport

    var showFromPicker by remember { mutableStateOf(false) }
    var showToPicker by remember { mutableStateOf(false) }
    var selectedDayDate by remember(report.fromDate, report.toDate) { mutableStateOf<String?>(null) }
    var selectedDeviceRow by remember { mutableStateOf<DeviceAnalyticsRow?>(null) }

    LaunchedEffect(Unit) {
        if (state.routerCollectorEnabled == null) {
            onSyncRouter()
        }
        onRefreshDeepAnalytics()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Date Range Filter Card (From Date -> To Date + Quick Presets)
        // v2.0.2: Deep Analytics status + one-tap Traffic Flow enable (zero-config, auto-registered)
        item {
            DeepAnalyticsStatusCard(
                language = state.language,
                trafficFlowStatus = state.trafficFlowStatus,
                collectorStatus = state.collectorStatus,
                isConfiguring = state.isConfiguringTrafficFlow,
                onToggleTrafficFlow = onToggleTrafficFlow,
                onRefreshStatus = onRefreshDeepAnalytics
            )
        }

        item {
            DateRangeFilterCard(
                fromDate = state.analyticsFromDate,
                toDate = state.analyticsToDate,
                selectedPreset = state.analyticsPreset,
                onClickFrom = { showFromPicker = true },
                onClickTo = { showToPicker = true },
                onSelectPreset = onSelectPreset
            )
        }

        // 1b. Category Filter Chips
        if (state.categories.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.analyticsCategoryFilterId == null,
                        onClick = { onSelectCategoryFilter(null) },
                        label = { Text(if (strings.isArabic) "كل المجموعات" else "All Groups") }
                    )
                    state.categories.forEach { cat ->
                        val selected = state.analyticsCategoryFilterId == cat.id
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
                }
            }
        }

        // 2. Total Consumption Hero Card
        item {
            TotalUsageHeroCard(report = report)
        }

        // 2b. Usage by Category Breakdown Card (when viewing All Groups)
        if (state.analyticsCategoryFilterId == null && report.categorySummaries.isNotEmpty()) {
            item {
                CategoryUsageBreakdownCard(
                    summaries = report.categorySummaries,
                    onSelectCategory = { catId ->
                        if (catId != "__uncategorized__") onSelectCategoryFilter(catId)
                    }
                )
            }
        }

        // 3. Daily Usage Bar Chart
        if (report.dailySeries.isNotEmpty()) {
            item {
                DailyUsageChartCard(
                    series = report.dailySeries,
                    selectedDate = selectedDayDate,
                    onSelectDate = { date ->
                        selectedDayDate = if (selectedDayDate == date) null else date
                    }
                )
            }
        }

        // 4. Per-Device Section Header + Search + Sort Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.analyticsDevicesTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${report.devices.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = state.analyticsSearchQuery,
                    onValueChange = onSearchChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(strings.analyticsSearchHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnalyticsSortOption.entries.forEach { option ->
                        FilterChip(
                            selected = state.analyticsSort == option,
                            onClick = { onSelectSort(option) },
                            label = { Text(option.label(strings.language)) }
                        )
                    }
                }
            }
        }

        // 5. Per-Device Consumption List or Empty State
        if (report.devices.isEmpty()) {
            item {
                AnalyticsEmptyCard()
            }
        } else {
            items(report.devices, key = { it.mac }) { row ->
                val deepSummary = state.deepDevicesByMac[row.mac.uppercase()]
                    ?: state.deepDevicesByIp[row.ip]
                DeviceAnalyticsCard(
                    row = row,
                    deepSummary = deepSummary,
                    isAr = state.language == AppLanguage.AR,
                    onClick = {
                        selectedDeviceRow = row
                        onOpenDeepDrillDown(row)
                    }
                )
            }
        }

        // 6. 24/7 Router Collector Banner + Export CSV Action
        item {
            RouterCollectorAndExportCard(
                collectorEnabled = state.routerCollectorEnabled,
                isSyncing = state.isSyncingAnalytics,
                hasData = report.devices.isNotEmpty(),
                onEnable = onEnableRouterCollector,
                onSync = onSyncRouter,
                onExportCsv = {
                    val csvFile = onExportCsvFile()
                    if (csvFile != null) {
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            csvFile
                        )
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, "MikroGuard Usage ${report.fromDate}..${report.toDate}")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, strings.analyticsExportCsv))
                    }
                }
            )
        }
    }

    // From Date Picker Dialog
    if (showFromPicker) {
        val initialMillis = state.analyticsFromDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showFromPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { ms ->
                            val chosen = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                            val newTo = if (chosen.isAfter(state.analyticsToDate)) chosen else state.analyticsToDate
                            onSelectDateRange(chosen, newTo)
                        }
                        showFromPicker = false
                    }
                ) { Text(strings.analyticsOk) }
            },
            dismissButton = {
                TextButton(onClick = { showFromPicker = false }) { Text(strings.cancel) }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    // To Date Picker Dialog
    if (showToPicker) {
        val initialMillis = state.analyticsToDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showToPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { ms ->
                            val chosen = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                            val newFrom = if (chosen.isBefore(state.analyticsFromDate)) chosen else state.analyticsFromDate
                            onSelectDateRange(newFrom, chosen)
                        }
                        showToPicker = false
                    }
                ) { Text(strings.analyticsOk) }
            },
            dismissButton = {
                TextButton(onClick = { showToPicker = false }) { Text(strings.cancel) }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    // 4-Level Interactive Deep Traffic Drill-Down Bottom Sheet
    if (state.deepDrillDown.isOpen) {
        DeepAnalyticsDrillDownSheet(
            language = state.language,
            drillState = state.deepDrillDown,
            localRow = selectedDeviceRow,
            fromDate = report.fromDate,
            toDate = report.toDate,
            trafficFlowActive = state.trafficFlowStatus?.isFullyActive == true,
            onBack = onDrillBack,
            onDismiss = {
                selectedDeviceRow = null
                onCloseDeepDrillDown()
            },
            onSelectCategory = onDrillIntoCategory,
            onSelectApp = onDrillIntoApp,
            onEnableTrafficFlow = { onToggleTrafficFlow(true) },
            onRetry = onRetryDeepDrillDown
        )
    }
}

@Composable
private fun DateRangeFilterCard(
    fromDate: LocalDate,
    toDate: LocalDate,
    selectedPreset: AnalyticsDatePreset?,
    onClickFrom: () -> Unit,
    onClickTo: () -> Unit,
    onSelectPreset: (AnalyticsDatePreset) -> Unit
) {
    val strings = LocalAppStrings.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DateButtonBox(
                    label = strings.analyticsFromDate,
                    dateStr = fromDate.format(UsageHistoryStore.DATE_FMT),
                    onClick = onClickFrom,
                    modifier = Modifier.weight(1f)
                )
                DateButtonBox(
                    label = strings.analyticsToDate,
                    dateStr = toDate.format(UsageHistoryStore.DATE_FMT),
                    onClick = onClickTo,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalyticsDatePreset.entries.forEach { preset ->
                    FilterChip(
                        selected = selectedPreset == preset,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(preset.label(strings.language), style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DateButtonBox(
    label: String,
    dateStr: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = null,
                tint = SkyBlue,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                LtrText(
                    text = dateStr,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    monospace = true
                )
            }
        }
    }
}

@Composable
private fun TotalUsageHeroCard(report: AnalyticsReport) {
    val strings = LocalAppStrings.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.analyticsTotalUsage,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SkyBlue.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${report.dayCount} ${strings.analyticsDaysCount}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = SkyBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            LtrText(
                text = Formatters.formatBytes(report.totalBytes),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeroStatPill(
                    icon = Icons.Default.ArrowDownward,
                    tint = Emerald,
                    label = strings.analyticsDownload,
                    value = Formatters.formatBytes(report.totalDownloadBytes),
                    modifier = Modifier.weight(1f)
                )
                HeroStatPill(
                    icon = Icons.Default.ArrowUpward,
                    tint = SkyBlue,
                    label = strings.analyticsUpload,
                    value = Formatters.formatBytes(report.totalUploadBytes),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeroStatPill(
                    icon = Icons.Default.Devices,
                    tint = AmberWarn,
                    label = strings.analyticsActiveDevices,
                    value = report.activeDeviceCount.toString(),
                    modifier = Modifier.weight(1f)
                )
                HeroStatPill(
                    icon = Icons.Default.Speed,
                    tint = MaterialTheme.colorScheme.primary,
                    label = strings.analyticsDailyAvg,
                    value = Formatters.formatBytes(report.dailyAverageBytes),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeroStatPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                LtrText(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun DailyUsageChartCard(
    series: List<DailyUsagePoint>,
    selectedDate: String?,
    onSelectDate: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val maxBytes = series.maxOfOrNull { it.totalBytes }?.coerceAtLeast(1L) ?: 1L
    val highlighted = series.firstOrNull { it.date == selectedDate }
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.BarChart, contentDescription = null, tint = SkyBlue, modifier = Modifier.size(18.dp))
                    Text(
                        text = strings.analyticsDailyChartTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                LtrText(
                    text = "Max: " + Formatters.formatBytes(maxBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (highlighted != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SkyBlue.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LtrText(
                            text = highlighted.date,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = SkyBlue,
                            monospace = true
                        )
                        LtrText(
                            text = Formatters.formatBytes(highlighted.totalBytes) +
                                " (↓" + Formatters.formatBytes(highlighted.downloadBytes) +
                                " • ↑" + Formatters.formatBytes(highlighted.uploadBytes) + ")",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            val barSlotWidth = if (series.size <= 7) 42.dp else if (series.size <= 14) 30.dp else 24.dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                series.forEach { point ->
                    val isSelected = point.date == selectedDate
                    val totalFrac = (point.totalBytes.toFloat() / maxBytes.toFloat()).coerceIn(0f, 1f)
                    val downFrac = if (point.totalBytes > 0L) {
                        (point.downloadBytes.toFloat() / point.totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val shortLabel = if (point.date.length >= 10) point.date.substring(5, 10) else point.date

                    Column(
                        modifier = Modifier
                            .width(barSlotWidth)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) SkyBlue.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable { onSelectDate(point.date) }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                        ) {
                            // Subtle baseline
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, size.height),
                                end = Offset(size.width, size.height),
                                strokeWidth = 2f
                            )
                            val barW = size.width * 0.65f
                            val left = (size.width - barW) / 2f
                            val totalH = (size.height - 6f) * totalFrac
                            if (totalH > 2f) {
                                val top = size.height - totalH
                                // Upload top segment (SkyBlue)
                                drawRoundRect(
                                    color = if (isSelected) AmberWarn else SkyBlue,
                                    topLeft = Offset(left, top),
                                    size = Size(barW, totalH),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                                // Download bottom segment (Emerald)
                                val downH = totalH * downFrac
                                if (downH > 2f) {
                                    drawRoundRect(
                                        color = if (isSelected) Emerald else Emerald.copy(alpha = 0.9f),
                                        topLeft = Offset(left, size.height - downH),
                                        size = Size(barW, downH),
                                        cornerRadius = CornerRadius(8f, 8f)
                                    )
                                }
                            }
                        }
                        LtrText(
                            text = shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) SkyBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // Legend
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Emerald))
                    Text(strings.analyticsDownload, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(SkyBlue))
                    Text(strings.analyticsUpload, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun DeviceAnalyticsCard(
    row: DeviceAnalyticsRow,
    deepSummary: DeepDeviceSummary? = null,
    isAr: Boolean = true,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SkyBlue.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = deviceTypeIcon(row.deviceType),
                        contentDescription = null,
                        tint = SkyBlue,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = listOf(row.vendorHint, row.ip).filter { it.isNotBlank() }.joinToString(" • ")
                    if (meta.isNotBlank()) {
                        LtrText(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        LtrText(
                            text = Formatters.formatBytes(row.totalBytes),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        LtrText(
                            text = String.format(Locale.US, "%.1f%%", row.sharePercent),
                            style = MaterialTheme.typography.labelSmall,
                            color = SkyBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (deepSummary != null && deepSummary.topApp.isNotBlank()) {
                val catLabel = DeepAnalyticsFormatter.categoryLabel(deepSummary.topCategory, isAr)
                val durLabel = DeepAnalyticsFormatter.formatDuration(deepSummary.durationSec, isAr)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = WarmGold.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = "▶ ${deepSummary.topApp} • $catLabel • $durLabel",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = WarmGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (row.sharePercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = Emerald,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LtrText(
                    text = "↓ " + Formatters.formatBytes(row.downloadBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = Emerald,
                    fontWeight = FontWeight.Medium
                )
                LtrText(
                    text = "↑ " + Formatters.formatBytes(row.uploadBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = SkyBlue,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "${row.dailyBreakdown.size} ${strings.analyticsDaysCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceAnalyticsDetailSheet(
    row: DeviceAnalyticsRow,
    fromDate: LocalDate,
    toDate: LocalDate,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val maxDayBytes = row.dailyBreakdown.maxOfOrNull { it.totalBytes }?.coerceAtLeast(1L) ?: 1L

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(SkyBlue.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(deviceTypeIcon(row.deviceType), contentDescription = null, tint = SkyBlue)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(row.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    LtrText(
                        text = listOf(row.ip, row.mac).filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        monospace = true
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(strings.analyticsTotalUsage, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LtrText(
                            text = Formatters.formatBytes(row.totalBytes),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        LtrText(
                            text = "↓ " + Formatters.formatBytes(row.downloadBytes),
                            style = MaterialTheme.typography.labelMedium,
                            color = Emerald,
                            fontWeight = FontWeight.SemiBold
                        )
                        LtrText(
                            text = "↑ " + Formatters.formatBytes(row.uploadBytes),
                            style = MaterialTheme.typography.labelMedium,
                            color = SkyBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f%% ", row.sharePercent) + strings.analyticsShareOfTotal,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.analyticsDailyBreakdown,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                LtrText(
                    text = "$fromDate → $toDate",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    monospace = true
                )
            }

            HorizontalDivider()

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(row.dailyBreakdown.reversed(), key = { it.date }) { day ->
                    val frac = (day.totalBytes.toFloat() / maxDayBytes.toFloat()).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LtrText(
                                text = day.date,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                monospace = true
                            )
                            LtrText(
                                text = Formatters.formatBytes(day.totalBytes) +
                                    "  (↓" + Formatters.formatBytes(day.downloadBytes) +
                                    " / ↑" + Formatters.formatBytes(day.uploadBytes) + ")",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LinearProgressIndicator(
                            progress = { frac },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = SkyBlue,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun AnalyticsEmptyCard() {
    val strings = LocalAppStrings.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.BarChart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(38.dp)
            )
            Text(
                text = strings.analyticsNoDataTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = strings.analyticsNoDataDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RouterCollectorAndExportCard(
    collectorEnabled: Boolean?,
    isSyncing: Boolean,
    hasData: Boolean,
    onEnable: () -> Unit,
    onSync: () -> Unit,
    onExportCsv: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isEnabled = collectorEnabled == true

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (isEnabled) Icons.Default.CloudDone else Icons.Default.CloudSync,
                    contentDescription = null,
                    tint = if (isEnabled) Emerald else SkyBlue,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.analyticsRouter247Title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isEnabled) strings.analyticsRouter247Enabled else strings.analyticsRouter247DisabledDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isEnabled) {
                    OutlinedButton(
                        onClick = onSync,
                        enabled = !isSyncing,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.analyticsRouter247SyncBtn, maxLines = 1)
                    }
                } else {
                    Button(
                        onClick = onEnable,
                        enabled = !isSyncing,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SkyBlue, contentColor = Color.White)
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.analyticsRouter247EnableBtn, maxLines = 1)
                    }
                }

                OutlinedButton(
                    onClick = onExportCsv,
                    enabled = hasData,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.analyticsExportCsv, maxLines = 1)
                }
            }
        }
    }
}


@Composable
private fun CategoryUsageBreakdownCard(
    summaries: List<CategoryUsageSummary>,
    onSelectCategory: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (strings.isArabic) "استهلاك المجموعات" else "Usage by Category",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            summaries.forEach { item ->
                val accent = Color(item.colorHex)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectCategory(item.categoryId) },
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(accent)
                            )
                            Text(
                                text = "${item.label(strings.language)} (${item.deviceCount})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "${Formatters.formatBytes(item.totalBytes)} • ${String.format(Locale.US, "%.0f%%", item.sharePercent)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (item.sharePercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = accent,
                        trackColor = accent.copy(alpha = 0.14f)
                    )
                }
            }
        }
    }
}
