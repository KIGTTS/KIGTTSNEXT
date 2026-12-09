package com.kigtts.next.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.util.UUID

internal val ExifInterface.needsPixelOrientation: Boolean
    get() = isFlipped || rotationDegrees != 0

/** Receivers may strip EXIF before displaying the JPEG. Orient its raster and keep its attachments. */
internal fun orientJpegForTransfer(source: File, directory: File): File? {
    val exif = runCatching { ExifInterface(source) }.getOrNull() ?: return null
    if (!exif.needsPixelOrientation) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(source.path, bounds)
    if (bounds.outMimeType != "image/jpeg" || bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    require(bounds.outWidth.toLong() * bounds.outHeight <= 80_000_000)
    check(directory.isDirectory || directory.mkdirs())
    val stem = UUID.randomUUID().toString()
    val temps = mutableListOf<File>()
    fun stage(suffix: String) = File(directory, "$stem$suffix").also(temps::add)
    try {
        var image = stage(".jpg")
        orientJpegPixels(source, exif, image)
        if (MotionPhoto.locate(source) != null) {
            val video = stage(".mp4")
            check(MotionPhoto.extract(source, video))
            val position = motionPresentationTimestampUs(exif.getAttribute(ExifInterface.TAG_XMP).orEmpty()) ?: -1L
            image = MotionPhotoWriter.write(image, video, stage(".MP.jpg"), position)
        }
        val original = stage(".original")
        val embedded = EmbeddedPhotoOriginal.extract(source, original)
        if (embedded != null) {
            val target = stage(if (image.name.endsWith("MP.jpg")) ".embedded.MP.jpg" else ".embedded.jpg")
            image = EmbeddedPhotoOriginal.write(image, original, embedded.recipe, target)
        }
        temps.remove(image)
        return image
    } finally { temps.forEach(File::delete) }
}

private fun orientJpegPixels(source: File, exif: ExifInterface, output: File) {
    val raw = requireNotNull(BitmapFactory.decodeFile(source.path))
    val matrix = Matrix().apply {
        if (exif.isFlipped) postScale(-1f, 1f)
        postRotate(exif.rotationDegrees.toFloat())
    }
    var oriented = raw
    try {
        oriented = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        output.outputStream().use { check(oriented.compress(Bitmap.CompressFormat.JPEG, 98, it)) }
        ExifInterface(output).apply {
            for (key in preservedJpegTags) exif.getAttribute(key)?.let { setAttribute(key, it) }
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
            saveAttributes()
        }
    } finally {
        if (oriented !== raw) oriented.recycle()
        raw.recycle()
    }
}

private val preservedJpegTags = listOf(
    ExifInterface.TAG_DATETIME, ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME_DIGITIZED,
    ExifInterface.TAG_OFFSET_TIME, ExifInterface.TAG_OFFSET_TIME_ORIGINAL, ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
    ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL, ExifInterface.TAG_EXPOSURE_TIME, ExifInterface.TAG_F_NUMBER,
    ExifInterface.TAG_FOCAL_LENGTH, ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, ExifInterface.TAG_WHITE_BALANCE,
    ExifInterface.TAG_FLASH, ExifInterface.TAG_GPS_LATITUDE, ExifInterface.TAG_GPS_LATITUDE_REF, ExifInterface.TAG_GPS_LONGITUDE,
    ExifInterface.TAG_GPS_LONGITUDE_REF, ExifInterface.TAG_GPS_ALTITUDE, ExifInterface.TAG_GPS_ALTITUDE_REF)
