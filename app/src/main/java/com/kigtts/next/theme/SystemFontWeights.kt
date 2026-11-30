package com.kigtts.next.theme

import android.graphics.Typeface
import android.os.Build
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File

/** Inspect the default family only. OEMs can put unrelated variable fonts elsewhere in the fallback list. */
internal val systemFontWeights: FontWeights? by lazy {
    val family = if (Build.VERSION.SDK_INT >= 34) Typeface.DEFAULT.systemFontFamilyName ?: "sans-serif" else "sans-serif"
    listOf("/system/etc/fonts.xml", "/system/etc/font_fallback.xml").firstNotNullOfOrNull { path ->
        runCatching { File(path).inputStream().use { parseSystemFontWeights(it, family) } }.getOrNull()
    }
}

private fun parseSystemFontWeights(stream: java.io.InputStream, family: String): FontWeights? {
    val parser = Xml.newPullParser().apply { setInput(stream, null) }
    var depth = 0
    val defaultFaces = mutableListOf<Int>()
    var axis: FontWeightAxis? = null
    while (parser.eventType != XmlPullParser.END_DOCUMENT) {
        if (parser.eventType == XmlPullParser.START_TAG && parser.name == "family" &&
            parser.getAttributeValue(null, "name") == family) {
            depth = parser.depth
        }
        if (depth > 0 && parser.eventType == XmlPullParser.START_TAG && parser.name == "font" &&
            parser.getAttributeValue(null, "style") != "italic") {
            val weight = parser.getAttributeValue(null, "weight")?.toIntOrNull() ?: 400
            val index = parser.getAttributeValue(null, "index")?.toIntOrNull() ?: 0
            val name = buildString {
                val fontDepth = parser.depth
                do {
                    if (parser.next() == XmlPullParser.TEXT && parser.depth == fontDepth) append(parser.text)
                } while (!(parser.eventType == XmlPullParser.END_TAG && parser.depth == fontDepth) &&
                    parser.eventType != XmlPullParser.END_DOCUMENT)
            }.trim()
            if (name.matches(fontFileName)) {
                val file = listOf("/system/fonts", "/product/fonts").asSequence()
                    .map { File(it, name) }.firstOrNull(File::isFile)
                if (file != null) {
                    if (weight in 1..1000) defaultFaces += weight
                    if (axis == null) axis = readFontWeightAxis(file, index)
                }
            }
        }
        if (depth > 0 && parser.eventType == XmlPullParser.END_TAG && parser.depth == depth) break
        parser.next()
    }
    return FontWeights.of(axis, defaultFaces)
}

private val fontFileName = Regex("[a-zA-Z0-9._-]+\\.(ttf|otf|ttc|otc)")
