package com.kigtts.next.theme

import kotlin.math.abs
import kotlin.math.roundToInt

/** A variable axis accepts every integer weight; a static family accepts only its real faces. */
internal data class FontWeights(val axis: FontWeightAxis? = null, val faces: List<Int> = emptyList()) {
    val min: Int get() = axis?.min?.roundToInt() ?: faces.first()
    val max: Int get() = axis?.max?.roundToInt() ?: faces.last()
    val default: Int get() = axis?.default?.roundToInt() ?: resolve(400)

    fun resolve(weight: Int): Int = axis?.clamp(weight) ?: faces.minBy { abs(it - weight) }

    fun snap(value: Float, anchor: Int): Int {
        val normal = resolve(anchor)
        if (axis != null && abs(value - normal) <= ((max - min) * .02f).coerceAtLeast(3f)) return normal
        return resolve(value.roundToInt())
    }

    companion object {
        fun of(axis: FontWeightAxis?, faces: List<Int>): FontWeights? {
            val supported = faces.distinct().sorted()
            return if (axis != null || supported.size > 1) FontWeights(axis, supported) else null
        }
    }
}
