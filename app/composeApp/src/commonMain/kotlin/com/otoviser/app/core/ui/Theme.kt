package com.otoviser.app.core.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Foreground + soft background pair, as in the icon tiles: e.g. violet stroke on a pale violet square. */
@Immutable
data class Tone(val content: Color, val container: Color)

/** OtoViser's light palette: white surfaces, thin grey lines and a violet accent. */
object AppColors {
    val Base = Color.White
    val Surface = Color.White
    val Ink = Color(0xFF1D1A24)
    val Muted = Color(0xFF6E6878)
    val Line = Color(0xFFE9E7EE)
    /** Neutral filled surface for quiet chips and tracks. */
    val Subtle = Color(0xFFF5F5F7)
    /** Brand violet used for buttons, selection and icons. */
    val Accent = Color(0xFF8B5CF6)
    /** Violet readable as small text on white. */
    val AccentText = Color(0xFF7C3AED)

    val Violet = Tone(Color(0xFF8B5CF6), Color(0xFFF5F3FF))
    val Teal = Tone(Color(0xFF00A699), Color(0xFFEAFBF9))
    val Green = Tone(Color(0xFF128C7E), Color(0xFFE8FDF2))
    val Red = Tone(Color(0xFFF03245), Color(0xFFFFF0F3))
    val Amber = Tone(Color(0xFFD97706), Color(0xFFFFF7E8))
    val Blue = Tone(Color(0xFF2563EB), Color(0xFFEFF5FF))
    val Grey = Tone(Color(0xFF6E6878), Color(0xFFF5F5F7))

    val Danger = Red.content
}

private val colorScheme = lightColorScheme(
    primary = AppColors.Accent,
    onPrimary = Color.White,
    primaryContainer = AppColors.Violet.container,
    onPrimaryContainer = AppColors.AccentText,
    secondary = AppColors.AccentText,
    onSecondary = AppColors.Surface,
    background = AppColors.Base,
    onBackground = AppColors.Ink,
    surface = AppColors.Surface,
    onSurface = AppColors.Ink,
    surfaceVariant = AppColors.Base,
    onSurfaceVariant = AppColors.Muted,
    surfaceContainerHigh = AppColors.Surface,
    surfaceContainerHighest = AppColors.Surface,
    outline = AppColors.Line,
    outlineVariant = AppColors.Line,
    error = AppColors.Danger,
)

private val typography = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp),
)

@Composable
fun OtoViserTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colorScheme, typography = typography) {
        CompositionLocalProvider(LocalContentColor provides AppColors.Ink, content = content)
    }
}
