package com.cairocoder.mikrotekmanager.ui

import com.cairocoder.mikrotekmanager.util.LocalAppStrings

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cairocoder.mikrotekmanager.data.AppBlockCatalog
import com.cairocoder.mikrotekmanager.data.DeviceCategory
import com.cairocoder.mikrotekmanager.data.DeviceCategoryStore
import com.cairocoder.mikrotekmanager.data.SafeDnsAndWebBlock
import com.cairocoder.mikrotekmanager.model.DeviceStatus
import com.cairocoder.mikrotekmanager.model.NetworkDevice

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryManagerSheet(
    categories: List<DeviceCategory>,
    devices: List<NetworkDevice>,
    isBusy: Boolean,
    onCreateCategory: (nameAr: String, nameEn: String, colorHex: Long) -> Unit,
    onUpdateCategory: (DeviceCategory) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onApplyToAllDevices: (DeviceCategory) -> Unit,
    onPauseCategory: (DeviceCategory, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var editingCategory by remember { mutableStateOf<DeviceCategory?>(null) }
    var showCreateForm by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newColor by remember { mutableLongStateOf(DeviceCategoryStore.PALETTE_COLORS.first()) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (editingCategory != null) {
                val cat = editingCategory!!
                CategoryEditorContent(
                    category = cat,
                    deviceCount = devices.count { it.status == DeviceStatus.APPROVED && it.categoryId == cat.id },
                    isBusy = isBusy,
                    onSave = { updated ->
                        onUpdateCategory(updated)
                        editingCategory = null
                    },
                    onApplyToAll = { updated ->
                        onApplyToAllDevices(updated)
                        editingCategory = null
                    },
                    onPauseAll = { pause -> onPauseCategory(cat, pause) },
                    onDelete = if (!cat.isBuiltIn) {
                        {
                            onDeleteCategory(cat.id)
                            editingCategory = null
                        }
                    } else null,
                    onBack = { editingCategory = null }
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (strings.isArabic) "إدارة المجموعات والتصنيفات" else "Manage Device Groups",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (strings.isArabic) "نظّم الأجهزة وطبّق قيود التطبيقات و +18 بضغطة واحدة" else "Organize devices & apply app/+18 rules in 1 tap",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = { showCreateForm = !showCreateForm }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (strings.isArabic) "جديد" else "New")
                    }
                }

                if (showCreateForm) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = newName,
                                onValueChange = { newName = it },
                                label = { Text(if (strings.isArabic) "اسم المجموعة (مثلاً: عمل، زوار)" else "Group name (e.g. Work, Visitors)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DeviceCategoryStore.PALETTE_COLORS.forEach { cHex ->
                                    val selected = newColor == cHex
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(cHex))
                                            .then(
                                                if (selected) Modifier.border(2.5.dp, Color.White, CircleShape)
                                                else Modifier
                                            )
                                            .clickable { newColor = cHex },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { showCreateForm = false }) {
                                    Text(strings.cancel)
                                }
                                Button(
                                    onClick = {
                                        if (newName.isNotBlank()) {
                                            onCreateCategory(newName.trim(), newName.trim(), newColor)
                                            newName = ""
                                            showCreateForm = false
                                        }
                                    },
                                    enabled = newName.isNotBlank()
                                ) {
                                    Text(if (strings.isArabic) "إنشاء" else "Create")
                                }
                            }
                        }
                    }
                }

                categories.forEach { cat ->
                    val count = devices.count { it.status == DeviceStatus.APPROVED && it.categoryId == cat.id }
                    val accent = Color(cat.colorHex)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingCategory = cat },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Column {
                                        Text(
                                            text = cat.label(strings.language),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (strings.isArabic) "$count جهاز في المجموعة" else "$count device(s) in group",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = { editingCategory = cat }) {
                                    Icon(Icons.Default.Edit, contentDescription = null, tint = accent)
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (cat.safeDnsAdultBlock) {
                                    Surface(color = RoseRed.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            text = if (strings.isArabic) "🛡️ حظر +18 مفعّل" else "🛡️ +18 Safe DNS",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RoseRed,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                if (cat.blockedApps.isNotEmpty()) {
                                    Surface(color = AmberWarn.copy(alpha = 0.15f), shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            text = if (strings.isArabic) "🚫 ${cat.blockedApps.size} تطبيق محظور" else "🚫 ${cat.blockedApps.size} blocked app(s)",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AmberWarn,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                if (cat.customBlockedDomains.isNotEmpty()) {
                                    Surface(color = SkyBlue.copy(alpha = 0.15f), shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            text = if (strings.isArabic) "🌐 ${cat.customBlockedDomains.size} موقع محظور" else "🌐 ${cat.customBlockedDomains.size} blocked site(s)",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SkyBlue,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                if (!cat.hasAnyRestriction) {
                                    Text(
                                        text = if (strings.isArabic) "اضغط لتعديل القيود أو إيقاف المجموعة" else "Tap to configure restrictions or pause group",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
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
private fun CategoryEditorContent(
    category: DeviceCategory,
    deviceCount: Int,
    isBusy: Boolean,
    onSave: (DeviceCategory) -> Unit,
    onApplyToAll: (DeviceCategory) -> Unit,
    onPauseAll: (Boolean) -> Unit,
    onDelete: (() -> Unit)?,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    var nameAr by remember(category.id) { mutableStateOf(category.nameAr) }
    var nameEn by remember(category.id) { mutableStateOf(category.nameEn) }
    var colorHex by remember(category.id) { mutableLongStateOf(category.colorHex) }
    var safeDns by remember(category.id) { mutableStateOf(category.safeDnsAdultBlock) }
    var blockedApps by remember(category.id) { mutableStateOf(category.blockedApps) }
    var blockedDomains by remember(category.id) { mutableStateOf(category.customBlockedDomains) }
    var domainInput by remember { mutableStateOf("") }

    fun currentEdited(): DeviceCategory = category.copy(
        nameAr = nameAr.trim().ifBlank { category.nameAr },
        nameEn = nameEn.trim().ifBlank { nameAr.trim().ifBlank { category.nameEn } },
        colorHex = colorHex,
        safeDnsAdultBlock = safeDns,
        blockedApps = blockedApps,
        customBlockedDomains = blockedDomains
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (strings.isArabic) "تعديل: ${category.label(strings.language)}" else "Edit: ${category.label(strings.language)}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        TextButton(onClick = onBack) {
            Text(if (strings.isArabic) "رجوع" else "Back")
        }
    }

    OutlinedTextField(
        value = if (strings.isArabic) nameAr else nameEn,
        onValueChange = { if (strings.isArabic) nameAr = it else nameEn = it },
        label = { Text(if (strings.isArabic) "اسم المجموعة" else "Group Name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DeviceCategoryStore.PALETTE_COLORS.forEach { cHex ->
            val selected = colorHex == cHex
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(cHex))
                    .then(if (selected) Modifier.border(2.5.dp, Color.White, CircleShape) else Modifier)
                    .clickable { colorHex = cHex },
                contentAlignment = Alignment.Center
            ) {
                if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
    }

    // Pause / Unpause All in Group
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { onPauseAll(true) },
            enabled = !isBusy && deviceCount > 0,
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberWarn)
        ) {
            Icon(Icons.Default.PauseCircle, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (strings.isArabic) "إيقاف الكل (2س)" else "Pause All (2h)")
        }
        OutlinedButton(
            onClick = { onPauseAll(false) },
            enabled = !isBusy && deviceCount > 0,
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Emerald)
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (strings.isArabic) "تشغيل الكل" else "Unpause All")
        }
    }

    HorizontalDivider()

    // +18 Safe DNS Filter Toggle
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = if (safeDns) RoseRed.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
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
                Icon(Icons.Default.Security, contentDescription = null, tint = if (safeDns) RoseRed else MaterialTheme.colorScheme.onSurfaceVariant)
                Column {
                    Text(
                        text = if (strings.isArabic) "🔞 محتوى إباحي (+18)" else "🔞 Adult & Pornography (+18)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (strings.isArabic) "تحويل DNS لـ Cloudflare Family (1.1.1.3) + قفل DoT" else "Forces Cloudflare Family 1.1.1.3 + blocks DoT bypass",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            MikroGuardSwitch(checked = safeDns, onCheckedChange = { safeDns = it }, checkedTrackColor = if (isSystemInDarkTheme()) null else MintSafe)
        }
    }

    // Category Blocked Apps
    Text(
        text = if (strings.isArabic) "التطبيقات المحظورة لهذه المجموعة" else "Blocked Apps for Group",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AppBlockCatalog.apps.forEach { app ->
            val selected = blockedApps.contains(app.id)
            FilterChip(
                selected = selected,
                onClick = {
                    blockedApps = if (selected) blockedApps - app.id else blockedApps + app.id
                },
                label = { Text(app.label(strings.language), style = MaterialTheme.typography.labelSmall) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = RoseRed.copy(alpha = 0.20f),
                    selectedLabelColor = RoseRed
                )
            )
        }
    }

    // Custom Blocked Websites
    Text(
        text = if (strings.isArabic) "مواقع مخصصة محظورة للمجموعة" else "Custom Blocked Websites",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = domainInput,
            onValueChange = { domainInput = it },
            placeholder = { Text("reddit.com") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        Button(
            onClick = {
                val dom = SafeDnsAndWebBlock.normalizeDomain(domainInput)
                if (dom != null) {
                    blockedDomains = blockedDomains + dom
                    domainInput = ""
                }
            },
            enabled = SafeDnsAndWebBlock.normalizeDomain(domainInput) != null
        ) {
            Text(if (strings.isArabic) "إضافة" else "Add")
        }
    }
    if (blockedDomains.isNotEmpty()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            blockedDomains.forEach { dom ->
                InputChip(
                    selected = true,
                    onClick = { blockedDomains = blockedDomains - dom },
                    label = { LtrText(dom, style = MaterialTheme.typography.labelSmall) },
                    trailingIcon = { Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp)) }
                )
            }
        }
    }

    HorizontalDivider()

    Button(
        onClick = { onApplyToAll(currentEdited()) },
        enabled = !isBusy,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = SkyBlue, contentColor = Color.White),
        shape = RoundedCornerShape(12.dp)
    ) {
        Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            if (strings.isArabic) "تطبيق القيود على كل أجهزة المجموعة ($deviceCount)"
            else "Apply Restrictions to All Devices ($deviceCount)"
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { onSave(currentEdited()) },
            modifier = Modifier.weight(1f)
        ) {
            Text(if (strings.isArabic) "حفظ الإعدادات فقط" else "Save Only")
        }
        if (onDelete != null) {
            OutlinedButton(
                onClick = onDelete,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseRed)
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (strings.isArabic) "حذف" else "Delete")
            }
        }
    }
}
