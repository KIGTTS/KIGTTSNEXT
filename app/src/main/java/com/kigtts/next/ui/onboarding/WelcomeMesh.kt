package com.kigtts.next.ui.onboarding

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Picture
import android.graphics.Rect
import androidx.compose.ui.geometry.Offset
import kotlin.math.sin
import kotlin.math.cos

internal data class WelcomeBend(val cross: Float = 0f, val stretch: Float = 0f, val angles: Offset = Offset.Zero, val garment: WelcomePose? = null)

internal class WelcomeMesh(
    val image: Bitmap,
    private val bounds: Rect,
    private val root: Offset,
    private val axis: Offset,
    private val length: Float,
    private val strand: WelcomeStrand?,
    private val part: WelcomePart,
) {
    fun newVertices(): FloatArray = FloatArray((COLUMNS + 1) * (ROWS + 1) * 2)

    private val count = (COLUMNS + 1) * (ROWS + 1)
    private val rest = Array(count) { i ->
        Offset(bounds.left + bounds.width().toFloat() * (i % (COLUMNS + 1)) / COLUMNS,
            bounds.top + bounds.height().toFloat() * (i / (COLUMNS + 1)) / ROWS)
    }
    private val weights = Array(count) { i -> strand?.weights(rest[i]) ?: Offset.Zero }
    private val gripWeights = FloatArray(count) { i ->
        val delta = rest[i] - root
        WelcomeStrand.smooth(.24f, .76f, (delta.x * axis.x + delta.y * axis.y) / length)
    }

    private val garmentWeights = if (strand == null) rest.map { WelcomeGarmentWeights(it, part) } else emptyList()

    fun draw(canvas: Canvas, vertices: FloatArray, paint: Paint, bend: WelcomeBend) {
        val radians = .01745329252f
        val up = bend.angles.x * radians
        val tip = bend.angles.y * radians
        val rear = strand == WelcomeStrand.REAR_L || strand == WelcomeStrand.REAR_R
        val upperCos = if (rear) cos(up) - 1f else 0f
        val upperSin = if (rear) sin(up) else up
        val lowerCos = if (rear) cos(up + tip) - cos(up) else 0f
        val lowerSin = if (rear) sin(up + tip) - sin(up) else tip
        val angle = bend.cross * radians
        val dragCos = cos(angle)
        val dragSin = sin(angle)
        val slideX = bend.stretch * (dragCos * axis.x - dragSin * axis.y)
        val slideY = bend.stretch * (dragSin * axis.x + dragCos * axis.y)
        for (i in rest.indices) {
            val p = rest[i]
            val q = if (strand == null && bend.garment != null) garmentWeights[i].point(bend.garment)
                else if (strand == null) deformWelcomePoint(p, root, axis, length, bend) else {
                val r = p - root
                val h = p - strand.hinge
                val w = weights[i]
                val grip = gripWeights[i]
                Offset(p.x + w.x * (upperCos * r.x - upperSin * r.y) + w.y * (lowerCos * h.x - lowerSin * h.y) +
                    grip * ((dragCos - 1f) * r.x - dragSin * r.y + slideX),
                    p.y + w.x * (upperSin * r.x + upperCos * r.y) + w.y * (lowerSin * h.x + lowerCos * h.y) +
                    grip * (dragSin * r.x + (dragCos - 1f) * r.y + slideY))
            }
            vertices[i * 2] = q.x
            vertices[i * 2 + 1] = q.y
        }
        canvas.drawBitmapMesh(image, COLUMNS, ROWS, vertices, 0, null, 0, paint)
    }

    private companion object {
        const val COLUMNS = 10
        const val ROWS = 12
    }
}

/** Root vertices stay put. The offset grows towards the free end of each limb. */
internal fun deformWelcomePoint(point: Offset, root: Offset, axis: Offset, length: Float, bend: WelcomeBend): Offset {
    val local = point - root
    val along = ((local.x * axis.x + local.y * axis.y) / length).coerceIn(0f, 1f)
    val weight = along * along
    return point + Offset(axis.x * bend.stretch - axis.y * bend.cross, axis.y * bend.stretch + axis.x * bend.cross) * weight
}

/** Record only the moving parts as tight, full-resolution textures, off the UI thread. */
internal fun recordWelcomeMeshes(layers: List<WelcomeLayer>): List<WelcomeLayer> {
    val boundsSample = 4
    val width = WELCOME_ART_WIDTH / boundsSample
    val height = WELCOME_ART_HEIGHT / boundsSample
    val scratch = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(scratch).apply { scale(1f / boundsSample, 1f / boundsSample) }
    val pixels = IntArray(width * height)
    try {
        return layers.map { layer ->
            val strand = layer.part.strand
            if (strand == null && layer.part != WelcomePart.ARM && layer.part != WelcomePart.COAT) return@map layer
            val pivot = strand?.root ?: Offset(801f, 659f)
            val direction = strand?.let { it.tip - it.root } ?: Offset(-.93f, -.37f)
            val length = if (strand != null) direction.getDistance() else 810f
            scratch.eraseColor(0)
            canvas.drawPicture(layer.picture)
            scratch.getPixels(pixels, 0, width, 0, 0, width, height)
            val sample = alphaBounds(pixels, width, height) ?: return@map layer
            val bounds = Rect(sample.left * boundsSample, sample.top * boundsSample,
                sample.right * boundsSample, sample.bottom * boundsSample)
            val bitmap = Bitmap.createBitmap(bounds.width(), bounds.height(), Bitmap.Config.ARGB_8888)
            Canvas(bitmap).apply {
                translate(-bounds.left.toFloat(), -bounds.top.toFloat())
                drawPicture(layer.picture)
            }
            layer.copy(mesh = WelcomeMesh(bitmap, bounds, pivot + Offset(0f, WELCOME_ORIGIN_Y),
                direction / direction.getDistance(), length, strand, layer.part))
        }
    } finally {
        scratch.recycle()
    }
}

private fun alphaBounds(pixels: IntArray, width: Int, height: Int): Rect? {
    var left = width
    var right = 0
    var top = height
    var bottom = 0
    for (y in 0 until height) {
        val start = y * width
        for (x in 0 until width) {
            if (pixels[start + x] ushr 24 == 0) continue
            left = minOf(left, x)
            right = maxOf(right, x + 1)
            top = minOf(top, y)
            bottom = y + 1
        }
    }
    if (left >= right || top >= bottom) return null
    return Rect((left - 2).coerceAtLeast(0), (top - 2).coerceAtLeast(0),
        (right + 2).coerceAtMost(width), (bottom + 2).coerceAtMost(height))
}
