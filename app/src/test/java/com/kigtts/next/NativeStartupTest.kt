package com.kigtts.next

import android.app.Activity
import android.graphics.drawable.AnimatedVectorDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.InsetDrawable
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.kigtts.next.theme.ThemeMode
import com.kigtts.next.theme.ThemeSettings
import com.kigtts.next.theme.themeColors
import com.kigtts.next.ui.onboarding.NativeStartup
import com.kigtts.next.ui.onboarding.platformStartupTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], qualifiers = "w393dp-h852dp-mdpi")
class NativeStartupTest {
    @Test @Config(sdk = [29, 35])
    fun coverUsesSavedColorsBeforeTheFirstContentFrameAndRemovesWhenReady() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val activity = controller.get()
            activity.setContentView(FrameLayout(activity))
            val startup = NativeStartup(activity)
            val settings = ThemeSettings(seed = 0xFF986500, mode = ThemeMode.LIGHT)
            val colors = themeColors(settings, isDark = false)
            startup.install(settings, reduceMotion = true)

            val content = activity.findViewById<FrameLayout>(android.R.id.content)
            val cover = content.getChildAt(1) as FrameLayout
            val mark = cover.getChildAt(0) as ImageView
            val markLayout = mark.layoutParams as FrameLayout.LayoutParams
            assertEquals(colors.background.toArgb(), (cover.background as ColorDrawable).color)
            assertEquals(R.drawable.logo_horizontal, shadowOf(mark.drawable).createdFromResId)
            assertEquals(Gravity.CENTER, markLayout.gravity)
            assertEquals(180, markLayout.width)
            assertEquals(45, markLayout.height)
            assertEquals(lerp(colors.onSurfaceVariant, colors.primary, 0.16f).toArgb(), mark.imageTintList?.defaultColor)
            assertNotEquals(colors.primary.toArgb(), mark.imageTintList?.defaultColor)
            cover.viewTreeObserver.dispatchOnPreDraw()
            assertEquals(2, content.childCount)
            startup.ready()
            cover.viewTreeObserver.dispatchOnPreDraw()
            assertEquals(1, content.childCount)
        }
    }

    @Test
    @Config(sdk = [35])
    fun platformIconKeepsTheHorizontalMarkWithinTheNativeMask() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val mark = controller.get().getDrawable(R.drawable.startup_mark) as InsetDrawable
            mark.setBounds(0, 0, 288, 288)

            val bounds = requireNotNull(mark.drawable).bounds
            assertEquals(180, bounds.width())
            assertEquals(45f, bounds.height().toFloat(), 1f)
            assertEquals(144, bounds.centerX())
            assertEquals(144, bounds.centerY())
        }
    }

    @Test @Config(sdk = [35])
    fun platformStartupStyleTracksSavedLightDarkAndPureBlackModes() {
        assertEquals(R.style.Theme_KigttsNext_Starting, platformStartupTheme(ThemeMode.SYSTEM, false))
        assertEquals(R.style.Theme_KigttsNext_Starting_Light, platformStartupTheme(ThemeMode.LIGHT, true))
        assertEquals(R.style.Theme_KigttsNext_Starting_Dark, platformStartupTheme(ThemeMode.DARK, false))
        assertEquals(R.style.Theme_KigttsNext_Starting_Black, platformStartupTheme(ThemeMode.DARK, true))
    }

    @Test @Config(sdk = [35])
    fun platformWordmarkUsesNativeVectorMotionUnlessReducedMotionIsSelected() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val activity = controller.get()
            fun icon(reducedMotion: Boolean): Int {
                val theme = activity.resources.newTheme()
                theme.applyStyle(platformStartupTheme(ThemeMode.DARK, deeperDark = true, reduceMotion = reducedMotion), true)
                val attrs = theme.obtainStyledAttributes(intArrayOf(android.R.attr.windowSplashScreenAnimatedIcon))
                return try { attrs.getResourceId(0, 0) } finally { attrs.recycle() }
            }

            val animatedIcon = icon(false)
            assertEquals(R.drawable.startup_wordmark_growth, animatedIcon)
            assertTrue(activity.getDrawable(animatedIcon) is AnimatedVectorDrawable)
            assertEquals(R.drawable.startup_mark, icon(true))
        }
    }

    @Test
    fun legacyLaunchPlaysTheSameCenteredVectorWhenMotionIsEnabled() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val activity = controller.get()
            activity.setContentView(FrameLayout(activity))
            NativeStartup(activity).install(ThemeSettings())

            val content = activity.findViewById<FrameLayout>(android.R.id.content)
            val cover = content.getChildAt(1) as FrameLayout
            val mark = cover.getChildAt(0) as ImageView
            val layout = mark.layoutParams as FrameLayout.LayoutParams
            assertTrue(mark.drawable is AnimatedVectorDrawable)
            assertEquals(Gravity.CENTER, layout.gravity)
            assertEquals(288, layout.width)
            assertEquals(288, layout.height)
        }
    }
}
