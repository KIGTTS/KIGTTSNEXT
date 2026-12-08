@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.kigtts.next.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.*
import com.kigtts.plugin.api.PluginIcon
import com.kigtts.next.theme.ThemeIcon
import com.kigtts.next.theme.ThemeText
import com.kigtts.next.theme.LocalInkScreen

fun PluginIcon.vector(): ImageVector = when (this) {
    PluginIcon.INFO -> Icons.Default.Info
    PluginIcon.MIC -> Icons.Default.Mic
    PluginIcon.SPEAKER -> Icons.AutoMirrored.Filled.VolumeUp
    PluginIcon.ADD -> Icons.Default.Add
    PluginIcon.MENU -> Icons.Default.MoreHoriz
    PluginIcon.SETTINGS -> Icons.Default.Tune
    PluginIcon.TEXT -> Icons.Default.TextFields
    PluginIcon.STAR -> Icons.Default.Star
    PluginIcon.HEARING -> Icons.Default.Hearing
    PluginIcon.CLOSE -> Icons.Default.Close
    PluginIcon.PIN -> Icons.Default.PushPin
    PluginIcon.EDIT -> Icons.Default.Edit
    PluginIcon.IMAGE -> Icons.Default.Image
    PluginIcon.EXPORT -> Icons.Default.FileUpload
    PluginIcon.NONE -> Icons.Default.Info // Settings/list rows omit this sentinel before rendering.
    PluginIcon.ROBOT2 -> Robot2Icon
}

@Composable
fun ToolButton(
    label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    shapes: IconButtonShapes = IconButtonDefaults.shapes(
        shape = RoundedCornerShape(16.dp), pressedShape = RoundedCornerShape(8.dp)),
    colors: IconButtonColors = compactTonalIconColors(),
    size: Dp = 32.dp,
    enabled: Boolean = true,
    busy: Boolean = false,
    iconSize: Dp = size / 2,
    onLongClick: (() -> Unit)? = null,
    iconBlend: ToolIconBlend? = null,
    badge: com.kigtts.plugin.api.PluginBadge? = null,
    inkOutline: Boolean = true,
    overlay: @Composable () -> Unit = {},
) {
    val ink = LocalInkScreen.current
    val targetIconSize = if (busy) size / 2 else iconSize
    val iconExtent = if (ink) targetIconSize else animateDpAsState(targetIconSize,
        MaterialTheme.motionScheme.fastSpatialSpec(), label = "tool-icon-size").value
    val working = if (busy) com.kigtts.next.i18n.uiText("ui.working") else null
    val press = rememberImmediateButtonPress(interactionSource)
    LaunchedEffect(enabled) { if (!enabled) press.cancel() }
    IconActionHint(label, onLongClick != null) {
        val action = feedbackClick { if (!ink) press.click(); onClick() }
        val bounds = modifier.iconLongAction(enabled, onLongClick)
            .then(if (enabled && !ink) Modifier.immediateButtonPress(press) else Modifier).height(size).widthIn(min = size)
            .semantics { contentDescription = label; if (working != null) stateDescription = working }
        val content: @Composable () -> Unit = {
            Box(contentAlignment = Alignment.Center) {
                PluginIconBadge(badge, contained = size < 40.dp) {
                    if (iconBlend == null || ink) AnimatedButtonContent(icon) {
                        ThemeIcon(it, contentDescription = null, modifier = Modifier.size(iconExtent))
                    } else BlendedToolIcon(iconBlend, iconExtent)
                }
                overlay()
                if (ink) {
                    if (busy) CircularProgressIndicator(progress = { 1f },
                        modifier = Modifier.size(size - 4.dp), strokeWidth = 1.dp)
                } else AnimatedVisibility(busy, enter = fadeIn(), exit = fadeOut()) {
                    CircularProgressIndicator(Modifier.size(size - 4.dp), strokeWidth = 2.dp)
                }
            }
        }
        if (ink) InkActionIconButton(action, bounds, enabled, shapes.shape, interactionSource, inkOutline, content)
        else FilledTonalIconButton(onClick = action, modifier = bounds, shapes = shapes, interactionSource = press.native,
            colors = colors.animateEnabled(enabled), enabled = enabled, content = content)
    }
}

@Composable
fun PillButton(
    label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    shapes: ButtonShapes = expressivePillShapes(),
    colors: ButtonColors = compactTonalButtonColors(),
    enabled: Boolean = true,
    badge: com.kigtts.plugin.api.PluginBadge? = null,
    onLongClick: (() -> Unit)? = null,
    inkOutline: Boolean = true,
) {
    val ink = LocalInkScreen.current
    val press = rememberImmediateButtonPress(interactionSource)
    LaunchedEffect(enabled) { if (!enabled) press.cancel() }
    val action = feedbackClick { if (!ink) press.click(); onClick() }
    val bounds = modifier.iconLongAction(enabled, onLongClick)
        .then(if (enabled && !ink) Modifier.immediateButtonPress(press) else Modifier).height(32.dp)
    val padding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
    val content: @Composable RowScope.() -> Unit = {
        AnimatedButtonContent(icon to label) { (image, text) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                PluginIconBadge(badge, contained = true) { ThemeIcon(image, null, Modifier.size(16.dp)) }
                Spacer(Modifier.width(6.dp))
                ThemeText(text, maxLines = 1, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    if (ink) {
        if (inkOutline) ActionButton(action, bounds, enabled, shape = shapes.shape, contentPadding = padding,
            interactionSource = interactionSource, content = content)
        else TextButton(action, bounds, enabled, shape = shapes.shape, colors = inkButtonColors(),
            contentPadding = padding, interactionSource = interactionSource, content = content)
    } else FilledTonalButton(onClick = action, modifier = bounds, shapes = shapes, interactionSource = press.native,
        colors = colors.animateEnabled(enabled), enabled = enabled, contentPadding = padding, content = content)
}

@Composable
fun expressivePillShapes() = ButtonDefaults.shapes(
    shape = RoundedCornerShape(100.dp), pressedShape = RoundedCornerShape(8.dp))
