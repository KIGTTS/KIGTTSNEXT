package com.kigtts.next.theme

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import com.kigtts.next.state.SubtitleAppearance
import com.kigtts.next.state.adjustableWeight
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class SubtitleTypeface(val face: AppearanceFont, val weight: FontWeight, val emphasis: FontWeight) {
    fun apply(style: TextStyle): TextStyle = face.apply(style.copy(fontWeight = weight))
}

@Composable
internal fun rememberSubtitleTypeface(theme: ThemeSettings, subtitle: SubtitleAppearance): SubtitleTypeface {
    val context = LocalContext.current
    val resolver = LocalFontFamilyResolver.current
    val revision by fontLibraryRevision.collectAsState()
    val initial = SubtitleTypeface(LocalAppearanceFont.current,
        if (subtitle.bold) FontWeight.Bold else FontWeight.Normal, FontWeight.Bold)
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
    val variable = files.variableFace()
    val selected = weights?.let { subtitle.adjustableWeight(it, theme.fontWeight) }
    val base = selected?.let(::FontWeight) ?: if (subtitle.bold) FontWeight.Bold else FontWeight.Normal
    val emphasis = weights?.max?.let(::FontWeight) ?: FontWeight.Bold
    if (key == null) return SubtitleTypeface(AppearanceFont(FontFamily.Default), base, emphasis)
    if (files.isEmpty()) return SubtitleTypeface(AppearanceFont(), base, emphasis)
    val family = when {
        variable != null -> FontFamily(listOf(base, emphasis).distinct().map { weight ->
            Font(variable.file, weight = weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
        })
        weights != null -> staticFontFamily(files)
        else -> FontFamily(files.distinctBy { it.italic }.map {
            Font(it.file, weight = FontWeight.Normal, style = if (it.italic) FontStyle.Italic else FontStyle.Normal)
        })
    }
    val normal = variable ?: files.normalFaces().minBy { kotlin.math.abs(it.weight - base.weight) }
    val metrics = AppearanceTypeface(normal.file, base.weight)
    return SubtitleTypeface(AppearanceFont(family, metrics.heightScale, baselineCorrection = metrics.baselineCorrection), base, emphasis)
}
