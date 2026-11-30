package com.kigtts.next.theme

import android.content.Context
import java.io.File
import kotlin.math.abs

data class InstalledFont(val key: String, val name: String, val members: Set<String> = setOf(key)) {
    fun contains(selection: String?) = selection in members
}

class InstalledFonts(context: Context) {
    private val preferences = context.getSharedPreferences("appearance-fonts", Context.MODE_PRIVATE)
    private val root = File(context.filesDir, "appearance-assets")
    fun remember(key: String, name: String) {
        require(fontAssetKey.matches(key))
        if (preferences.getString(key, null) == name.take(120)) return
        preferences.edit().putString(key, name.take(120)).apply()
        fontLibraryChanged()
    }
    fun remove(key: String) {
        require(fontAssetKey.matches(key))
        val file = File(root, key)
        check(!file.exists() || file.delete()) { "字体未能删除，请重试" }
        preferences.edit().remove(key).apply()
        fontLibraryChanged()
    }
    private val application = context.applicationContext
    fun list(current: ThemeSettings): List<InstalledFont> {
        val selection = current.font
        if (selection != null && fontAssetKey.matches(selection) && current.fontName.isNotBlank() &&
            !preferences.contains(selection) && File(root, selection).isFile) remember(selection, current.fontName)
        return installedFontFiles(application).groupBy { it.face?.familyKey() ?: it.file.name }.values.map { family ->
            val representative = family.variableFace() ?: family.normalFaces().minBy { abs(it.weight - 400) }
            val key = representative.file.name
            val name = if (family.size > 1) representative.face?.family else preferences.getString(key, null)
            InstalledFont(key, name ?: representative.face?.family ?: "导入的字体", family.map { it.file.name }.toSet())
        }
            .sortedWith(compareBy<InstalledFont> { it.name }.thenBy { it.key })
    }
}
