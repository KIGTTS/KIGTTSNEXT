@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package com.kigtts.next.ui.cards

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import com.kigtts.next.cards.*
import com.kigtts.next.ui.media.MotionPhotoControls
import com.kigtts.next.ui.media.MotionPhotoPlayback
import com.kigtts.next.ui.media.MotionPhotoVideo
import com.kigtts.plugin.api.PolaroidCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Stable
internal class CardMotionPreview(val clip: CardMotionClip, val overlay: Bitmap, val effect: CardMotionPaperEffect) {
    val playback = MotionPhotoPlayback()
}

/** Only a preview requests this metadata/overlay; gallery and flip-page thumbnails remain ordinary stills. */
@Composable internal fun rememberCardMotionPreview(stickers: StickerRepository, card: PolaroidCard): CardMotionPreview? {
    val frame = stickers.frameStyle(card)
    val loaded by produceState<CardMotionPreview?>(null, stickers, card, frame) {
        value = withContext(Dispatchers.IO) {
            val source = CardMotionRepository(stickers).get(card.imageId)?.withPhotoStyle(card.photoStyle, stickers::imageFile) ?: return@withContext null
            val overlay = PolaroidRenderer.renderBitmap(stickers, card, transparentPhoto = true, maximumHeight = 720)
            CardMotionPreview(source, overlay, CardMotionPaperEffect(card, frame, overlay, source.colorMatrix, true, source.lut, source.lutStrength, source.effects))
        }
    }
    // The GL producer can still be releasing its bounded overlay after disposal.
    return loaded
}

@Composable internal fun CardMotionControls(preview: CardMotionPreview, enabled: Boolean, modifier: Modifier = Modifier) {
    MotionPhotoControls(preview.playback, enabled, modifier.testTag("card-motion-controls"))
}

@Composable internal fun CardMotionVideo(preview: CardMotionPreview, enabled: Boolean, modifier: Modifier = Modifier) {
    val size = IntSize(preview.overlay.width.coerceAtLeast(2) / 2 * 2, preview.overlay.height.coerceAtLeast(2) / 2 * 2)
    MotionPhotoVideo(preview.playback, Uri.fromFile(preview.clip.video), enabled, modifier.testTag("card-motion-paper"),
        duration = preview.clip.durationMs, frameSize = size, effects = listOf(preview.effect))
}
