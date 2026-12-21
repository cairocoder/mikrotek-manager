package com.cairocoder.mikrotekmanager.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Luxury Warm Home-Network Palette (MikroGuard v1.8.0)
val NavyPrimary = Color(0xFF12274A)
val NavyDeep = Color(0xFF0E1626)
val NavySurfaceDark = Color(0xFF162238)
val WarmGold = Color(0xFFC89B3C)
val WarmGoldLight = Color(0xFFD9B25A)
val WarmGoldSoft = Color(0xFFFBF3E0)
val WarmBackground = Color(0xFFFAF9F5)
val WarmBorder = Color(0xFFE8E5DC)
val MintSafe = Color(0xFF1F8A65)
val MintSoft = Color(0xFFE7F6F0)
val CoralBlocked = Color(0xFFC94A4A)
val CoralSoft = Color(0xFFFDECEC)
val SlateMuted = Color(0xFF64748B)

// Preserved semantic aliases used across screens
val Emerald = MintSafe
val EmeraldDark = Color(0xFF156E4F)
val RoseRed = CoralBlocked
val AmberWarn = WarmGold
val SkyBlue = Color(0xFF2563EB)

private val DarkColors = darkColorScheme(
    primary = WarmGoldLight,
    onPrimary = NavyDeep,
    primaryContainer = Color(0xFF233554),
    onPrimaryContainer = Color(0xFFF6E7C3),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF022C22),
    secondaryContainer = Color(0xFF12362B),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = Color(0xFF60A5FA),
    onTertiary = NavyDeep,
    background = NavyDeep,
    onBackground = Color(0xFFF5F6FA),
    surface = NavySurfaceDark,
    onSurface = Color(0xFFF5F6FA),
    surfaceVariant = Color(0xFF1E2E4A),
    onSurfaceVariant = Color(0xFF9FB0C9),
    outline = Color(0xFF2B3E5E),
    outlineVariant = Color(0xFF23334F),
    error = Color(0xFFF87171)
)

private val LightColors = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = WarmGoldSoft,
    onPrimaryContainer = NavyPrimary,
    secondary = WarmGold,
    onSecondary = NavyPrimary,
    secondaryContainer = MintSoft,
    onSecondaryContainer = MintSafe,
    tertiary = MintSafe,
    onTertiary = Color.White,
    background = WarmBackground,
    onBackground = NavyPrimary,
    surface = Color.White,
    onSurface = NavyPrimary,
    surfaceVariant = Color(0xFFF3F1EA),
    onSurfaceVariant = SlateMuted,
    outline = WarmBorder,
    outlineVariant = WarmBorder,
    error = CoralBlocked
)

@Composable
fun MikrotekTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
