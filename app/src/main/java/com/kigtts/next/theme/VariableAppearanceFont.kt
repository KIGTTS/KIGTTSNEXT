package com.kigtts.next.theme

import android.graphics.Typeface
import android.content.Context
import android.util.LruCache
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

internal fun loadAppearanceFont(context: Context, key: String?, weight: Int): AppearanceFont {
    if (key == null) return AppearanceFont(FontFamily.Default, nativeWeight = systemFontWeights?.resolve(weight))
    val members = fontFamilyFiles(context, key)
    val face = members.variableFace()
    if (face != null) return loadAppearanceFont(face.file, weight)
    if (members.size <= 1) return members.firstOrNull()?.let { loadAppearanceFont(it.file, weight) } ?: AppearanceFont()
    val normal = members.normalFaces().minBy { kotlin.math.abs(it.weight - weight) }
    val metrics = AppearanceTypeface(normal.file, weight)
    return AppearanceFont(staticFontFamily(members), metrics.heightScale,
        members.weightChoices()?.resolve(weight), metrics.baselineCorrection)
}

internal fun staticFontFamily(members: List<FontFile>): FontFamily = FontFamily(
    members.distinctBy { it.weight to it.italic }.map { member ->
        Font(member.file, weight = FontWeight(member.weight), style = if (member.italic) FontStyle.Italic else FontStyle.Normal)
    }
)
