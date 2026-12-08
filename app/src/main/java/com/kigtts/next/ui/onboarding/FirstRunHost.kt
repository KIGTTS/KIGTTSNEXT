package com.kigtts.next.ui.onboarding

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kigtts.next.i18n.LocalUiLocale
import com.kigtts.next.i18n.UiLanguage
import com.kigtts.next.state.AppViewModel
import com.kigtts.next.state.Destination
import com.kigtts.next.theme.KigttsTheme
import com.kigtts.next.ui.KigttsApp
import com.kigtts.next.ui.components.ProvideButtonFeedback
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
internal fun FirstRunHost(model: AppViewModel, progress: FirstRunStore, startup: NativeStartup,
    complete: () -> Unit, exit: () -> Unit, returnToCaller: (() -> Unit)? = null) {
    val startedInHome = remember(progress) { progress.step() == FirstRunStep.COMPLETE }
    val appearance = remember(model) {
        model.state.map { it.theme to it.subtitleAppearance.reducedMotion }.distinctUntilChanged()
    }
    val initial = model.state.value
    val startupAppearance by appearance.collectAsStateWithLifecycle(initial.theme to initial.subtitleAppearance.reducedMotion)
    val (settings, reduceMotion) = startupAppearance
    LaunchedEffect(startup, settings.mode, settings.deeperDark, reduceMotion) {
        startup.updatePlatformTheme(settings.mode, settings.deeperDark, reduceMotion)
    }
    var firstContentCommitted by remember(startup) { mutableStateOf(!startup.coldStart) }
    if (!firstContentCommitted) {
        val secondary = remember { !startedInHome || model.state.value.destination != Destination.Home || model.state.value.sidePage != null }
        if (!rememberStartupBackdropReady(settings, startedInHome, secondary)) return
        SideEffect {
            firstContentCommitted = true
            startup.ready()
        }
    }
    if (startedInHome) {
        KigttsApp(model, progress, returnToCaller)
        return
    }
    var finished by remember(progress) { mutableStateOf(false) }
    AnimatedContent(
        targetState = finished,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            val motion = ValueAnimator.areAnimatorsEnabled() && !model.state.value.subtitleAppearance.reducedMotion
            if (motion) {
                ((fadeIn(tween(200, delayMillis = 100)) +
                    slideInVertically(tween(200, delayMillis = 100)) { it / 32 }) togetherWith
                    fadeOut(tween(110))).using(null)
            } else {
                (EnterTransition.None togetherWith ExitTransition.None).using(null)
            }
        },
        label = "Onboarding completion",
    ) { showHome ->
        if (showHome) KigttsApp(model, progress, returnToCaller)
        else FirstRunGuide(model, progress, active = !finished,
            complete = { finished = true; complete() }, exit = exit)
    }
}

@Composable
private fun FirstRunGuide(model: AppViewModel, progress: FirstRunStore, active: Boolean,
    complete: () -> Unit, exit: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    KigttsTheme(state.theme) {
        CompositionLocalProvider(LocalUiLocale provides state.uiLocale) {
            ProvideButtonFeedback(state.hapticsEnabled) {
                val language = if (state.followsSystemUiLanguage) UiLanguage.SYSTEM else UiLanguage.fromTag(state.uiLocale)
                OnboardingScreen(progress, state.theme, state.subtitleAppearance.reducedMotion,
                    language, model::setUiLanguage, model::theme,
                    savePresets = { model.installQuickTextPresets(it, firstRun = true) },
                    complete = complete, exit = exit, active = active)
            }
        }
    }
}
