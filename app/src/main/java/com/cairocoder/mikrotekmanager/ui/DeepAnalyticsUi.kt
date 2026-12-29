package com.cairocoder.mikrotekmanager.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cairocoder.mikrotekmanager.data.DeepUsageReconciler
import com.cairocoder.mikrotekmanager.data.DeviceAnalyticsRow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.cairocoder.mikrotekmanager.model.AppUsageSession
import com.cairocoder.mikrotekmanager.model.CollectorStatus
import com.cairocoder.mikrotekmanager.model.DeepAnalyticsFormatter
import com.cairocoder.mikrotekmanager.model.DeepDrillDownState
import com.cairocoder.mikrotekmanager.model.DeviceAppUsage
import com.cairocoder.mikrotekmanager.model.DeviceCategoryUsage
import com.cairocoder.mikrotekmanager.model.DrillDownLevel
import com.cairocoder.mikrotekmanager.model.HourlyTrafficPoint
import com.cairocoder.mikrotekmanager.model.TrafficFlowStatus
import com.cairocoder.mikrotekmanager.util.AppLanguage
import com.cairocoder.mikrotekmanager.util.Formatters
import java.time.LocalDate

@Composable
fun DeepAnalyticsStatusCard(
    language: AppLanguage,
    trafficFlowStatus: TrafficFlowStatus?,
    collectorStatus: CollectorStatus?,
    isConfiguring: Boolean,
    onToggleTrafficFlow: (Boolean) -> Unit,
    onRefreshStatus: () -> Unit
) {
    val isAr = language == AppLanguage.AR
    val flowActive = trafficFlowStatus?.isFullyActive == true
    val collectorRunning = collectorStatus?.running == true

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (flowActive) {
                WarmGold.copy(alpha = 0.08f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            1.dp,
            if (flowActive) WarmGold.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (flowActive && collectorRunning) WarmGold.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (flowActive && collectorRunning) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = if (flowActive && collectorRunning) WarmGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = if (isAr) "التحليل العميق للتطبيقات والمواقع" else "Deep App & Site Analytics",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        val subtitle = when {
                            flowActive && collectorRunning -> {
                                val sess = collectorStatus?.totalSessions ?: 0L
                                val pkts = collectorStatus?.packetsReceived ?: 0L
                                if (isAr) "مفعّل (UDP 2055) • $sess جلسة • $pkts حزمة"
                                else "Active (UDP 2055) • $sess sessions • $pkts packets"
                            }
                            flowActive -> if (isAr) "Traffic Flow مفعّل على الراوتر" else "Traffic Flow enabled on router"
                            else -> if (isAr) "فعّل Traffic Flow لرؤية التطبيقات والمواقع والمدد" else "Enable Traffic Flow to see exact apps, sites & durations"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isConfiguring) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = WarmGold
                    )
                } else {
                    MikroGuardSwitch(
                        checked = flowActive,
                        onCheckedChange = { onToggleTrafficFlow(it) }
                    )
                }
            }

            // One clean action: enable deep analytics (cloud registration is automatic)
            if (!flowActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onToggleTrafficFlow(true) },
                        enabled = !isConfiguring,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WarmGold,
                            contentColor = NavyPrimary
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (isAr) "تفعيل التحليل العميق (Traffic Flow)" else "Enable Deep Analytics (Traffic Flow)",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val lastPkt = collectorStatus?.lastPacketAt ?: 0L
                    Text(
                        text = if (lastPkt > 0L) {
                            val timeLabel = DeepAnalyticsFormatter.formatSessionTimeRange(lastPkt, lastPkt, isAr)
                            if (isAr) "آخر تدفق: $timeLabel • اضغط على أي جهاز للتفاصيل"
                            else "Last flow: $timeLabel • Tap any device to drill down"
                        } else {
                            if (isAr) "اضغط على أي جهاز بالأسفل لعرض التطبيقات والمواقع والمدد"
                            else "Tap any device below to drill down into apps & sessions"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Row {
                        IconButton(onClick = onRefreshStatus, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Informational FastTrack tip (non-destructive)
            if (trafficFlowStatus?.fastTrackActive == true && flowActive) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = WarmGold.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            tint = WarmGold,
                            modifier = Modifier.size(16.dp).padding(top = 2.dp)
                        )
                        Text(
                            text = if (isAr) {
                                "ملاحظة: قاعدة FastTrack مفعّلة على الراوتر — قد تظهر أحجام الجيجا أقل من الحقيقي للجلسات السريعة، بينما أسماء التطبيقات والمواقع والمدد تُسجّل بدقة."
                            } else {
                                "Note: FastTrack is active on your router — byte totals for fast-tracked flows may appear lower, while apps, sites, and durations are still tracked."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DeepAnalyticsDrillDownSheet(
    language: AppLanguage,
    drillState: DeepDrillDownState,
    localRow: DeviceAnalyticsRow?,
    fromDate: LocalDate,
    toDate: LocalDate,
    trafficFlowActive: Boolean,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectApp: (String) -> Unit,
    onEnableTrafficFlow: () -> Unit,
    onRetry: () -> Unit
) {
    val isAr = language == AppLanguage.AR
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar with Back / Breadcrumb / Refresh
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (drillState.level != DrillDownLevel.CATEGORIES) {
                        IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    Column {
                        Text(
                            text = drillState.deviceName.ifBlank { drillState.deviceIp },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val crumb = buildString {
                            if (drillState.exactModel.isNotBlank()) {
                                append(drillState.exactModel)
                                append(" • ")
                            }
                            append("$fromDate → $toDate")
                            if (drillState.selectedCategory != null) {
                                append(" › ")
                                append(DeepAnalyticsFormatter.categoryLabel(drillState.selectedCategory, isAr))
                            }
                            if (drillState.selectedApp != null) {
                                append(" › ")
                                append(drillState.selectedApp)
                            }
                        }
                        Text(
                            text = crumb,
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmGold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(onClick = onRetry) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            if (drillState.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = WarmGold)
                        Text(
                            text = if (isAr) "جاري تحميل التفاصيل..." else "Loading deep analytics...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    when (drillState.level) {
                        DrillDownLevel.CATEGORIES -> {
                            val bd = drillState.categoryBreakdown
                            val hasDeepData = bd != null && bd.categories.isNotEmpty()
                            // The headline total must match the per-device card on the Analytics list
                            // for the same device and range (router usage ledger).
                            val reconciliation = DeepUsageReconciler.reconcile(
                                ledgerTotalBytes = localRow?.totalBytes,
                                ledgerDownloadBytes = localRow?.downloadBytes,
                                ledgerUploadBytes = localRow?.uploadBytes,
                                breakdown = bd
                            )

                            // Summary KPI strip
                            item {
                                val totalDur = bd?.totalDurationSec ?: 0L
                                DrillSummaryStrip(
                                    isAr = isAr,
                                    totalBytes = reconciliation.totalBytes,
                                    downBytes = reconciliation.downloadBytes,
                                    upBytes = reconciliation.uploadBytes,
                                    durationSec = totalDur
                                )
                            }

                            if (hasDeepData && reconciliation.usesLedgerTotal &&
                                (reconciliation.hasUnclassified || reconciliation.classifiedExceedsTotal)
                            ) {
                                item {
                                    ReconciliationNote(
                                        isAr = isAr,
                                        classifiedBytes = reconciliation.classifiedBytes,
                                        totalBytes = reconciliation.totalBytes,
                                        exceeds = reconciliation.classifiedExceedsTotal
                                    )
                                }
                            }

                            if (hasDeepData) {
                                // Hourly Activity Bar Chart
                                if (bd!!.hourly.isNotEmpty()) {
                                    item {
                                        HourlyTrafficChartCard(
                                            isAr = isAr,
                                            points = bd.hourly,
                                            fromDate = fromDate,
                                            toDate = toDate
                                        )
                                    }
                                }

                                // Level 2: Categories header
                                item {
                                    Text(
                                        text = if (isAr) "التصنيفات (اضغط لعرض التطبيقات)" else "Categories (tap to view apps)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                val maxCatBytes = bd.categories.maxOfOrNull { it.totalBytes }?.coerceAtLeast(1L) ?: 1L
                                items(bd.categories, key = { it.category }) { cat ->
                                    CategoryDrillCard(
                                        isAr = isAr,
                                        item = cat,
                                        progress = (cat.totalBytes.toFloat() / maxCatBytes.toFloat()).coerceIn(0.05f, 1f),
                                        onClick = { onSelectCategory(cat.category) }
                                    )
                                }

                                if (reconciliation.hasUnclassified) {
                                    item {
                                        UnclassifiedRemainderCard(
                                            isAr = isAr,
                                            bytes = reconciliation.unclassifiedBytes,
                                            downBytes = reconciliation.unclassifiedDownloadBytes,
                                            upBytes = reconciliation.unclassifiedUploadBytes,
                                            sharePercent = reconciliation.unclassifiedSharePercent
                                        )
                                    }
                                }
                            } else {
                                // Graceful fallback with local daily breakdown + setup prompt
                                item {
                                    NoDeepFlowsFallbackCard(
                                        isAr = isAr,
                                        error = drillState.error,
                                        trafficFlowActive = trafficFlowActive,
                                        onEnableTrafficFlow = onEnableTrafficFlow
                                    )
                                }
                                if (localRow != null && localRow.dailyBreakdown.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = if (isAr) "الاستهلاك اليومي من الراوتر" else "Daily Usage from Router",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    items(localRow.dailyBreakdown) { day ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(day.date, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                                Text(
                                                    text = "↓ ${Formatters.formatBytes(day.downloadBytes)}  ↑ ${Formatters.formatBytes(day.uploadBytes)}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        DrillDownLevel.APPS -> {
                            item {
                                Text(
                                    text = if (isAr) "التطبيقات والمواقع (اضغط لعرض السجل الزمني)" else "Apps & Websites (tap for session timeline)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (drillState.apps.isEmpty()) {
                                item {
                                    Text(
                                        text = drillState.error ?: if (isAr) "لا توجد تطبيقات مسجلة في هذه الفترة" else "No apps recorded in this period",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                val maxAppBytes = drillState.apps.maxOfOrNull { it.totalBytes }?.coerceAtLeast(1L) ?: 1L
                                items(drillState.apps, key = { "${it.category}:${it.appName}" }) { app ->
                                    AppDrillCard(
                                        isAr = isAr,
                                        app = app,
                                        progress = (app.totalBytes.toFloat() / maxAppBytes.toFloat()).coerceIn(0.05f, 1f),
                                        onClick = { onSelectApp(app.appName) }
                                    )
                                }
                            }
                        }

                        DrillDownLevel.SESSIONS -> {
                            item {
                                Text(
                                    text = if (isAr) "السجل الزمني للجلسات (بالساعة والدقيقة والمدة)" else "Timestamped Session Timeline",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (drillState.sessions.isEmpty()) {
                                item {
                                    Text(
                                        text = drillState.error ?: if (isAr) "لا توجد جلسات مسجلة" else "No sessions recorded",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                items(drillState.sessions, key = { it.id }) { sess ->
                                    SessionTimelineCard(isAr = isAr, session = sess)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrillSummaryStrip(
    isAr: Boolean,
    totalBytes: Long,
    downBytes: Long,
    upBytes: Long,
    durationSec: Long
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = NavyPrimary.copy(alpha = 0.08f),
            modifier = Modifier.weight(1f)
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = if (isAr) "إجمالي الاستهلاك" else "Total Usage",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = Formatters.formatBytes(totalBytes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "↓ ${Formatters.formatBytes(downBytes)}  ↑ ${Formatters.formatBytes(upBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = WarmGold.copy(alpha = 0.12f),
            modifier = Modifier.weight(0.8f)
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = if (isAr) "مدة النشاط" else "Active Time",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (durationSec > 0L) DeepAnalyticsFormatter.formatDuration(durationSec, isAr) else "—",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = WarmGold
                )
                Text(
                    text = if (isAr) "وقت فعلي" else "Tracked time",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}


private fun axisLabel(epochSec: Long, withDate: Boolean, zone: ZoneId): String {
    val pattern = if (withDate) "dd/MM HH:mm" else "HH:mm"
    return DateTimeFormatter.ofPattern(pattern, Locale.US).withZone(zone).format(Instant.ofEpochSecond(epochSec))
}

@Composable
private fun LtrCaption(text: String) {
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ReconciliationNote(
    isAr: Boolean,
    classifiedBytes: Long,
    totalBytes: Long,
    exceeds: Boolean
) {
    val text = if (exceeds) {
        if (isAr) {
            "إجمالي الاستهلاك هنا هو نفس رقم بطاقة الجهاز في القائمة لنفس الفترة. التحليل العميق صنّف " +
                Formatters.formatBytes(classifiedBytes) +
                "، وهو أكثر من إجمالي العداد، لذلك قد تختلف تفاصيل التصنيفات عن الإجمالي."
        } else {
            "Total usage here is the same figure as the device card for this range. Deep analysis classified " +
                Formatters.formatBytes(classifiedBytes) +
                ", which is more than the counter total, so the category details may not add up to the total."
        }
    } else {
        if (isAr) {
            "إجمالي الاستهلاك هنا هو نفس رقم بطاقة الجهاز في القائمة لنفس الفترة. التحليل العميق صنّف " +
                Formatters.formatBytes(classifiedBytes) +
                " من " + Formatters.formatBytes(totalBytes) +
                "، والباقي معروض في بند غير مصنّف."
        } else {
            "Total usage here is the same figure as the device card for this range. Deep analysis classified " +
                Formatters.formatBytes(classifiedBytes) +
                " of " + Formatters.formatBytes(totalBytes) +
                "; the rest is shown as Unclassified."
        }
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SkyBlue.copy(alpha = 0.08f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun UnclassifiedRemainderCard(
    isAr: Boolean,
    bytes: Long,
    downBytes: Long,
    upBytes: Long,
    sharePercent: Float
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = if (isAr) "غير مصنّف / خارج تغطية التحليل العميق" else "Unclassified / not covered by deep analysis",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isAr) {
                                String.format(Locale.US, "%.1f%% من إجمالي الفترة", sharePercent)
                            } else {
                                String.format(Locale.US, "%.1f%% of the range total", sharePercent)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = Formatters.formatBytes(bytes),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "↓ ${Formatters.formatBytes(downBytes)}   ↑ ${Formatters.formatBytes(upBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LinearProgressIndicator(
                progress = { (sharePercent / 100f).coerceIn(0.02f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.outline,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
private fun HourlyTrafficChartCard(
    isAr: Boolean,
    points: List<HourlyTrafficPoint>,
    fromDate: LocalDate,
    toDate: LocalDate
) {
    val shown = points.sortedBy { it.hourEpoch }.takeLast(24)
    val zone = ZoneId.systemDefault()
    val dateHourFmt = DateTimeFormatter.ofPattern("dd MMM HH:mm", Locale.US).withZone(zone)
    fun dayOf(epoch: Long) = Instant.ofEpochSecond(epoch).atZone(zone).toLocalDate()
    val firstDay = shown.firstOrNull()?.let { dayOf(it.hourEpoch) }
    val lastDay = shown.lastOrNull()?.let { dayOf(it.hourEpoch) }
    val rangeStart = if (fromDate <= toDate) fromDate else toDate
    val rangeEnd = if (fromDate <= toDate) toDate else fromDate
    val coversWholeRange = firstDay != null && lastDay != null &&
        !firstDay.isAfter(rangeStart) && !lastDay.isBefore(rangeEnd)
    val maxVal = shown.maxOfOrNull { it.totalBytes }?.coerceAtLeast(1L) ?: 1L

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (isAr) "النشاط بالساعة" else "Hourly Activity",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
            if (firstDay != null && lastDay != null) {
                val span = "${dateHourFmt.format(Instant.ofEpochSecond(shown.first().hourEpoch))} → " +
                    dateHourFmt.format(Instant.ofEpochSecond(shown.last().hourEpoch + 3599L))
                val caption = when {
                    coversWholeRange && isAr -> "كل ساعات الفترة المحددة التي سجّل فيها التحليل العميق حركة"
                    coversWholeRange -> "All recorded deep-analysis hours in the selected range"
                    isAr -> "آخر ${shown.size} ساعة سجّل فيها التحليل العميق حركة، من إجمالي الفترة المحددة"
                    else -> "Latest ${shown.size} hours with recorded deep-analysis traffic, within the selected range"
                }
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LtrCaption(span)
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
            ) {
                val count = shown.size.coerceAtLeast(1)
                val gap = 4.dp.toPx()
                val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4f)
                shown.forEachIndexed { idx, pt ->
                    val ratio = (pt.totalBytes.toFloat() / maxVal.toFloat()).coerceIn(0.06f, 1f)
                    val barH = size.height * ratio
                    val x = idx * (barW + gap)
                    drawRoundRect(
                        color = if (ratio > 0.7f) WarmGold else NavyPrimary,
                        topLeft = Offset(x, size.height - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = axisLabel(shown.first().hourEpoch, firstDay != lastDay, zone),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (isAr) "الذروة: ${Formatters.formatBytes(maxVal)}" else "Peak: ${Formatters.formatBytes(maxVal)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = WarmGold,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = axisLabel(shown.last().hourEpoch, firstDay != lastDay, zone),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CategoryDrillCard(
    isAr: Boolean,
    item: DeviceCategoryUsage,
    progress: Float,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = WarmGoldSoft.copy(alpha = 0.35f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = categoryIcon(item.category),
                                contentDescription = null,
                                tint = WarmGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = DeepAnalyticsFormatter.categoryLabel(item.category, isAr),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isAr) {
                                "${item.appCount} تطبيق • ${DeepAnalyticsFormatter.formatDuration(item.durationSec, true)}"
                            } else {
                                "${item.appCount} apps • ${DeepAnalyticsFormatter.formatDuration(item.durationSec, false)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = Formatters.formatBytes(item.totalBytes),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = WarmGold,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppDrillCard(
    isAr: Boolean,
    app: DeviceAppUsage,
    progress: Float,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isAr) {
                            "${DeepAnalyticsFormatter.formatDuration(app.durationSec, true)} • ${app.sessionCount} جلسة"
                        } else {
                            "${DeepAnalyticsFormatter.formatDuration(app.durationSec, false)} • ${app.sessionCount} sessions"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = Formatters.formatBytes(app.totalBytes),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "↓ ${Formatters.formatBytes(app.bytesDown)}  ↑ ${Formatters.formatBytes(app.bytesUp)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = NavyPrimary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            if (app.topDomains.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    app.topDomains.take(3).forEach { dom ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = dom,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionTimelineCard(
    isAr: Boolean,
    session: AppUsageSession
) {
    val timeRange = DeepAnalyticsFormatter.formatSessionTimeRange(session.startedAt, session.endedAt, isAr)
    val dateLabel = DeepAnalyticsFormatter.formatSessionDate(session.startedAt, isAr)
    val durLabel = DeepAnalyticsFormatter.formatDuration(session.durationSec, isAr)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = WarmGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$dateLabel • $timeRange",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = WarmGold.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = durLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = WarmGold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = Formatters.formatBytes(session.totalBytes),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "↓ ${Formatters.formatBytes(session.bytesDown)}  /  ↑ ${Formatters.formatBytes(session.bytesUp)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (session.domain.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = session.domain,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoDeepFlowsFallbackCard(
    isAr: Boolean,
    error: String?,
    trafficFlowActive: Boolean,
    onEnableTrafficFlow: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = WarmGold.copy(alpha = 0.08f)),
        border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = when {
                    !trafficFlowActive -> if (isAr) "Traffic Flow غير مفعّل على الراوتر" else "Traffic Flow is not enabled on router"
                    !error.isNullOrBlank() -> error
                    else -> if (isAr) "لا توجد جلسات تفصيلية لهذا الجهاز بعد" else "No detailed app sessions recorded for this device yet"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = when {
                    !trafficFlowActive -> if (isAr) "فعّل Traffic Flow بضغطة واحدة ليبدأ الراوتر بإرسال تفاصيل الاستخدام فوراً." else "Enable Traffic Flow in one tap so the router starts streaming flow summaries."
                    else -> if (isAr) "انتظر 1–2 دقيقة بعد نشاط الجهاز ليظهر تفصيل التطبيقات والمواقع والمدد هنا." else "Wait 1–2 minutes after device activity for app, site, and duration flows to appear."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!trafficFlowActive) {
                Button(
                    onClick = onEnableTrafficFlow,
                    colors = ButtonDefaults.buttonColors(containerColor = WarmGold, contentColor = NavyPrimary)
                ) {
                    Text(if (isAr) "تفعيل Traffic Flow الآن" else "Enable Traffic Flow Now", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun categoryIcon(category: String): ImageVector = when (category.lowercase()) {
    "streaming" -> Icons.Default.PlayCircle
    "social" -> Icons.Default.Share
    "messaging" -> Icons.AutoMirrored.Filled.Chat
    "gaming" -> Icons.Default.SportsEsports
    "browsing" -> Icons.Default.Language
    "cloud_updates" -> Icons.Default.SystemUpdate
    else -> Icons.Default.Apps
}
