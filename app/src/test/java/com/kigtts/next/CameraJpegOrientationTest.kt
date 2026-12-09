package com.kigtts.next

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import com.kigtts.next.media.EmbeddedPhotoOriginal
import com.kigtts.next.media.MotionPhoto
import com.kigtts.next.media.MotionPhotoWriter
import com.kigtts.next.media.orientJpegForTransfer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class CameraJpegOrientationTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun orientedShareRotatesPixelsAndRetainsMotionAndEmbeddedOriginal() {
        val still = temp.newFile("sensor.jpg")
        val image = Bitmap.createBitmap(96, 64, Bitmap.Config.ARGB_8888)
        Canvas(image).apply {
            drawColor(Color.GREEN)
            drawRect(0f, 0f, 48f, 64f, Paint().apply { color = Color.RED })
        }
        still.outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.JPEG, 98, it)) }
        image.recycle()
        assertNull(orientJpegForTransfer(still, temp.root))
        ExifInterface(still).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, "2026:12:10 12:00:00")
            saveAttributes()
        }
        val clip = temp.newFile("clip.mp4").apply {
            writeBytes(byteArrayOf(0, 0, 0, 16, 102, 116, 121, 112, 109, 112, 52, 50, 0, 0, 0, 0))
        }
        val motion = MotionPhotoWriter.write(still, clip, File(temp.root, "motion.MP.jpg"), 123_000)
        val source = EmbeddedPhotoOriginal.write(motion, still, "recipe", File(temp.root, "share.MP.jpg"))
        val output = requireNotNull(orientJpegForTransfer(source, temp.root))
        val result = requireNotNull(BitmapFactory.decodeFile(output.path))
        try {
            assertEquals(64, result.width)
            assertEquals(96, result.height)
            assertTrue(Color.red(result.getPixel(32, 12)) > 210)
            assertTrue(Color.green(result.getPixel(32, 83)) > 210)
        } finally { result.recycle() }
        val metadata = ExifInterface(output)
        assertEquals(ExifInterface.ORIENTATION_NORMAL, metadata.getAttributeInt(ExifInterface.TAG_ORIENTATION, 0))
        assertEquals("2026:12:10 12:00:00", metadata.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))
        val restored = File(temp.root, "restored.jpg")
        assertEquals("recipe", EmbeddedPhotoOriginal.extract(output, restored)?.recipe)
        assertArrayEquals(still.readBytes(), restored.readBytes())
        val video = File(temp.root, "restored.mp4")
        assertTrue(MotionPhoto.extract(output, video))
        assertArrayEquals(clip.readBytes(), video.readBytes())
    }
}
