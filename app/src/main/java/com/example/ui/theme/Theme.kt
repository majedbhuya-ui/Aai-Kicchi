package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AaiKicchiColorScheme = darkColorScheme(
    primary = CngGreenPrimary,
    onPrimary = CrispWhite,
    primaryContainer = CngGreenDark,
    onPrimaryContainer = GoldenYellowLight,
    secondary = GoldenYellow,
    onSecondary = DeepCharcoal,
    secondaryContainer = SurfaceElevated,
    onSecondaryContainer = GoldenYellow,
    tertiary = CngGreenVibrant,
    onTertiary = DeepCharcoal,
    background = DeepCharcoal,
    onBackground = CrispWhite,
    surface = SurfaceDark,
    onSurface = CrispWhite,
    surfaceVariant = SurfaceContainer,
    onSurfaceVariant = MutedMint,
    outline = SurfaceOutline,
    error = BrakeRed,
    onError = CrispWhite,
)

private val AaiKicchiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun AaiKicchiTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = AaiKicchiColorScheme,
        typography = AaiKicchiTypography,
        shapes = AaiKicchiShapes,
        content = content,
    )
}
