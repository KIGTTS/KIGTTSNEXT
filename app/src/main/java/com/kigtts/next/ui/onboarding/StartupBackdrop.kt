package com.kigtts.next.ui.onboarding

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.kigtts.next.theme.AppearanceBackgrounds
import com.kigtts.next.theme.BackgroundBlur
import com.kigtts.next.theme.ThemeSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun rememberStartupBackdropReady(settings: ThemeSettings, home: Boolean, secondary: Boolean): Boolean {
    val asset = settings.visibleBackground?.takeIf { settings.backgroundDim < 1f } ?: return true
    val context = LocalContext.current.applicationContext
    val layers = remember(home, secondary, settings.secondaryPageBackground) {
        buildList {
            if (home) add(BackgroundBlur.NONE)
            if (secondary && settings.secondaryPageBackground) {
                add(BackgroundBlur.PAGE)
                add(BackgroundBlur.CARD)
            }
        }
    }
    var ready by remember(context, asset, layers) {
        mutableStateOf(layers.all { AppearanceBackgrounds.peek(context, asset, it) != null })
    }
    if (!ready) LaunchedEffect(context, asset, layers) {
        withContext(Dispatchers.IO) {
            for (blur in layers) {
                try { AppearanceBackgrounds.load(context, asset, blur) }
                catch (failure: Exception) { Log.w("KigttsStartup", "Could not prepare the appearance background", failure) }
            }
        }
        // An unavailable file falls back to the palette background.
        ready = true
    }
    return ready
}
