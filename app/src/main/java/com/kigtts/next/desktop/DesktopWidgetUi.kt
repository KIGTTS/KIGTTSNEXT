package com.kigtts.next.desktop

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.background
import androidx.glance.layout.size
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.unit.dp
import com.kigtts.next.R
import com.kigtts.next.theme.CornerLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun <T> desktopWidgetData(initial: T, initialRevision: Int, load: suspend () -> T): T {
    val revision by DesktopUpdates.revision.collectAsState()
    return produceState(initial, revision) {
        if (revision != initialRevision) value = withContext(Dispatchers.IO) { load() }
    }.value
}

// Shape drawables are drawn in the launcher's actual view bounds, including on Android 10.
internal fun GlanceModifier.desktopSurface(@DrawableRes shape: Int, color: Color) =
    background(ImageProvider(shape), alpha = color.alpha,
        colorFilter = ColorFilter.tint(ColorProvider(color.copy(alpha = 1f))))

@DrawableRes
internal fun desktopContainerShape(level: CornerLevel): Int = when (level) {
    CornerLevel.SMALL -> R.drawable.widget_surface_small
    CornerLevel.MEDIUM -> R.drawable.widget_surface_medium
    CornerLevel.LARGE -> R.drawable.widget_surface_large
}

internal fun desktopContainerRadius(level: CornerLevel) = level.radius

@DrawableRes
internal fun quickEntryShape(level: CornerLevel, index: Int, last: Int, vertical: Boolean): Int {
    if (level == CornerLevel.SMALL || index in 1 until last) return R.drawable.widget_join_middle
    val first = index == 0
    return when (level) {
        CornerLevel.SMALL -> R.drawable.widget_join_middle
        CornerLevel.MEDIUM -> if (vertical) {
            if (first) R.drawable.widget_quick_top_medium else R.drawable.widget_quick_bottom_medium
        } else if (first) R.drawable.widget_quick_left_medium else R.drawable.widget_quick_right_medium
        CornerLevel.LARGE -> if (vertical) {
            if (first) R.drawable.widget_quick_top_large else R.drawable.widget_quick_bottom_large
        } else if (first) R.drawable.widget_quick_left_large else R.drawable.widget_quick_right_large
    }
}

@DrawableRes
internal fun desktopJoinedShape(index: Int, count: Int, vertical: Boolean = false): Int = when {
    count == 1 -> R.drawable.widget_pill
    index == 0 -> if (vertical) R.drawable.widget_join_top else R.drawable.widget_join_left
    index == count - 1 -> if (vertical) R.drawable.widget_join_bottom else R.drawable.widget_join_right
    else -> R.drawable.widget_join_middle
}

@Composable
internal fun DesktopGlyph(@DrawableRes icon: Int, ink: Color, edge: Int) =
    Image(ImageProvider(icon), null, GlanceModifier.size(edge.dp), colorFilter = ColorFilter.tint(ColorProvider(ink)))
