package com.kigtts.next

import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.kigtts.next.state.AppViewModel
import com.kigtts.next.desktop.DesktopEntry
import com.kigtts.next.desktop.DesktopUpdates
import com.kigtts.next.state.notificationLink
import com.kigtts.next.overlay.overlayLink
import com.kigtts.next.quickactions.LockScreenShortcut
import com.kigtts.next.quickactions.requiresKeyguardAuthentication
import com.kigtts.next.ui.onboarding.FirstRunHost
import com.kigtts.next.ui.onboarding.FirstRunStep
import com.kigtts.next.ui.onboarding.FirstRunStore
import com.kigtts.next.ui.onboarding.NativeStartup
import com.kigtts.next.ui.onboarding.WelcomeIllustration
import com.kigtts.next.ui.cards.camera.CameraShutterKeys
import com.kigtts.next.ui.cards.camera.CameraShutterKeyOwner
import com.kigtts.next.updates.appUpdateNetwork
import kotlinx.coroutines.launch

private const val PENDING_LAUNCH = "pending-launch"
private const val EXTERNAL_OPEN = "external-open"
private var hasCreatedMainActivity = false

class MainActivity : ComponentActivity(), CameraShutterKeyOwner {
    override val cameraShutterKeys = CameraShutterKeys()
    private val model: AppViewModel by viewModels()
    private val onboarding by lazy {
        @Suppress("DEPRECATION")
        val install = packageManager.getPackageInfo(packageName, 0)
        val existing = install.lastUpdateTime > install.firstInstallTime && getSharedPreferences("quick-phrases", 0).contains("items")
        FirstRunStore(this, existingInstall = existing, upgradingOriginal =
            install.lastUpdateTime > install.firstInstallTime && com.kigtts.next.legacy.OriginalPreferences.exists(this))
    }
    private var pendingLaunch = false
    private var observingUpdates = false
    private var externalOpen by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_KigttsNext)
        super.onCreate(savedInstanceState)
        // The retained ViewModel keeps the current session during rotation. A new process
        // starts on Home instead of reopening an editor or project from an old task bundle.
        enableEdgeToEdge()
        val progress = onboarding
        if (progress.step() == FirstRunStep.WELCOME) WelcomeIllustration.prepare(application)
        val startup = NativeStartup(this, coldStart = savedInstanceState == null || !hasCreatedMainActivity)
        hasCreatedMainActivity = true
        pendingLaunch = savedInstanceState?.getBoolean(PENDING_LAUNCH) ?: true
        val openedFromOutside = isExternalOpen(intent)
        externalOpen = savedInstanceState?.getBoolean(EXTERNAL_OPEN, openedFromOutside) ?: openedFromOutside
        setContent {
            FirstRunHost(model, progress, startup, complete = ::deliverLaunch, exit = ::finish,
                returnToCaller = if (externalOpen) ::returnToCaller else null)
        }
        val state = model.state.value
        startup.install(state.theme, state.subtitleAppearance.reducedMotion)
        deliverLaunch()
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(PENDING_LAUNCH, pendingLaunch)
        outState.putBoolean(EXTERNAL_OPEN, externalOpen)
        super.onSaveInstanceState(outState)
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        externalOpen = isExternalOpen(intent)
        pendingLaunch = true
        deliverLaunch()
    }
    private fun returnToCaller() {
        externalOpen = false
        // An older caller can still address MainActivity directly inside its own task.
        if (!isTaskRoot || !moveTaskToBack(true)) finish()
    }
    private fun deliverLaunch() {
        if (onboarding.step() != FirstRunStep.COMPLETE) return
        if (!observingUpdates) {
            observingUpdates = true
            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    model.appUpdates.monitor(appUpdateNetwork(application))
                }
            }
        }
        if (!pendingLaunch) return
        if (LockScreenShortcut.isLaunch(intent)) {
            val keyguard = getSystemService(KeyguardManager::class.java)
            if (requiresKeyguardAuthentication(keyguard.isDeviceSecure, keyguard.isDeviceLocked)) return
            pendingLaunch = false
            LockScreenShortcut.deliver(this, intent, model)
            return
        }
        pendingLaunch = false
        DesktopEntry.from(intent)?.let { entry -> entry.open(model, intent); return }
        model.sourceLink(intent?.data)
        model.externalIntent(intent)
        model.notificationLink(intent)
        model.overlayLink(intent)
    }
    override fun onStart() {
        super.onStart()
        model.refreshUiLanguage()
        DesktopUpdates.refresh(application)
        if (model.quickActionPreferences.lockScreenShortcut) LockScreenShortcut.sync(this)
        com.kigtts.next.manager.HostPluginRuntime.get(application).resumeReadingCache()
        com.kigtts.next.overlay.NativeOverlayService.sync(this)
    }
    override fun onResume() {
        super.onResume()
        deliverLaunch()
        com.kigtts.next.overlay.OverlayHostWindow.resume(this)
        model.resumeCaptionWindow()
    }
    override fun onPause() { com.kigtts.next.overlay.OverlayHostWindow.pause(this); super.onPause() }
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean =
        cameraShutterKeys.dispatch(event) || super.onKeyDown(keyCode, event)
    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        cameraShutterKeys.dispatch(event) || super.onKeyUp(keyCode, event)
    override fun onStop() { cameraShutterKeys.clearPressed(); if (!isChangingConfigurations) model.onBackground(); super.onStop() }
}
