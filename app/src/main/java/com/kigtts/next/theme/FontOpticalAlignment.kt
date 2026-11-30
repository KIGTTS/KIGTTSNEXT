package com.kigtts.next.theme

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import kotlin.math.abs

private const val METRICS_SAMPLE_SIZE = 1000f

internal fun opticalBaselineCorrection(typeface: Typeface): Float {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = METRICS_SAMPLE_SIZE
        this.typeface = typeface
    }
    val metrics = paint.fontMetrics
    if (-metrics.ascent <= 0f) return 0f
    val bounds = Rect()
    val cjk = "国中田"
    val sample = if (cjk.all { paint.hasGlyph(it.toString()) }) cjk else "HEO"
    paint.getTextBounds(sample, 0, sample.length, bounds)
    if (bounds.isEmpty) return 0f

    val inkCenter = (bounds.top + bounds.bottom) / 2f
    val lineCenter = (metrics.ascent + metrics.descent) / 2f
    val offset = inkCenter - lineCenter
    // Ignore subpixel differences at UI sizes and bound unusual display fonts.
    if (abs(offset) < METRICS_SAMPLE_SIZE * .015f) return 0f
    return (offset / -metrics.ascent).coerceIn(-.15f, .15f)
}
