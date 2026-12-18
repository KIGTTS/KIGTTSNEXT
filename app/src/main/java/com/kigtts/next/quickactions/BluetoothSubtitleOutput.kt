package com.kigtts.next.quickactions

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.kigtts.next.state.AppState

/** Watches and other media controllers can read a title without being an audio output. */
internal class BluetoothSubtitleOutput(private val context: Context) {
    private val notification = SubtitleMediaNotification(context)
    private val main = Handler(Looper.getMainLooper())
    private var session: MediaSession? = null
    private var revision = 0L
    private var subtitle = ""
    private var published = ""
    private var enabled = false
    private var sendScheduled = false
    private val send = Runnable {
        sendScheduled = false
        publish()
    }
    fun setEnabled(enabled: Boolean) {
        if (this.enabled == enabled) return
        this.enabled = enabled
        if (enabled) {
            publish()
        } else {
            cancelPending()
            release()
        }
    }

    fun update(text: String) {
        val normalized = bluetoothSubtitleTitle(text)
        if (normalized == subtitle) return
        subtitle = normalized
        if (!enabled) return
        if (subtitle.isEmpty()) {
            cancelPending()
            release()
        } else if (!sendScheduled) {
            sendScheduled = main.postDelayed(send, 120)
        }
    }

    private fun cancelPending() {
        main.removeCallbacks(send)
        sendScheduled = false
    }

    private fun publish() {
        if (!enabled || subtitle.isEmpty()) {
            release()
            return
        }
        if (published == subtitle) return
        val active = session ?: MediaSession(context, "KIGTTS.BluetoothSubtitles").also {
            it.setPlaybackToLocal(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            session = it
        }
        // Some controllers cache the track until both the media ID and active queue item change.
        val now = SystemClock.elapsedRealtime()
        revision = maxOf(revision + 1, now)
        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, "kigtts-subtitle-$revision")
            .putString(MediaMetadata.METADATA_KEY_TITLE, subtitle)
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, subtitle)
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, "KIGTTS")
            .putString(MediaMetadata.METADATA_KEY_ARTIST, "KIGTTS")
            .build()
        active.setMetadata(metadata)
        active.setQueue(listOf(MediaSession.QueueItem(metadata.description, revision)))
        active.setQueueTitle(subtitle)
        // Refresh PLAYING on each new title. No audio stream, focus request or media-key actions.
        active.setPlaybackState(PlaybackState.Builder()
            .setState(PlaybackState.STATE_PLAYING, 0L, 1f, now)
            .setActiveQueueItemId(revision)
            .build())
        active.isActive = true
        notification.show(active.sessionToken, subtitle)
        published = subtitle
    }

    private fun release() {
        session?.let {
            it.setPlaybackState(PlaybackState.Builder().setState(PlaybackState.STATE_STOPPED, 0L, 0f).build())
            it.setMetadata(null)
            it.setQueue(null)
            it.setQueueTitle(null)
            it.isActive = false
            it.release()
        }
        notification.clear()
        session = null
        published = ""
    }
}

private val titleWhitespace = Regex("[\\p{Z}\\s\\p{Cc}]+")

internal fun AppState.bluetoothSubtitleText(): String = if (mediaId == null) editorText else ""

internal fun bluetoothSubtitleTitle(text: String): String {
    val clean = titleWhitespace.replace(text.take(4096), " ").trim()
    val limit = 64
    if (clean.codePointCount(0, clean.length) <= limit) return clean
    return clean.substring(0, clean.offsetByCodePoints(0, limit - 1)).trimEnd() + "…"
}
