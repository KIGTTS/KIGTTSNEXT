@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package com.kigtts.next.ui.media

import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.*
import androidx.media3.exoplayer.SeekParameters
import com.kigtts.next.i18n.uiText
import com.kigtts.next.media.MediaScale
import com.kigtts.next.ui.navigation.LocalPageActive

@Stable
internal class MotionPhotoPlayback {
    val state = PlaybackState().apply { muted = true }
    var opened by mutableStateOf(false)
}

@Composable
internal fun MotionPhotoControls(playback: MotionPhotoPlayback, enabled: Boolean, modifier: Modifier = Modifier) {
    playback.state.allowed = enabled
    CompositionLocalProvider(LocalPageActive provides (LocalPageActive.current && enabled)) {
        PlaybackControls(playback.state, playback.opened, true,
            { if (enabled) playback.opened = true }, { playback.opened = false }, modifier,
            collapsedLabel = uiText("album.play_motion"), closeLabel = uiText("album.return_to_still"), idleCollapse = false)
    }
}

@Composable
internal fun MotionPhotoVideo(playback: MotionPhotoPlayback, source: Uri, enabled: Boolean, modifier: Modifier = Modifier,
    duration: Long = 0L, frameSize: IntSize? = null, effects: List<Effect> = emptyList(), onError: () -> Unit = {}) {
    if (!playback.opened) return
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state = playback.state
    val factory = LocalVideoPlayerFactory.current
    val player = remember(source, effects) { factory(context).apply {
        if (effects.isNotEmpty()) setVideoEffects(effects)
        setSeekParameters(SeekParameters.EXACT)
        volume = if (state.muted) 0f else 1f
        setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).build(), true)
        setHandleAudioBecomingNoisy(true)
    } }
    var videoSize by remember(player) { mutableStateOf(IntSize(2, 2)) }
    val active = rememberUpdatedState(enabled)
    val report = rememberUpdatedState(onError)
    DisposableEffect(player, lifecycle) {
        state.player = player
        state.rendered = false
        state.duration = duration.toFloat()
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() { state.rendered = true }
            override fun onIsPlayingChanged(isPlaying: Boolean) { state.playing = isPlaying }
            override fun onVideoSizeChanged(size: VideoSize) {
                if (size.width > 0 && size.height > 0) videoSize = IntSize(size.width, size.height)
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (player.duration > 0) state.duration = player.duration.toFloat()
                if (playbackState == Player.STATE_ENDED && !state.scrubbing) playback.opened = false
            }
            override fun onPlayerError(error: PlaybackException) { playback.opened = false; report.value() }
        }
        val observer = LifecycleEventObserver { _, _ -> if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) player.pause() }
        lifecycle.addObserver(observer)
        player.addListener(listener)
        player.setMediaItem(MediaItem.fromUri(source))
        player.prepare()
        if (active.value) player.play()
        onDispose {
            state.cancelScrub()
            lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
            if (state.player === player) state.player = null
            state.playing = false
            state.rendered = false
            state.position = 0f
        }
    }
    LaunchedEffect(enabled) { if (!enabled) player.pause() }
    LaunchedEffect(player) {
        while (true) withFrameNanos { if (!state.scrubbing) state.position = player.currentPosition.toFloat() }
    }
    // Changing media creates a new texture binding as well as a new player.
    key(player) {
        AndroidView(factory = { TextureView(it).apply { isOpaque = false; player.setVideoTextureView(this) } },
            modifier = modifier.fillMaxSize().graphicsLayer { alpha = if (state.rendered) 1f else 0f }
                .videoFrameLayout(frameSize ?: videoSize, MediaScale.FIT),
            onRelease = { if (state.player === player) player.clearVideoTextureView(it) })
    }
}
