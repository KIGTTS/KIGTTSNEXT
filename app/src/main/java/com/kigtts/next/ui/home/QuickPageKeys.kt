package com.kigtts.next.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kigtts.next.i18n.uiText
import com.kigtts.next.state.AppViewModel
import com.kigtts.next.theme.LocalInkScreen
import com.kigtts.next.theme.inkControl
import com.kigtts.next.ui.components.compactTonalIconColors
import com.kigtts.next.ui.components.feedbackClick
import kotlinx.coroutines.launch

// Both the row and grid can be composed during a resize. Only the active layout owns the keys.
internal class QuickPaging(val category: String, val categories: List<String>, val select: (String) -> Unit) {
    class Target(val scroll: ScrollableState, val distance: () -> Int)
    var target by mutableStateOf<Target?>(null)
}

internal val LocalQuickPaging = compositionLocalOf<QuickPaging?> { null }

@Composable
internal fun QuickPagingHost(model: AppViewModel, category: String, categories: List<String>, content: @Composable () -> Unit) {
    val enabled by model.quickPageKeys.enabled.collectAsStateWithLifecycle()
    val paging = remember(enabled, category, categories, model) {
        if (enabled) QuickPaging(category, categories, model::category) else null
    }
    CompositionLocalProvider(LocalQuickPaging provides paging, content = content)
}

internal fun quickPageDistance(viewport: Int, item: Int, spacing: Int): Int {
    if (viewport <= 0 || item <= 0) return 0
    if (viewport < item) return viewport
    val stride = item + spacing
    return (viewport + spacing) / stride * stride
}

@Composable
internal fun QuickPageCapsule(paging: QuickPaging, groups: Boolean, vertical: Boolean, modifier: Modifier) {
    val colors = compactTonalIconColors()
    val ink = LocalInkScreen.current
    val scope = rememberCoroutineScope()
    val shell = modifier.testTag(if (groups) "quick-group-keys" else "quick-page-keys").clip(CircleShape)
        .then(if (ink) Modifier.inkControl(CircleShape) else Modifier.background(colors.containerColor))

    @Composable fun Arrow(forward: Boolean, cell: Modifier) {
        val step = if (forward) 1 else -1
        val index = paging.categories.indexOf(paging.category)
        val group = if (index < 0) null else paging.categories.getOrNull(index + step)
        val target = paging.target
        val enabled = when {
            groups -> group != null
            forward -> target?.scroll?.canScrollForward == true
            else -> target?.scroll?.canScrollBackward == true
        }
        val action = feedbackClick {
            if (groups) group?.let(paging.select)
            else if (target != null) scope.launch {
                val delta = step * target.distance().toFloat()
                if (ink) target.scroll.scrollBy(delta) else target.scroll.animateScrollBy(delta)
            }
        }
        val icon = when {
            groups -> if (forward) Icons.Default.ChevronRight else Icons.Default.ChevronLeft
            forward -> Icons.Default.ExpandMore
            else -> Icons.Default.ExpandLess
        }
        val label = when {
            groups -> if (forward) "quick.next_group" else "quick.prev_group"
            forward -> "quick.page_down"
            else -> "quick.page_up"
        }
        Box(cell.clickable(enabled, role = Role.Button, onClick = action), contentAlignment = Alignment.Center) {
            Icon(icon, uiText(label), Modifier.size(if (ink && !enabled) 16.dp else 22.dp),
                tint = if (ink) MaterialTheme.colorScheme.onSurface else colors.contentColor.copy(alpha = if (enabled) 1f else .38f))
        }
    }
    if (vertical) Column(shell) {
        Arrow(false, Modifier.fillMaxWidth().weight(1f))
        Arrow(true, Modifier.fillMaxWidth().weight(1f))
    } else Row(shell) {
        Arrow(false, Modifier.fillMaxHeight().weight(1f))
        Arrow(true, Modifier.fillMaxHeight().weight(1f))
    }
}
