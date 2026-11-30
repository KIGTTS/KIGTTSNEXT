package com.kigtts.next.theme

import java.io.File
import kotlin.math.roundToInt

data class FontWeightAxis(val min: Float, val default: Float, val max: Float) {
    fun clamp(weight: Int) = weight.toFloat().coerceIn(min, max).roundToInt()
    fun forStyle(weight: Int, style: Int) = (clamp(weight) + style - 400f).coerceIn(min, max)
}

internal fun readFontWeightAxis(file: File, index: Int = 0): FontWeightAxis? =
    readOpenTypeFace(file, index)?.axis
