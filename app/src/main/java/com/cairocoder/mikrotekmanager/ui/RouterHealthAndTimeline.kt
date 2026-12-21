package com.cairocoder.mikrotekmanager.ui

import com.cairocoder.mikrotekmanager.util.LocalAppStrings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cairocoder.mikrotekmanager.data.ActivityEventType
import com.cairocoder.mikrotekmanager.data.ActivityLogEntry
import com.cairocoder.mikrotekmanager.model.RouterInfo
import com.cairocoder.mikrotekmanager.util.Formatters
import com.cairocoder.mikrotekmanager.util.TimestampFormatter

@Composable
fun RouterHealthCard(
    routerInfo: RouterInfo?,
    pingMs: Long?,
    isChecking: Boolean,
    isRebooting: Boolean,
    onRefreshHealth: () -> Unit,
    onPing: () -> Unit,
    onReboot: () -> Unit,
    onOpenTimeline: () -> Unit
) {
    val strings = LocalAppStrings.current
    var showRebootConfirm by remember { mutableStateOf(false) }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Router, contentDescription = null, tint = SkyBlue)
                    Column {
                        Text(
                            text = if (strings.isArabic) "صحة الراوتر والنشاط" else "Router Health & Activity",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (routerInfo != null && routerInfo.boardName.isNotBlank()) {
                            Text(
                                text = "${routerInfo.identity} • ${routerInfo.boardName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                IconButton(onClick = onRefreshHealth, enabled = !isChecking) {
                    if (isChecking) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                    }
                }
            }

            if (routerInfo != null) {
                val ramUsed = (routerInfo.totalMemoryBytes - routerInfo.freeMemoryBytes).coerceAtLeast(0L)
                val ramFraction = if (routerInfo.totalMemoryBytes > 0L) {
                    (ramUsed.toFloat() / routerInfo.totalMemoryBytes.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val cpuFraction = (routerInfo.cpuLoad / 100f).coerceIn(0f, 1f)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("CPU", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${routerInfo.cpuLoad}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(
                            progress = { cpuFraction },
                            modifier = Modifier.fillMaxWidth(),
                            color = if (routerInfo.cpuLoad > 80) RoseRed else Emerald
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("RAM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${(ramFraction * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(
                            progress = { ramFraction },
                            modifier = Modifier.fillMaxWidth(),
                            color = if (ramFraction > 0.85f) AmberWarn else SkyBlue
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = (if (strings.isArabic) "التشغيل: " else "Uptime: ") + routerInfo.uptime.ifBlank { "—" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "RouterOS ${routerInfo.version.ifBlank { "—" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (routerInfo.temperatureC != null || routerInfo.voltage.isNotBlank() || pingMs != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        routerInfo.temperatureC?.let { t ->
                            Surface(color = AmberWarn.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = "🌡️ ${t}°C",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberWarn,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (routerInfo.voltage.isNotBlank()) {
                            Surface(color = SkyBlue.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = "⚡ ${routerInfo.voltage}",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SkyBlue
                                )
                            }
                        }
                        pingMs?.let { ms ->
                            Surface(color = Emerald.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = "Ping: ${ms} ms",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Emerald,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = if (strings.isArabic) "اضغط فحص Ping أو التحديث لعرض حالة الراوتر" else "Tap Ping or Refresh to load router health",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onPing,
                    enabled = !isChecking,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.NetworkPing, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (strings.isArabic) "فحص Ping" else "Ping")
                }
                OutlinedButton(
                    onClick = onOpenTimeline,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (strings.isArabic) "سجل النشاط" else "Activity")
                }
            }

            OutlinedButton(
                onClick = { showRebootConfirm = true },
                enabled = !isRebooting,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseRed)
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (strings.isArabic) "إعادة تشغيل الراوتر (Reboot)" else "Reboot Router")
            }
        }
    }

    if (showRebootConfirm) {
        AlertDialog(
            onDismissRequest = { showRebootConfirm = false },
            title = { Text(if (strings.isArabic) "إعادة تشغيل الراوتر؟" else "Reboot MikroTik Router?") },
            text = {
                Text(
                    if (strings.isArabic) {
                        "سيتم فصل الإنترنت والـ VPN عن كل الأجهزة لمدة ~45 ثانية حتى يعود الراوتر للعمل. هل أنت متأكد؟"
                    } else {
                        "Internet and VPN will disconnect for ~45 seconds while the router restarts. Continue?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRebootConfirm = false
                        onReboot()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseRed, contentColor = Color.White)
                ) {
                    Text(if (strings.isArabic) "نعم، أعد التشغيل" else "Yes, Reboot")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRebootConfirm = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityTimelineSheet(
    entries: List<ActivityLogEntry>,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.History, contentDescription = null, tint = SkyBlue)
                    Text(
                        text = if (strings.isArabic) "سجل النشاط" else "Activity Timeline",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (entries.isNotEmpty()) {
                    TextButton(onClick = onClear) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (strings.isArabic) "مسح" else "Clear")
                    }
                }
            }

            if (entries.isEmpty()) {
                Text(
                    text = if (strings.isArabic) "لا توجد أحداث مسجّلة بعد — أي موافقة أو حظر أو تعديل سيظهر هنا." else "No events logged yet — approvals, blocks, and filter changes will appear here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                entries.forEach { entry ->
                    val (icon, tint) = when (entry.type) {
                        ActivityEventType.DEVICE_APPROVED -> Icons.Default.CheckCircle to Emerald
                        ActivityEventType.DEVICE_BLOCKED -> Icons.Default.Block to RoseRed
                        ActivityEventType.DEVICE_PAUSED -> Icons.Default.PauseCircle to AmberWarn
                        ActivityEventType.DEVICE_UNPAUSED -> Icons.Default.PlayArrow to Emerald
                        ActivityEventType.CATEGORY_CHANGED -> Icons.Default.Group to SkyBlue
                        ActivityEventType.APP_BLOCK_CHANGED -> Icons.Default.Shield to AmberWarn
                        ActivityEventType.SAFE_DNS_CHANGED -> Icons.Default.Security to RoseRed
                        ActivityEventType.WEB_BLOCK_CHANGED -> Icons.Default.Public to SkyBlue
                        ActivityEventType.CATEGORY_RULES_APPLIED -> Icons.Default.Shield to Emerald
                        ActivityEventType.ROUTER_REBOOTED -> Icons.Default.RestartAlt to RoseRed
                    }
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                if (entry.deviceName.isNotBlank()) {
                                    Text(
                                        text = entry.deviceName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = entry.detail(strings.language),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = TimestampFormatter.formatTimestamp(entry.timestampMillis, strings.language),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
