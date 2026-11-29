package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FlipLiteAmoledColorScheme = darkColorScheme(
    primary = ElectricMint,
    onPrimary = ElectricMintDark,
    primaryContainer = ElectricMintContainer,
    onPrimaryContainer = OnElectricMintContainer,
    secondary = IceCyan,
    onSecondary = AmoledBlack,
    secondaryContainer = IceCyanContainer,
    onSecondaryContainer = OnIceCyanContainer,
    tertiary = CrispWhite,
    onTertiary = AmoledBlack,
    background = AmoledBlack,
    onBackground = CrispWhite,
    surface = ObsidianSurface,
    onSurface = CrispWhite,
    surfaceVariant = GraphiteSurfaceVariant,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = GraphiteSurfaceVariant,
    surfaceContainerHigh = GraphiteContainerHigh,
    outline = HairlineBorderStrong,
    outlineVariant = HairlineBorder,
    error = CoralError,
    onError = AmoledBlack,
    errorContainer = CoralErrorContainer,
    onErrorContainer = OnCoralErrorContainer,
)

private val FlipLiteShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FlipLiteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FlipLiteAmoledColorScheme,
        typography = FlipLiteTypography,
        shapes = FlipLiteShapes,
        content = content,
    )
}
