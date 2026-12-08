package com.kigtts.next.ui.onboarding

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.kigtts.next.i18n.uiText

@Composable
internal fun OnboardingWelcomeArt(modifier: Modifier, active: Boolean, reducedMotion: Boolean, tilt: State<Offset>) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val drawing by WelcomeIllustration.drawings.collectAsState()
    val motion = remember { WelcomeMotion() }
    val ink = com.kigtts.next.theme.LocalInkScreen.current
    val still = remember { WelcomePose(alpha = 1f) }
    val description = uiText("onboarding.welcome.art")
    LaunchedEffect(context) { WelcomeIllustration.prepare(context) }
    val present = drawing != null
    LaunchedEffect(present, active, reducedMotion, owner, tilt, ink) {
        if (!present || !active || ink) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var previous = withFrameNanos { it }
            while (true) withInfiniteAnimationFrameNanos { frame ->
                val dt = ((frame - previous) / 1_000_000_000.0).toFloat().coerceIn(.001f, .032f)
                previous = frame
                motion.step(dt, tilt.value, reducedMotion)
            }
        }
    }
    val artwork = drawing
    val interactive = artwork?.layers?.isNotEmpty() == true
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.aspectRatio(WELCOME_ART_ASPECT).clipToBounds()
            .semantics { contentDescription = description }
            .then(if (interactive && !ink) Modifier.interactWithWelcome(motion) else Modifier)) {
            if (artwork != null) Box(Modifier.matchParentSize().graphicsLayer {
                val pose = if (ink) still else motion.pose
                alpha = pose.alpha
                val unit = size.width / WELCOME_ART_WIDTH
                translationX = pose.bodyShift.x * unit
                translationY = 18.dp.toPx() * pose.entranceY + pose.bodyShift.y * unit
                rotationZ = pose.bodyRoll
                transformOrigin = TransformOrigin(990f / WELCOME_ART_WIDTH, (1036f + WELCOME_ORIGIN_Y) / WELCOME_ART_HEIGHT)
            }) {
                val renderer = remember(artwork) { WelcomeRenderer(artwork) }
                Canvas(Modifier.matchParentSize()) {
                    drawIntoCanvas {
                        val canvas = it.nativeCanvas
                        val mark = canvas.save()
                        canvas.scale(size.width / WELCOME_ART_WIDTH, size.height / WELCOME_ART_HEIGHT)
                        renderer.draw(canvas, if (ink) still else motion.pose)
                        canvas.restoreToCount(mark)
                    }
                }
            }
        }
    }
}

private fun Modifier.interactWithWelcome(motion: WelcomeMotion) = pointerInput(motion) {
    try {
        awaitPointerEventScope {
            var selected: androidx.compose.ui.input.pointer.PointerId? = null
            while (true) {
                val event = awaitPointerEvent()
                val change = if (selected == null) event.changes.firstOrNull()
                    else event.changes.firstOrNull { it.id == selected }
                if (change == null) continue
                val position = Offset(change.position.x * WELCOME_ART_WIDTH / size.width,
                    change.position.y * WELCOME_ART_HEIGHT / size.height - WELCOME_ORIGIN_Y)
                when {
                    change.changedToDownIgnoreConsumed() && selected == null -> {
                        if (motion.press(position)) { selected = change.id; change.consume() }
                    }
                    change.changedToUpIgnoreConsumed() && selected == change.id -> {
                        motion.release()
                        if (change.type == PointerType.Mouse) motion.hover(position)
                        selected = null
                        change.consume()
                    }
                    change.pressed && selected == change.id -> {
                        motion.drag(position)
                        change.consume()
                    }
                    change.type == PointerType.Mouse -> motion.hover(if (event.type == PointerEventType.Exit) null else position)
                }
            }
        }
    } finally {
        motion.release()
        motion.hover(null)
    }
}
