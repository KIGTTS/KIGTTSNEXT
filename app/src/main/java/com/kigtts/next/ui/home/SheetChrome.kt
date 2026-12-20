@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.kigtts.next.ui.home

import com.kigtts.next.ui.onboarding.HomeTip
import com.kigtts.next.ui.onboarding.homeTipAnchor
import com.kigtts.next.i18n.uiText
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TextSnippet
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.kigtts.next.state.*
import com.kigtts.next.ui.components.*
import com.kigtts.next.theme.LocalInkScreen
import com.kigtts.next.theme.themeFill
import com.kigtts.next.theme.ThemeIcon
import com.kigtts.next.theme.ThemeText
import com.kigtts.next.ui.plugins.SlotActions
import com.kigtts.plugin.api.UiSlot
import com.kigtts.plugin.api.PluginGesture

@Composable
fun SheetChrome(state: AppState, model: AppViewModel, motion: HomeSheetMotion, editPhrases: () -> Unit) {
    val open = state.panel != null
    val openCamera = homeCameraShortcut(model)
    val progress = ((motion.height - HomePanelSizes.COLLAPSED) /
        (HomePanelSizes.PEEK - HomePanelSizes.COLLAPSED)).coerceIn(0f, 1f)
    val sideSize = (48f - 16f * progress).dp
    val chromeHeight = (64f - 16f * progress).dp
    val sources = remember { List(5) { MutableInteractionSource() } }
    val shapes = IconButtonDefaults.shapes(RoundedCornerShape(sideSize / 2), RoundedCornerShape(8.dp))
    val context = model.context()
    val startSlot = open && remember(context, state.pluginRevision) { model.registry.actions(UiSlot.QUICK_PANEL_START, context).isNotEmpty() }
    val endSlot = open && remember(context, state.pluginRevision) { model.registry.actions(UiSlot.QUICK_PANEL_END, context).isNotEmpty() }
    val ink = LocalInkScreen.current
    val startTarget = if (startSlot) 1f else 0f
    val endTarget = if (endSlot) 1f else 0f
    val startAmount = if (ink) startTarget else animateFloatAsState(
        startTarget, MaterialTheme.motionScheme.fastSpatialSpec(), label = "dock-start-slot").value
    val endAmount = if (ink) endTarget else animateFloatAsState(
        endTarget, MaterialTheme.motionScheme.fastSpatialSpec(), label = "dock-end-slot").value
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(chromeHeight)
        .snackbarAnchor(!state.subtitleExpanded && motion.height <= 80f).testTag("portrait-bottom-bar")) {
        val a = startAmount.coerceIn(0f, 1f); val b = endAmount.coerceIn(0f, 1f)
        val paging = LocalQuickPaging.current
        val keyAmount = if (paging == null) 0f else progress
        val gaps = (2f + a + b + 2f * keyAmount) * 6f
        val free = (maxWidth.value - 2 * sideSize.value - gaps).coerceAtLeast(0f)
        val handleMin = 88f - 40f * keyAmount
        val pillWidth = ((free - handleMin - 32f * (a + b)) / 2f).coerceIn(0f, 72f) * keyAmount
        val slotWidth = ((free - 2 * pillWidth - handleMin) / (a + b).coerceAtLeast(1f)).coerceIn(0f, 64f)
        val centerWidth = (free - (a + b) * slotWidth - 2 * pillWidth).coerceAtLeast(0f)
        val base = listOf(sideSize.value, slotWidth * a, centerWidth, slotWidth * b, sideSize.value)
        val widths = rememberBalancedWidths(base, sources)
        Row(Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically) {
            // Five stable identities: inserting extension slots must never dispose the live drag node.
            (0..4).forEach { index -> key(index) {
                val width = widths[index].dp
                if (index == 4 && paging != null && pillWidth > 0f) {
                    QuickPageCapsule(paging, true, false, Modifier.width(pillWidth.dp).height(32.dp))
                    Spacer(Modifier.width((6f * keyAmount).dp))
                }
                when (index) {
                    0 -> ToolButton(if (open) uiText("quick.edit") else uiText("quick.sketch"), if (open) Icons.Default.Edit else Icons.Default.Draw,
                        { if (open) editPhrases() else model.openSidePage(SidePage.SKETCH) },
                        Modifier.width(width).testTag("dock-start").homePreviewRegion("dock-start").homeTipAnchor(HomeTip.QUICK_EDIT, enabled = !motion.active), sources[0], shapes, size = sideSize)
                    1 -> SlotActions(UiSlot.QUICK_PANEL_START, model.registry, model::invoke, Modifier.width(width).clipToBounds(), context = context, revision = state.pluginRevision, visible = startSlot)
                    2 -> DockHandle(state, model, motion, sources[2], progress, Modifier.width(width).height(chromeHeight))
                    3 -> SlotActions(UiSlot.QUICK_PANEL_END, model.registry, model::invoke, Modifier.width(width).clipToBounds(), context = context, revision = state.pluginRevision, visible = endSlot)
                    4 -> ToolButton(if (open) uiText("quick.collapse") else uiText("quick.camera"), if (open) Icons.Default.ExpandMore else Icons.Default.PhotoCamera,
                        { if (open) model.closePanel() else openCamera(false) },
                        Modifier.width(width).testTag("dock-end").homePreviewRegion("dock-end"), sources[4], shapes, size = sideSize,
                        onLongClick = if (open) null else ({ openCamera(true) }),
                        iconBlend = ToolIconBlend(Icons.Default.PhotoCamera, Icons.Default.ExpandMore, progress))
                }
                if (index == 0 && paging != null && pillWidth > 0f) {
                    Spacer(Modifier.width((6f * keyAmount).dp))
                    QuickPageCapsule(paging, false, false, Modifier.width(pillWidth.dp).height(32.dp))
                }
                if (index < 4) Spacer(Modifier.width((when (index) { 0 -> a; 3 -> b; else -> 1f } * 6f).dp))
            } }
        }
    }
}

@Composable
private fun DockHandle(state: AppState, model: AppViewModel, motion: HomeSheetMotion,
    source: MutableInteractionSource, progress: Float, modifier: Modifier) {
    val open = state.panel != null
    val context = model.context()
    val longPress = remember(context, state.pluginRevision) {
        model.registry.gestureActions(PluginGesture.QUICK_TEXT_LONG_PRESS, context).firstOrNull()
    }
    val action = { if (open) model.closePanel() else model.openPanel(HomePanel.QUICK_TEXT) }
    val click = feedbackClick(action)
    val hold = { if (state.continuousRecognition) model.endVoiceInput(false) else longPress?.let(model::startVoiceInputFromDock); Unit }
    val label = if (state.continuousRecognition) uiText("quick.dock_stop") else if (longPress == null) uiText("quick.dock") else uiText("quick.dock_voice")
    val ink = LocalInkScreen.current
    val pressed = !ink && source.collectIsPressedAsState().value
    val pulling = !ink && motion.active
    val height by animateDpAsState(if (pressed && !open) 44.dp else (48f - 43f * progress + if (pulling) 2f * progress else 0f).dp,
        MaterialTheme.motionScheme.fastSpatialSpec(), label = "dock-handle-height")
    val radius by animateDpAsState(if (pressed && !open) 8.dp else (24f - 21.5f * progress).dp,
        MaterialTheme.motionScheme.fastSpatialSpec(), label = "dock-handle-corner")
    BoxWithConstraints(modifier.then(motion.dragModifier).testTag("sheet-handle"), contentAlignment = Alignment.Center) {
        val gripWidth by animateDpAsState(if (pulling) 88.dp else 76.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "dock-grip-width")
        Box(Modifier.width(maxWidth * (1f - progress) + gripWidth * progress).height(height)
            .testTag("dock-main").homePreviewRegion("dock-handle").homeTipAnchor(HomeTip.PANEL, enabled = !open && !motion.active)
            .clip(RoundedCornerShape(radius)).themeFill { it.primary }
            .clearAndSetSemantics {
                contentDescription = label; role = Role.Button
                onClick { click(); true }
                if (longPress != null) onLongClick(longPress.action.label) { hold(); true }
            }
            .combinedClickable(interactionSource = source, indication = null, role = Role.Button,
                onClick = if (open) action else click, hapticFeedbackEnabled = longPress != null,
                onLongClickLabel = longPress?.action?.label,
                onLongClick = hold),
                contentAlignment = Alignment.Center) {
            Row(Modifier.alpha(1f - progress), verticalAlignment = Alignment.CenterVertically) {
                ThemeIcon(Icons.AutoMirrored.Filled.TextSnippet, null, Modifier.size((24f - 8f * progress).dp),
                    tint = MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.width(6.dp))
                ThemeText(label, color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
    }
}
