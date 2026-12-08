@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.kigtts.next.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button as MaterialButton
import androidx.compose.material3.FilledIconButton as MaterialFilledIconButton
import androidx.compose.material3.FilledTonalIconButton as MaterialTonalIconButton
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.kigtts.next.theme.LocalInkScreen

@Composable
internal fun ActionButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape, colors: ButtonColors = ButtonDefaults.buttonColors(),
    elevation: ButtonElevation? = ButtonDefaults.buttonElevation(), border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding, interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit) =
    actionButton(onClick, modifier, enabled, shape, null, colors, elevation, border, contentPadding, interactionSource, content)

@Composable
internal fun ActionButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shapes: ButtonShapes, colors: ButtonColors = ButtonDefaults.buttonColors(),
    elevation: ButtonElevation? = ButtonDefaults.buttonElevation(), border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding, interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit) =
    actionButton(onClick, modifier, enabled, ButtonDefaults.shape, shapes, colors, elevation, border, contentPadding, interactionSource, content)

@Composable
private fun actionButton(onClick: () -> Unit, modifier: Modifier, enabled: Boolean,
    shape: Shape, shapes: ButtonShapes?, colors: ButtonColors,
    elevation: ButtonElevation?, border: BorderStroke?, contentPadding: PaddingValues, interactionSource: MutableInteractionSource?,
    content: @Composable RowScope.() -> Unit) {
    if (LocalInkScreen.current) {
        MaterialButton(onClick, modifier, enabled, shape = shapes?.shape ?: shape, colors = inkButtonColors(),
            elevation = null, border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface), contentPadding = contentPadding,
            interactionSource = interactionSource, content = content)
    } else if (shapes == null) {
        MaterialButton(onClick, modifier, enabled, shape, colors, elevation, border, contentPadding, interactionSource, content)
    } else {
        MaterialButton(onClick, shapes, modifier, enabled, colors, elevation, border, contentPadding, interactionSource, content)
    }
}

@Composable
internal fun TonalActionButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape, colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    elevation: ButtonElevation? = ButtonDefaults.filledTonalButtonElevation(), border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding, interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit) =
    actionButton(onClick, modifier, enabled, shape, null, colors, elevation, border, contentPadding, interactionSource, content)

@Composable
internal fun TonalActionButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shapes: ButtonShapes, colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    elevation: ButtonElevation? = ButtonDefaults.filledTonalButtonElevation(), border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding, interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit) =
    actionButton(onClick, modifier, enabled, ButtonDefaults.shape, shapes, colors, elevation, border, contentPadding, interactionSource, content)

@Composable
internal fun TonalActionIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shape: Shape = IconButtonDefaults.filledShape,
    colors: IconButtonColors = IconButtonDefaults.filledTonalIconButtonColors(), interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit) {
    if (LocalInkScreen.current) InkActionIconButton(onClick, modifier, enabled, shape, interactionSource, content = content)
    else MaterialTonalIconButton(onClick, modifier, enabled, shape, colors, interactionSource, content)
}

@Composable
internal fun TonalActionIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shapes: IconButtonShapes, colors: IconButtonColors = IconButtonDefaults.filledTonalIconButtonColors(),
    interactionSource: MutableInteractionSource? = null, content: @Composable () -> Unit) {
    if (LocalInkScreen.current) InkActionIconButton(onClick, modifier, enabled, shapes.shape, interactionSource, content = content)
    else MaterialTonalIconButton(onClick, shapes, modifier, enabled, colors, interactionSource, content)
}

@Composable
internal fun FilledActionIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shape: Shape = IconButtonDefaults.filledShape, colors: IconButtonColors = IconButtonDefaults.filledIconButtonColors(),
    interactionSource: MutableInteractionSource? = null, content: @Composable () -> Unit) {
    if (LocalInkScreen.current) InkActionIconButton(onClick, modifier, enabled, shape, interactionSource, content = content)
    else MaterialFilledIconButton(onClick, modifier, enabled, shape, colors, interactionSource, content)
}

@Composable
internal fun InkActionIconButton(onClick: () -> Unit, modifier: Modifier, enabled: Boolean, shape: Shape,
    interactionSource: MutableInteractionSource?, outlined: Boolean = true, content: @Composable () -> Unit) {
    if (outlined) OutlinedIconButton(onClick, modifier = modifier, enabled = enabled, shape = shape,
        colors = inkIconColors(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface),
        interactionSource = interactionSource, content = content)
    else IconButton(onClick, modifier = modifier, enabled = enabled, colors = inkIconColors(),
        interactionSource = interactionSource, content = content)
}
