package com.kigtts.next.ui.cards.camera

import android.content.Context
import android.media.MediaActionSound
import android.media.SoundPool
import androidx.test.core.app.ApplicationProvider
import com.kigtts.next.R
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaActionSound

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CameraShutterSoundTest {
    @get:Rule val folder = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun successfulSystemSamplePlaysThroughMediaActionSoundOnce() {
        val path = folder.newFile("camera_click.ogg")
        val pool = SoundPool.Builder().build()
        val shadow = shadowOf(pool)
        val sound = CameraShutterSound(context, pool, listOf(path))
        try {
            shadow.notifyResourceLoaded(R.raw.camera_shutter_fallback, true)
            sound.play()
            assertEquals(0, ShadowMediaActionSound.getPlayCount(MediaActionSound.SHUTTER_CLICK))
            shadow.notifyPathLoaded(path.path, true)
            assertEquals(1, ShadowMediaActionSound.getPlayCount(MediaActionSound.SHUTTER_CLICK))
            assertFalse(shadow.wasResourcePlayed(R.raw.camera_shutter_fallback))
        } finally { sound.release() }
    }

    @Test fun failedSystemDecodePlaysTheSuppliedFallbackOnceItIsReady() {
        val path = folder.newFile("camera_click.ogg")
        val pool = SoundPool.Builder().build()
        val shadow = shadowOf(pool)
        val sound = CameraShutterSound(context, pool, listOf(path))
        try {
            shadow.notifyPathLoaded(path.path, false)
            sound.play()
            assertFalse(shadow.wasResourcePlayed(R.raw.camera_shutter_fallback))
            shadow.notifyResourceLoaded(R.raw.camera_shutter_fallback, true)
            assertEquals(1, shadow.getResourcePlaybacks(R.raw.camera_shutter_fallback).size)
            assertEquals(0, ShadowMediaActionSound.getPlayCount(MediaActionSound.SHUTTER_CLICK))
        } finally { sound.release() }
    }

    @Test fun absentPlatformSampleUsesFallbackAndClosingStopsFurtherPlayback() {
        val pool = SoundPool.Builder().build()
        val shadow = shadowOf(pool)
        val sound = CameraShutterSound(context, pool, emptyList())
        shadow.notifyResourceLoaded(R.raw.camera_shutter_fallback, true)
        sound.play()
        sound.release()
        sound.play()
        assertEquals(1, shadow.getResourcePlaybacks(R.raw.camera_shutter_fallback).size)
    }
}
