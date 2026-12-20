package com.kigtts.next.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kigtts.next.i18n.uiText
import com.kigtts.next.state.QuickPageKeysPreference
import com.kigtts.next.ui.components.*

@Composable
internal fun QuickPageKeysPrompt(preference: QuickPageKeysPreference) {
    val show by preference.prompt.collectAsStateWithLifecycle()
    if (!show) return
    var never by rememberSaveable { mutableStateOf(false) }
    fun finish(enable: Boolean) = preference.answer(enable, never)
    MotionAlertDialog(onDismissRequest = { finish(false) },
        title = { Text(uiText("feedback.page_keys.prompt")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(uiText("feedback.page_keys.explain"))
                Row(Modifier.fillMaxWidth().toggleable(never, role = Role.Checkbox,
                    onValueChange = feedbackChange { never = it }), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(never, null)
                    Spacer(Modifier.width(8.dp))
                    Text(uiText("theme.skip_prompt"))
                }
            }
        },
        confirmButton = { TextButton(dialogFeedbackClick { finish(true) }) { Text(uiText("action.enable")) } },
        dismissButton = { TextButton(dialogFeedbackClick { finish(false) }) { Text(uiText("quick.not_now")) } })
}
