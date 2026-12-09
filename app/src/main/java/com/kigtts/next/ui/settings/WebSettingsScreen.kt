package com.kigtts.next.ui.settings

import android.util.Log
import com.kigtts.next.i18n.uiText

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.kigtts.next.ui.components.MotionAlertDialog
import com.kigtts.next.ui.components.dialogFeedbackClick
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.kigtts.next.media.WebBrowsingData
import com.kigtts.next.ui.navigation.LocalPageActive
import kotlinx.coroutines.launch

@Composable
fun WebSettingsScreen() {
    val clear = rememberWebDataClearAction()
    SettingsLayout {
        SettingsGroup(uiText("web.data")) {
            SettingItem(uiText("web.clear_data"), clear.summary, Icons.Default.DeleteSweep,
                SettingPosition.SINGLE, Modifier.testTag("clear-web-data"), onClick = clear.request, enabled = !clear.running)
        }
    }
}

internal data class WebDataClearAction(val request: () -> Unit, val running: Boolean, val summary: String)

@Composable
internal fun rememberWebDataClearAction(): WebDataClearAction {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirming by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Boolean?>(null) }
    if (confirming && LocalPageActive.current) MotionAlertDialog(onDismissRequest = { confirming = false }, title = { Text(uiText("web.data_confirm")) },
        text = { Text(uiText("web.data_notice")) }, confirmButton = {
            TextButton(dialogFeedbackClick {
                confirming = false
                clearing = true
                scope.launch {
                    result = runCatching { WebBrowsingData.clear(context) }
                        .onFailure { Log.w("KigttsWebData", "Could not clear all web data", it) }.isSuccess
                    clearing = false
                }
            }, Modifier.testTag("confirm-clear-web-data")) { Text(uiText("web.clear")) }
        }, dismissButton = { TextButton(dialogFeedbackClick { confirming = false }, Modifier.testTag("cancel-clear-web-data")) { Text(uiText("action.cancel")) } })
    val summary = when {
        clearing -> uiText("web.data_clearing")
        result == true -> uiText("web.data_cleared")
        result == false -> uiText("web.data_failed")
        else -> uiText("web.data_hint")
    }
    return WebDataClearAction({ if (!clearing) confirming = true }, clearing, summary)
}
