package com.kigtts.next.ui.album

import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MotionPhotosOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kigtts.next.i18n.uiText
import com.kigtts.next.media.AlbumMedia
import com.kigtts.next.media.MotionPhoto
import com.kigtts.next.ui.media.MotionPhotoControls
import com.kigtts.next.ui.media.MotionPhotoPlayback
import com.kigtts.next.ui.media.MotionPhotoVideo
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

private val motionProbeDispatcher = Dispatchers.IO.limitedParallelism(2)
private val motionMetadata = LruCache<String, MotionPhoto.Clip>(512)

@Composable
private fun rememberAlbumMotion(media: AlbumMedia): MotionPhoto.Clip? {
    if (!media.mime.equals("image/jpeg", true) && !media.mime.equals("image/jpg", true)) return null
    val resolver = LocalContext.current.contentResolver
    val cacheKey = "${media.uri}/${media.takenAt}/${media.addedAt}/${media.name}"
    val clip by key(cacheKey) {
        produceState(motionMetadata.get(cacheKey), cacheKey) {
            value = withContext(motionProbeDispatcher) {
                val result = motionMetadata.get(cacheKey) ?: runCatching {
                    resolver.openAssetFileDescriptor(media.uri, "r")?.use { MotionPhoto.locate(it) }
                }.getOrNull()?.also { motionMetadata.put(cacheKey, it) }
                result?.takeIf { it.length <= 256L * 1024 * 1024 }
            }
        }
    }
    return clip
}

@Composable
internal fun AlbumMotionBadge(item: AlbumMedia, modifier: Modifier = Modifier) {
    if (rememberAlbumMotion(item) == null) return
    Surface(modifier.testTag("album-motion-badge"), color = Color.Black.copy(alpha = .6f), shape = CircleShape) {
        Icon(Icons.Default.MotionPhotosOn, uiText("camera.motion_photo"),
            Modifier.padding(4.dp).size(16.dp), tint = Color.White)
    }
}

@Composable
internal fun BoxScope.AlbumMotionOverlay(item: AlbumMedia, message: (String) -> Unit) {
    val clip = rememberAlbumMotion(item) ?: return
    val playback = remember(item.uri, clip) { MotionPhotoPlayback() }
    val failed = uiText("album.motion_failed")
    if (playback.opened) {
        val video = rememberAlbumMotionVideo(item.uri, clip) { playback.opened = false; message(failed) }
        if (video != null) MotionPhotoVideo(playback, video, true, onError = { message(failed) })
    }
    MotionPhotoControls(playback, true, Modifier.align(Alignment.BottomCenter).padding(12.dp)
        .widthIn(max = 480.dp).fillMaxWidth())
}

@Composable
private fun rememberAlbumMotionVideo(uri: Uri, clip: MotionPhoto.Clip, failed: () -> Unit): Uri? {
    val context = LocalContext.current
    val onFailed = rememberUpdatedState(failed)
    val video by produceState<Uri?>(null, uri, clip) {
        val file = File(context.cacheDir, "album-motion-${UUID.randomUUID()}.mp4")
        try {
            withContext(Dispatchers.IO) {
                check(context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { MotionPhoto.extract(it, clip, file) } == true)
            }
            value = Uri.fromFile(file)
            awaitCancellation()
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { onFailed.value() }
        finally { withContext(NonCancellable + Dispatchers.IO) { file.delete() } }
    }
    return video
}
