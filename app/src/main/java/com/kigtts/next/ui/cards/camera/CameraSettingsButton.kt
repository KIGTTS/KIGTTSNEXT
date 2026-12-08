@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.kigtts.next.ui.cards.camera

import com.kigtts.next.ui.components.TonalActionIconButton

import com.kigtts.next.i18n.uiText
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kigtts.next.ui.components.feedbackClick

@Composable
internal fun CameraSettingsButton(open: () -> Unit, modifier: Modifier, shapes: IconButtonShapes,
    colors: IconButtonColors, enabled: Boolean, unlock: Boolean = false) {
    TonalActionIconButton(onClick = feedbackClick(open), modifier = modifier.size(44.dp),
        shapes = shapes, colors = colors, enabled = enabled) {
        Icon(if (unlock) Icons.Default.LockOpen else Icons.Default.Tune,
            uiText(if (unlock) "quick_actions.lock_unlock" else "camera.settings"), Modifier.size(22.dp))
    }
}
