package com.abuhaiba.player.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.abuhaiba.player.data.ThemeMode

val CyanPrimary = Color(0xFF06B6D4)
val CyanDark = Color(0xFF0891B2)
val VioletAccent = Color(0xFF8B5CF6)
val RoseHighlight = Color(0xFFF43F5E)

private val DarkColors = darkColorScheme(
    primary = CyanPrimary,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF164E63),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = VioletAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF4C1D95),
    onSecondaryContainer = Color(0xFFEDE9FE),
    background = Color(0xFF090D16),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF111827),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF1F2937),
    error = RoseHighlight,
    onError = Color.White
)

private val AmoledColors = DarkColors.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF0A0A0F),
    surfaceVariant = Color(0xFF14141C),
    outlineVariant = Color(0xFF1C1C28)
)

private val LightColors = lightColorScheme(
    primary = CyanDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFFAFE),
    onPrimaryContainer = Color(0xFF164E63),
    secondary = VioletAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF4C1D95),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFE11D48),
    onError = Color.White
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 19.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 13.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp)
)

@Composable
fun AbuHaibaPlayerTheme(
    themeMode: ThemeMode,
    dynamicColors: ExtractedArtColors? = null,
    content: @Composable () -> Unit
) {
    val baseScheme = when (themeMode) {
        ThemeMode.DARK -> DarkColors
        ThemeMode.AMOLED -> AmoledColors
        ThemeMode.LIGHT -> LightColors
        ThemeMode.SYSTEM -> if (isSystemInDarkTheme()) DarkColors else LightColors
    }
    val targetPrimary = dynamicColors?.primary ?: baseScheme.primary
    val targetSecondary = dynamicColors?.secondary ?: baseScheme.secondary
    val animPrimary = androidx.compose.animation.animateColorAsState(targetPrimary, label = "dynPrimary").value
    val animSecondary = androidx.compose.animation.animateColorAsState(targetSecondary, label = "dynSecondary").value

    val scheme = if (dynamicColors != null && themeMode != ThemeMode.LIGHT) {
        val bgTint = androidx.compose.animation.animateColorAsState(
            if (themeMode == ThemeMode.AMOLED) Color.Black else dynamicColors.backgroundTint,
            label = "dynBg"
        ).value
        baseScheme.copy(
            primary = animPrimary,
            secondary = animSecondary,
            background = bgTint,
            primaryContainer = animPrimary.copy(alpha = 0.25f)
        )
    } else if (dynamicColors != null) {
        baseScheme.copy(primary = animPrimary, secondary = animSecondary)
    } else {
        baseScheme
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            content = content
        )
    }
}
