package com.kigtts.next.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kigtts.next.theme.*
import com.kigtts.next.ui.components.*
import com.kigtts.next.i18n.uiText

@Composable internal fun FontWeightDialog(key: String?, name: String, weights: FontWeights, weight: Int,
    bold: Boolean, dismiss: () -> Unit, confirm: (Int) -> Unit) {
    var draft by remember(key, weights) { mutableIntStateOf(weights.resolve(weight)) }
    val face = rememberAppearanceFont(key, draft, bold)
    WeightSelectionDialog(name, weights, draft, weights.default,
        uiText(if (draft == weights.default) "fonts.weight_default" else "subtitle.weight_custom"),
        uiText("camera.reset_default"), draft != weights.default, uiText("fonts.weight_preview"), face::apply,
        Modifier.testTag("font-weight-control"), "font-weight-reset", "font-weight-preview",
        change = { draft = it }, confirm = { confirm(draft) }, dismiss = dismiss)
}

@Composable
internal fun WeightSelectionDialog(title: String, weights: FontWeights, weight: Int, anchor: Int,
    summary: String, resetLabel: String, canReset: Boolean, previewLabel: String, previewStyle: (TextStyle) -> TextStyle,
    modifier: Modifier, resetTag: String, previewTag: String, change: (Int) -> Unit, confirm: () -> Unit, dismiss: () -> Unit) {
    MotionAlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SettingItem(uiText("fonts.weight"), summary, MaterialSymbols.vector("tune"), SettingPosition.FIRST,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(weight.toString(), style = MaterialTheme.typography.labelLarge)
                        IconButton(feedbackClick { change(anchor) }, Modifier.testTag(resetTag), enabled = canReset) {
                            Icon(Icons.Default.RestartAlt, resetLabel)
                        }
                    }
                }) {
                WeightSlider(weights, weight, anchor, Modifier.fillMaxWidth(), change)
            }
            SettingItem(previewLabel, "", null, SettingPosition.LAST) {
                Text(uiText("appearance.preview.font") + " · Aa 123", Modifier.fillMaxWidth().testTag(previewTag),
                    style = previewStyle(TextStyle(fontSize = 26.sp, lineHeight = 34.sp)))
            }
        }
    }, confirmButton = { MotionTextButton(onClick = dialogFeedbackClick(confirm)) { Text(uiText("action.done")) } },
        dismissButton = { MotionTextButton(onClick = dialogFeedbackClick(dismiss)) { Text(uiText("action.cancel")) } })
}
