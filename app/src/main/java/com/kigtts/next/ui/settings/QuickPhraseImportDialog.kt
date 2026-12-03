package com.kigtts.next.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kigtts.next.i18n.uiText
import com.kigtts.next.legacy.LegacyContent
import com.kigtts.next.state.AppViewModel
import com.kigtts.next.state.CategoryIcon
import com.kigtts.next.ui.components.MotionAlertDialog
import com.kigtts.next.ui.components.dialogFeedbackClick
import com.kigtts.next.ui.components.feedbackChange
import com.kigtts.next.ui.components.feedbackClick
import com.kigtts.next.ui.home.vector
import com.kigtts.next.ui.plugins.settingPosition
import com.kigtts.plugin.api.QuickCardKind
import com.kigtts.plugin.api.QuickEntry
import com.kigtts.plugin.api.QuickGroup

@Composable
internal fun QuickPhraseImportHost(model: AppViewModel) {
    val native = model.quickTextBackup
    val archived by native.pendingImport.collectAsStateWithLifecycle()
    val original = model.legacyImports
    val legacy by original.preview.collectAsStateWithLifecycle()
    val selection = archived
    if (selection != null) {
        val busy by native.importBusy.collectAsStateWithLifecycle()
        key(selection.path) {
            QuickPhraseImportDialog(selection.groups, selection.entries, busy, native::cancelImport, native::confirmImport)
        }
    } else legacy?.takeIf(LegacyContent::quickPhrasePackage)?.let { preview ->
        val busy by original.busy.collectAsStateWithLifecycle()
        val groups = remember(preview) { preview.groups.map { group ->
            val icon = runCatching { CategoryIcon.symbol(group.icon) }.getOrDefault(CategoryIcon.LIST)
            QuickGroup(group.id, group.title, icon.name)
        } }
        val entries = remember(preview) { preview.groups.flatMap { group ->
            group.items.map { item -> QuickEntry(item.id, group.id, item.text) }
        } }
        QuickPhraseImportDialog(groups, entries, busy, original::cancel, original::confirm)
    }
}

@Composable
internal fun QuickPhraseImportDialog(groups: List<QuickGroup>, entries: List<QuickEntry>, busy: Boolean,
    dismiss: () -> Unit, confirm: (Set<String>) -> Unit) {
    val groupIds = remember(groups) { groups.map { it.id } }
    var checked by rememberSaveable(groupIds) { mutableStateOf(ArrayList(groupIds)) }
    var expanded by rememberSaveable(groupIds) { mutableStateOf<String?>(null) }
    val byGroup = remember(entries) { entries.groupBy { it.groupId } }
    val checkedIds = remember(checked) { checked.toSet() }
    MotionAlertDialog(onDismissRequest = dismiss, dismissEnabled = !busy,
        title = { Text(uiText("backup.quick_phrase_import")) },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(enabled = !busy, onClick = feedbackClick {
                    checked = if (checked.size == groups.size) arrayListOf() else ArrayList(groupIds)
                }) {
                    Text(uiText(if (checked.size == groups.size) "album.deselect_all" else "album.select_all"))
                }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    groups.forEachIndexed { index, group ->
                        val phrases = byGroup[group.id].orEmpty()
                        val open = expanded == group.id
                        item(key = "group/${group.id}") {
                            val icon = remember(group.icon) { runCatching { CategoryIcon.valueOf(group.icon) }.getOrDefault(CategoryIcon.LIST) }
                            SettingItem(group.name, uiText("backup.quick_phrase_count", "count" to phrases.size.toString()),
                                icon.vector(), settingPosition(index, groups.size),
                                Modifier.animateItem().testTag("quick-import-group/${group.id}"),
                                onClick = if (phrases.isEmpty()) null else { { expanded = if (open) null else group.id } },
                                enabled = !busy, trailing = {
                                    Row {
                                        if (phrases.isNotEmpty()) Icon(if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            null, Modifier.align(androidx.compose.ui.Alignment.CenterVertically))
                                        Checkbox(group.id in checkedIds, onCheckedChange = feedbackChange { enabled ->
                                            checked = ArrayList(if (enabled) checkedIds + group.id else checkedIds - group.id)
                                        }, enabled = !busy,
                                            modifier = Modifier.testTag("quick-import-check/${group.id}")
                                                .semantics { contentDescription = group.name })
                                    }
                                })
                        }
                        if (open) itemsIndexed(phrases, key = { _, entry -> "phrase/${group.id}/${entry.id}" }) { itemIndex, entry ->
                            QuickPhraseImportPreview(entry, settingPosition(itemIndex, phrases.size),
                                Modifier.animateItem().padding(start = 16.dp))
                        }
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = feedbackClick { confirm(checkedIds) }, enabled = !busy && checkedIds.isNotEmpty(),
                modifier = Modifier.testTag("quick-import-confirm")) { Text(uiText("common.import")) }
        },
        dismissButton = { TextButton(onClick = dialogFeedbackClick(dismiss), enabled = !busy) { Text(uiText("action.cancel")) } })
}

@Composable
private fun QuickPhraseImportPreview(entry: QuickEntry, position: SettingPosition, modifier: Modifier) {
    val kind = when (entry.kind) {
        QuickCardKind.TEXT -> "quick.dock"
        QuickCardKind.AUDIO -> "media.kind_audio"
        QuickCardKind.PAGE -> "media.kind_web"
        QuickCardKind.MEDIA -> "experiments.media"
    }
    val title = entry.title.ifBlank { entry.text.ifBlank { uiText(kind) } }
    Surface(modifier.fillMaxWidth(), shape = groupedSettingShape(position, MaterialTheme.shapes.small),
        color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (entry.title.isNotBlank() && entry.text.isNotBlank() && entry.title != entry.text) {
                Text(entry.text, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
