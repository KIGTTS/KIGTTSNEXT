package com.kigtts.next.ui.home

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.kigtts.next.i18n.uiText
import com.kigtts.next.state.SubtitleAppearance
import com.kigtts.next.state.adjustableWeight
import com.kigtts.next.theme.FontWeights
import com.kigtts.next.theme.ThemeSettings
import com.kigtts.next.theme.rememberSubtitleTypeface
import com.kigtts.next.ui.settings.WeightSelectionDialog

@Composable
internal fun SubtitleWeightDialog(theme: ThemeSettings, subtitle: SubtitleAppearance, choices: FontWeights,
    change: (Int?) -> Unit, dismiss: () -> Unit) {
    val anchor = choices.resolve(theme.fontWeight)
    var draft by remember(theme.font, choices) { mutableStateOf(subtitle.customWeight?.let(choices::resolve)) }
    val preview = subtitle.copy(customWeight = draft)
    val weight = preview.adjustableWeight(choices, theme.fontWeight)
    val font = rememberSubtitleTypeface(theme, preview)
    WeightSelectionDialog(uiText("subtitle.adjust_weight"), choices, weight, anchor,
        uiText(if (draft == null) "subtitle.weight_theme" else "subtitle.weight_custom"), uiText("subtitle.weight_reset"),
        draft != null, uiText("subtitle.weight_preview"), font::apply, Modifier.testTag("subtitle-weight-dialog"),
        "subtitle-weight-reset", "subtitle-weight-preview", change = { draft = it.takeUnless { it == anchor } },
        confirm = { change(draft); dismiss() }, dismiss = dismiss)
}
