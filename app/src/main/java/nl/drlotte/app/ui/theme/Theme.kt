package nl.drlotte.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import nl.drlotte.app.R

val Sand = Color(0xFFF6F1EA)
val Paper = Color(0xFFFFFDF9)
val Sage = Color(0xFF4F6F5C)
val SageLight = Color(0xFFDCE6DE)
val Clay = Color(0xFFB98A64)
val Ink = Color(0xFF26332C)
val Muted = Color(0xFF6B7A71)

/** Low-stimulus palette for the practicing screen. */
object Night {
    val bg = Color(0xFF0A0D0C)
    val text = Color(0xFF7F8C85)
    val faint = Color(0xFF26302B)
    val accent = Color(0xFF5E7D6A)
}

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
    displaySmall = base.displaySmall.n().copy(fontWeight = FontWeight.ExtraBold),
    headlineMedium = base.headlineMedium.n().copy(fontWeight = FontWeight.ExtraBold, fontSize = 28.sp),
    headlineSmall = base.headlineSmall.n().copy(fontWeight = FontWeight.ExtraBold),
    titleLarge = base.titleLarge.n().copy(fontWeight = FontWeight.ExtraBold),
    titleMedium = base.titleMedium.n().copy(fontWeight = FontWeight.Bold),
    titleSmall = base.titleSmall.n().copy(fontWeight = FontWeight.Bold),
    bodyLarge = base.bodyLarge.n().copy(lineHeight = 24.sp),
    bodyMedium = base.bodyMedium.n().copy(lineHeight = 21.sp),
    bodySmall = base.bodySmall.n(),
    labelLarge = base.labelLarge.n().copy(fontWeight = FontWeight.Bold),
    labelMedium = base.labelMedium.n().copy(fontWeight = FontWeight.Bold),
    labelSmall = base.labelSmall.n(),
)

private val colors = lightColorScheme(
    primary = Sage, onPrimary = Color.White,
    primaryContainer = SageLight, onPrimaryContainer = Ink,
    secondary = Clay, onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1E4D6), onSecondaryContainer = Ink,
    background = Sand, onBackground = Ink,
    surface = Paper, onSurface = Ink,
    surfaceVariant = Color(0xFFEDE6DC), onSurfaceVariant = Muted,
    surfaceContainer = Paper, surfaceContainerHigh = Paper, surfaceContainerLow = Paper,
    outline = Color(0xFFD9D0C4), outlineVariant = Color(0xFFE6DED3),
)

@Composable
fun DrLotteTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = colors, typography = AppTypography, content = content)
