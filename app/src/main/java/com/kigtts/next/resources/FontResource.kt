package com.kigtts.next.resources

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import com.kigtts.next.theme.AppearanceAssets
import com.kigtts.next.theme.InstalledFonts
import com.kigtts.next.theme.familyKey
import com.kigtts.next.theme.fontLibraryChanged
import com.kigtts.next.theme.readOpenTypeFace
import java.io.File

/** Older clients read just the primary face. Only verified manifest entries under weights/ add faces. */
internal fun ResourceArchive.fontFiles(): List<File> {
    val primary = requireNotNull(content.payload)
    val additional = manifest.files.keys.filter { it.startsWith("weights/") && it != primary }
    require(additional.size <= 15 && additional.all { it.count { c -> c == '/' } == 1 })
    val files = (listOf(primary) + additional).map(::file)
    require(files.all { it.extension.lowercase() in setOf("ttf", "otf") &&
        it.length() in 12..AppearanceAssets.MAX_FONT.toLong() } && files.sumOf { it.length() } <= 160L * 1024 * 1024)
    if (files.size > 1) {
        val faces = files.map { requireNotNull(readOpenTypeFace(it)) }
        val family = requireNotNull(faces.first().familyKey())
        require(family.isNotBlank() && faces.all { it.familyKey() == family && it.axis == null })
        require(faces.distinctBy { it.weight to it.italic }.size == files.size)
    }
    return files
}

internal fun ResourceArchive.installFontFamily(context: Context) {
    val fonts = fontFiles()
    val assets = AppearanceAssets(context)
    val installed = InstalledFonts(context)
    if (fonts.size == 1) {
        installed.remember(assets.importFont(Uri.fromFile(fonts.first())), manifest.name)
        return
    }
    // Stage and validate every face before publishing a family. Never roll back a pre-existing face.
    val root = File(context.filesDir, "appearance-assets")
    val pending = mutableMapOf<File, File>()
    val created = mutableListOf<File>()
    try {
        val targets = fonts.map { font ->
            val header = font.inputStream().use { java.io.DataInputStream(it).readInt() }
            val suffix = when (header) {
                0x00010000 -> ".ttf"
                0x4f54544f -> ".otf"
                else -> throw IllegalArgumentException()
            }
            val digest = manifest.files.getValue(font.relativeTo(directory).invariantSeparatorsPath)
            val target = File(root, digest + suffix)
            if (!target.exists()) {
                Typeface.createFromFile(font)
                val temp = File.createTempFile("weight-", ".tmp", root)
                pending[temp] = target
                font.copyTo(temp, overwrite = true)
                require(ResourceArchive.hash(temp) == digest)
            }
            target
        }
        pending.forEach { (temp, target) ->
            if (!target.exists()) {
                check(temp.renameTo(target))
                created.add(target)
            }
        }
        installed.remember(targets.first().name, manifest.name)
        if (created.isNotEmpty()) fontLibraryChanged()
    } catch (failure: Throwable) {
        created.forEach { it.delete() }
        throw failure
    } finally {
        pending.keys.forEach { it.delete() }
    }
}
