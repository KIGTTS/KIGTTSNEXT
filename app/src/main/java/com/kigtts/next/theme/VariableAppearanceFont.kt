package com.kigtts.next.theme

import android.graphics.Typeface
import android.content.Context
import android.util.LruCache
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.*
import java.io.File

private val fontCache = LruCache<String, AppearanceFont>(16)

/** Use the same font file, weight mapping and height correction on Compose and Canvas. */
internal class AppearanceTypeface(private val file: File, private val weight: Int) {
    val axis = readFontWeightAxis(file)
    private val base by lazy { face(axis?.clamp(weight)?.toFloat()) }
    val heightScale by lazy { AppearanceAssets.heightScale(base) }
    val baselineCorrection by lazy { opticalBaselineCorrection(base) }

    fun forWeight(style: Int): Typeface = if (style == 400 || axis == null) base else face(axis.forStyle(weight, style))

    private fun face(weight: Float?): Typeface = if (weight == null) Typeface.createFromFile(file) else
        Typeface.Builder(file).setFontVariationSettings("'wght' $weight").build() ?: error("无法读取字体")
}

/** Construct off the UI thread; Compose preloads the family before it becomes visible. */
internal fun loadAppearanceFont(file: File, weight: Int): AppearanceFont {
    val key = "${file.path}:${file.lastModified()}:$weight"
    fontCache.get(key)?.let { return it }
    val font = AppearanceTypeface(file, weight)
    val axis = font.axis
    val family = if (axis == null) FontFamily(font.forWeight(400)) else FontFamily((100..900 step 100).map { style ->
        Font(file, weight = FontWeight(style), variationSettings = FontVariation.Settings(
            FontVariation.Setting("wght", axis.forStyle(weight, style))))
    })
    return AppearanceFont(family, font.heightScale, baselineCorrection = font.baselineCorrection)
        .also { fontCache.put(key, it) }
}

internal fun loadAppearanceFont(context: Context, key: String?, weight: Int, bold: Boolean = false,
    includeRichText: Boolean = false): AppearanceFont {
    if (key == null) {
        val weights = systemFontWeights
        val normal = AppearanceFont(FontFamily.Default, nativeWeight = weights?.resolve(weight), systemMetrics = true)
        return normal.withPreparedWeights(systemFontSources, weights, weight, bold, includeRichText,
            useAxis = weights?.axis != null)
    }
    val members = fontFamilyFiles(context, key)
    val weights = members.weightChoices()
    val face = members.variableFace()
    val normal = when {
        face != null -> loadAppearanceFont(face.file, weight)
        members.isEmpty() -> AppearanceFont(FontFamily.Default)
        members.size == 1 -> loadAppearanceFont(members.single().file, weight)
        else -> {
            val file = members.normalFaces().minBy { kotlin.math.abs(it.weight - weight) }.file
            val metrics = AppearanceTypeface(file, weight)
            AppearanceFont(staticFontFamily(members), metrics.heightScale, weights?.resolve(weight), metrics.baselineCorrection)
        }
    }
    return normal.withPreparedWeights(members.map(FontFile::weightSource), weights, weight, bold, includeRichText)
}

private fun AppearanceFont.withPreparedWeights(sources: List<WeightFontSource>, weights: FontWeights?, base: Int,
    bold: Boolean, includeRichText: Boolean, useAxis: Boolean = false): AppearanceFont {
    if (sources.isEmpty()) return copy(fallbackBold = bold)
    val selected = weights?.resolve(base) ?: 400
    val prepared = if (bold || useAxis) copy(family = sources.appearanceFamily(selected, bold), nativeWeight = null) else this
    if (!includeRichText) return prepared
    val richEmphasis = if (bold) SpanStyle() else SpanStyle(
        fontFamily = sources.appearanceFamily(selected, true, listOf(400, 500)), fontSynthesis = FontSynthesis.Style)
    return prepared.copy(richEmphasis = richEmphasis)
}

private fun List<WeightFontSource>.appearanceFamily(selected: Int, bold: Boolean,
    styles: Iterable<Int> = 100..900 step 100): FontFamily = FontFamily(styles.flatMap { style ->
        val target = (selected + style - 400).coerceIn(1, 1000)
        preparedFonts(target, FontWeight(style), bold)
    })

internal fun staticFontFamily(members: List<FontFile>): FontFamily = FontFamily(
    members.distinctBy { it.weight to it.italic }.map { member ->
        Font(member.file, weight = FontWeight(member.weight), style = if (member.italic) FontStyle.Italic else FontStyle.Normal)
    }
)
