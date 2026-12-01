package com.kigtts.next.theme

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import com.kigtts.next.state.SubtitleAppearance
import com.kigtts.next.state.adjustableWeight
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class SubtitleTypeface(val face: AppearanceFont, val weight: FontWeight, val emphasis: SpanStyle) {
    fun apply(style: TextStyle): TextStyle = face.apply(style.copy(fontWeight = weight,
        fontSynthesis = if (emphasis.fontFamily != null) FontSynthesis.Style else style.fontSynthesis))
}

@Composable
internal fun rememberSubtitleTypeface(theme: ThemeSettings, subtitle: SubtitleAppearance): SubtitleTypeface {
    val context = LocalContext.current
    val resolver = LocalFontFamilyResolver.current
    val revision by fontLibraryRevision.collectAsState()
    val initial = SubtitleTypeface(LocalAppearanceFont.current,
        if (subtitle.bold) FontWeight.Bold else FontWeight.Normal, SpanStyle(fontWeight = FontWeight.Bold))
    val typeface by produceState(initial, theme.font, theme.fontWeight, subtitle.bold, subtitle.customWeight, revision, resolver) {
        value = withContext(Dispatchers.IO) {
            try {
                loadSubtitleTypeface(context, theme, subtitle).also { it.face.family?.let { family -> resolver.preload(family) } }
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { initial }
        }
    }
    return typeface
}

internal fun loadSubtitleTypeface(context: Context, theme: ThemeSettings, subtitle: SubtitleAppearance): SubtitleTypeface {
    val key = theme.font
    val files = key?.let { fontFamilyFiles(context, it) }.orEmpty()
    val weights = if (key == null) systemFontWeights else files.weightChoices()
    val selected = weights?.let { subtitle.adjustableWeight(it, theme.fontWeight) } ?: 400
    val sources = if (key == null) systemFontSources else files.map(FontFile::weightSource)
    if (sources.isEmpty()) {
        val base = FontWeight(if (subtitle.bold) (selected + 300).coerceAtMost(1000) else selected)
        return SubtitleTypeface(AppearanceFont(FontFamily.Default), base,
            SpanStyle(fontWeight = FontWeight((selected + 300).coerceAtMost(1000))))
    }
    val normal = sources.sourceFor(selected) ?: sources.first()
    val emphasis = FontFamily(sources.preparedFonts(selected, FontWeight.Normal, true))
    val family = if (subtitle.bold) emphasis else if (key == null && weights == null) FontFamily.Default
        else FontFamily(sources.preparedFonts(selected, FontWeight.Normal, false))
    val face = if (key == null) AppearanceFont(family, systemMetrics = true) else {
        val metrics = AppearanceTypeface(normal.file, selected)
        AppearanceFont(family, metrics.heightScale, baselineCorrection = metrics.baselineCorrection)
    }
    return SubtitleTypeface(face, FontWeight.Normal, SpanStyle(fontFamily = emphasis, fontSynthesis = FontSynthesis.Style))
}
