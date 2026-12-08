package com.kigtts.next.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import com.kigtts.next.theme.LocalInkScreen
import com.kigtts.next.theme.inkControl
import kotlin.math.abs

internal fun snapSliderValue(value: Float, range: ClosedFloatingPointRange<Float>, anchor: Float): Float =
    if (anchor in range && abs(value - anchor) <= (range.endInclusive - range.start) * .02f) anchor else value

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetentSlider(value: Float, change: (Float) -> Unit, range: ClosedFloatingPointRange<Float>, anchor: Float,
    modifier: Modifier = Modifier, onValueChangeFinished: (() -> Unit)? = null) {
    Slider(value, { change(snapSliderValue(it, range, anchor)) }, modifier, valueRange = range,
        onValueChangeFinished = onValueChangeFinished, track = { DetentTrack(it, anchor) })
}

/** A single detent on a continuous Material track, with the same marker as a discrete tick. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DetentTrack(state: SliderState, anchor: Float, modifier: Modifier = Modifier,
    enabled: Boolean = true, colors: SliderColors = SliderDefaults.colors(), trackCornerSize: Dp = Dp.Unspecified) {
    val ink = LocalInkScreen.current
    val scheme = MaterialTheme.colorScheme
    val trackColors = if (ink) SliderDefaults.colors(
        activeTrackColor = scheme.onSurface, inactiveTrackColor = scheme.surface,
        activeTickColor = scheme.surface, inactiveTickColor = scheme.onSurface,
        disabledActiveTrackColor = scheme.onSurface, disabledInactiveTrackColor = scheme.surface,
        disabledActiveTickColor = scheme.surface, disabledInactiveTickColor = scheme.onSurface,
    ) else colors
    val outline = if (ink) modifier.inkControl(CircleShape) else modifier
    SliderDefaults.Track(state, trackCornerSize = trackCornerSize, enabled = enabled, colors = trackColors,
        modifier = outline.drawWithContent {
            drawContent()
            val range = state.valueRange
            val span = range.endInclusive - range.start
            if (span <= 0f || anchor !in range || anchor == range.endInclusive) return@drawWithContent
            val tick = SliderDefaults.TickSize
            if (size.width < tick.toPx() * 2 || abs(state.value - anchor) / span * size.width < 9.dp.toPx()) return@drawWithContent
            val fraction = (anchor - range.start) / span
            val position = if (layoutDirection == LayoutDirection.Rtl) 1f - fraction else fraction
            val inset = tick.toPx()
            val x = (position * size.width).coerceIn(inset, size.width - inset)
            val active = anchor < state.value
            val color = if (enabled) {
                if (active) trackColors.activeTickColor else trackColors.inactiveTickColor
            } else {
                if (active) trackColors.disabledActiveTickColor else trackColors.disabledInactiveTickColor
            }
            with(SliderDefaults) { drawStopIndicator(Offset(x, center.y), tick, color) }
        })
}
