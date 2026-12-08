package com.kigtts.next.desktop

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.core.content.res.ResourcesCompat
import com.kigtts.next.theme.CornerLevel
import com.kigtts.next.theme.ThemeSettingsStore
import com.kigtts.next.theme.themeColors
import kotlin.math.roundToInt

internal data class DesktopAppearance(val colors: ColorScheme, val corner: CornerLevel) {
    companion object {
        fun load(context: Context): DesktopAppearance {
            val settings = ThemeSettingsStore(context).load()
            val systemDark = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            val dark = settings.mode.usesDark(systemDark)
            val wallpaper = if (settings.usesWallpaperColors && Build.VERSION.SDK_INT >= 31) {
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else null
            return DesktopAppearance(themeColors(settings, wallpaper, dark), settings.cornerLevel)
        }
    }
}

internal fun roundShortcutIcon(context: Context, @DrawableRes icon: Int, color: Int, ink: Int, edge: Int): Bitmap {
    val space = Bitmap.createBitmap(edge, edge, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(space)
    val center = edge / 2f
    canvas.drawCircle(center, center, edge * (4f / 9f), Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    ResourcesCompat.getDrawable(context.resources, icon, context.theme)?.mutate()?.let { glyph ->
        val inset = (edge * .295f).roundToInt()
        glyph.setTint(ink)
        glyph.setBounds(inset, inset, edge - inset, edge - inset)
        glyph.draw(canvas)
    }
    return space
}
