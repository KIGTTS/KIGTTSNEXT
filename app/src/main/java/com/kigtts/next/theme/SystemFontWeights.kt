package com.kigtts.next.theme

import android.graphics.Typeface
import android.os.Build
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File

/** Inspect the default family only. OEMs can put unrelated variable fonts elsewhere in the fallback list. */
internal val systemFontSources: List<WeightFontSource> by lazy {
    val family = if (Build.VERSION.SDK_INT >= 34) Typeface.DEFAULT.systemFontFamilyName ?: "sans-serif" else "sans-serif"
    listOf("/system/etc/fonts.xml", "/system/etc/font_fallback.xml").firstNotNullOfOrNull { path ->
        runCatching { File(path).inputStream().use { parseSystemFontSources(it, family) } }.getOrNull()?.takeIf { it.isNotEmpty() }
    }.orEmpty()
}

internal val systemFontWeights: FontWeights? by lazy { systemFontSources.weightChoices() }

private fun parseSystemFontSources(stream: java.io.InputStream, family: String): List<WeightFontSource> {
    val parser = Xml.newPullParser().apply { setInput(stream, null) }
    var depth = 0
    val sources = mutableListOf<WeightFontSource>()
    val axes = mutableMapOf<Pair<File, Int>, FontWeightAxis?>()
    while (parser.eventType != XmlPullParser.END_DOCUMENT) {
        if (parser.eventType == XmlPullParser.START_TAG && parser.name == "family" &&
            parser.getAttributeValue(null, "name") == family) {
            depth = parser.depth
        }
        if (depth > 0 && parser.eventType == XmlPullParser.START_TAG && parser.name == "font") {
            val weight = parser.getAttributeValue(null, "weight")?.toIntOrNull() ?: 400
            val index = parser.getAttributeValue(null, "index")?.toIntOrNull() ?: 0
            val italic = parser.getAttributeValue(null, "style") == "italic"
            val name = buildString {
                val fontDepth = parser.depth
                do {
                    if (parser.next() == XmlPullParser.TEXT && parser.depth == fontDepth) append(parser.text)
                } while (!(parser.eventType == XmlPullParser.END_TAG && parser.depth == fontDepth) &&
                    parser.eventType != XmlPullParser.END_DOCUMENT)
            }.trim()
            if (weight in 1..1000 && index >= 0 && name.matches(fontFileName)) {
                val file = listOf("/system/fonts", "/product/fonts", "/system_ext/fonts").asSequence()
                    .map { File(it, name) }.firstOrNull { it.isFile && it.canRead() }
                if (file != null) {
                    val key = file to index
                    if (key !in axes) axes[key] = readFontWeightAxis(file, index)
                    sources += WeightFontSource(file, weight, axes[key], index, italic)
                }
            }
        }
        if (depth > 0 && parser.eventType == XmlPullParser.END_TAG && parser.depth == depth) break
        parser.next()
    }
    return sources
}

private val fontFileName = Regex("[a-zA-Z0-9._-]+\\.(ttf|otf|ttc|otc)")
