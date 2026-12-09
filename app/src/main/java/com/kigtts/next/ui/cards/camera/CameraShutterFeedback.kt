package com.kigtts.next.ui.cards.camera

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.kigtts.next.theme.LocalInkScreen

internal class CameraShutterFeedback {
    private var sound: CameraShutterSound? = null
    var shot by mutableIntStateOf(0); private set

    fun loadSound(context: Context) {
        sound = runCatching { CameraShutterSound(context) }.getOrNull()
    }

    fun expose() {
        shot++
        sound?.play()
    }

    fun releaseSound() {
        sound?.release()
        sound = null
    }
}

@Composable
internal fun rememberCameraShutterFeedback(soundEnabled: Boolean): CameraShutterFeedback {
    val feedback = remember { CameraShutterFeedback() }
    val context = LocalContext.current.applicationContext
    DisposableEffect(feedback, soundEnabled, context) {
        if (soundEnabled) feedback.loadSound(context)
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
