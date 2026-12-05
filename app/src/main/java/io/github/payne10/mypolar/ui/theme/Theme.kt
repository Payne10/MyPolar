package io.github.payne10.mypolar.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// --- Calm palette: muted seafoam on warm paper. Low-key, non-alarming. ---

private val LightColors = lightColorScheme(
    primary = Color(0xFF3E7C74),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC4E7E0),
    onPrimaryContainer = Color(0xFF0C3D36),
    secondary = Color(0xFF57635F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDBE7E2),
    onSecondaryContainer = Color(0xFF14211D),
    tertiary = Color(0xFF7D5721),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFBDFB6),
    onTertiaryContainer = Color(0xFF2C1A00),
    background = Color(0xFFF4F3EE),
    onBackground = Color(0xFF191C1B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF191C1B),
    surfaceVariant = Color(0xDDE4E0),
    onSurfaceVariant = Color(0xFF414945),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFEEEA),
    surfaceContainer = Color(0xFFE9E8E3),
    surfaceContainerHigh = Color(0xFFE3E2DD),
    surfaceContainerHighest = Color(0xFFDDDCD7),
    outline = Color(0xFF717975),
    outlineVariant = Color(0xFFC1C9C4),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FD0C5),
    onPrimary = Color(0xFF003731),
    primaryContainer = Color(0xFF22564E),
    onPrimaryContainer = Color(0xFFB9EBE1),
    secondary = Color(0xFFBCC9C3),
    onSecondary = Color(0xFF283430),
    secondaryContainer = Color(0xFF3A4A44),
    onSecondaryContainer = Color(0xFFD8E5DF),
    tertiary = Color(0xFFE3B87E),
    onTertiary = Color(0xFF452B00),
    tertiaryContainer = Color(0xFF5F4113),
    onTertiaryContainer = Color(0xFFFBDFB6),
    background = Color(0xFF141817),
    onBackground = Color(0xFFE1E4E1),
    surface = Color(0xFF1E2422),
    onSurface = Color(0xFFE1E4E1),
    surfaceVariant = Color(0xFF414945),
    surfaceContainerLowest = Color(0xFF0F1211),
    surfaceContainerLow = Color(0xFF191D1C),
    surfaceContainer = Color(0xFF1E2422),
    surfaceContainerHigh = Color(0xFF282E2C),
    surfaceContainerHighest = Color(0xFF333937),
    outline = Color(0xFF8B948F),
    outlineVariant = Color(0xFF414945),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

// Restrained radii: cards read as calm containers, not bubbles.
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

// Quiet hierarchy: bold only for headlines, medium for titles, normal for body.
private val AppTypography = Typography(
    headlineLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.25).sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.1.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.4.sp),
)

@Composable
fun MyPolarTheme(
    // Material You on Android 12+. Off by default so the brand palette is used.
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(LocalContext.current) else dynamicLightColorScheme(LocalContext.current)
        dark -> DarkColors
        else -> LightColors
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        shapes = AppShapes,
        typography = AppTypography,
        content = content,
    )
}