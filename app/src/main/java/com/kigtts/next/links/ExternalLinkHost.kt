package com.kigtts.next.links

import com.kigtts.next.ui.components.ActionButton

import com.kigtts.next.i18n.uiText

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kigtts.next.state.AppViewModel
import com.kigtts.next.ui.components.*

@Composable fun ExternalLinkHost(model: AppViewModel) {
    val pending by model.externalLinks.pending.collectAsState()
    val link = pending ?: return
    val context = LocalContext.current
    val color = MaterialTheme.colorScheme.surface.toArgb()
    var browserFailed by remember(link) { mutableStateOf(false) }
    if (browserFailed) {
        val url = requireNotNull(link.url)
        MotionAlertDialog(onDismissRequest = model.externalLinks::dismiss,
            title = { Text(uiText("link.browser_failed")) },
            text = { Text(url, maxLines = 5, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
            confirmButton = { ActionButton(dialogFeedbackClick {
                context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("URL", url))
                model.externalLinks.dismiss()
            }) { Text(uiText("action.copy")) } },
            dismissButton = { TextButton(dialogFeedbackClick(model.externalLinks::dismiss)) { Text(uiText("action.close")) } })
        return
    }
    fun open() {
        try {
            model.externalLinks.perform(link)
            if (link.mode == WebOpenMode.CUSTOM_TAB && !openBrowser(context, requireNotNull(link.url), color)) {
                browserFailed = true
                return
            }
        } catch (_: Exception) { model.message(model.hostCopy("link.open_failed")) }
        model.externalLinks.dismiss()
    }
    if (link.trusted && !link.add) { LaunchedEffect(link) { open() }; return }
    MotionAlertDialog(onDismissRequest = model.externalLinks::dismiss,
        title = { Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(uiText(if (link.add) "link.add_prompt" else if (link.url != null) "link.external_prompt" else "link.quick_prompt"), Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(24.dp))
        } }, text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (link.title.isNotBlank()) Text(link.title, style = MaterialTheme.typography.titleMedium)
            Text(link.url ?: link.text.take(500))
            if (link.url != null && !link.trusted) Text(uiText("link.third_party"), style = MaterialTheme.typography.bodyMedium)
        } }, confirmButton = { ActionButton(dialogFeedbackClick(::open)) { Text(uiText(if (link.add) "link.add_open" else "link.continue")) } },
        dismissButton = { TextButton(dialogFeedbackClick(model.externalLinks::dismiss)) { Text(uiText("action.cancel")) } })
}
