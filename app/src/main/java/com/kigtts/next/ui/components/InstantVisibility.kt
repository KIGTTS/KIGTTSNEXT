package com.kigtts.next.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kigtts.next.theme.LocalInkScreen

/** Use the final layout in the same composition as the visibility change. */
@Composable
internal fun InstantVisibility(visible: Boolean, modifier: Modifier = Modifier, enter: EnterTransition,
    exit: ExitTransition, content: @Composable () -> Unit) {
    if (LocalInkScreen.current) {
        if (visible) Box(modifier, propagateMinConstraints = true) { content() }
    } else AnimatedVisibility(visible, modifier, enter, exit) { content() }
}
