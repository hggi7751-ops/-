package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkTelemetryColorScheme = darkColorScheme(
    primary = SignalCyan,
    onPrimary = MidnightNavy,
    primaryContainer = SignalCyanContainer,
    onPrimaryContainer = SignalCyan,
    secondary = SignalEmerald,
    onSecondary = MidnightNavy,
    secondaryContainer = SignalEmeraldContainer,
    onSecondaryContainer = SignalEmerald,
    tertiary = SignalAmber,
    onTertiary = MidnightNavy,
    tertiaryContainer = SignalAmberContainer,
    onTertiaryContainer = SignalAmber,
    error = SignalCoral,
    onError = Color.White,
    errorContainer = SignalCoralContainer,
    onErrorContainer = SignalCoral,
    background = MidnightNavy,
    onBackground = Color(0xFFF0F4FC),
    surface = DeepSlateSurface,
    onSurface = Color(0xFFF0F4FC),
    surfaceVariant = ElevatedNavyCard,
    onSurfaceVariant = Color(0xFFA3B4D0),
    outline = SubtleBorderNavy,
    outlineVariant = Color(0xFF1C2B47)
)

private val LightTelemetryColorScheme = lightColorScheme(
    primary = SignalCyanDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD0F4FF),
    onPrimaryContainer = Color(0xFF003542),
    secondary = SignalEmeraldDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC8F7DD),
    onSecondaryContainer = Color(0xFF003919),
    tertiary = SignalAmberDark,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFECB3),
    onTertiaryContainer = Color(0xFF3E2700),
    error = SignalCoralDark,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = DaylightCanvas,
    onBackground = DeepNavyInk,
    surface = DaylightSurface,
    onSurface = DeepNavyInk,
    surfaceVariant = DaylightCardVariant,
    onSurfaceVariant = SlateSecondaryInk,
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun WifiOptimizerTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkTelemetryColorScheme else LightTelemetryColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
