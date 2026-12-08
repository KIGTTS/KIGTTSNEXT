@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.kigtts.next.ui.home

import androidx.compose.foundation.interaction.*
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.kigtts.next.state.*
import com.kigtts.next.theme.LocalInkScreen
import com.kigtts.next.ui.components.*
import com.kigtts.next.ui.components.reorder.*

@Composable
fun QuickTextPanel(state: AppState, phrases: List<QuickPhrase>, categories: List<String>, model: AppViewModel, motion: HomeSheetMotion, modifier: Modifier = Modifier) {
    val singleRow by remember(motion) { derivedStateOf { motion.height <= 192f } }
    val density = androidx.compose.ui.platform.LocalDensity.current
    var width by remember { mutableIntStateOf(0) }
    Box(modifier.onSizeChanged { width = it.width }) {
        val columns = with(density) { quickPhraseColumns(width.toDp().value - 16f) }
        QuickTextContent(state, phrases, categories, model, singleRow, columns, Modifier.fillMaxSize(),
            categoryOpacity = { ((motion.height - 96f) / (HomePanelSizes.PEEK - 96f)).coerceIn(0f, 1f) })
    }
}

@Composable
fun QuickTextContent(state: AppState, phrases: List<QuickPhrase>, categories: List<String>, model: AppViewModel,
    singleRow: Boolean, columns: Int, modifier: Modifier = Modifier, categoryOpacity: () -> Float = { 1f }) {
    val ink = LocalInkScreen.current
    val feedback = rememberDragFeedback()
    val drag = rememberReorderDrag({ emptyList() }, horizontalOnly = singleRow, animateDrop = !ink,
        feedback = feedback, move = model.quickTexts::movePhrase)
    var width by remember { mutableIntStateOf(0) }
    val grouped = remember(phrases) { phrases.groupBy { it.category } }
    val layouts = rememberSaveableStateHolder()
    var menu by remember { mutableStateOf<QuickTextMenuTarget?>(null) }
    var editGroup by remember { mutableStateOf<String?>(null) }
    Box(modifier.padding(horizontal = 8.dp).onSizeChanged { width = it.width }.testTag("quick-sort-pane").reorderGestures(drag,
        onStart = model.quickSort::begin, onStationaryHold = { menu = it.menuTarget() })) {
        Column(Modifier.fillMaxSize()) {
            // The pager changes axis with the layout. Keep the fade outside that keyed
            // pager so rebuilding it cannot discard the outgoing list before it fades.
            val layout: @Composable (Boolean) -> Unit = { isRow ->
                layouts.SaveableStateProvider(isRow) {
                    CategoryContentMotion(state.selectedCategory, categories, drag.key == null && isRow == singleRow,
                        model::category, vertical = isRow) { category, active ->
                        QuickPhraseLayout(grouped[category].orEmpty(), isRow, columns, model, drag,
                            active && isRow == singleRow)
                    }
                }
            }
            val viewport = Modifier.weight(1f).fillMaxWidth()
            if (ink) Box(viewport, propagateMinConstraints = true) { layout(singleRow) }
            else AnimatedContent(singleRow, viewport, label = "quick-text-layout-mode",
                transitionSpec = { fadeIn(tween(180)).togetherWith(fadeOut(tween(140))).using(null) }) { layout(it) }
            CategoryTabs(state, categories, model, Modifier.graphicsLayer { alpha = categoryOpacity() })
        }
        PhraseEdgeTransfer(drag, state.selectedCategory, categories, width.toFloat(), model, enabled = !singleRow)
        QuickPhraseDragOverlay(drag, phrases, singleRow, columns, model)
    }
    QuickTextContextMenu(menu, model, { menu = null }, { editGroup = it })
    editGroup?.let { EditCategoryDialog(it, categories, model) { editGroup = null } }
}

@Composable
internal fun PhraseTile(phrase: QuickPhrase, select: () -> Unit, neighbors: CornerNeighbors,
    pressed: Boolean, neighborPressed: Boolean, source: MutableInteractionSource, modifier: Modifier,
    repository: com.kigtts.next.media.MediaRepository, hidden: Boolean = false, elevation: androidx.compose.ui.unit.Dp = 0.dp) {
    val ink = LocalInkScreen.current
    val shape = homeCardShape(neighbors, !ink && pressed, !ink && neighborPressed)
    // A local shadow follows the translated floating card. Platform elevation projects
    // against the window light and can separate from a card lifted from the final row.
    val lifted = if (!ink && elevation > 0.dp) Modifier.dropShadow(shape,
        Shadow(radius = 12.dp, color = Color.Black.copy(alpha = .2f * (elevation.value / 8f).coerceIn(0f, 1f)),
            offset = DpOffset(0.dp, 4.dp))) else Modifier
    Surface(onClick = feedbackClick(select), interactionSource = source,
        modifier = modifier.then(lifted).homePreviewRegion("phrase/" + phrase.id).then(if (hidden) Modifier.clearAndSetSemantics {} else Modifier.testTag("quick-phrase-" + phrase.id)),
        color = quickPhraseColor(phrase), contentColor = quickPhraseContentColor(phrase), shape = shape,
        border = if (ink) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface) else null) {
        Box(Modifier.fillMaxSize()) {
        com.kigtts.next.ui.media.PhraseMediaBackdrop(phrase, repository, Modifier.matchParentSize(), quickPhraseColor(phrase))
        QuickPhraseText(phrase, Modifier.fillMaxHeight().fillMaxWidth(if (phrase.mediaId == null) 1f else .60f)
            .padding(start = 12.dp, end = if (phrase.mediaId == null) 12.dp else 4.dp, top = 12.dp, bottom = 12.dp))
        }
    }
}
