package com.kigtts.next.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kigtts.next.i18n.uiText
import com.kigtts.next.theme.ThemeIcon
import com.kigtts.next.theme.ThemeText
import kotlin.math.abs

// Match the web indicators. Only a change of side or readiness invalidates the pill.
internal const val INK_SWIPE_START_DP = 22f
private const val COMMIT_DP = 76f

internal enum class InkSwipeHint(val sketch: Boolean, val ready: Boolean) {
    SKETCH(true, false), SKETCH_READY(true, true), CAMERA(false, false), CAMERA_READY(false, true)
}

@Stable
internal class InkHomeSwipe(
    private val openSketch: () -> Unit,
    private val openCamera: () -> Unit,
    private val cameraAllowed: (Offset) -> Boolean,
) {
    var hint by mutableStateOf<InkSwipeHint?>(null)
        private set

    fun update(dxDp: Float, start: Offset) {
        hint = when {
            abs(dxDp) < INK_SWIPE_START_DP -> null
            dxDp >= COMMIT_DP -> InkSwipeHint.SKETCH_READY
            dxDp > 0 -> InkSwipeHint.SKETCH
            !cameraAllowed(start) -> null
            dxDp <= -COMMIT_DP -> InkSwipeHint.CAMERA_READY
            else -> InkSwipeHint.CAMERA
        }
    }

    fun finish(released: Boolean) {
        val selected = hint
        hint = null
        if (!released || selected?.ready != true) return
        if (selected.sketch) openSketch() else openCamera()
    }
}

@Composable
internal fun BoxScope.InkHomeSwipeHint(swipe: InkHomeSwipe) {
    val hint = swipe.hint ?: return
    val colors = MaterialTheme.colorScheme
    val foreground = if (hint.ready) colors.surface else colors.onSurface
    val fill = if (hint.ready) colors.onSurface else colors.surface
    val edge = if (hint.sketch) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight
    Row(
        Modifier.align(edge).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(horizontal = 8.dp).testTag("ink-home-swipe")
            .background(fill, CircleShape).border(2.dp, colors.onSurface, CircleShape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThemeIcon(if (hint.sketch) Icons.Default.Draw else Icons.Default.PhotoCamera, null, Modifier.size(20.dp), foreground)
        ThemeText(uiText(if (hint.sketch) "quick.sketch" else "quick.camera"), color = foreground,
            style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
