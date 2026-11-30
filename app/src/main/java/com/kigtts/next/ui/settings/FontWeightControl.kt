package com.kigtts.next.ui.settings

import com.kigtts.next.i18n.uiText

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Canvas
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.kigtts.next.theme.FontWeights
import com.kigtts.next.ui.components.feedbackClick
import com.kigtts.next.ui.components.rememberDragFeedback

@Composable internal fun FontWeightControl(weights: FontWeights, weight: Int, change: (Int) -> Unit) {
    val selected = weights.resolve(weight)
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(16.dp).testTag("font-weight-control")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(uiText("fonts.weight"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text(selected.toString(), style = MaterialTheme.typography.labelLarge)
                TextButton(feedbackClick { change(weights.default) }, enabled = selected != weights.default) { Text(uiText("camera.reset_default")) }
            }
            WeightSlider(weights, selected, weights.default, Modifier.fillMaxWidth(), change)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(uiText("fonts.light"), style = MaterialTheme.typography.labelMedium)
                Text(uiText("fonts.heavy"), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
internal fun WeightSlider(weights: FontWeights, weight: Int, anchor: Int,
    modifier: Modifier = Modifier, change: (Int) -> Unit) {
    val description = uiText("fonts.weight")
    val feedback = rememberDragFeedback()
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
    val fraction = (anchor - weights.min).toFloat() / (weights.max - weights.min)
    DisposableEffect(feedback) { onDispose { feedback.finish(cancelled = true) } }
    Box(modifier) {
        Slider(weight.toFloat(), { position ->
            val next = weights.snap(position, anchor)
            if (next != weight) { feedback.start(weight.toFloat()); feedback.move(next.toFloat()) }
            change(next)
        }, Modifier.fillMaxWidth().semantics { contentDescription = description; stateDescription = weight.toString() },
            valueRange = weights.min.toFloat()..weights.max.toFloat(), onValueChangeFinished = { feedback.finish() })
        Canvas(Modifier.matchParentSize()) {
            val inset = 8.dp.toPx()
            val x = inset + (size.width - inset * 2) * fraction
            val y = size.height / 2f
            drawCircle(tickColor, 2.dp.toPx(), Offset(x, y + 9.dp.toPx()))
        }
    }
}
