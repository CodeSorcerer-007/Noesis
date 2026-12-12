package com.noesis.privacylens.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.noesis.privacylens.domain.model.ThemePreference

@Immutable
data class SemanticColors(
    val verified: Color,
    val verifiedContainer: Color,
    val accent: Color,
    val accentContainer: Color,
    val attention: Color,
    val attentionContainer: Color,
    val critical: Color,
    val criticalContainer: Color,
    val neutral: Color,
    val neutralContainer: Color
)

private val DarkSemantic = SemanticColors(
    verified = Color(0xFF34D399),
    verifiedContainer = Color(0xFF0D2E26),
    accent = Color(0xFF60A5FA),
    accentContainer = Color(0xFF172554),
    attention = Color(0xFFFBBF24),
    attentionContainer = Color(0xFF33260B),
    critical = Color(0xFFF87171),
    criticalContainer = Color(0xFF38161A),
    neutral = Color(0xFF94A3B8),
    neutralContainer = Color(0xFF1E2735)
)

private val LightSemantic = SemanticColors(
    verified = Color(0xFF15803D),
    verifiedContainer = Color(0xFFDCFCE7),
    accent = Color(0xFF1D4ED8),
    accentContainer = Color(0xFFDBEAFE),
    attention = Color(0xFFB45309),
    attentionContainer = Color(0xFFFEF3C7),
    critical = Color(0xFFB91C1C),
    criticalContainer = Color(0xFFFEE2E2),
    neutral = Color(0xFF475569),
    neutralContainer = Color(0xFFE2E8F0)
)

val LocalSemanticColors = staticCompositionLocalOf { DarkSemantic }

private val DarkColors = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF113E3B),
    onPrimaryContainer = Color(0xFF99F6E4),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = Color(0xFFE2E8F0),
    background = Color(0xFF0D1117),
    onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF141A23),
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF1C2430),
    onSurfaceVariant = Color(0xFF9FB0C4),
    outline = Color(0xFF2D3848),
    outlineVariant = Color(0xFF212936),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF134E4A),
    secondary = Color(0xFF475569),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE5E3DC),
    onSecondaryContainer = Color(0xFF1E293B),
    background = Color(0xFFF7F6F2),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFEFEDE7),
    onSurfaceVariant = Color(0xFF4B5563),
    outline = Color(0xFFD4D0C5),
    outlineVariant = Color(0xFFE5E2DA),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF)
)

private val NoesisTypography = Typography(
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum"
    )
)

val TabularMetricStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.SemiBold,
    fontSize = 20.sp,
    lineHeight = 24.sp,
    fontFeatureSettings = "tnum"
)

@Composable
fun NoesisTheme(
    preference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val dark = when (preference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
    }
    val colors = if (dark) DarkColors else LightColors
    val semantics = if (dark) DarkSemantic else LightSemantic
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
        }
    }

    androidx.compose.runtime.CompositionLocalProvider(
        LocalSemanticColors provides semantics
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = NoesisTypography,
            content = content
        )
    }
}
