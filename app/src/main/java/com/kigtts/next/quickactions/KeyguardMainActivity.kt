package com.kigtts.next.quickactions

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.kigtts.next.i18n.UiLanguageStore
import com.kigtts.next.i18n.uiCopy
import com.kigtts.next.theme.ThemeSettingsStore
import com.kigtts.next.ui.cards.camera.CameraShutterKeyOwner
import com.kigtts.next.ui.cards.camera.CameraShutterKeys
import com.kigtts.next.ui.onboarding.FirstRunStore

/** The main controls run in a separate task while keyguard is secure, with fresh session state. */
class KeyguardMainActivity : ComponentActivity(), CameraShutterKeyOwner {
    override val cameraShutterKeys = CameraShutterKeys()
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    private val session: KeyguardMainSession by viewModels()
    private var registered = false
    private var unlocking = false
    private var forwarding = false
    private val reader by lazy { LockScreenReader(this) { showMessage(uiCopy("quick_actions.lock_tts_unavailable")) } }
    private val userPresent = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!keyguard.isDeviceLocked) enterMain()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!QuickActionPreferences(this).lockScreenShortcut) { finish(); return }
        if (savedInstanceState == null) session.begin(LockScreenShortcut.shortcutTarget(intent))
        if (!FirstRunStore.isComplete(this)) { enterMain(); return }
        if (!keyguard.isKeyguardLocked && !keyguard.isDeviceLocked) { enterMain(); return }
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (android.os.Build.VERSION.SDK_INT < 27) {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
        enableEdgeToEdge()
        val locale = UiLanguageStore(this).load()
        val theme = ThemeSettingsStore(this).load().copy(background = null)
        setContent {
            KeyguardMainScreen(session, theme, locale, reader.reading,
                read = { reader.toggle(session.text, locale) }, unlock = ::unlock, close = ::finish, message = ::showMessage)
        }
        ContextCompat.registerReceiver(this, userPresent, IntentFilter(Intent.ACTION_USER_PRESENT), ContextCompat.RECEIVER_NOT_EXPORTED)
        registered = true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!QuickActionPreferences(this).lockScreenShortcut) { finish(); return }
        reader.stop()
        session.begin(LockScreenShortcut.shortcutTarget(intent))
        continueIfUnlocked()
    }

    override fun onPostResume() {
        super.onPostResume()
        if (!isFinishing) continueIfUnlocked()
    }

    private fun continueIfUnlocked() {
        if (requiresKeyguardAuthentication(keyguard.isDeviceSecure, keyguard.isDeviceLocked)) return
        if (keyguard.isKeyguardLocked) keyguard.requestDismissKeyguard(this, null)
        enterMain()
    }

    private fun unlock() {
        if (unlocking) return
        if (!requiresKeyguardAuthentication(keyguard.isDeviceSecure, keyguard.isDeviceLocked)) {
            continueIfUnlocked()
            return
        }
        unlocking = true
        keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() {
                unlocking = false
                if (!keyguard.isDeviceLocked) enterMain()
            }
            override fun onDismissCancelled() { unlocking = false }
            override fun onDismissError() {
                unlocking = false
                showMessage(uiCopy("quick_actions.lock_unlock_failed"))
            }
        })
    }

    private fun enterMain() {
        if (forwarding || isFinishing || isDestroyed) return
        forwarding = true
        startActivity(LockScreenShortcut.mainIntent(this, session.target))
        finish()
    }

    private fun showMessage(text: String) { Toast.makeText(this, text, Toast.LENGTH_SHORT).show() }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean =
        cameraShutterKeys.dispatch(event) || super.onKeyDown(keyCode, event)

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        cameraShutterKeys.dispatch(event) || super.onKeyUp(keyCode, event)

    override fun onStop() {
        cameraShutterKeys.clearPressed()
        reader.stop()
        super.onStop()
    }

    override fun onDestroy() {
        if (registered) unregisterReceiver(userPresent)
        reader.close()
        super.onDestroy()
    }
}

internal fun requiresKeyguardAuthentication(secure: Boolean, locked: Boolean) = secure && locked
