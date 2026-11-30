package com.kigtts.next.state

import android.content.Context
import androidx.core.content.edit
import com.kigtts.next.theme.FontWeights

/** Display preferences are independent of the text and its per-range formatting. */
data class SubtitleAppearance(
    val bold: Boolean = false,
    val alignment: SubtitleAlignment = SubtitleAlignment.CENTER,
    val richTextEditing: Boolean = true,
    val reducedMotion: Boolean = false,
    val displayReflow: Boolean = true,
    val customWeight: Int? = null,
)

internal fun SubtitleAppearance.adjustableWeight(choices: FontWeights, themeWeight: Int): Int =
    choices.resolve(customWeight ?: if (bold) choices.max else themeWeight)

internal fun SubtitleAppearance.onFontChanged(
    previous: FontWeights?, next: FontWeights?, previousThemeWeight: Int,
): SubtitleAppearance = when {
    next == null -> copy(bold = if (previous != null) {
        adjustableWeight(previous, previousThemeWeight) > previous.resolve(previousThemeWeight)
    } else customWeight?.let { it > previousThemeWeight } ?: bold, customWeight = null)
    previous == null -> copy(bold = false, customWeight = if (bold) next.max else customWeight?.let(next::resolve))
    else -> copy(bold = false, customWeight = customWeight?.let(next::resolve) ?: if (bold) next.max else null)
}

enum class SubtitleAlignment(val label: String, val row: Int, val column: Int) {
    TOP_LEFT("左上", 0, 0), TOP_CENTER("上中", 0, 1), TOP_RIGHT("右上", 0, 2),
    CENTER_LEFT("左中", 1, 0), CENTER("居中", 1, 1), CENTER_RIGHT("右中", 1, 2),
    BOTTOM_LEFT("左下", 2, 0), BOTTOM_CENTER("下中", 2, 1), BOTTOM_RIGHT("右下", 2, 2),
}

internal class SubtitleAppearanceStore(context: Context) {
    private val preferences = context.getSharedPreferences("subtitle-appearance", Context.MODE_PRIVATE)
    fun load() = SubtitleAppearance(preferences.getBoolean("bold", false),
        runCatching { SubtitleAlignment.valueOf(preferences.getString("alignment", null).orEmpty()) }.getOrDefault(SubtitleAlignment.CENTER),
        preferences.getBoolean("rich-text-editing", true),
        preferences.getBoolean("reduced-motion", false), preferences.getBoolean("display-reflow", true),
        preferences.getInt("custom-weight", 0).takeIf { it in 1..1000 })
    fun save(value: SubtitleAppearance) { preferences.edit {
        putBoolean("bold", value.bold); putString("alignment", value.alignment.name)
        putBoolean("rich-text-editing", value.richTextEditing)
        putBoolean("reduced-motion", value.reducedMotion); putBoolean("display-reflow", value.displayReflow)
        if (value.customWeight == null) remove("custom-weight") else putInt("custom-weight", value.customWeight)
    } }
}
