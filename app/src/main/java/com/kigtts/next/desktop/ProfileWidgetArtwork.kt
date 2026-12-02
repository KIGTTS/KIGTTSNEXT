package com.kigtts.next.desktop

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.ui.unit.DpSize
import androidx.core.graphics.PathParser
import com.kigtts.next.identity.AvatarFrames
import kotlin.math.roundToInt

internal const val PROFILE_WIDGET_AVATAR_PIXELS = 192

internal fun desktopAvatar(source: Bitmap, shape: String): Bitmap {
    val edge = PROFILE_WIDGET_AVATAR_PIXELS
    val path = PathParser.createPathFromPathData(AvatarFrames.svgPath(shape)).apply {
        transform(Matrix().apply { setScale(edge.toFloat(), edge.toFloat()) })
    }
    return Bitmap.createBitmap(edge, edge, Bitmap.Config.ARGB_8888).also {
        Canvas(it).drawPath(path, centerCropPaint(source, edge.toFloat(), edge.toFloat()))
    }
}

internal fun profileCoverForLegacyLauncher(source: Bitmap, size: DpSize, density: Float, corner: Float): Bitmap {
    val scale = minOf(density, 850f / maxOf(size.width.value, size.height.value))
    val width = (size.width.value * scale).roundToInt().coerceAtLeast(1)
    val height = (size.height.value * scale).roundToInt().coerceAtLeast(1)
    val radius = (corner * scale).coerceAtMost(minOf(width, height) / 2f)
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
        Canvas(it).drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius,
            centerCropPaint(source, width.toFloat(), height.toFloat()))
    }
}

private fun centerCropPaint(source: Bitmap, width: Float, height: Float): Paint {
    val scale = maxOf(width / source.width, height / source.height)
    val image = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        setLocalMatrix(Matrix().apply {
            setScale(scale, scale)
            postTranslate((width - source.width * scale) / 2f, (height - source.height * scale) / 2f)
        })
    }
    return Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { shader = image }
}
