package com.jaswanth.panda.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class PandaSemanticColors(
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val emberAccent: Color,
    val emberSoft: Color
)

private val LightSemanticColors = PandaSemanticColors(
    successContainer = Color(0xFFE6F4EA),
    onSuccessContainer = Color(0xFF134E24),
    warningContainer = Color(0xFFFFF0DB),
    onWarningContainer = Color(0xFF4E2600),
    emberAccent = Color(0xFFFF8A00),
    emberSoft = Color(0xFFFFB45E)
)

private val DarkSemanticColors = PandaSemanticColors(
    successContainer = Color(0xFF1B3322),
    onSuccessContainer = Color(0xFFA5D6B2),
    warningContainer = Color(0xFF3D2408),
    onWarningContainer = Color(0xFFFFDCC4),
    emberAccent = Color(0xFFFF8A00),
    emberSoft = Color(0xFFFFB45E)
)

val LocalPandaSemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val PandaLightColorScheme = lightColorScheme(
    primary = Color(0xFF914C00),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFEDE3),
    onPrimaryContainer = Color(0xFF4E2600),
    secondary = Color(0xFF885200),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF4EFE8),
    onSecondaryContainer = Color(0xFF27180C),
    background = Color(0xFFFAF6F0),
    onBackground = Color(0xFF27180C),
    surface = Color(0xFFFAF6F0),
    onSurface = Color(0xFF27180C),
    surfaceVariant = Color(0xFFEBE4DC),
    onSurfaceVariant = Color(0xFF564334),
    surfaceContainerLow = Color(0xFFF4EFE8),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEBE4DC),
    outline = Color(0xFF8A7362),
    outlineVariant = Color(0xFFDDC1AE),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val PandaDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFF8A00),
    onPrimary = Color(0xFF2F1500),
    primaryContainer = Color(0xFF4E2600),
    onPrimaryContainer = Color(0xFFFFDCC4),
    secondary = Color(0xFFFFB45E),
    onSecondary = Color(0xFF2C1700),
    secondaryContainer = Color(0xFF2C241D),
    onSecondaryContainer = Color(0xFFF7F1E9),
    background = Color(0xFF15120F),
    onBackground = Color(0xFFF7F1E9),
    surface = Color(0xFF15120F),
    onSurface = Color(0xFFF7F1E9),
    surfaceVariant = Color(0xFF2C241D),
    onSurfaceVariant = Color(0xFFB8AEA6),
    surfaceContainerLow = Color(0xFF1B1612),
    surfaceContainer = Color(0xFF211B16),
    surfaceContainerHigh = Color(0xFF2C241D),
    outline = Color(0xFF6E655E),
    outlineVariant = Color(0xFF383029),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFF541414),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val PandaTypography = Typography(
    displayMedium = TextStyle(
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp,
        fontWeight = FontWeight.Bold
    ),
    headlineLarge = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
        fontWeight = FontWeight.SemiBold
    ),
    headlineSmall = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.1).sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        fontWeight = FontWeight.Medium
    )
)

private val PandaShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

object PandaTheme {
    val semantic: PandaSemanticColors
        @Composable
        get() = LocalPandaSemanticColors.current
}

@Composable
fun PandaEmberTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) PandaDarkColorScheme else PandaLightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalPandaSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PandaTypography,
            shapes = PandaShapes,
            content = content
        )
    }
}
