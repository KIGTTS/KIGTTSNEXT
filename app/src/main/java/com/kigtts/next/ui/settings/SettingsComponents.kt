package com.kigtts.next.ui.settings

import com.kigtts.next.ui.components.animateEnabled
import com.kigtts.next.ui.components.keepColorsWhenLocked

import com.kigtts.next.ui.components.feedbackChange

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.kigtts.next.ui.components.feedbackClick
import com.kigtts.next.theme.themeFill
import com.kigtts.next.theme.inkControl
import com.kigtts.next.theme.LocalInkScreen
import com.kigtts.next.theme.ThemeText
import com.kigtts.next.theme.ThemeIcon

internal enum class SettingPosition { SINGLE, FIRST, MIDDLE, LAST }

internal fun groupedSettingShape(position: SettingPosition, outer: CornerBasedShape): RoundedCornerShape {
    val inner = CornerSize(4.dp)
    return RoundedCornerShape(
        topStart = if (position in setOf(SettingPosition.SINGLE, SettingPosition.FIRST)) outer.topStart else inner,
        topEnd = if (position in setOf(SettingPosition.SINGLE, SettingPosition.FIRST)) outer.topEnd else inner,
        bottomStart = if (position in setOf(SettingPosition.SINGLE, SettingPosition.LAST)) outer.bottomStart else inner,
        bottomEnd = if (position in setOf(SettingPosition.SINGLE, SettingPosition.LAST)) outer.bottomEnd else inner)
}

private class SettingCorners(val topStart: State<Dp>, val topEnd: State<Dp>, val bottomEnd: State<Dp>,
    val bottomStart: State<Dp>) {
    fun shape() = RoundedCornerShape(topStart.value, topEnd.value, bottomEnd.value, bottomStart.value)
}

@Composable internal fun animatedSettingShape(position: SettingPosition, outer: CornerBasedShape): RoundedCornerShape =
    animatedSettingCorners(position, outer).shape()

@Composable private fun animatedSettingCorners(position: SettingPosition, outer: CornerBasedShape): SettingCorners {
    val density = LocalDensity.current
    val target = remember(position, outer) { groupedSettingShape(position, outer) }
    @Composable fun corner(size: CornerSize, label: String) = animateDpAsState(
        with(density) { size.toPx(Size.Zero, density).toDp() }, tween(180), label = label)
    val topStart = corner(target.topStart, "setting-top-start")
    val topEnd = corner(target.topEnd, "setting-top-end")
    val bottomEnd = corner(target.bottomEnd, "setting-bottom-end")
    val bottomStart = corner(target.bottomStart, "setting-bottom-start")
    return remember(topStart, topEnd, bottomEnd, bottomStart) { SettingCorners(topStart, topEnd, bottomEnd, bottomStart) }
}

@Composable
internal fun SettingsLayout(content: @Composable ColumnScope.() -> Unit) {
    com.kigtts.next.ui.components.ReadablePage(840.dp) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(com.kigtts.next.ui.navigation.pageContentPadding()),
        verticalArrangement = Arrangement.spacedBy(20.dp), content = content)
    }
}

@Composable
internal fun SettingsGroup(title: String, subtitle: String = "", headerAction: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit) {
    com.kigtts.next.theme.AppearanceCardSurface(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().settingFocus(title).padding(8.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            if (title.isNotBlank() || subtitle.isNotBlank() || headerAction != null) {
                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (title.isNotBlank() || headerAction != null) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically) {
                            if (title.isNotBlank()) ThemeText(title, Modifier.weight(1f).semantics { heading() },
                                style = MaterialTheme.typography.titleMedium)
                            headerAction?.invoke()
                        }
                    }
                    if (subtitle.isNotBlank()) ThemeText(subtitle, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(2.dp),content=content)
        }
    }
}

@Composable
internal fun SettingItem(title: String, summary: String, icon: ImageVector?, position: SettingPosition,
    modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {},
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    badge: com.kigtts.plugin.api.PluginBadge? = null,
    corners: CornerBasedShape = MaterialTheme.shapes.small,
    interaction: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit = {}) {
    val animatedCorners = animatedSettingCorners(position, corners)
    val action = if (onClick == null) interaction else Modifier.clickable(enabled = enabled, onClick = feedbackClick(onClick))
    val ink = LocalInkScreen.current
    val scheme = MaterialTheme.colorScheme
    val contentColor = if (ink) scheme.onSurface else contentColorFor(scheme.surfaceContainerLow)
    val fill = if (ink) Modifier.inkControl(animatedCorners.shape())
        else Modifier.themeFill { it.surfaceContainerLow }
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Column(modifier.fillMaxWidth().graphicsLayer { shape = animatedCorners.shape(); clip = true }.settingFocus(title).then(action)
            .then(fill).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (leading != null || icon != null || badge != null) com.kigtts.next.ui.components.PluginIconBadge(badge) {
                    if (leading != null) leading() else if (icon != null) ThemeIcon(icon,null,Modifier.size(24.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
                    else Spacer(Modifier.size(24.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ThemeText(title, style = MaterialTheme.typography.titleMedium)
                    if (summary.isNotBlank()) ThemeText(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                trailing()
            }
            content()
        }
    }
}

@Composable
internal fun ToggleSetting(title: String, summary: String, icon: ImageVector?, checked: Boolean, onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier, position: SettingPosition = SettingPosition.SINGLE, enabled: Boolean = true,
    preserveColorWhenLocked: Boolean = false) {
    SettingItem(title, summary, icon, position,
        modifier = modifier,
        interaction = Modifier.toggleable(checked, enabled = enabled, role = Role.Switch,
            onValueChange = feedbackChange(onChange)).semantics { contentDescription = title },
        enabled = enabled, trailing = {
        val scheme = MaterialTheme.colorScheme
        Switch(checked, onCheckedChange = null, enabled = enabled,
            colors = if (LocalInkScreen.current) SwitchDefaults.colors(
                checkedThumbColor = scheme.onSurface, checkedTrackColor = scheme.surface, checkedBorderColor = scheme.onSurface,
                uncheckedThumbColor = scheme.onSurface, uncheckedTrackColor = scheme.surface, uncheckedBorderColor = scheme.onSurface,
                disabledCheckedThumbColor = scheme.onSurface, disabledCheckedTrackColor = scheme.surface, disabledCheckedBorderColor = scheme.onSurface,
                disabledUncheckedThumbColor = scheme.onSurface, disabledUncheckedTrackColor = scheme.surface, disabledUncheckedBorderColor = scheme.onSurface,
            ) else if (preserveColorWhenLocked) SwitchDefaults.colors().keepColorsWhenLocked()
                else SwitchDefaults.colors().animateEnabled(enabled),
        )
    })
}
