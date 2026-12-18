package com.kigtts.next.ui.cards.camera

import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.kigtts.next.media.color.*
import com.kigtts.next.ui.components.feedbackClick

@Composable internal fun CameraEffectPicker(selected: PhotoEffect, effects: PhotoEffects, enabled: Boolean, vertical: Boolean,
    choose: (PhotoEffect) -> Unit) {
    val copy = rememberCameraCopy()
    val tile: @Composable (PhotoEffect) -> Unit = { effect ->
        val amount = effects.amount(effect)
        val active = amount > 0f
        Surface(onClick = feedbackClick { choose(effect) }, enabled = enabled, modifier = Modifier.size(80.dp).testTag("camera-effect/"+effect.name)
            .semantics { this.selected = selected == effect }, shape = RoundedCornerShape(12.dp),
            border = when {
                selected == effect -> BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
                active -> BorderStroke(2.dp, MaterialTheme.colorScheme.primaryContainer)
                else -> null
            }) {
            Box(Modifier.fillMaxSize()) {
                val preview = rememberCameraLookThumbnail("effect/${effect.name}") {
                    applyPhotoEffects(it, PhotoEffects.NONE.with(effect, .8f))
                }
                if (preview != null) Image(preview, null, Modifier.fillMaxSize())
                CameraStrengthBadge(amount, selected == effect, "camera-effect-percent/" + effect.name)
                Surface(Modifier.align(Alignment.BottomStart), color = Color.Black.copy(alpha = .68f)) {
                    Text((if (active) "• " else "") + copy.label(effect),
                        Modifier.padding(6.dp), color = Color.White, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
    if (vertical) LazyColumn(Modifier.width(80.dp).fillMaxHeight(), reverseLayout = true, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(PhotoEffect.entries, key = { it.name }) { tile(it) }
    } else LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(PhotoEffect.entries, key = { it.name }) { tile(it) } }
}
