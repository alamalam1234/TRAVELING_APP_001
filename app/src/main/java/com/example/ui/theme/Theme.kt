package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MonolithDarkColorScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = ObsidianVoid,
    primaryContainer = SlateClay,
    onPrimaryContainer = PureWhite,
    secondary = SilverInk,
    onSecondary = ObsidianVoid,
    secondaryContainer = GraphiteClay,
    onSecondaryContainer = ChalkInk,
    tertiary = ChalkInk,
    onTertiary = ObsidianVoid,
    tertiaryContainer = BasaltClay,
    onTertiaryContainer = SilverInk,
    background = ObsidianVoid,
    onBackground = ChalkInk,
    surface = BasaltClay,
    onSurface = ChalkInk,
    surfaceVariant = GraphiteClay,
    onSurfaceVariant = SilverInk,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = CarbonDepth,
    surfaceContainer = BasaltClay,
    surfaceContainerHigh = GraphiteClay,
    surfaceContainerHighest = SlateClay,
    outline = HairlineBorder,
    outlineVariant = SubtleDivider,
    error = PureWhite,
    onError = ObsidianVoid,
    errorContainer = SlateClay,
    onErrorContainer = PureWhite,
    inverseSurface = PureWhite,
    inverseOnSurface = ObsidianVoid,
    inversePrimary = ObsidianVoid
)

val MonolithShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MonolithTripsTheme(
    content: @Composable () -> Unit
) {
    // Strictly monochrome dark mode per user design specification (zero color mixing)
    MaterialTheme(
        colorScheme = MonolithDarkColorScheme,
        typography = MonolithTypography,
        shapes = MonolithShapes,
        content = content
    )
}
