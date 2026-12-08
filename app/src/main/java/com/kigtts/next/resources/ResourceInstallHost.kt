package com.kigtts.next.resources

import com.kigtts.next.ui.components.ActionButton

import com.kigtts.next.i18n.uiText

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kigtts.next.state.AppViewModel
import com.kigtts.next.ui.components.*

@Composable fun ResourceInstallHost(model: AppViewModel) {
    val pending by model.resourceInstalls.prompt.collectAsState()
    val prompt = pending ?: return
    val archive = prompt.archive
    val expression = archive.manifest.resourceType == com.kigtts.plugin.api.ResourceType.EXPRESSION
    val missingVoice = model.resourceInstalls.missingVoice()
    MotionAlertDialog(onDismissRequest = model.resourceInstalls::dismiss,
        title = { Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (expression) uiText("expression.install_title") else if (missingVoice != null) uiText("resource.voice_engine_needed") else "添加${archive.manifest.resourceType.label}", Modifier.weight(1f))
            com.kigtts.next.ui.components.MaterialSymbols.vector(archive.manifest.resourceType.symbol)?.let { Icon(it, null, Modifier.size(24.dp)) }
        } }, text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(archive.manifest.name, style = MaterialTheme.typography.titleMedium)
            archive.author?.takeIf(String::isNotBlank)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Text(if (expression) uiText("expression.install_count", "count" to archive.count.toString())
                else if (missingVoice != null) uiText("resource.voice_market_download_hint", "name" to missingVoice.engineName.orEmpty())
                else "${archive.count} 项${archive.manifest.resourceType.label}")
            if (archive.manifest.resourceType == com.kigtts.plugin.api.ResourceType.QUICK_TEXT) Text(uiText("resource.quick_text_group"), style = MaterialTheme.typography.bodyMedium)
            prompt.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (prompt.busy) { Text(uiText("resource.adding")); LinearProgressIndicator(Modifier.fillMaxWidth()) }
        } }, confirmButton = { ActionButton(dialogFeedbackClick(model.resourceInstalls::confirm), enabled = !prompt.busy) {
            Text(if (expression) uiText(if (prompt.error != null) "camera.retry" else "expression.install_action")
                else if (missingVoice != null) uiText("resource.voice_open_market") else if (prompt.error != null) "重试" else "添加")
        } }, dismissButton = { TextButton(dialogFeedbackClick(model.resourceInstalls::dismiss)) { Text(if (expression) uiText(if (prompt.busy) "expression.install_background" else "action.cancel")
            else if (prompt.busy) "后台添加" else "取消") } })
}
