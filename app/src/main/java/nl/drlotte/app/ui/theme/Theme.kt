package nl.drlotte.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import nl.drlotte.app.R

/** Rustpunt 2.0 palette (taken from the v2 app), reused for Dr. Lotte 3.1. */
object V2 {
    val Blue = Color(0xFF2D5BE3)
    val GreenDark = Color(0xFF14A27A)
    val Green = Color(0xFF19B58A)
    val Mint = Color(0xFF7FE3C4)
    val MintPale = Color(0xFFEFFFF8)
    val Sun = Color(0xFFFFD04A)
    val Navy = Color(0xFF12284C)
    val Cream = Color(0xFFFFF9EC)
    val NightBg = Color(0xFF0B1730)
    val NightDeep = Color(0xFF081226)
}

private val Light = lightColorScheme(
    primary = V2.Blue, onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4FF), onPrimaryContainer = Color(0xFF0A1F5C),
    inversePrimary = Color(0xFF9DB6FF),
    secondary = Color(0xFF0E7F60), onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFF5E4), onSecondaryContainer = Color(0xFF0A3B2D),
    tertiary = Color(0xFF6B5300), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE9A6), onTertiaryContainer = Color(0xFF3B2E00),
    background = V2.Cream, onBackground = V2.Navy,
    surface = Color(0xFFFFFCF5), onSurface = V2.Navy,
    surfaceVariant = Color(0xFFEEF1F7), onSurfaceVariant = Color(0xFF55657F),
    surfaceTint = V2.Blue,
    error = Color(0xFFB3261E), errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    outline = Color(0xFF8A97AD), outlineVariant = Color(0xFFDCE2EC),
    surfaceContainerLowest = Color(0xFFFFFCF5), surfaceContainerLow = Color(0xFFF7F3E8),
    surfaceContainer = Color(0xFFF2EDE0), surfaceContainerHigh = Color(0xFFEFE8D8),
    surfaceContainerHighest = Color(0xFFEDE7D9), surfaceBright = Color(0xFFFFFCF5),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF9DB6FF), onPrimary = Color(0xFF0A1F5C),
    primaryContainer = Color(0xFF1F3F9F), onPrimaryContainer = Color(0xFFDCE6FF),
    inversePrimary = V2.Blue,
    secondary = Color(0xFF5FD9B3), onSecondary = Color(0xFF00382A),
    secondaryContainer = Color(0xFF0F5A45), onSecondaryContainer = Color(0xFFCFF5E4),
    tertiary = V2.Sun, onTertiary = Color(0xFF3B2E00),
    tertiaryContainer = Color(0xFF5C4A0A), onTertiaryContainer = Color(0xFFFFE9A6),
    background = V2.NightBg, onBackground = Color(0xFFEAF0FF),
    surface = Color(0xFF15274A), onSurface = Color(0xFFEAF0FF),
    surfaceVariant = Color(0xFF223659), onSurfaceVariant = Color(0xFFAEBBD6),
    error = Color(0xFFF2B8B5), onError = Color(0xFF601410), errorContainer = Color(0xFF8C1D18),
    outline = Color(0xFF7D8BA8), outlineVariant = Color(0xFF2C3F66),
    surfaceContainerLowest = V2.NightDeep, surfaceContainerLow = Color(0xFF101F3D),
    surfaceContainer = Color(0xFF15274A), surfaceContainerHigh = Color(0xFF1C3058),
    surfaceContainerHighest = Color(0xFF243A66), surfaceBright = Color(0xFF2A3D66),
)

/** Low-stimulus palette for the practicing screen (v2 night colours). */
object Night {
    val bg = V2.NightDeep
    val text = Color(0xFF8A97AD)
    val faint = Color(0xFF1C3058)
    val accent = Color(0xFF5FD9B3)
}

// Theme-aware shorthands used across the screens.
val Muted: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurfaceVariant
val Accent: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primary
val AccentSoft: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primaryContainer
val Warm: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.secondary

val Nunito = FontFamily(
    Font(R.font.nunito_medium, FontWeight.Normal),
    Font(R.font.nunito_medium, FontWeight.Medium),
    Font(R.font.nunito_bold, FontWeight.SemiBold),
    Font(R.font.nunito_bold, FontWeight.Bold),
    Font(R.font.nunito_extrabold, FontWeight.ExtraBold),
    Font(R.font.nunito_black, FontWeight.Black),
)

private val base = Typography()
private fun TextStyle.n() = copy(fontFamily = Nunito)

val AppTypography = Typography(
    displaySmall = base.displaySmall.n().copy(fontWeight = FontWeight.Black),
    headlineMedium = base.headlineMedium.n().copy(fontWeight = FontWeight.Black, fontSize = 28.sp),
    headlineSmall = base.headlineSmall.n().copy(fontWeight = FontWeight.ExtraBold),
    titleLarge = base.titleLarge.n().copy(fontWeight = FontWeight.ExtraBold),
    titleMedium = base.titleMedium.n().copy(fontWeight = FontWeight.Bold),
    titleSmall = base.titleSmall.n().copy(fontWeight = FontWeight.Bold),
    bodyLarge = base.bodyLarge.n().copy(lineHeight = 24.sp),
    bodyMedium = base.bodyMedium.n().copy(lineHeight = 21.sp),
    bodySmall = base.bodySmall.n(),
    labelLarge = base.labelLarge.n().copy(fontWeight = FontWeight.ExtraBold),
    labelMedium = base.labelMedium.n().copy(fontWeight = FontWeight.Bold),
    labelSmall = base.labelSmall.n(),
)

@Composable
fun DrLotteTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = AppTypography) {
        androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.background, content = content)
    }
