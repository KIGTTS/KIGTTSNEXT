@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.kigtts.next.ui.settings

import com.kigtts.next.i18n.rememberUiCopy

import com.kigtts.next.i18n.uiText

import androidx.activity.compose.rememberLauncherForActivityResult
import com.kigtts.next.ui.media.PickGalleryImage
import com.kigtts.next.ui.media.VisualMediaPicker
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kigtts.next.theme.*
import com.kigtts.next.ui.components.*
import kotlinx.coroutines.*

@Composable internal fun AppearanceAssetSettings(settings: ThemeSettings, onChange: (ThemeSettings) -> Unit, onFonts: () -> Unit) {
    SettingsGroup(uiText(if (settings.inkScreen) "nav.fonts" else "appearance.background_fonts")) {
        if (!settings.inkScreen) {
            AppearanceBackgroundRows(settings, onChange, startsGroup = true, endsGroup = false)
            ToggleSetting(uiText("appearance.other_pages"), "", Icons.Default.Wallpaper, settings.secondaryPageBackground,
                { onChange(settings.copy(secondaryPageBackground = it)) }, position = SettingPosition.MIDDLE)
        }
        SettingItem(uiText("nav.fonts"), settings.fontName, Icons.Default.TextFields,
            if (settings.inkScreen) SettingPosition.SINGLE else SettingPosition.LAST,
            onClick = onFonts, trailing = { Icon(Icons.Default.ChevronRight, null) })
    }
}

@Composable internal fun AppearanceBackgroundRows(settings: ThemeSettings, onChange: (ThemeSettings) -> Unit,
    startsGroup: Boolean, endsGroup: Boolean) {
    val copy = rememberUiCopy()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(settings)
    var busy by remember { mutableStateOf(false) }
    var crop by rememberSaveable { mutableStateOf<String?>(null) }
    var prompt by rememberSaveable { mutableStateOf(false) }
    val background = rememberLauncherForActivityResult(VisualMediaPicker()) { uri -> uri?.let {
        scope.launch { busy = true; try {
            crop = withContext(Dispatchers.IO) { AppearanceAssets(context).importBackground(it) }
        } catch (cancel: CancellationException) { throw cancel }
        catch (e: Exception) { android.widget.Toast.makeText(context, copy("appearance.background_read_failed"), android.widget.Toast.LENGTH_SHORT).show() }
        finally { busy = false } }
    } }
    val hasBackground = settings.background != null
    val imagePosition = when {
        startsGroup -> SettingPosition.FIRST
        endsGroup && !hasBackground -> SettingPosition.LAST
        else -> SettingPosition.MIDDLE
    }
    SettingItem(uiText("appearance.background_image"), if (!hasBackground) uiText("appearance.not_selected") else uiText("appearance.selected"),
        Icons.Default.Image, imagePosition, Modifier.testTag("appearance-background-image"),
        onClick = { if (!busy) background.launch(PickGalleryImage) }, trailing = {
            if (busy) CircularProgressIndicator(Modifier.size(24.dp))
            else if (hasBackground) IconButton(feedbackClick {
                onChange(settings.copy(background = null, backgroundSeed = null, backgroundColorEnabled = false))
            }) { Icon(Icons.Default.Close, copy("appearance.remove_background")) }
        })
    if (hasBackground) SettingItem(uiText("appearance.background_dim"), "", Icons.Default.Opacity,
        if (endsGroup) SettingPosition.LAST else SettingPosition.MIDDLE) {
        Slider(settings.backgroundDim, { onChange(settings.copy(backgroundDim = it)) })
    }
    crop?.let { source -> BackgroundCropScreen(source, { crop = null }) { key, seed ->
        val next = current.copy(background = key, backgroundSeed = seed)
        prompt = next.askBackgroundColor && next.colorSource != ThemeColorSource.BACKGROUND
        onChange(next); crop = null
    } }
    if (prompt) BackgroundThemePrompt { switch, remind ->
        val next = current.copy(askBackgroundColor = remind)
        onChange(if (switch) next.withColorSource(ThemeColorSource.BACKGROUND) else next)
        prompt = false
    }
}
