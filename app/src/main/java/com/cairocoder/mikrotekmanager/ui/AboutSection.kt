package com.cairocoder.mikrotekmanager.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cairocoder.mikrotekmanager.BuildConfig
import com.cairocoder.mikrotekmanager.R
import com.cairocoder.mikrotekmanager.util.AppLanguage
import com.cairocoder.mikrotekmanager.util.LocalAppStrings

const val APP_BRAND_NAME = "MikroGuard"
const val DEVELOPER_NAME = "Said Abdul Aziem"
const val DEVELOPER_EMAIL = "cairocoder@gmail.com"
const val DEVELOPER_WEBSITE = "https://cairocoder.com"
const val DEVELOPER_FACEBOOK = "https://facebook.com/cairocoder"
const val DEVELOPER_LINKEDIN = "https://linkedin.com/in/cairocoder"
const val DEVELOPER_X = "https://x.com/cairocoder"

private data class AboutLink(
    val label: String,
    val uri: String,
    val icon: ImageVector,
    val isEmail: Boolean = false
)

/** Opens a link safely; a missing browser/mail app never crashes the app. */
internal fun openAboutLink(context: Context, link: String, isEmail: Boolean): Boolean = runCatching {
    val intent = if (isEmail) {
        Intent(Intent.ACTION_SENDTO, Uri.parse(link))
    } else {
        Intent(Intent.ACTION_VIEW, Uri.parse(link))
    }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    context.startActivity(intent)
    true
}.getOrDefault(false)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutSection(modifier: Modifier = Modifier) {
    val strings = LocalAppStrings.current
    val isArabic = strings.language == AppLanguage.AR
    val context = LocalContext.current

    val links = listOf(
        AboutLink(DEVELOPER_EMAIL, "mailto:$DEVELOPER_EMAIL", Icons.Default.Email, isEmail = true),
        AboutLink("cairocoder.com", DEVELOPER_WEBSITE, Icons.Default.Language),
        AboutLink("Facebook", DEVELOPER_FACEBOOK, Icons.Default.Link),
        AboutLink("LinkedIn", DEVELOPER_LINKEDIN, Icons.Default.Link),
        AboutLink("X", DEVELOPER_X, Icons.Default.Link)
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isArabic) "حول التطبيق" else "About",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.ic_mikroguard_logo),
                    contentDescription = APP_BRAND_NAME,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
                Spacer(Modifier.width(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = APP_BRAND_NAME,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = if (isArabic) {
                            "إدارة وحماية شبكة MikroTik المنزلية"
                        } else {
                            "Manage & protect your home MikroTik network"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider()

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isArabic) "تطوير" else "Developed by",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = DEVELOPER_NAME,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                links.forEach { link ->
                    AssistChip(
                        onClick = { openAboutLink(context, link.uri, link.isEmail) },
                        label = {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(link.label)
                            }
                        },
                        leadingIcon = {
                            Icon(
                                link.icon,
                                contentDescription = null,
                                modifier = Modifier.size(AssistChipDefaults.IconSize)
                            )
                        },
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }
    }
}
