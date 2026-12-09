package com.kigtts.next

import android.app.Application
import android.os.Looper
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.kigtts.next.theme.APPEARANCE_PREFERENCES
import com.kigtts.next.theme.AppMotionScale
import com.kigtts.next.theme.INK_SCREEN_KEY
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(sdk = [35])
class InkScreenMotionScaleTest {
    @Test fun disablingInkAfterColdStartRestoresTheSystemScaleOnTheSameWindow() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences(APPEARANCE_PREFERENCES, 0)
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, .75f)
        prefs.edit().putBoolean(INK_SCREEN_KEY, true).commit()
        val running = AppMotionScale(app)
        assertEquals(0f, running.scaleFactor)

        prefs.edit().putBoolean(INK_SCREEN_KEY, false).apply()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(.75f, running.scaleFactor)

        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(0f, running.scaleFactor)
    }
}
