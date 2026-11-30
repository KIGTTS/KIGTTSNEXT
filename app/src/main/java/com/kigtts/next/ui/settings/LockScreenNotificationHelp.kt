package com.kigtts.next.ui.settings

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AppSettingsAlt
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.kigtts.next.i18n.uiText
import com.kigtts.next.quickactions.LockScreenShortcut
import com.kigtts.next.ui.navigation.LocalPageActive

@Composable
internal fun LockScreenNotificationHelp() {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(NotificationManager::class.java) }
    var canNotify by remember(manager) { mutableStateOf(manager.areNotificationsEnabled()) }
    val available = LocalPageActive.current
    val vendor = remember { lockScreenHelpVendor(Build.BRAND, Build.MANUFACTURER) }
    val xiaomi = vendor == "xiaomi"
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        canNotify = manager.areNotificationsEnabled()
        LockScreenShortcut.sync(context)
    }
    LifecycleResumeEffect(context) {
        canNotify = manager.areNotificationsEnabled()
        LockScreenShortcut.sync(context)
        onPauseOrDispose { }
    }

    SettingsLayout {
        SettingsGroup(uiText("quick_actions.lock_notification_help_group")) {
            SettingItem(uiText("quick_actions.lock_notification_app"), uiText(
                if (canNotify) "quick_actions.lock_notification_allowed" else "quick_actions.lock_notification_blocked"
            ), Icons.Default.Notifications, SettingPosition.FIRST, enabled = available, onClick = {
                if (!canNotify && Build.VERSION.SDK_INT >= 33 &&
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else context.startActivity(LockScreenShortcut.appNotificationSettings(context))
            })
            SettingItem(uiText("quick_actions.lock_notification_display_rule"), uiText("quick_actions.lock_notification_rule.$vendor"),
                Icons.Default.Tune, SettingPosition.MIDDLE, enabled = available,
                onClick = { context.startActivity(Intent(Settings.ACTION_SETTINGS)) })
            SettingItem(uiText("quick_actions.lock_notification_settings"), uiText("quick_actions.lock_notification_channel"),
                Icons.Default.ScreenLockPortrait, if (xiaomi) SettingPosition.MIDDLE else SettingPosition.LAST,
                enabled = available, onClick = { context.startActivity(LockScreenShortcut.notificationSettings(context)) })
            if (xiaomi) SettingItem(uiText("quick_actions.lock_notification_xiaomi"), uiText("quick_actions.lock_notification_xiaomi_body"),
                Icons.Default.AppSettingsAlt, SettingPosition.LAST, enabled = available, onClick = {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                })
        }
    }
}

internal fun lockScreenHelpVendor(brand: String, manufacturer: String): String =
    sequenceOf(brand, manufacturer).map { it.lowercase(java.util.Locale.ROOT) }.firstNotNullOfOrNull {
        when (it) {
            "xiaomi", "redmi", "poco" -> "xiaomi"
            "huawei" -> "huawei"
            "honor" -> "honor"
            "oppo", "oneplus", "realme" -> "oppo"
            "vivo", "iqoo" -> "vivo"
            "samsung" -> "samsung"
            else -> null
        }
    } ?: "android"
