package com.kigtts.next.theme

import java.io.File
import java.io.RandomAccessFile
import java.util.Locale

internal data class OpenTypeFace(val family: String?, val weight: Int, val italic: Boolean, val axis: FontWeightAxis?)

internal fun readOpenTypeFace(file: File, index: Int = 0): OpenTypeFace? = runCatching {
    RandomAccessFile(file, "r").use { input ->
        val tables = readFontTables(input, index)
        val names = tables[0x6E616D65]?.let { readFamilyName(input, it) }
        val os2 = tables[0x4F532F32]
        val weight = if (os2 != null && os2.size >= 6) {
            input.seek(os2.offset + 4)
            input.readUnsignedShort().takeIf { it in 1..1000 } ?: 400
        } else 400
        val italic = os2 != null && os2.size >= 64 && run {
            input.seek(os2.offset + 62)
            input.readUnsignedShort() and 1 != 0
        }
        OpenTypeFace(names, weight, italic, tables[0x66766172]?.let { readWeightAxis(input, it) })
    }
}.getOrNull()

private data class FontTable(val offset: Long, val size: Long)

private fun readFontTables(input: RandomAccessFile, index: Int): Map<Int, FontTable> {
    require(input.length() >= 12)
    if (input.readInt() == 0x74746366) {
        input.skipBytes(4)
        val count = input.readInt()
        require(count in 1..4096 && index in 0 until count && 12L + count * 4L <= input.length())
        input.seek(12L + index * 4L)
        input.seek(input.readUInt())
    } else {
        require(index == 0)
        input.seek(0)
    }
    require(input.filePointer <= input.length() - 12)
    require(input.readInt() in listOf(0x00010000, 0x4F54544F))
    val count = input.readUnsignedShort()
    input.skipBytes(6)
    require(count in 1..256 && input.filePointer + count * 16L <= input.length())
    return buildMap {
        repeat(count) {
            val tag = input.readInt()
            input.skipBytes(4)
            val offset = input.readUInt()
            val size = input.readUInt()
            if (offset >= 12 && offset + size <= input.length()) put(tag, FontTable(offset, size))
        }
    }
}

private fun RandomAccessFile.readUInt(): Long = readInt().toLong() and 0xFFFFFFFFL

private fun readFamilyName(input: RandomAccessFile, table: FontTable): String? {
    if (table.size < 6) return null
    input.seek(table.offset)
    if (input.readUnsignedShort() !in 0..1) return null
    val count = input.readUnsignedShort()
    val strings = input.readUnsignedShort()
    if (count > 4096 || 6 + count * 12 > strings || strings > table.size) return null
    var best = -1
    var family: String? = null
    repeat(count) { index ->
        input.seek(table.offset + 6 + index * 12L)
        val platform = input.readUnsignedShort()
        input.skipBytes(2)
        val language = input.readUnsignedShort()
        val id = input.readUnsignedShort()
        val length = input.readUnsignedShort()
        val offset = input.readUnsignedShort()
        if (id !in setOf(1, 16) || platform !in setOf(0, 1, 3) ||
            length !in 1..512 || strings.toLong() + offset + length > table.size) return@repeat
        val score = (if (id == 16) 8 else 0) + when {
            platform == 3 && language and 0x3ff == 9 -> 4
            platform == 0 || platform == 3 -> 2
            language == 0 -> 1
            else -> 0
        }
        if (score <= best) return@repeat
        input.seek(table.offset + strings + offset)
        val bytes = ByteArray(length).also(input::readFully)
        val name = bytes.toString(if (platform == 1) Charsets.ISO_8859_1 else Charsets.UTF_16BE)
            .trim().replace(Regex("\\s+"), " ")
        if (name.isNotBlank() && name.none(Char::isISOControl)) {
            best = score
            family = name
        }
    }
    return family
}

internal fun OpenTypeFace.familyKey(): String? = family?.lowercase(Locale.ROOT)

private fun readWeightAxis(input: RandomAccessFile, table: FontTable): FontWeightAxis? {
    if (table.size < 16) return null
    input.seek(table.offset)
    if (input.readInt() != 0x00010000) return null
    val offset = input.readUnsignedShort()
    input.skipBytes(2)
    val count = input.readUnsignedShort()
    val size = input.readUnsignedShort()
    if (offset < 16 || count !in 1..64 || size < 20 || offset.toLong() + count * size > table.size) return null
    repeat(count) { index ->
        input.seek(table.offset + offset + index * size)
        if (input.readInt() == 0x77676874) {
            val min = input.readInt() / 65536f
            val default = input.readInt() / 65536f
            val max = input.readInt() / 65536f
            return if (min >= 1 && max <= 1000 && min < max && default in min..max) FontWeightAxis(min, default, max) else null
        }
    }
    return null
}
