package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val EcoLightColorScheme = lightColorScheme(
    primary = PiezoCyan,
    onPrimary = Color.White,
    primaryContainer = PiezoCyanDim,
    onPrimaryContainer = TextPrimary,
    secondary = SolarAmber,
    onSecondary = Color.White,
    secondaryContainer = SolarAmberDim,
    onSecondaryContainer = TextPrimary,
    tertiary = BatteryEmerald,
    onTertiary = Color.White,
    tertiaryContainer = BatteryEmeraldDim,
    onTertiaryContainer = TextPrimary,
    error = StatusCritical,
    onError = Color.White,
    errorContainer = StatusCriticalDim,
    onErrorContainer = StatusCritical,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = SlateSurface,
    surfaceContainerLow = ObsidianBg,
    surfaceContainer = SlateSurfaceElevated,
    surfaceContainerHigh = SlateSurfaceHighest,
    surfaceContainerHighest = SlateBorder,
    outline = SlateBorder,
    outlineVariant = SlateBorderBright
)

val TelemetryShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PiezoSolarBusTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = EcoLightColorScheme,
        typography = Typography,
        shapes = TelemetryShapes,
        content = content
    )
}

