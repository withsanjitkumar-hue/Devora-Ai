package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DevoraDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = NavyElevated,
    onPrimaryContainer = CrispWhite,
    secondary = NeonPurple,
    onSecondary = CrispWhite,
    secondaryContainer = VioletGlow,
    onSecondaryContainer = SoftLavender,
    tertiary = ElectricBlue,
    onTertiary = CrispWhite,
    background = ObsidianVoid,
    onBackground = CrispWhite,
    surface = DeepNavy,
    onSurface = CrispWhite,
    surfaceVariant = NavySurface,
    onSurfaceVariant = MutedSlate,
    outline = GlassBorderLight,
    outlineVariant = SubtleDivider,
    error = ErrorCoral,
    onError = ObsidianVoid
)

private val DevoraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun DevoraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DevoraDarkColorScheme,
        typography = DevoraTypography,
        shapes = DevoraShapes,
        content = content
    )
}
