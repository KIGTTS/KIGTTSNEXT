package com.kigtts.next.theme

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.snap
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.WindowRecomposerPolicy
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal object InkScreenMotionScheme : MotionScheme {
    override fun <T> defaultEffectsSpec() = snap<T>()
    override fun <T> fastEffectsSpec() = snap<T>()
    override fun <T> slowEffectsSpec() = snap<T>()
    override fun <T> defaultSpatialSpec() = snap<T>()
    override fun <T> fastSpatialSpec() = snap<T>()
    override fun <T> slowSpatialSpec() = snap<T>()
}

/** Every Compose window settles finite animations immediately and suspends infinite ones in ink mode. */
@OptIn(InternalComposeUiApi::class)
internal fun installInkScreenMotion(app: Application) {
    val motion = AppMotionScale(app)
    WindowRecomposerPolicy.setFactory { view -> view.createLifecycleAwareWindowRecomposer(motion) }
}

internal class AppMotionScale(app: Application) : MotionDurationScale, SharedPreferences.OnSharedPreferenceChangeListener {
    private val preferences = app.getSharedPreferences(APPEARANCE_PREFERENCES, Context.MODE_PRIVATE)
    private val resolver = app.contentResolver
    private var inkScreen by mutableStateOf(preferences.getBoolean(INK_SCREEN_KEY, false))
    private var systemScale by mutableFloatStateOf(readSystemScale())
    private val systemListener = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) { systemScale = readSystemScale() }
    }

    init {
        // SharedPreferences holds listeners weakly. The recomposer keeps this instance alive
        // even after Release optimization, so the preference and animation scale stay in sync.
        preferences.registerOnSharedPreferenceChangeListener(this)
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, systemListener)
    }

    override fun onSharedPreferenceChanged(preferences: SharedPreferences, key: String?) {
        if (key == null || key == INK_SCREEN_KEY) inkScreen = preferences.getBoolean(INK_SCREEN_KEY, false)
    }

    override val scaleFactor: Float get() = if (inkScreen) 0f else systemScale

    private fun readSystemScale() = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
}
