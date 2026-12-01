package com.kigtts.next.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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
    MotionAlertDialog(onDismissRequest = dismiss, title = { Text(name) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(uiText("appearance.preview.font") + "\nAa 123", Modifier.fillMaxWidth(),
                style = face.apply(TextStyle(fontSize = 28.sp, lineHeight = 38.sp)))
            FontWeightControl(weights, draft) { draft = it }
        }
    }, confirmButton = { MotionTextButton(onClick = dialogFeedbackClick { confirm(draft) }) { Text(uiText("action.done")) } },
        dismissButton = { MotionTextButton(onClick = dialogFeedbackClick(dismiss)) { Text(uiText("action.cancel")) } })
}
