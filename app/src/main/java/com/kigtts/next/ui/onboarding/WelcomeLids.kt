package com.kigtts.next.ui.onboarding

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.PathParser
import kotlin.math.roundToInt

internal data class WelcomeLidFrame(val aperture: Path, val crease: Path, val lash: Path, val glint: Path?)

/** The SVG masks the stationary eyeball with an animated aperture and morphs the lashes separately. */
internal class WelcomeLids private constructor(
    private val frames: List<WelcomeLidFrame>,
    private val creasePaint: Paint,
    private val lashPaint: Paint,
    private val glintPaint: Paint,
) {
    fun frame(open: Float) = frames[((1f - open.coerceIn(0f, 1f)) * frames.lastIndex).roundToInt()]

    fun draw(canvas: Canvas, frame: WelcomeLidFrame) {
        canvas.drawPath(frame.crease, creasePaint)
        canvas.drawPath(frame.lash, lashPaint)
        frame.glint?.let { canvas.drawPath(it, glintPaint) }
    }

    companion object {
        fun fromSvg(source: String, side: String): WelcomeLids {
            fun shape(name: String): LidShape {
                val tag = requireNotNull(Regex("""<path\b[^>]*\bid="eye-$side-$name"[^>]*>""").find(source)).value
                fun attr(key: String) = requireNotNull(Regex("""\s$key="([^"]+)"""").find(tag)).groupValues[1]
                return LidShape(attr("d"), attr("data-closed"), attr("fill"))
            }
            val aperture = shape("aperture")
            val crease = shape("crease")
            val lash = shape("lash")
            val glint = if (side == "right") shape("glint") else null
            val frames = (0..32).map { index ->
                val t = index / 32f
                WelcomeLidFrame(aperture.path(t), crease.path(t), lash.path(t), glint?.path(t))
            }
            return WelcomeLids(frames, crease.paint().apply {
                style = Paint.Style.FILL_AND_STROKE
                strokeWidth = .35f
            }, lash.paint(), glint?.paint() ?: Paint())
        }
    }
}

private class LidShape(open: String, closed: String, private val fill: String) {
    private val source = requireNotNull(PathParser.createNodesFromPathData(open))
    private val target = requireNotNull(PathParser.createNodesFromPathData(closed))
    private val nodes = requireNotNull(PathParser.deepCopyNodes(source))

    fun path(t: Float): Path {
        for (i in nodes.indices) nodes[i].interpolatePathDataNode(source[i], target[i], t)
        return Path().also { PathParser.PathDataNode.nodesToPath(nodes, it) }
    }

    fun paint() = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(fill) }
}
