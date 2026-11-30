@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.kigtts.next.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuDropdownProvider
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuToolbarProvider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.kigtts.next.i18n.uiText
import com.kigtts.next.state.SubtitleAppearance
import com.kigtts.next.state.SubtitleSize
import com.kigtts.next.theme.ThemeSettings
import com.kigtts.next.theme.rememberSubtitleTypeface
import com.kigtts.next.ui.components.CornerNeighbors
import com.kigtts.next.ui.components.PillButton

/** Host the main subtitle card with a fresh draft, without binding the existing app's private state. */
@Composable
internal fun KeyguardSubtitleCard(text: String, change: (String) -> Unit, theme: ThemeSettings,
    reading: Boolean, read: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val font = rememberSubtitleTypeface(theme, SubtitleAppearance())
    val placeholder = uiText("subtitle.placeholder")
    val style = font.apply(TextStyle(color = MaterialTheme.colorScheme.onSurface,
        fontSize = preferredSubtitleFontSize(SubtitleSize.DEFAULT_PERCENT), lineHeight = 1.25.em, textAlign = TextAlign.Center))
    Column(modifier.testTag("subtitle-card").subtitleCardCorners(CornerNeighbors(), focused)
        .background(subtitleCardColor(false)).padding(subtitleControlsInset)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center) {
            val density = LocalDensity.current
            val (width, height) = with(density) { maxWidth.roundToPx() to maxHeight.roundToPx() }
            val visible = if (text.isEmpty()) placeholder else text
            val fitted = style.copy(fontSize = stableSubtitleFontSize(AnnotatedString(visible), style, width, height).sp)
            CompositionLocalProvider(LocalTextContextMenuToolbarProvider provides null, LocalTextContextMenuDropdownProvider provides null) {
                BasicTextField(text, { if (it.length <= 4000) change(it) },
                    Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }.testTag("speech-editor"),
                    textStyle = fitted, cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false), decorationBox = { field ->
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            if (text.isEmpty()) Text(placeholder, Modifier.fillMaxWidth(), style = fitted,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            field()
                        }
                    })
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            PillButton(uiText("action.clear"), Icons.Default.DeleteSweep, { change("") }, enabled = text.isNotEmpty())
            PillButton(uiText(if (reading) "subtitle.stop" else "subtitle.read_aloud"),
                if (reading) Icons.Default.Stop else Icons.Default.PlayArrow, read, enabled = reading || text.isNotBlank())
        }
    }
}
