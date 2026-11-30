package com.kigtts.next.quickactions

import android.app.PendingIntent
import android.content.Context
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.toArgb
import com.kigtts.next.R
import com.kigtts.next.desktop.DesktopAppearance
import com.kigtts.next.desktop.DesktopEntry
import com.kigtts.next.desktop.quickEntryShape
import com.kigtts.next.i18n.uiCopy

internal data class LockScreenNotificationButton(@param:DrawableRes val icon: Int, val label: String, val intent: PendingIntent)

internal fun lockScreenNotificationButtons(context: Context) = listOf(
    LockScreenNotificationButton(DesktopEntry.CAPTIONS.icon, context.uiCopy("quick_actions.lock_captions"),
        LockScreenShortcut.shortcutIntent(context, LockScreenTarget.HOME)),
    LockScreenNotificationButton(DesktopEntry.DRAWING.icon, context.uiCopy("quick_actions.lock_sketch"),
        LockScreenShortcut.shortcutIntent(context, LockScreenTarget.SKETCH)),
    LockScreenNotificationButton(DesktopEntry.CAMERA.icon, context.uiCopy("nav.camera"),
        LockScreenShortcut.shortcutIntent(context, LockScreenTarget.CAMERA)),
    LockScreenNotificationButton(R.drawable.ic_lock_shortcut_close, context.uiCopy("action.close"),
        LockScreenShortcut.closeIntent(context)),
)

internal fun lockScreenButtonRow(context: Context, buttons: List<LockScreenNotificationButton>): RemoteViews {
    val appearance = DesktopAppearance.load(context)
    val colors = appearance.colors
    val palette = listOf(colors.primaryContainer to colors.onPrimaryContainer,
        colors.secondaryContainer to colors.onSecondaryContainer, colors.tertiaryContainer to colors.onTertiaryContainer,
        colors.surfaceContainerHighest to colors.onSurface)
    return RemoteViews(context.packageName, R.layout.notification_shortcut_row).apply {
        buttons.forEachIndexed { index, button ->
            val (fill, ink) = palette[index]
            val cell = RemoteViews(context.packageName, R.layout.notification_shortcut_button).apply {
                setImageViewResource(R.id.lock_shortcut_shape, quickEntryShape(appearance.corner, index, buttons.lastIndex, false))
                setInt(R.id.lock_shortcut_shape, "setColorFilter", fill.toArgb())
                setImageViewResource(R.id.lock_shortcut_icon, button.icon)
                setInt(R.id.lock_shortcut_icon, "setColorFilter", ink.toArgb())
                setTextViewText(R.id.lock_shortcut_label, button.label)
                setTextColor(R.id.lock_shortcut_label, ink.toArgb())
                setContentDescription(R.id.lock_shortcut_button, button.label)
                setOnClickPendingIntent(R.id.lock_shortcut_button, button.intent)
            }
            addView(R.id.lock_shortcut_buttons, cell)
        }
    }
}
