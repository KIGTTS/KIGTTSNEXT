package com.kigtts.next.ui.home

import com.kigtts.next.i18n.rememberUiCopy

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.kigtts.next.ui.components.*

@Composable
fun ResizableTopPanel(
    height: Float, maximum: Float, resize: (Float) -> Unit, modifier: Modifier = Modifier,
    singleLine: Boolean = false, availableHeight: () -> Float = { maximum },
    horizontal: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    color: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    controls: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit,
) {
    val copy = rememberUiCopy()
    val density = LocalDensity.current.density
    val latestHeight by rememberUpdatedState(height)
    val latestResize by rememberUpdatedState(resize)
    val dragging = remember { mutableStateOf(false) }
    val pressed = remember { mutableStateOf(false) }
    val localHeight = remember { mutableFloatStateOf(height) }
    val feedback = rememberDragFeedback()
    val latestFeedback by rememberUpdatedState(feedback)
    val minimum = if (singleLine) LISTENING_COMPACT_HEIGHT else 112f
    val current = remember(maximum, singleLine, availableHeight) { derivedStateOf {
        if (singleLine) LISTENING_COMPACT_HEIGHT else
            (if (dragging.value) localHeight.floatValue else latestHeight).coerceIn(112f, minOf(maximum, availableHeight().coerceAtLeast(112f)))
    } }
    val latestCurrent by rememberUpdatedState(current)
    val gestures = remember(maximum, minimum, density, horizontal) { Modifier.pointerInput(Unit) {
        topHandleGestures(
            press = { pressed.value = true; latestFeedback.start(latestCurrent.value) },
            release = { pressed.value = false; latestFeedback.finish(cancelled = true) },
            start = { localHeight.floatValue = latestCurrent.value; dragging.value = true },
            end = { latestResize(localHeight.floatValue); dragging.value = false; latestFeedback.finish() },
            cancel = { dragging.value = false; latestFeedback.finish(cancelled = true) },
            move = { delta ->
                localHeight.floatValue = (localHeight.floatValue + delta / density).coerceIn(minimum, maximum)
                latestFeedback.move(localHeight.floatValue)
            }, horizontal = horizontal)
    } }
    val card: @Composable () -> Unit = {
        val border = if (com.kigtts.next.theme.LocalInkScreen.current)
            androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface) else null
        Surface((if (horizontal) Modifier.fillMaxHeight().widthFrom { current.value } else Modifier.fillMaxWidth().heightFrom { current.value })
            .testTag("listening-card"), color = color, border = border,
            shape = homeCardShape(if (horizontal) CornerNeighbors(end = true) else CornerNeighbors(below = true))) {
            Column {
                Column(Modifier.weight(1f).fillMaxWidth().padding(contentPadding).clipToBounds(), content = content)
                if (!singleLine) Box(Modifier.fillMaxWidth().padding(horizontal = subtitleControlsInset)
                    .padding(bottom = subtitleControlsInset)) { controls() }
            }
        }
    }
    val handle: @Composable () -> Unit = {
        Box((if (horizontal) Modifier.fillMaxHeight().width(LISTENING_HANDLE_GAP.dp) else Modifier.fillMaxWidth().height(LISTENING_HANDLE_GAP.dp))
            .testTag("top-panel-resize").semantics {
            contentDescription = if (horizontal) copy("listening.resize_width") else copy("listening.resize_height")
            progressBarRangeInfo = ProgressBarRangeInfo(current.value, minimum..maximum)
            setProgress { latestResize(it.coerceIn(minimum, maximum)); true }
        }.then(gestures), contentAlignment = Alignment.Center) {
            PanelDragIndicator(pressed.value || dragging.value, "listening-drag-indicator", vertical = horizontal)
        }
    }
    if (horizontal) Row(modifier) { card(); handle() } else Column(modifier) { card(); handle() }
}
