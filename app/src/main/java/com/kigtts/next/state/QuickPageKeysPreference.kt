package com.kigtts.next.state

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class QuickPageKeysPreference(context: Context) {
    private val prefs = context.getSharedPreferences("interaction", Context.MODE_PRIVATE)
    private val choice = MutableStateFlow(prefs.getBoolean("quick-page-keys", false))
    private val asking = MutableStateFlow(false)
    val enabled = choice.asStateFlow()
    val prompt = asking.asStateFlow()

    internal fun reload() {
        choice.value = prefs.getBoolean("quick-page-keys", false)
        asking.value = false
    }

    internal fun inkModeChanged(enabled: Boolean) {
        asking.value = enabled && !choice.value && !prefs.getBoolean("skip-quick-page-keys", false)
    }

    fun choose(enabled: Boolean) {
        prefs.edit().putBoolean("quick-page-keys", enabled).apply()
        choice.value = enabled
        asking.value = false
    }

    internal fun answer(enable: Boolean, never: Boolean) {
        if (never) prefs.edit().putBoolean("skip-quick-page-keys", true).apply()
        if (enable) choose(true) else asking.value = false
    }
}
