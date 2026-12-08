@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.kigtts.next.ui.home

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt
import com.kigtts.next.state.*
import com.kigtts.next.ui.components.*
import com.kigtts.next.ui.navigation.AppHeader
import com.kigtts.next.ui.navigation.IdleReturnProgress
import com.kigtts.next.ui.navigation.ReturnProgress
import com.kigtts.next.ui.navigation.predictiveReturn
import com.kigtts.next.theme.LocalUseCompactControlPalette

@Composable
fun HomeScreen(
    state: AppState, phrases: List<QuickPhrase>, categories: List<String>, model: AppViewModel,
    openDrawer: () -> Unit,
    back: State<ReturnProgress> = IdleReturnProgress,
    inlineTips: Boolean = false,
) {
    if (!inlineTips) QuickSortPrompt(model.quickSort)
    val sections = rememberSaveableStateHolder()
    val preview = LocalHomePreviewGeometry.current
    SideEffect { preview?.automaticRead = state.autoPlayback }
    val chosenRenderer by model.subtitleRenderer.selection.collectAsState()
    val renderer = chosenRenderer.takeUnless { state.theme.inkScreen }
    val fade = rememberHomeChromeFade(state, model, renderer?.presentation?.homeChrome)
    val exterior = renderer?.presentation?.fullscreenBackground?.takeIf { state.fullscreen && state.mediaId == null }
    var backdropViewport by remember { mutableStateOf(Rect.Zero) }
    Box(Modifier.fillMaxSize().homePreviewRegion("viewport").onGloballyPositioned { backdropViewport = Rect(it.positionInWindow(), androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat())) }
        .then(if (exterior != null) Modifier.background(Color(exterior.toInt())) else Modifier).then(fade.wake)) {
    CompositionLocalProvider(com.kigtts.next.theme.LocalBackdropViewport provides backdropViewport, LocalRecordHomePreview provides true) {
    if (exterior == null) com.kigtts.next.theme.AppearanceBackdrop(state.theme, Modifier.matchParentSize())
    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE)
        LandscapeHomeScreen(state, phrases, categories, model, openDrawer, sections, back, fade)
    else PortraitHomeScreen(state, phrases, categories, model, openDrawer, sections, back, fade)
    }
    }
}

@Composable
private fun PortraitHomeScreen(
    state: AppState, phrases: List<QuickPhrase>, categories: List<String>, model: AppViewModel,
    openDrawer: () -> Unit, sections: SaveableStateHolder, back: State<ReturnProgress>, fade: HomeChromeFade,
) {
    var expandedViewport by remember { mutableFloatStateOf(852f) }
    CompositionLocalProvider(LocalUseCompactControlPalette provides true) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(homeDrawingInsets().only(WindowInsetsSides.Top+WindowInsetsSides.Horizontal))
            .smallWindowSafeArea()) {
            val topMaximum = (maxHeight.value * .4f).coerceAtLeast(112f)
            LaunchedEffect(maxHeight, state.subtitleExpanded) { if (!state.subtitleExpanded) expandedViewport = maxHeight.value }
            val motion = rememberHomeSheet(state, model, expandedViewport)
            val viewport = maxHeight.value
            val captionSpace = remember(motion, viewport) { {
                viewport - 64f - (if (motion.panel == HomePanel.QUICK_TEXT) motion.height else HomePanelSizes.COLLAPSED) -
                    12f - 180f - LISTENING_HANDLE_GAP
            } }
            val captionLayout by remember(captionSpace) { derivedStateOf { listeningLayout(captionSpace()) } }
            val showCaptions = !state.subtitleExpanded && !state.quickTextEditing && state.captionsVisible && captionLayout != ListeningLayout.HIDDEN
            val chromeTarget = if (state.subtitleExpanded || state.quickTextEditing) 0f else 1f
            val chrome = if (state.theme.inkScreen) rememberUpdatedState(chromeTarget) else animateFloatAsState(chromeTarget,
                androidx.compose.animation.core.tween(220), label = "input-chrome-space")
            val enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                expandVertically(androidx.compose.animation.core.tween(220), expandFrom = Alignment.Top)
            val exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                shrinkVertically(androidx.compose.animation.core.tween(220), shrinkTowards = Alignment.Top)
            Column(Modifier.fillMaxSize()) {
                InstantVisibility(!state.subtitleExpanded && !state.quickTextEditing, enter = enter, exit = exit,
                    modifier = Modifier.testTag("header-transition").then(fade.header)) {
                    sections.SaveableStateProvider("header") { AppHeader(state, model, openDrawer) }
                }
                Column(Modifier.weight(1f).horizontalPaddingFrom { 12f * chrome.value.coerceIn(0f, 1f) }) {
                    InstantVisibility(showCaptions, enter = enter, exit = exit,
                        modifier = Modifier.testTag("listening-transition")) {
                        sections.SaveableStateProvider("listening") {
                            ListeningPanel(state, model, topMaximum, captionLayout == ListeningLayout.SINGLE_LINE, captionSpace)
                        }
                    }
                    InstantVisibility(!state.quickTextEditing, enter = enter, exit = exit, modifier = Modifier.fillMaxWidth().weight(1f)) {
                        TextEditor(state, model, showCaptions, !state.subtitleExpanded && motion.panel == HomePanel.QUICK_TEXT,
                            Modifier.fillMaxSize().testTag("editor-area")
                                .then(if (state.fullscreen && state.sidePage == null) Modifier.predictiveReturn(back) else Modifier))
                    }
                    Spacer(Modifier.heightFrom {
                        val reserve = if (motion.panel == HomePanel.QUICK_TEXT) motion.height else HomePanelSizes.COLLAPSED
                        (reserve + 12f) * chrome.value.coerceIn(0f, 1f)
                    })
                }
            }
            InstantVisibility(!state.subtitleExpanded && !state.quickTextEditing, modifier = Modifier.align(Alignment.BottomCenter).then(fade.dock),
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                    slideInVertically(androidx.compose.animation.core.tween(220)) { it },
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                    slideOutVertically(androidx.compose.animation.core.tween(220)) { it }) {
                sections.SaveableStateProvider("quick-text") { HomePanels(state, phrases, categories, model, motion,
                Modifier.layout { measurable, constraints ->
                    val child = measurable.measure(constraints)
                    layout(child.width, child.height) {
                        val preview = if (state.sidePage == null) back.value.progress else 0f
                        child.placeRelative(0, (motion.height.dp.toPx() * preview * .7f).roundToInt())
                    }
                }) }
            }
            InstantVisibility(state.quickTextEditing, modifier = Modifier.fillMaxSize(),
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) + slideInVertically(androidx.compose.animation.core.tween(220)) { it / 6 },
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + slideOutVertically(androidx.compose.animation.core.tween(220)) { it / 6 }) {
                QuickTextEditor(state, phrases, categories, model, Modifier.predictiveReturn(back))
            }
        }
    }
}
