package com.kigtts.next.theme

import android.content.Context
import android.graphics.Typeface
import android.util.LruCache
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import java.io.File
import kotlin.math.abs

internal data class WeightFontSource(
    val file: File,
    val weight: Int,
    val axis: FontWeightAxis?,
    val index: Int = 0,
    val italic: Boolean = false,
)

internal fun FontFile.weightSource() = WeightFontSource(file, weight, face?.axis, italic = italic)

internal fun List<WeightFontSource>.weightChoices(): FontWeights? {
    val normal = filterNot { it.italic }.ifEmpty { this }
    return FontWeights.of(normal.firstNotNullOfOrNull { it.axis }, normal.map { it.weight })
}

internal fun List<WeightFontSource>.sourceFor(weight: Int, italic: Boolean = false): WeightFontSource? {
    val matching = filter { it.italic == italic }
    return matching.firstOrNull { it.axis != null } ?: matching.minByOrNull { abs(it.weight - weight) }
}

internal fun List<WeightFontSource>.preparedFonts(weight: Int, matchWeight: FontWeight, bold: Boolean): List<Font> =
    listOfNotNull(sourceFor(weight) ?: first(), sourceFor(weight, italic = true))
        .distinct().map { it.preparedFont(weight, matchWeight, bold) }

private data class NativeWeightKey(val source: WeightFontSource, val variation: Int?, val bold: Boolean)
private val nativeWeightFaces = LruCache<NativeWeightKey, Typeface>(40)

private fun WeightFontSource.preparedFont(variation: Int, matchWeight: FontWeight, bold: Boolean): Font {
    val value = axis?.clamp(variation)
    val key = NativeWeightKey(this, value, bold)
    val native = nativeWeightFaces.get(key) ?: run {
        // The axis selects the outlines. A normal style label lets Android synthesize bold
        // on those outlines, including at the maximum value of the axis.
        val base = Typeface.Builder(file).setTtcIndex(index).setWeight(400).setItalic(italic).apply {
            if (value != null) setFontVariationSettings("'wght' $value")
        }.build() ?: error("Could not prepare the selected font")
        (if (bold) Typeface.create(base, if (italic) Typeface.BOLD_ITALIC else Typeface.BOLD) else base)
            .also { nativeWeightFaces.put(key, it) }
    }
    return PreparedWeightFont(native, matchWeight, if (italic) FontStyle.Italic else FontStyle.Normal)
}

private class PreparedWeightFont(
    val typeface: Typeface,
    override val weight: FontWeight,
    override val style: FontStyle,
) : AndroidFont(FontLoadingStrategy.Blocking, Loader, FontVariation.Settings()) {
    private object Loader : TypefaceLoader {
        override fun loadBlocking(context: Context, font: AndroidFont): Typeface = (font as PreparedWeightFont).typeface
        override suspend fun awaitLoad(context: Context, font: AndroidFont): Typeface = loadBlocking(context, font)
    }
}
