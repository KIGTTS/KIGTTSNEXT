package com.kigtts.next.ui.onboarding

import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset

/** Paint one native artboard in original SVG stacking order; mesh buffers belong to this view. */
internal class WelcomeRenderer(private val drawing: WelcomeDrawing) {
    private val projection = WelcomeProjection()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val vertices = drawing.layers.map { it.mesh?.newVertices() }

    fun draw(canvas: Canvas, pose: WelcomePose) {
        if (drawing.layers.isEmpty()) {
            canvas.drawPicture(drawing.still)
            return
        }
        drawing.layers.forEachIndexed { index, layer ->
            val mark = canvas.save()
            projection.apply(canvas, pose, layer.part)
            if (layer.part == WelcomePart.ZIPPER) canvas.rotate(pose.zipper, 1085.5f, 735f)
            val mesh = layer.mesh
            val buffer = vertices[index]
            if (mesh == null || buffer == null) canvas.drawPicture(layer.picture)
            else mesh.draw(canvas, buffer, paint, pose.bend(layer.part))
            canvas.restoreToCount(mark)
        }
        val mark = canvas.save()
        projection.apply(canvas, pose, WelcomePart.HEAD)
        drawing.eyes.forEachIndexed { index, eye ->
            if (pose.squeeze) canvas.drawPicture(eye.squeezed)
            else {
                val open = if (index == 0) pose.eyeOpen else pose.rightEyeOpen
                val frame = eye.lids.frame(open)
                if (open > .005f) {
                    val clip = canvas.save()
                    canvas.clipPath(frame.aperture)
                    canvas.drawPicture(eye.white)
                    canvas.translate(pose.gaze.x * (if (index == 0) 3.8f else 4.5f), pose.gaze.y * 2.65f)
                    canvas.drawPicture(eye.iris)
                    canvas.restoreToCount(clip)
                }
                if (open == 1f) canvas.drawPicture(eye.lash) else eye.lids.draw(canvas, frame)
            }
        }
        canvas.restoreToCount(mark)
    }

    private fun WelcomePose.bend(part: WelcomePart): WelcomeBend {
        val angles = part.strand?.let { strandAngles.getOrNull(it.ordinal) } ?: Offset.Zero
        return when (part) {
            WelcomePart.LEFT_EAR -> WelcomeBend(leftEar, leftStretch, angles)
            WelcomePart.RIGHT_EAR -> WelcomeBend(rightEar, rightStretch, angles)
            WelcomePart.ARM, WelcomePart.COAT -> WelcomeBend(garment = this)
            else -> WelcomeBend(angles = angles)
        }
    }
}
