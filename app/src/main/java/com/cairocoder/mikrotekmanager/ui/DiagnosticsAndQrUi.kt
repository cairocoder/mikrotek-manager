package com.cairocoder.mikrotekmanager.ui

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.cairocoder.mikrotekmanager.diagnostics.ConnectionStep
import com.cairocoder.mikrotekmanager.diagnostics.FriendlyConnectionError
import com.cairocoder.mikrotekmanager.diagnostics.StepStatus
import com.cairocoder.mikrotekmanager.model.RouterSettings
import com.cairocoder.mikrotekmanager.util.AppLanguage
import com.cairocoder.mikrotekmanager.util.LocalAppStrings
import com.cairocoder.mikrotekmanager.util.QrCodeManager
import com.cairocoder.mikrotekmanager.vpn.VpnConfig

@Composable
fun ConnectionStepTracker(
    steps: List<ConnectionStep>,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    if (steps.isEmpty()) return
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            steps.forEach { step ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (step.status) {
                        StepStatus.DONE -> Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Emerald,
                            modifier = Modifier.size(18.dp)
                        )
                        StepStatus.RUNNING -> CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = SkyBlue
                        )
                        StepStatus.FAILED -> Icon(
                            Icons.Default.Error,
                            contentDescription = null,
                            tint = RoseRed,
                            modifier = Modifier.size(18.dp)
                        )
                        StepStatus.PENDING -> Icon(
                            Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "${step.index + 1}. ${step.title(language)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (step.status == StepStatus.RUNNING || step.status == StepStatus.FAILED) FontWeight.Bold else FontWeight.Normal,
                        color = when (step.status) {
                            StepStatus.FAILED -> RoseRed
                            StepStatus.DONE -> Emerald
                            StepStatus.RUNNING -> MaterialTheme.colorScheme.primary
                            StepStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun FriendlyErrorCard(
    error: FriendlyConnectionError,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val strings = LocalAppStrings.current

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = RoseRed.copy(alpha = 0.12f)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = RoseRed,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    LtrText(
                        text = error.code,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        monospace = true
                    )
                }
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(error.formatForCopy(language)))
                        Toast.makeText(context, strings.copiedFeedback, Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = RoseRed)
                    Spacer(Modifier.width(4.dp))
                    Text(strings.copyError, style = MaterialTheme.typography.labelSmall, color = RoseRed)
                }
            }

            Text(
                text = error.title(language),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = RoseRed
            )
            Text(
                text = error.message(language),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                color = AmberWarn.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Default.Lightbulb, contentDescription = null, tint = AmberWarn, modifier = Modifier.size(16.dp))
                    Text(
                        text = error.tip(language),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun QrShareDialog(
    settings: RouterSettings,
    vpnConfig: VpnConfig,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var includePasswords by remember { mutableStateOf(false) }

    val payload = remember(settings, vpnConfig, includePasswords) {
        QrCodeManager.encodeConfig(settings, vpnConfig, includePasswords)
    }
    val bitmap = remember(payload) {
        runCatching { QrCodeManager.generateQrBitmap(payload, 520) }.getOrNull()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.qrShareTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (bitmap != null) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.padding(4.dp)
                    ) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "QR Code",
                            modifier = Modifier
                                .size(220.dp)
                                .padding(10.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.qrIncludePasswords,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = includePasswords, onCheckedChange = { includePasswords = it })
                }
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(payload))
                        Toast.makeText(context, strings.copiedFeedback, Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.qrCopyCode)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.close) }
        }
    )
}

@Composable
fun QrImportDialog(
    onPickQrImage: () -> Unit,
    onImportCode: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var pasted by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.qrImportTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        onDismiss()
                        onPickQrImage()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.qrPickImage)
                }
                OutlinedTextField(
                    value = pasted,
                    onValueChange = { pasted = it },
                    label = { Text(strings.qrPasteCode) },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = pasted.isNotBlank(),
                onClick = {
                    onImportCode(pasted)
                    onDismiss()
                }
            ) {
                Text(strings.qrImportAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun SetupWizardScreen(
    state: MainUiState,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSaveSettings: (RouterSettings) -> Unit,
    onTestConnection: () -> Unit,
    onToggleDefaultBlock: (Boolean) -> Unit,
    onRunAutoVpnSetup: () -> Unit,
    onFinish: () -> Unit
) {
    val strings = LocalAppStrings.current
    val s = state.settings
    var step by remember { mutableIntStateOf(0) }
    var localHost by remember(s.localHost) { mutableStateOf(s.localHost) }
    var username by remember(s.username) { mutableStateOf(s.username) }
    var password by remember(s.password) { mutableStateOf(s.password) }
    var showPassword by remember { mutableStateOf(false) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(com.cairocoder.mikrotekmanager.R.drawable.ic_mikroguard_logo),
                    contentDescription = APP_BRAND_NAME,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(APP_BRAND_NAME, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = strings.wizardTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            LinearProgressIndicator(
                progress = { (step + 1) / 3f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
            )

            when (step) {
                0 -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(strings.wizardStep1Title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Language, contentDescription = null, tint = SkyBlue)
                                AppLanguage.entries.forEach { lang ->
                                    FilterChip(
                                        selected = state.language == lang,
                                        onClick = { onSelectLanguage(lang) },
                                        label = { Text(lang.label) }
                                    )
                                }
                            }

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

                            OutlinedButton(
                                onClick = {
                                    onSaveSettings(s.copy(localHost = localHost.trim(), username = username.trim(), password = password))
                                    onTestConnection()
                                },
                                enabled = !state.isTestingConnection,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.testConnection)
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
                                        text = "✓ ${info.identity} (${info.version})",
                                        modifier = Modifier.padding(10.dp),
                                        color = Emerald,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = Emerald)
                                Spacer(Modifier.width(8.dp))
                                Text(strings.wizardStep2Title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = if (strings.isArabic) {
                                    "عند التفعيل، أي جهاز جديد يتصل بالواي فاي لن يحصل على إنترنت حتى توافق عليه بضغطة واحدة من هاتفك."
                                } else {
                                    "When enabled, unknown devices joining your Wi-Fi cannot access the internet until you tap Allow on your phone."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(strings.defaultBlockTitle, fontWeight = FontWeight.SemiBold)
                                Switch(
                                    checked = state.defaultBlockEnabled,
                                    enabled = state.defaultBlockRuleId != null,
                                    onCheckedChange = onToggleDefaultBlock
                                )
                            }
                        }
                    }
                }

                2 -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(strings.wizardStep3Title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = strings.vpnAutoSetupDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (state.isProvisioningVpn) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text(state.vpnProvisionProgress ?: "...", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Button(
                                onClick = onRunAutoVpnSetup,
                                enabled = !state.isProvisioningVpn,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = SkyBlue, contentColor = Color.White)
                            ) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.vpnAutoSetupBtn)
                            }
                            if (state.vpnConfig.isConfigured) {
                                Text(
                                    text = "✓ ${state.vpnConfig.serverHost}:${state.vpnConfig.serverPort}",
                                    color = Emerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (step > 0) {
                    OutlinedButton(onClick = { step-- }) { Text(strings.wizardBack) }
                } else {
                    TextButton(onClick = onFinish) { Text(strings.wizardSkip) }
                }

                if (step < 2) {
                    Button(
                        onClick = {
                            if (step == 0) {
                                onSaveSettings(s.copy(localHost = localHost.trim(), username = username.trim(), password = password))
                            }
                            step++
                        }
                    ) {
                        Text(strings.wizardNext)
                    }
                } else {
                    Button(
                        onClick = onFinish,
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald, contentColor = Color.White)
                    ) {
                        Text(strings.wizardFinish)
                    }
                }
            }
        }
    }
}
