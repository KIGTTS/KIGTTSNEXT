package com.kigtts.next.ui.settings

import com.kigtts.next.ui.components.TonalActionButton

import com.kigtts.next.i18n.uiCopy

import com.kigtts.next.i18n.uiText

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import com.kigtts.next.theme.*
import com.kigtts.next.ui.components.*
import com.kigtts.next.ui.management.managedItemShape
import kotlinx.coroutines.*

private data class FontWeightTarget(val key: String?, val name: String, val choices: FontWeights)

@Composable internal fun FontSettingsScreen(settings: ThemeSettings, onChange: (ThemeSettings) -> Unit, fromStore: (() -> Unit)? = null) {
    val context = LocalContext.current
    val installed = remember { InstalledFonts(context) }
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(settings)
    var locals by remember { mutableStateOf<List<InstalledFont>>(emptyList()) }
    var revision by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var revealed by remember { mutableStateOf<String?>(null) }
    var remove by remember { mutableStateOf<InstalledFont?>(null) }
    var weightEditor by remember { mutableStateOf<FontWeightTarget?>(null) }
    val library by fontLibraryRevision.collectAsState()
    val selectedWeights = rememberFontWeights(settings.font)
    val lazy = rememberLazyListState()
    LaunchedEffect(lazy.isScrollInProgress) { if (lazy.isScrollInProgress) revealed = null }
    suspend fun importFonts(uris: List<android.net.Uri>) {
        busy = "import"
        error = null
        try {
            val (imported, failed) = withContext(Dispatchers.IO) {
                var failure: Exception? = null
                val assets = AppearanceAssets(context)
                val added = uris.mapNotNull { uri ->
                    try {
                        val key = assets.importFont(uri)
                        val label = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                            if (it.moveToFirst()) it.getString(0)?.substringBeforeLast('.') else null
                        } ?: assets.file(key)?.let(::fontFile)?.face?.family ?: context.uiCopy("fonts.imported_font")
                        installed.remember(key, label)
                        key
                    } catch (cancel: CancellationException) { throw cancel }
                    catch (e: Exception) { failure = e; null }
                }
                val first = added.firstOrNull()
                installed.list(current).firstOrNull { it.contains(first) } to failure
            }
            if (imported != null) onChange(current.copy(font = imported.key, fontName = imported.name))
            if (failed != null) error = context.uiCopy("font.import_failed")
            revision++
        } catch (cancel: CancellationException) { throw cancel }
        catch (e: Exception) { error = e.message ?: context.uiCopy("font.import_failed") }
        finally { busy = null }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty() && busy == null) scope.launch { importFonts(uris) }
    }
    LaunchedEffect(settings.font, revision, library) { locals = withContext(Dispatchers.IO) { installed.list(current) } }
    ReadablePage(840.dp) {
        LazyColumn(Modifier.fillMaxSize().testTag("font-settings-list"), state = lazy, contentPadding = com.kigtts.next.ui.navigation.pageContentPadding(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            item { TonalActionButton(feedbackClick { if (busy == null) picker.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Icon(Icons.Default.FileOpen, null); Spacer(Modifier.width(8.dp)); Text(uiText("fonts.import"))
            } }
            fromStore?.let { open -> item {
                OutlinedButton(feedbackClick(open), Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Icon(Icons.Default.Storefront, null); Spacer(Modifier.width(8.dp)); Text(uiText("fonts.get_store"))
                }
            } }
            if (busy != null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            error?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
            selectedWeights?.let { weights -> item {
                SettingItem(uiText("fonts.weight"), weights.resolve(settings.fontWeight).toString(), Icons.Default.Tune,
                    SettingPosition.FIRST, Modifier.testTag("interface-font-weight"), onClick = {
                        weightEditor = FontWeightTarget(settings.font, settings.fontName, weights)
                    })
            } }
            item {
                ToggleSetting(uiText("fonts.interface_bold"), "", Icons.Default.FormatBold, settings.fontBold,
                    { onChange(current.copy(fontBold = it)) }, Modifier.testTag("interface-font-bold"),
                    if (selectedWeights == null) SettingPosition.SINGLE else SettingPosition.LAST)
            }
            item { Text(uiText("fonts.my_fonts"), Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.titleMedium) }
            item {
                val name = uiText("fonts.system_default")
                val preview = rememberFontListPreview(null, if (settings.font == null) settings.fontWeight else 400)
                val weights = preview?.weights
                val adjust = weights?.let { ({ weightEditor = FontWeightTarget(null, name, it) }) }
                val systemStyle = defaultThemeTitleMedium.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Default)
                FontChoiceRow("system", name, settings.font == null,
                    if (locals.isEmpty()) SettingPosition.SINGLE else SettingPosition.FIRST,
                    { if (current.font == null) adjust?.invoke() else onChange(current.copy(font = null, fontName = name)) },
                    changeWeight = adjust, weights = weights, titleStyle = preview?.face?.apply(systemStyle) ?: systemStyle)
            }
            items(locals, key = { it.key }) { font ->
                val selected = font.contains(settings.font)
                val preview = rememberFontListPreview(font.key, if (selected) settings.fontWeight else 400)
                val weights = preview?.weights
                val adjust = weights?.let { ({ weightEditor = FontWeightTarget(font.key, font.name, it) }) }
                    FontChoiceRow(font.key, font.name, selected,
                        if (font == locals.last()) SettingPosition.LAST else SettingPosition.MIDDLE,
                        {
                            if (font.contains(current.font)) adjust?.invoke()
                            else onChange(current.copy(font = font.key, fontName = font.name))
                        },
                        revealed == font.key, { revealed = font.key }, { remove = font },
                        adjust, weights = weights,
                        titleStyle = preview?.face?.apply(defaultThemeTitleMedium), loaded = preview != null)
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
    weightEditor?.let { (key, name, weights) -> FontWeightDialog(key, name, weights, settings.fontWeight, settings.fontBold, { weightEditor = null }) { weight ->
        onChange(current.copy(font = key, fontName = name, fontWeight = weight))
        weightEditor = null
    } }
    remove?.let { font -> MotionAlertDialog(onDismissRequest = { remove = null }, title = { Text(uiText("font.delete")) },
        text = { Text(if (font.contains(settings.font)) uiText("font.delete_body") else font.name) },
        confirmButton = { MotionTextButton(onClick = dialogFeedbackClick {
            remove = null
            scope.launch {
                busy = "delete"
                try {
                    withContext(Dispatchers.IO) { font.members.forEach(installed::remove) }
                    if (font.contains(current.font)) onChange(current.copy(font = null, fontName = context.uiCopy("fonts.system_default")))
                    revision++
                } catch (cancel: CancellationException) { throw cancel }
                catch (failure: Exception) { error = failure.message ?: "字体未能删除，请重试" }
                finally { busy = null }
            }
        }) { Text(uiText("action.delete")) } }, dismissButton = { MotionTextButton(onClick = dialogFeedbackClick { remove = null }) { Text(uiText("action.cancel")) } }) }
}

@Composable private fun FontChoiceRow(id: String, name: String, selected: Boolean, position: SettingPosition, select: () -> Unit,
    active: Boolean = false, activate: () -> Unit = {}, remove: (() -> Unit)? = null,
    changeWeight: (() -> Unit)? = null, weights: FontWeights? = null, titleStyle: TextStyle? = null, loaded: Boolean = true) {
    val opacity by animateFloatAsState(if (loaded) 1f else 0f, tween(180), label = "font-row-load")
    SwipeRevealRow("font/$id", active, activate,
        endActions = listOfNotNull(changeWeight?.let { RevealAction("weight", uiText("appearance.adjust_font_weight"), Icons.Default.Tune) },
            remove?.let { RevealAction("delete", uiText("appearance.delete_font"), Icons.Default.Delete, true) }),
        modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = opacity }, enabled = loaded,
        invoke = { when (it) { "delete" -> remove?.invoke(); "weight" -> changeWeight?.invoke() } }) { revealed, toggle, close ->
    Surface(shape = managedItemShape(position, revealed), color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().combinedClickable(enabled = loaded, onLongClick = if (remove != null) feedbackClick(toggle) else null,
            onClick = feedbackClick { if (revealed) close() else select() })
            .padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.TextFields, null); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(name, style = titleStyle ?: MaterialTheme.typography.titleMedium)
                    if (weights != null) Surface(shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.tertiaryContainer) {
                        Text(uiText(if (weights.axis != null) "fonts.variable_weight" else "fonts.multiple_weights"), Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                }
                RadioButton(selected, null)
                if (remove != null) MotionIconButton(onClick = feedbackClick(toggle), modifier = Modifier.size(40.dp).testTag("font-more/$id")) {
                    Icon(Icons.Default.MoreHoriz, uiText("overlay.row.more"))
                }
            }
        }
    }
    }
}
