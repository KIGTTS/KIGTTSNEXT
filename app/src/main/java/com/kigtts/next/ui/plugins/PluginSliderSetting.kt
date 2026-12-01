package com.kigtts.next.ui.plugins

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import com.kigtts.engines.speechservice.SPEECH_RATE_SLIDER_ACTION
import com.kigtts.next.ui.components.DetentTrack
import com.kigtts.next.ui.components.snapSliderValue
import com.kigtts.plugin.api.PluginControl
import java.util.Locale
import kotlin.math.roundToInt

/** Same native slider in dialogs and cards. Inline pages commit at release, avoiding busy flicker. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun PluginSliderSetting(control: PluginControl.Slider, modifier: Modifier = Modifier, enabled: Boolean = true,
    continuous: Boolean = true, change: (String) -> Unit) {
    if (control.actionId == com.kigtts.next.audio.SPEECH_GAIN_ACTION) {
        SpeechGainSlider(control, modifier, enabled, continuous, change)
        return
    }
    val min = control.min.takeIf(Float::isFinite) ?: 0f
    val max = control.max.takeIf { it.isFinite() && it > min } ?: (min + 1f)
    val range = min..max
    val anchor = 1f.takeIf { control.actionId == SPEECH_RATE_SLIDER_ACTION }
    val haptic = LocalHapticFeedback.current
    var value by remember(control.actionId, control.value) {
        mutableFloatStateOf(control.value.takeIf(Float::isFinite)?.coerceIn(min, max) ?: min)
    }
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(control.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            val label = if (value == value.roundToInt().toFloat()) value.roundToInt().toString()
                else "%.2f".format(Locale.ROOT, value).trimEnd('0').trimEnd('.')
            Text(label + control.suffix, style = MaterialTheme.typography.labelLarge)
        }
        Slider(value, { raw ->
            val next = anchor?.let { snapSliderValue(raw, range, it) } ?: raw
            if (next == anchor && value != anchor) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            value = next
            if (continuous) change(next.toString())
        }, valueRange = range, enabled = enabled,
            steps = control.steps.coerceIn(0, 1000), onValueChangeFinished = { change(value.toString()) },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = control.title }, track = {
                if (anchor == null) SliderDefaults.Track(it, enabled = enabled) else DetentTrack(it, anchor, enabled = enabled)
            })
    }
}
