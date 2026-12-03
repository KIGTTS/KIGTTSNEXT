package com.kigtts.next.ui.onboarding

import android.animation.ValueAnimator
import android.app.Activity
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.doOnPreDraw
import androidx.core.view.WindowCompat
import com.kigtts.next.R
import com.kigtts.next.theme.ThemeMode
import com.kigtts.next.theme.ThemePaletteKey
import com.kigtts.next.theme.ThemePalettes
import com.kigtts.next.theme.ThemeSettings
import com.kigtts.next.theme.themeWallpaperColors
import kotlin.math.roundToInt

private data class StartupColors(val background: Int, val wordmark: Int)

/** The application cover is already themed when Android hands over its starting window. */
internal class NativeStartup(private val activity: Activity, val coldStart: Boolean = true) {
    private var cover: FrameLayout? = null
    private var platformTheme: Int? = null
    private var reducedMotion = false

    fun install(settings: ThemeSettings, reduceMotion: Boolean = false) {
        reducedMotion = reduceMotion
        val configuration = activity.resources.configuration
        val dark = settings.mode.usesDark(configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES)
        val wallpaper = themeWallpaperColors(activity, settings.wallpaperEnabled, dark)
        val colors = ThemePalettes.resolve(ThemePaletteKey(settings.effectiveSeed, settings.contrast, settings.deeperDark, dark, wallpaper)).colors
        val current = StartupColors(colors.background.toArgb(), lerp(colors.onSurfaceVariant, colors.primary, 0.16f).toArgb())
        activity.window.setBackgroundDrawable(ColorDrawable(current.background))
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
        updatePlatformTheme(settings.mode, settings.deeperDark)
        if (!coldStart) return
        val root = activity.findViewById<FrameLayout>(android.R.id.content)
        cover = FrameLayout(activity).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            isClickable = true
            paint(this, current)
            root.addView(this, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        if (Build.VERSION.SDK_INT >= 31) {
            activity.splashScreen.setOnExitAnimationListener { splash -> dismiss(splash, splash::remove) }
        }
    }

    fun updatePlatformTheme(mode: ThemeMode, deeperDark: Boolean) {
        if (Build.VERSION.SDK_INT < 31) return
        val style = platformStartupTheme(mode, deeperDark)
        if (style == platformTheme) return
        activity.splashScreen.setSplashScreenTheme(style)
        platformTheme = style
    }

    fun ready() {
        val view = cover ?: return
        cover = null
        view.doOnPreDraw { dismiss(view) { (view.parent as? ViewGroup)?.removeView(view) } }
    }

    private fun paint(frame: FrameLayout, colors: StartupColors) {
        frame.setBackgroundColor(colors.background)
        val metrics = activity.resources.displayMetrics
        val preferredWidth = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 180f, metrics)
        val width = minOf(preferredWidth, metrics.widthPixels * 0.75f).roundToInt().coerceAtLeast(1)
        frame.addView(ImageView(activity).apply {
            setImageResource(R.drawable.logo_horizontal)
            imageTintList = ColorStateList.valueOf(colors.wordmark)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }, FrameLayout.LayoutParams(width, (width / 4f).roundToInt().coerceAtLeast(1), Gravity.CENTER))
    }

    private fun dismiss(view: View, remove: () -> Unit) {
        if (reducedMotion || !ValueAnimator.areAnimatorsEnabled()) remove()
        else view.animate().alpha(0f).setDuration(160).withEndAction(remove).start()
    }
}

internal fun platformStartupTheme(mode: ThemeMode, deeperDark: Boolean): Int = when (mode) {
    ThemeMode.LIGHT -> R.style.Theme_KigttsNext_Starting_Light
    ThemeMode.DARK -> if (deeperDark) R.style.Theme_KigttsNext_Starting_Black else R.style.Theme_KigttsNext_Starting_Dark
    ThemeMode.SYSTEM -> R.style.Theme_KigttsNext_Starting
}
