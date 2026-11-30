package com.kigtts.next.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kigtts.next.i18n.uiText
import com.kigtts.next.theme.FontWeightAxis
import com.kigtts.next.theme.LocalAppearanceFont
import com.kigtts.next.ui.components.MotionAlertDialog
import com.kigtts.next.ui.components.MotionTextButton
import com.kigtts.next.ui.components.dialogFeedbackClick
import com.kigtts.next.ui.settings.FontWeightControl

private val SubtitleWeightAxis = FontWeightAxis(100f, 400f, 900f)

@Composable internal fun SubtitleWeightDialog(weight: Int, change: (Int) -> Unit, dismiss: () -> Unit) {
    val preview = LocalAppearanceFont.current.apply(TextStyle(fontSize = 28.sp, lineHeight = 38.sp,
        fontWeight = FontWeight(SubtitleWeightAxis.clamp(weight))))
    MotionAlertDialog(onDismissRequest = dismiss, title = { Text(uiText("subtitle.font_weight")) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(uiText("appearance.preview.font") + "\nAa 123", Modifier.fillMaxWidth().testTag("subtitle-weight-preview"),
                style = preview)
            FontWeightControl(SubtitleWeightAxis, weight, step = 100, change = change)
        }
    }, confirmButton = { MotionTextButton(onClick = dialogFeedbackClick(dismiss)) { Text(uiText("action.done")) } })
}
