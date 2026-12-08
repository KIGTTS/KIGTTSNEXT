package com.kigtts.next.quickactions

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.kigtts.next.MainActivity
import com.kigtts.next.R
import com.kigtts.next.desktop.DesktopEntry
import com.kigtts.next.i18n.uiCopy
import com.kigtts.next.state.AppViewModel
import com.kigtts.next.state.Destination

private const val CHANNEL_ID = "lock-screen-shortcut"
private const val NOTIFICATION_ID = 0x4B17
private const val ACTION_OPEN = "com.kigtts.next.LOCK_SCREEN_ROUTE"
private const val ACTION_CLOSE = "com.kigtts.next.LOCK_SCREEN_CLOSE"
private const val EXTRA_ROUTE = "route"

internal enum class LockScreenTarget { HOME, ALBUM, SETTINGS, SKETCH, CAMERA }

internal object LockScreenShortcut {
    fun canPost(manager: NotificationManager) = manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE

    fun systemAllowsLockScreenNotifications(context: Context): Boolean =
        Settings.Secure.getInt(context.contentResolver, "lock_screen_show_notifications", 1) != 0

    fun appNotificationSettings(context: Context): Intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

    fun notificationSettings(context: Context): Intent {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!systemAllowsLockScreenNotifications(context)) return Intent(Settings.ACTION_SETTINGS)
        val channel = manager.areNotificationsEnabled() && manager.getNotificationChannel(CHANNEL_ID) != null
        if (!channel) return appNotificationSettings(context)
        return Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL_ID)
    }

    fun sync(context: Context) {
        val notifications = context.getSystemService(NotificationManager::class.java)
        if (!QuickActionPreferences(context).lockScreenShortcut || !canPost(notifications)) {
            notifications.cancel(NOTIFICATION_ID)
            return
        }
        val channel = NotificationChannel(CHANNEL_ID, context.uiCopy("quick_actions.lock_screen"), NotificationManager.IMPORTANCE_DEFAULT)
            .apply {
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(null, null)
                enableVibration(false)
            }
        notifications.createNotificationChannel(channel)
        val buttons = lockScreenNotificationButtons(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_live_shortcut_notification)
            .setLargeIcon(notificationBadge(context))
            .setColor(0xFF038387.toInt())
            .setContentTitle(context.uiCopy("quick_actions.lock_notification_title"))
            .setContentText(context.uiCopy("quick_actions.lock_notification_summary"))
            .setContentIntent(buttons.first().intent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_STATUS)
        if (Build.VERSION.SDK_INT >= 36 && notifications.canPostPromotedNotifications()) {
            // Live updates require a system template. The notification body is the subtitle entry.
            notification.setRequestPromotedOngoing(true)
                .setShortCriticalText(context.uiCopy("quick_actions.lock_notification_title"))
                .setStyle(NotificationCompat.BigTextStyle().bigText(context.uiCopy("quick_actions.lock_notification_summary")))
            buttons.drop(1).forEach { button -> notification.addAction(button.icon, button.label, button.intent) }
        } else {
            notification.setStyle(NotificationCompat.DecoratedCustomViewStyle())
                .setCustomContentView(lockScreenButtonRow(context, buttons))
                .setCustomBigContentView(lockScreenButtonRow(context, buttons))
        }
        notifications.notify(NOTIFICATION_ID, notification.build())
    }

    private fun notificationBadge(context: Context): Bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).also {
        val canvas = Canvas(it)
        canvas.drawCircle(48f, 48f, 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF038387.toInt() })
        context.getDrawable(R.drawable.ic_live_shortcut_notification)?.apply {
            setBounds(9, 9, 87, 87)
            draw(canvas)
        }
    }

    fun shortcutIntent(context: Context, target: LockScreenTarget): PendingIntent = PendingIntent.getActivity(
        context, NOTIFICATION_ID + target.ordinal,
        Intent(context, KeyguardMainActivity::class.java).setAction(ACTION_OPEN).putExtra(EXTRA_ROUTE, target.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun closeIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, NOTIFICATION_ID, Intent(context, LockScreenShortcutBootReceiver::class.java).setAction(ACTION_CLOSE),
        PendingIntent.FLAG_IMMUTABLE,
    )

    fun shortcutTarget(intent: Intent?): LockScreenTarget =
        LockScreenTarget.entries.firstOrNull { it.name == intent?.getStringExtra(EXTRA_ROUTE) } ?: LockScreenTarget.HOME

    fun isLaunch(intent: Intent?): Boolean = intent?.action == ACTION_OPEN

    fun mainIntent(context: Context, target: LockScreenTarget) = Intent(context, MainActivity::class.java)
        .setAction(ACTION_OPEN).putExtra(EXTRA_ROUTE, target.name)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)

    fun deliver(context: Context, intent: Intent?, model: AppViewModel) {
        if (intent?.action != ACTION_OPEN) return
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        if (requiresKeyguardAuthentication(keyguard.isDeviceSecure, keyguard.isDeviceLocked)) return
        when (intent.getStringExtra(EXTRA_ROUTE)) {
            LockScreenTarget.ALBUM.name -> model.navigate(Destination.Cards)
            LockScreenTarget.SETTINGS.name -> model.navigate(Destination.Settings)
            LockScreenTarget.HOME.name -> DesktopEntry.CAPTIONS.open(model, null)
            LockScreenTarget.SKETCH.name -> DesktopEntry.DRAWING.open(model, null)
            LockScreenTarget.CAMERA.name -> DesktopEntry.CAMERA.open(model, null)
        }
    }
}

class LockScreenShortcutBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_CLOSE -> {
                QuickActionPreferences(context).lockScreenShortcut = false
                LockScreenShortcut.sync(context)
            }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> LockScreenShortcut.sync(context)
        }
    }
}
