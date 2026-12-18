package com.kigtts.next.quickactions

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.session.MediaSession
import com.kigtts.next.MainActivity
import com.kigtts.next.R
import com.kigtts.next.i18n.uiCopy

/** One quiet, replaceable media notification. Keep it independent of the public lock-screen shortcuts. */
internal class SubtitleMediaNotification(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val builder by lazy {
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.uiCopy("quick_actions.bluetooth"),
            NotificationManager.IMPORTANCE_LOW).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        })
        val launch = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_live_shortcut_notification)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setContentIntent(PendingIntent.getActivity(context, ID, launch, PendingIntent.FLAG_IMMUTABLE))
            .setContentText("KIGTTS")
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
    }

    fun show(token: MediaSession.Token, title: String) {
        try {
            val update = builder.setContentTitle(title)
                .setStyle(Notification.MediaStyle().setMediaSession(token))
                .build()
            manager.notify(ID, update)
        } catch (_: SecurityException) {
            // A blocked notification must not disable controllers reading the session directly.
        }
    }

    fun clear() {
        try { manager.cancel(ID) } catch (_: SecurityException) { }
    }

    private companion object {
        const val CHANNEL = "subtitle-media"
        const val ID = 0x4B18
    }
}
