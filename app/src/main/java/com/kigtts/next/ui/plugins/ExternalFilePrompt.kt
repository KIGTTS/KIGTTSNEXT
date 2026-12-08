package com.kigtts.next.ui.plugins

import com.kigtts.next.ui.components.TonalActionButton

import com.kigtts.next.i18n.uiText

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kigtts.next.state.*
import com.kigtts.next.ui.components.*
import com.kigtts.next.plugins.control.STORE_ID

@Composable
internal fun ExternalFilePrompt(model: AppViewModel) {
    val coordinator = model.externalFiles
    val prompt by coordinator.prompt.collectAsStateWithLifecycle()
    val voicePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(coordinator::voicePicked) }
    LaunchedEffect(coordinator) {
        coordinator.chooseVoiceRequests.collect { voicePicker.launch(arrayOf("*/*")) }
    }
    val current = prompt ?: return
    if (current.browsingEngine) {
        val navigation by model.state.collectAsStateWithLifecycle()
        val inMarket = (navigation.destination as? Destination.PluginPage)?.pluginId == STORE_ID
        LaunchedEffect(inMarket) { if (!inMarket) coordinator.returnFromEngineMarket() }
        return
    }
    current.candidate?.let { candidate ->
        LocalPackageInstaller(model, candidate, coordinator::dismiss)
        return
    }
    MotionAlertDialog(onDismissRequest = { if (!current.busy) coordinator.dismiss() },
        title = { Text(when {
            current.busy -> "正在准备"
            current.missing.isNotEmpty() -> uiText("resource.voice_engine_needed")
            current.kind == ExternalFileType.EXPRESSION -> uiText("expression.import")
            current.kind.isVoice -> "导入语音包"
            current.kind == ExternalFileType.UNKNOWN -> "无法打开文件"
            else -> "导入备份"
        }) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(current.name)
            if (current.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            else if (current.missing.isNotEmpty()) {
                Text(when (current.engineAction) {
                    VoiceImportAction.INSTALL -> uiText("resource.voice_market_hint", "name" to current.kind.engineName.orEmpty())
                    VoiceImportAction.ENABLE -> "请先启用${current.kind.engineName}，再导入这个语音包。"
                    null -> "未能加载${current.missing.joinToString("、")}，请在插件管理中检查。"
                })
            }
            current.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        } },
        confirmButton = {
            if (!current.busy && current.kind != ExternalFileType.UNKNOWN && (current.missing.isEmpty() || current.engineAction != null)) {
                val label = when (current.engineAction) {
                    VoiceImportAction.INSTALL -> uiText("resource.voice_open_market")
                    VoiceImportAction.ENABLE -> "启用引擎"
                    null -> if (current.kind == ExternalFileType.EXPRESSION) uiText("expression.install_action") else if (current.error != null) "重试" else if (current.kind.isVoice) "导入" else "继续"
                }
                TonalActionButton(onClick = dialogFeedbackClick {
                    when (current.engineAction) {
                        VoiceImportAction.INSTALL -> coordinator.openEngineMarket()
                        VoiceImportAction.ENABLE -> coordinator.enableEngine()
                        null -> coordinator.confirm()
                    }
                }) { Text(label) }
            }
        },
        dismissButton = { if (!current.busy) TextButton(onClick = dialogFeedbackClick(coordinator::dismiss)) {
            Text(if (current.kind == ExternalFileType.UNKNOWN) uiText("action.close") else uiText("action.cancel"))
        } })
}
