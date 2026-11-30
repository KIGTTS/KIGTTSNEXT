package com.kigtts.next.ui.onboarding

import android.graphics.Canvas
import android.graphics.Matrix
import kotlin.math.cos
import kotlin.math.sin

/** Orthographic projection shared by the face backing, eye artwork, and attached accessories. */
internal class WelcomeProjection {
    private val matrix = Matrix()
    private val values = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)

    fun apply(canvas: Canvas, pose: WelcomePose, part: WelcomePart) {
        val depth = when (part) {
            WelcomePart.HEAD -> 122f
            WelcomePart.LEFT_LOCK, WelcomePart.RIGHT_LOCK -> 119f
            WelcomePart.LEFT_BANG -> 126f
            WelcomePart.MID_BANG -> 125f
            WelcomePart.RIGHT_BANG -> 124f
            WelcomePart.HOOD, WelcomePart.LEFT_EAR, WelcomePart.RIGHT_EAR -> 86f
            WelcomePart.LEFT_HAIR, WelcomePart.RIGHT_HAIR -> 44f
            else -> return
        }
        val yaw = .128f * pose.head.x
        val pitch = .074f * pose.head.y
        val roll = pose.headRoll * .01745329252f
        val sy = sin(yaw)
        val cy = cos(yaw)
        val sp = sin(pitch)
        val cp = cos(pitch)
        val sr = sin(roll)
        val cr = cos(roll)
        val ax = cr * cy + sr * sp * sy - 1f
        val ay = -sr * cp
        val bx = sr * cy - cr * sp * sy
        val by = cr * cp - 1f
        val dx = depth * (cr * sy - sr * sp * cy)
        val dy = depth * (sr * sy + cr * sp * cy)
        if (part == WelcomePart.LEFT_HAIR || part == WelcomePart.RIGHT_HAIR) {
            val left = part == WelcomePart.LEFT_HAIR
            val x = (if (left) 783f else 1196f) - 1002f
            val y = (if (left) 567f else 549f) - 564f
            canvas.translate(.85f * (dx + ax * x + ay * y), .85f * (dy + bx * x + by * y))
            return
        }
        values[0] = ax + 1f
        values[1] = ay
        values[2] = dx - ax * 1002f - ay * 564f
        values[3] = bx
        values[4] = by + 1f
        values[5] = dy - bx * 1002f - by * 564f
        matrix.setValues(values)
        canvas.concat(matrix)
    }
}
