package com.kigtts.next.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

val LocalInkScreen = compositionLocalOf { false }

internal fun inkScreenColors(dark: Boolean) = (if (dark) darkColorScheme() else lightColorScheme()).let { base ->
    val paper = if (dark) Color.Black else Color.White
    val ink = if (dark) Color.White else Color.Black
    base.copy(
        primary = ink, onPrimary = paper, primaryContainer = paper, onPrimaryContainer = ink,
        inversePrimary = paper, secondary = ink, onSecondary = paper, secondaryContainer = paper,
        onSecondaryContainer = ink, tertiary = ink, onTertiary = paper, tertiaryContainer = paper,
        onTertiaryContainer = ink, background = paper, onBackground = ink, surface = paper, onSurface = ink,
        surfaceVariant = paper, onSurfaceVariant = ink, surfaceTint = paper, inverseSurface = ink,
        inverseOnSurface = paper, error = ink, onError = paper, errorContainer = paper, onErrorContainer = ink,
        outline = ink, outlineVariant = ink, scrim = Color.Black, surfaceBright = paper, surfaceDim = paper,
        surfaceContainerLowest = paper, surfaceContainerLow = paper, surfaceContainer = paper,
        surfaceContainerHigh = paper, surfaceContainerHighest = paper,
        primaryFixed = paper, primaryFixedDim = paper, onPrimaryFixed = ink, onPrimaryFixedVariant = ink,
        secondaryFixed = paper, secondaryFixedDim = paper, onSecondaryFixed = ink, onSecondaryFixedVariant = ink,
        tertiaryFixed = paper, tertiaryFixedDim = paper, onTertiaryFixed = ink, onTertiaryFixedVariant = ink,
    )
}

@Composable
internal fun Modifier.inkControl(shape: Shape, selected: Boolean = false): Modifier {
    val colors = MaterialTheme.colorScheme
    return background(colors.surface, shape).border(if (selected) 2.dp else 1.dp, colors.onSurface, shape)
}
