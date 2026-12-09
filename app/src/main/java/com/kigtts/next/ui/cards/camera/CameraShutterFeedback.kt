package com.kigtts.next.ui.cards.camera

import android.media.MediaActionSound
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import com.kigtts.next.theme.LocalInkScreen

internal class CameraShutterFeedback {
    private var sound: MediaActionSound? = null
    var shot by mutableIntStateOf(0); private set

    fun loadSound() {
        runCatching { MediaActionSound().also { sound = it; it.load(MediaActionSound.SHUTTER_CLICK) } }
    }

    fun expose() {
        shot++
        runCatching { sound?.play(MediaActionSound.SHUTTER_CLICK) }
    }

    fun releaseSound() {
        sound?.release()
        sound = null
    }
}

@Composable
internal fun rememberCameraShutterFeedback(soundEnabled: Boolean): CameraShutterFeedback {
    val feedback = remember { CameraShutterFeedback() }
    DisposableEffect(feedback, soundEnabled) {
        if (soundEnabled) feedback.loadSound()
        onDispose { feedback.releaseSound() }
    }
    return feedback
}

@Composable
internal fun CameraShutterShade(feedback: CameraShutterFeedback, modifier: Modifier) {
    if (LocalInkScreen.current) return
    val opacity = remember { Animatable(0f) }
    val shot = feedback.shot
    LaunchedEffect(shot) {
        if (shot == 0) return@LaunchedEffect
        opacity.snapTo(.24f)
        opacity.animateTo(0f, tween(135, easing = LinearOutSlowInEasing))
    }
    Box(modifier.drawBehind { if (opacity.value > 0f) drawRect(Color.Black, alpha = opacity.value) })
}
