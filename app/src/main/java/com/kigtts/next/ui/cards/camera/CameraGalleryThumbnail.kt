package com.kigtts.next.ui.cards.camera

import android.content.ContentUris
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kigtts.next.theme.LocalInkScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Receipts belong to one visit; a slow older save cannot replace a more recent preview. */
internal class CameraVisitGalleryPreview(initial: Uri? = null) {
    var uri by mutableStateOf(initial); private set
    private var sequence = 0L
    private var displayed = 0L
    fun capture(): (Uri) -> Unit {
        val ticket = ++sequence
        return { saved -> if (ticket >= displayed) { displayed = ticket; uri = saved } }
    }
    companion object {
        val Saver = Saver<CameraVisitGalleryPreview, String>(
            save = { it.uri?.toString() }, restore = { CameraVisitGalleryPreview(Uri.parse(it)) })
    }
}

@Composable
internal fun CameraGalleryThumbnail(uri: Uri?) {
    val context = LocalContext.current
    val ink = LocalInkScreen.current
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var previous by remember { mutableStateOf(uri) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(uri, ink) {
        preview = uri?.let { source ->
            withContext(Dispatchers.IO) { runCatching {
                if (Build.VERSION.SDK_INT >= 29) context.contentResolver.loadThumbnail(source, Size(192, 192), null)
                else {
                    @Suppress("DEPRECATION")
                    if (context.contentResolver.getType(source)?.startsWith("video/") == true)
                        MediaStore.Video.Thumbnails.getThumbnail(context.contentResolver, ContentUris.parseId(source),
                            MediaStore.Video.Thumbnails.MINI_KIND, null)
                    else MediaStore.Images.Thumbnails.getThumbnail(context.contentResolver, ContentUris.parseId(source),
                        MediaStore.Images.Thumbnails.MINI_KIND, null)
                }
            }.getOrNull() }
        }
        val updated = previous != uri
        previous = uri
        if (updated && preview != null && !ink) {
            scale.snapTo(1.13f)
            scale.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        } else scale.snapTo(1f)
    }
    Box(Modifier.size(44.dp).clipToBounds()) {
        Crossfade(preview, animationSpec = if (ink) snap() else tween(165), label = "camera-gallery-thumbnail") { bitmap ->
            if (bitmap != null) Image(remember(bitmap) { bitmap.asImageBitmap() }, null,
                Modifier.size(44.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value }
                    .testTag("camera-gallery-thumbnail"), contentScale = ContentScale.Crop)
        }
    }
}
