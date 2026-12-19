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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cairocoder.mikrotekmanager.model.ActiveRoute
import com.cairocoder.mikrotekmanager.model.NetworkDevice
import com.cairocoder.mikrotekmanager.util.Formatters

@Composable
fun LtrText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    fontWeight: FontWeight? = null,
    monospace: Boolean = false
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text = text,
            modifier = modifier,
            color = color,
            style = if (monospace) style.copy(fontFamily = FontFamily.Monospace) else style,
            fontWeight = fontWeight
        )
    }
}

@Composable
fun ConnectionBadge(route: ActiveRoute) {
    val bgColor = when (route) {
        ActiveRoute.LOCAL -> Emerald.copy(alpha = 0.18f)
        ActiveRoute.WIREGUARD -> SkyBlue.copy(alpha = 0.18f)
        ActiveRoute.DEMO -> AmberWarn.copy(alpha = 0.18f)
        ActiveRoute.DISCONNECTED -> RoseRed.copy(alpha = 0.18f)
    }
    val fgColor = when (route) {
        ActiveRoute.LOCAL -> Emerald
        ActiveRoute.WIREGUARD -> SkyBlue
        ActiveRoute.DEMO -> AmberWarn
        ActiveRoute.DISCONNECTED -> RoseRed
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(fgColor)
            )
            Text(
                text = route.badgeAr,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun SummaryStatsCard(
    totalDownloadBytes: Long,
    totalUploadBytes: Long,
    totalLiveDownloadBps: Long,
    totalLiveUploadBps: Long,
    onlineCount: Int,
    approvedCount: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "إجمالي استهلاك الشبكة",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "$onlineCount متصل / $approvedCount مقبول",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Download,
                            contentDescription = null,
                            tint = Emerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "التحميل (Download)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    LtrText(
                        text = Formatters.formatBytes(totalDownloadBytes),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    LtrText(
                        text = "الآن: " + Formatters.formatRateBps(totalLiveDownloadBps),
                        style = MaterialTheme.typography.labelSmall,
                        color = Emerald
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Upload,
                            contentDescription = null,
                            tint = SkyBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "الرفع (Upload)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    LtrText(
                        text = Formatters.formatBytes(totalUploadBytes),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    LtrText(
                        text = "الآن: " + Formatters.formatRateBps(totalLiveUploadBps),
                        style = MaterialTheme.typography.labelSmall,
                        color = SkyBlue
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DeviceDetailSheet(
    device: NetworkDevice,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onSetSpeedLimit: (String) -> Unit,
    onResetCounters: () -> Unit,
    onBlock: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nickname by remember(device.ip) { mutableStateOf(device.nickname.ifBlank { device.hostName }) }
    var customLimit by remember(device.ip) { mutableStateOf(if (device.hasSpeedLimit) device.maxLimit else "5M/10M") }

    val presets = listOf(
        "غير محدود" to "0/0",
        "2M" to "2M/2M",
        "5M" to "5M/5M",
        "10M" to "10M/10M",
        "20M" to "20M/20M",
        "50M" to "50M/50M"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = device.displayName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LtrText(
                    text = device.ip,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    monospace = true
                )
                if (device.macAddress.isNotBlank()) {
                    LtrText(
                        text = device.macAddress,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        monospace = true
                    )
                }
            }

            HorizontalDivider()

            // Rename section
            Text(
                text = "تسمية الجهاز",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("مثال: موبايل أحمد") }
                )
                Button(
                    onClick = {
                        onRename(nickname)
                        onDismiss()
                    },
                    enabled = nickname.isNotBlank()
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("حفظ")
                }
            }

            HorizontalDivider()

            // Speed limit section
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "تحديد السرعة (الحالي: " + Formatters.formatMaxLimit(device.maxLimit) + ")",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presets.forEach { (label, value) ->
                    val selected = device.maxLimit.equals(value, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            onSetSpeedLimit(value)
                            onDismiss()
                        },
                        label = { Text(label) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customLimit,
                    onValueChange = { customLimit = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("حد مخصص (رفع/تحميل مثل 3M/8M)") }
                )
                OutlinedButton(
                    onClick = {
                        onSetSpeedLimit(customLimit.trim())
                        onDismiss()
                    },
                    enabled = customLimit.contains("/")
                ) {
                    Text("تطبيق")
                }
            }

            HorizontalDivider()

            // Actions: Reset Counters + Block
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onResetCounters()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    enabled = device.queueId != null
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تصفير العداد")
                }

                Button(
                    onClick = {
                        onBlock()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = RoseRed, contentColor = Color.White)
                ) {
                    Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("حظر الجهاز")
                }
            }
        }
    }
}

@Composable
fun ConfirmDefaultBlockDialog(
    enabling: Boolean,
    approvedCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (enabling) "تفعيل القفل الافتراضي للأجهزة الجديدة؟"
                else "إيقاف القفل الافتراضي؟"
            )
        },
        text = {
            Text(
                if (enabling) {
                    "عند التفعيل، أي جهاز جديد يتصل بالواي فاي لن يحصل على إنترنت حتى تضغط (قبول) من التطبيق.\n\n" +
                        "عدد الأجهزة المقبولة حاليًا: $approvedCount جهاز. تأكد أن موبايلك ضمن الأجهزة المقبولة حتى لا تفقد الإنترنت."
                } else {
                    "عند الإيقاف، سيتمكن أي جهاز متصل بالواي فاي من الدخول للإنترنت بدون موافقة يدوية (ما عدا الأجهزة المحظورة في قائمة المرفوضة)."
                }
            )
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text(if (enabling) "تفعيل القفل" else "إيقاف مؤقت")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
