package com.kigtts.next.theme

import android.content.Context
import android.util.LruCache
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

internal val fontAssetKey = Regex("[a-f0-9]{64}\\.(ttf|otf)")
private val changes = MutableStateFlow(0)
internal val fontLibraryRevision = changes.asStateFlow()
internal fun fontLibraryChanged() { changes.update { it + 1 } }

internal data class FontFile(val file: File, val face: OpenTypeFace?) {
    val weight get() = face?.weight ?: 400
    val italic get() = face?.italic == true
}

private val metadata = LruCache<String, FontFile>(256)

internal fun fontFile(file: File): FontFile {
    val key = "${file.absolutePath}:${file.lastModified()}:${file.length()}"
    return metadata.get(key) ?: FontFile(file, readOpenTypeFace(file)).also { metadata.put(key, it) }
}

internal fun installedFontFiles(context: Context): List<FontFile> =
    File(context.filesDir, "appearance-assets").listFiles().orEmpty()
        .filter { it.isFile && fontAssetKey.matches(it.name) }.sortedBy { it.name }.map(::fontFile)

internal fun fontFamilyFiles(context: Context, key: String): List<FontFile> {
    val selected = AppearanceAssets(context).file(key)?.let(::fontFile) ?: return emptyList()
    val family = selected.face?.familyKey() ?: return listOf(selected)
    return installedFontFiles(context).filter { it.face?.familyKey() == family }
}

internal fun List<FontFile>.normalFaces(): List<FontFile> = filterNot { it.italic }.ifEmpty { this }

internal fun List<FontFile>.variableFace(): FontFile? = normalFaces().firstOrNull { it.face?.axis != null }

internal fun List<FontFile>.weightChoices(): FontWeights? =
    FontWeights.of(variableFace()?.face?.axis, normalFaces().map { it.weight })

internal fun fontWeightChoices(context: Context, key: String?): FontWeights? =
    if (key == null) systemFontWeights else fontFamilyFiles(context, key).weightChoices()
