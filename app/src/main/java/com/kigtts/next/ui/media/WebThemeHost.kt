package com.kigtts.next.ui.media

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.*
import com.kigtts.next.media.*

@Composable internal fun PublishWebTheme(colors: ColorScheme, dark: Boolean, corner: Int, inkScreen: Boolean = false) {
    val theme = remember(colors, dark, corner, inkScreen) { WebTheme(dark, webThemeColors(colors), corner, inkScreen) }
    SideEffect { WebThemeState.current = theme }
}
