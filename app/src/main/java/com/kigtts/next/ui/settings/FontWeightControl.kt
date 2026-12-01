package com.kigtts.next.ui.settings

import com.kigtts.next.i18n.uiText

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import com.kigtts.next.theme.FontWeights
import com.kigtts.next.ui.components.DetentTrack
import com.kigtts.next.ui.components.rememberDragFeedback

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeightSlider(weights: FontWeights, weight: Int, anchor: Int,
    modifier: Modifier = Modifier, change: (Int) -> Unit) {
    val description = uiText("fonts.weight")
    val feedback = rememberDragFeedback()
    DisposableEffect(feedback) { onDispose { feedback.finish(cancelled = true) } }
    Slider(weight.toFloat(), { position ->
        val next = weights.snap(position, anchor)
        if (next != weight) { feedback.start(weight.toFloat()); feedback.move(next.toFloat()) }
        change(next)
    }, modifier.semantics { contentDescription = description; stateDescription = weight.toString() },
        valueRange = weights.min.toFloat()..weights.max.toFloat(), onValueChangeFinished = { feedback.finish() },
        track = { DetentTrack(it, anchor.toFloat()) })
}
