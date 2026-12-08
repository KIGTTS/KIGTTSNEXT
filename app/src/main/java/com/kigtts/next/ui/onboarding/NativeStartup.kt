package com.kigtts.next.ui.onboarding

import android.animation.ValueAnimator
import android.app.Activity
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.drawable.Animatable
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.SystemClock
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
    private var platformCover: View? = null
    private var platformBackgroundFade: ValueAnimator? = null
    private var wordmarkEndsAt = 0L

    fun install(settings: ThemeSettings, reduceMotion: Boolean = false) {
        reducedMotion = reduceMotion || settings.inkScreen
        val movingMark = !reducedMotion && ValueAnimator.areAnimatorsEnabled()
        val configuration = activity.resources.configuration
        val dark = settings.mode.usesDark(configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES)
        val wallpaper = themeWallpaperColors(activity, settings.usesWallpaperColors, dark)
        val colors = if (settings.inkScreen) com.kigtts.next.theme.inkScreenColors(dark)
            else ThemePalettes.resolve(ThemePaletteKey(settings.effectiveSeed, settings.contrast, settings.deeperDark, dark, wallpaper)).colors
        val current = StartupColors(colors.background.toArgb(), lerp(colors.onSurfaceVariant, colors.primary, 0.16f).toArgb())
        activity.window.setBackgroundDrawable(ColorDrawable(current.background))
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
        updatePlatformTheme(settings.mode, settings.deeperDark, reducedMotion, settings.inkScreen)
        if (!coldStart) return
        val root = activity.findViewById<FrameLayout>(android.R.id.content)
        cover = FrameLayout(activity).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            isClickable = true
            setBackgroundColor(current.background)
            if (Build.VERSION.SDK_INT < 31 || !movingMark) addWordmark(this, current.wordmark, movingMark)
            root.addView(this, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        if (Build.VERSION.SDK_INT >= 31) {
            activity.splashScreen.setOnExitAnimationListener { splash ->
                val frame = cover
                if (movingMark && frame != null && splash.iconView != null) {
                    // Preserve the platform's animation surface while the app prepares its background.
                    // The retained cover supplies the theme color behind that single wordmark.
                    platformCover = splash
                    val remaining = splash.iconAnimationStart?.let { start ->
                        val elapsed = System.currentTimeMillis() - start.toEpochMilli()
                        (WORDMARK_MILLIS - elapsed).coerceIn(0L, WORDMARK_MILLIS)
                    } ?: 0L
                    wordmarkEndsAt = SystemClock.uptimeMillis() + remaining
                    val backdrop = splash.background?.mutate()
                    if (backdrop != null) {
                        platformBackgroundFade = ValueAnimator.ofInt(255, 0).apply {
                            duration = FADE_MILLIS
                            addUpdateListener { backdrop.alpha = it.animatedValue as Int }
                            start()
                        }
                    }
                } else {
                    if (movingMark && frame != null) addWordmark(frame, current.wordmark, animate = true)
                    dismiss(splash, splash::remove)
                }
            }
        }
    }

    fun updatePlatformTheme(mode: ThemeMode, deeperDark: Boolean, reduceMotion: Boolean, inkScreen: Boolean = false) {
        if (Build.VERSION.SDK_INT < 31) return
        val style = platformStartupTheme(mode, deeperDark, reduceMotion, inkScreen)
        if (style == platformTheme) return
        activity.splashScreen.setSplashScreenTheme(style)
        platformTheme = style
    }

    fun ready() {
        val view = cover ?: return
        view.doOnPreDraw {
            if (reducedMotion || !ValueAnimator.areAnimatorsEnabled()) finish(view)
            else view.post { finish(view) }
        }
    }

    private fun finish(view: FrameLayout) {
        if (cover !== view) return
        val remaining = wordmarkEndsAt - SystemClock.uptimeMillis()
        if (remaining > 0 && ValueAnimator.areAnimatorsEnabled()) {
            view.postDelayed({ finish(view) }, remaining)
            return
        }
        cover = null
        val splash = platformCover
        platformCover = null
        if (Build.VERSION.SDK_INT >= 31 && splash is android.window.SplashScreenView) {
            platformBackgroundFade?.cancel()
            platformBackgroundFade = null
            (view.parent as? ViewGroup)?.removeView(view)
            dismiss(splash, splash::remove)
        } else dismiss(view) { (view.parent as? ViewGroup)?.removeView(view) }
    }

    private fun addWordmark(frame: FrameLayout, tint: Int, animate: Boolean) {
        val metrics = activity.resources.displayMetrics
        val preferredWidth = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 180f, metrics)
        val width = minOf(preferredWidth, metrics.widthPixels * 0.75f)
        val frameWidth = (if (animate) width * (288f / 180f) else width).roundToInt().coerceAtLeast(1)
        val frameHeight = if (animate) frameWidth else (width / 4f).roundToInt().coerceAtLeast(1)
        val mark = ImageView(activity).apply {
            setImageResource(if (animate) R.drawable.startup_wordmark_growth else R.drawable.logo_horizontal)
            imageTintList = ColorStateList.valueOf(tint)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        frame.addView(mark, FrameLayout.LayoutParams(frameWidth, frameHeight, Gravity.CENTER))
        if (animate) mark.doOnPreDraw {
            wordmarkEndsAt = SystemClock.uptimeMillis() + WORDMARK_MILLIS
            (mark.drawable as? Animatable)?.start()
        }
    }

    private fun dismiss(view: View, remove: () -> Unit) {
        if (reducedMotion || !ValueAnimator.areAnimatorsEnabled()) remove()
        else view.animate().alpha(0f).setDuration(FADE_MILLIS).withEndAction(remove).start()
    }
}

private const val WORDMARK_MILLIS = 445L
private const val FADE_MILLIS = 160L

internal fun platformStartupTheme(mode: ThemeMode, deeperDark: Boolean, reduceMotion: Boolean = false, inkScreen: Boolean = false): Int = when {
    inkScreen -> when (mode) {
        ThemeMode.LIGHT -> R.style.Theme_KigttsNext_Starting_Ink_Light
        ThemeMode.DARK -> R.style.Theme_KigttsNext_Starting_Ink_Dark
        ThemeMode.SYSTEM -> R.style.Theme_KigttsNext_Starting_Ink
    }
    mode == ThemeMode.LIGHT -> if (reduceMotion) R.style.Theme_KigttsNext_Starting_Light_Still else R.style.Theme_KigttsNext_Starting_Light
    mode == ThemeMode.DARK && deeperDark -> if (reduceMotion) R.style.Theme_KigttsNext_Starting_Black_Still else R.style.Theme_KigttsNext_Starting_Black
    mode == ThemeMode.DARK -> if (reduceMotion) R.style.Theme_KigttsNext_Starting_Dark_Still else R.style.Theme_KigttsNext_Starting_Dark
    else -> if (reduceMotion) R.style.Theme_KigttsNext_Starting_Still else R.style.Theme_KigttsNext_Starting
}
