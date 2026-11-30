package com.kigtts.next.ui.home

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
import com.kigtts.next.i18n.uiText
import com.kigtts.next.state.SubtitleAppearance
import com.kigtts.next.state.adjustableWeight
import com.kigtts.next.theme.FontWeights
import com.kigtts.next.theme.ThemeSettings
import com.kigtts.next.theme.rememberSubtitleTypeface
import com.kigtts.next.ui.components.*
import com.kigtts.next.ui.settings.SettingItem
import com.kigtts.next.ui.settings.SettingPosition
import com.kigtts.next.ui.settings.WeightSlider

@Composable
internal fun SubtitleWeightDialog(theme: ThemeSettings, subtitle: SubtitleAppearance, choices: FontWeights,
    change: (Int?) -> Unit, dismiss: () -> Unit) {
    val anchor = choices.resolve(theme.fontWeight)
    var draft by remember(theme.font, choices) {
        mutableStateOf(subtitle.customWeight ?: if (subtitle.bold) choices.max else null)
    }
    val preview = subtitle.copy(bold = false, customWeight = draft)
    val weight = preview.adjustableWeight(choices, theme.fontWeight)
    val font = rememberSubtitleTypeface(theme, preview)
    MotionAlertDialog(onDismissRequest = dismiss, title = { Text(uiText("subtitle.adjust_weight")) }, text = {
        Column(Modifier.testTag("subtitle-weight-dialog"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SettingItem(uiText("fonts.weight"), uiText(if (draft == null) "subtitle.weight_theme" else "subtitle.weight_custom"),
                MaterialSymbols.vector("format_bold"), SettingPosition.FIRST) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    WeightSlider(choices, weight, anchor, Modifier.weight(1f)) {
                        draft = it.takeUnless { it == anchor }
                    }
                    IconButton(feedbackClick { draft = null }, Modifier.testTag("subtitle-weight-reset"), enabled = draft != null) {
                        Icon(Icons.Default.RestartAlt, uiText("subtitle.weight_reset"))
                    }
                }
            }
            SettingItem(uiText("subtitle.weight_preview"), "", null, SettingPosition.LAST) {
                Text(uiText("appearance.preview.font") + " · Aa 123", Modifier.fillMaxWidth().testTag("subtitle-weight-preview"),
                    style = font.apply(TextStyle(fontSize = 26.sp, lineHeight = 34.sp)))
            }
        }
    }, confirmButton = { MotionTextButton(onClick = dialogFeedbackClick { change(draft); dismiss() }) { Text(uiText("action.done")) } },
        dismissButton = { MotionTextButton(onClick = dialogFeedbackClick(dismiss)) { Text(uiText("action.cancel")) } })
}
