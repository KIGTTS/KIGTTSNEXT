package com.kigtts.next.ui.cards.camera

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaActionSound
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import com.kigtts.next.R
import java.io.File

/** Probe the platform sample because MediaActionSound does not expose decode errors. */
internal class CameraShutterSound(
    context: Context,
    private val pool: SoundPool? = createShutterPool(),
    platformSamples: List<File> = systemShutterSamples,
) {
    private val handler = Handler(Looper.getMainLooper())
    private var platform: MediaActionSound? = null
    private var probeId = 0
    private var fallbackId = 0
    private var fallbackLoading = false
    private var queued = false
    private var closed = false
    private val probeTimeout = Runnable { finishProbe(false) }

    init {
        val samples = pool
        if (samples == null) {
            platform = loadPlatformShutter()
        } else {
            samples.setOnLoadCompleteListener { _, id, status ->
                if (!closed) {
                    when (id) {
                        probeId -> finishProbe(status == 0)
                        fallbackId -> {
                            fallbackLoading = false
                            if (status != 0) fallbackId = 0
                            if (queued) play()
                        }
                    }
                }
            }
            fallbackId = runCatching { samples.load(context, R.raw.camera_shutter_fallback, 1) }.getOrDefault(0)
            fallbackLoading = fallbackId != 0
            probeId = platformSamples.asSequence().mapNotNull { file ->
                runCatching { if (file.canRead()) samples.load(file.path, 1) else 0 }.getOrNull()?.takeIf { it > 0 }
            }.firstOrNull() ?: 0
            if (probeId != 0) handler.postDelayed(probeTimeout, 500L)
        }
    }

    private fun finishProbe(ready: Boolean) {
        if (closed || probeId == 0) return
        val sample = probeId
        probeId = 0
        handler.removeCallbacks(probeTimeout)
        runCatching { pool?.unload(sample) }
        if (ready) platform = loadPlatformShutter()
        if (queued) play()
    }

    fun play() {
        if (closed) return
        val native = platform
        if (native != null) {
            if (runCatching { native.play(MediaActionSound.SHUTTER_CLICK) }.isSuccess) {
                queued = false
                return
            }
            platform = null
            runCatching { native.release() }
        }
        queued = probeId != 0 || fallbackLoading
        if (!queued && fallbackId != 0) runCatching { pool?.play(fallbackId, 1f, 1f, 1, 0, 1f) }
    }

    fun release() {
        if (closed) return
        closed = true
        queued = false
        handler.removeCallbacks(probeTimeout)
        pool?.setOnLoadCompleteListener(null)
        runCatching { pool?.release() }
        runCatching { platform?.release() }
        platform = null
    }
}

// MediaActionSound checks these partitions in this order.
private val systemShutterSamples = listOf(
    File("/product/media/audio/ui/camera_click.ogg"),
    File("/system/media/audio/ui/camera_click.ogg"),
)

private fun loadPlatformShutter(): MediaActionSound? {
    val sound = runCatching { MediaActionSound() }.getOrNull() ?: return null
    if (runCatching { sound.load(MediaActionSound.SHUTTER_CLICK) }.isSuccess) return sound
    runCatching { sound.release() }
    return null
}

private fun createShutterPool(): SoundPool? = runCatching {
    SoundPool.Builder().setMaxStreams(1)
        .setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()
}.getOrNull()
