package id.lolos.cpns.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Brand.Blue,
    onPrimary = Color.White,
    primaryContainer = Brand.BlueSoft,
    onPrimaryContainer = Brand.BlueDark,
    secondary = Color(0xFF0F766E),
    onSecondary = Color.White,
    secondaryContainer = Brand.TealSoft,
    onSecondaryContainer = Brand.TealDark,
    tertiary = Brand.AmberDeep,
    onTertiary = Color.White,
    tertiaryContainer = Brand.AmberSoft,
    onTertiaryContainer = Brand.AmberDark,
    background = Brand.BackgroundLight,
    onBackground = Brand.Ink,
    surface = Color.White,
    onSurface = Brand.Ink,
    surfaceVariant = Color(0xFFEEF2FF),
    onSurfaceVariant = Brand.Slate,
    outline = Color(0xFFCBD5E1),
    outlineVariant = Brand.Border,
    error = Brand.Red,
    onError = Color.White,
    errorContainer = Brand.RedSoft,
    onErrorContainer = Color(0xFF7F1D1D),
    scrim = Brand.Ink,
    surfaceTint = Brand.Blue,
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFE6EBF7),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFBFF),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF1F5FF),
    surfaceContainerHighest = Color(0xFFE8EEFF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AB4FF),
    onPrimary = Color(0xFF0A2A66),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF0B3B36),
    secondaryContainer = Color(0xFF134E4A),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFFCD34D),
    onTertiary = Color(0xFF4A2B00),
    tertiaryContainer = Color(0xFF78350F),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Brand.BackgroundDark,
    onBackground = Color(0xFFE6ECF8),
    surface = Brand.SurfaceDark,
    onSurface = Color(0xFFE6ECF8),
    surfaceVariant = Color(0xFF1B2740),
    onSurfaceVariant = Color(0xFFA9B7D0),
    outline = Color(0xFF44546F),
    outlineVariant = Color(0xFF26334D),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    scrim = Color.Black,
    surfaceTint = Color(0xFF8AB4FF),
    surfaceBright = Color(0xFF243354),
    surfaceDim = Brand.BackgroundDark,
    surfaceContainerLowest = Color(0xFF0B1220),
    surfaceContainerLow = Color(0xFF0F1729),
    surfaceContainer = Brand.SurfaceDark,
    surfaceContainerHigh = Color(0xFF17223B),
    surfaceContainerHighest = Color(0xFF1E2B47),
)

@Composable
fun LolosTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
