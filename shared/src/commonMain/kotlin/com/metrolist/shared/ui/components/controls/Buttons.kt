@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components.controls

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.design.lens.usesLensLook
import androidx.compose.material3.Button as MaterialButton
import androidx.compose.material3.FilledTonalButton as MaterialFilledTonalButton
import androidx.compose.material3.OutlinedButton as MaterialOutlinedButton
import androidx.compose.material3.TextButton as MaterialTextButton

// Material's buttons by the same names and parameters. In the Lens look they are capsules that give under the finger.

private enum class LensButtonStyle { MAIN, QUIET, PLAIN }

@Composable
private fun LensButton(
    style: LensButtonStyle,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    colors: ButtonColors?,
    contentPadding: PaddingValues?,
    interactionSource: MutableInteractionSource?,
    content: @Composable RowScope.() -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val role = LocalDialogActionRole.current
    // A dialog's own color, such as red for deleting, marks the text and not the whole button.
    val shown =
        when {
            role == null -> style
            role == DialogActionRole.CONFIRM && (colors == null || style == LensButtonStyle.MAIN) -> LensButtonStyle.MAIN
            else -> LensButtonStyle.QUIET
        }
    val scheme = MaterialTheme.colorScheme
    val quietContent =
        when {
            colors != null && colors.contentColor.isOpaque() -> colors.contentColor
            role == DialogActionRole.DISMISS -> scheme.onSurface
            else -> scheme.primary
        }
    val defaults =
        when (shown) {
            LensButtonStyle.MAIN -> ButtonDefaults.buttonColors(lensAccentFill(), lensOnAccentFill(), lensFill())
            LensButtonStyle.QUIET -> ButtonDefaults.buttonColors(lensFill(), quietContent, lensFill())
            LensButtonStyle.PLAIN -> ButtonDefaults.textButtonColors()
        }
    val resolved = if (shown == style || shown == LensButtonStyle.MAIN) colors ?: defaults else defaults
    MaterialButton(
        onClick = onClick,
        modifier = modifier.lensPress(source).heightIn(min = if (role == null) 44.dp else 48.dp),
        enabled = enabled,
        shape = CircleShape,
        colors = resolved,
        elevation = null,
        contentPadding =
            contentPadding
                ?: if (shown == LensButtonStyle.PLAIN) {
                    ButtonDefaults.TextButtonContentPadding
                } else {
                    PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                },
        interactionSource = source,
    ) {
        ProvideTextStyle(LocalTextStyle.current.copy(fontWeight = FontWeight.SemiBold)) { content() }
    }
}

private fun Color.isOpaque() = alpha > 0.5f

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = ButtonDefaults.buttonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (usesLensLook()) {
        LensButton(LensButtonStyle.MAIN, onClick, modifier, enabled, colors, contentPadding, interactionSource, content)
        return
    }
    MaterialButton(
        onClick = onClick,
        shape = shape,
        modifier = modifier,
        enabled = enabled,
        colors = colors ?: ButtonDefaults.buttonColors(),
        elevation = elevation,
        border = border,
        contentPadding = contentPadding ?: ButtonDefaults.ContentPadding,
        interactionSource = interactionSource,
        content = content,
    )
}

@Composable
fun Button(
    onClick: () -> Unit,
    shapes: ButtonShapes,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = ButtonDefaults.buttonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (usesLensLook()) {
        LensButton(LensButtonStyle.MAIN, onClick, modifier, enabled, colors, contentPadding, interactionSource, content)
        return
    }
    MaterialButton(
        onClick = onClick,
        shapes = shapes,
        modifier = modifier,
        enabled = enabled,
        colors = colors ?: ButtonDefaults.buttonColors(),
        elevation = elevation,
        border = border,
        contentPadding = contentPadding ?: ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        interactionSource = interactionSource,
        content = content,
    )
}

@Composable
fun FilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.filledTonalShape,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = ButtonDefaults.filledTonalButtonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (usesLensLook()) {
        LensButton(LensButtonStyle.QUIET, onClick, modifier, enabled, colors, contentPadding, interactionSource, content)
        return
    }
    MaterialFilledTonalButton(
        onClick = onClick,
        shape = shape,
        modifier = modifier,
        enabled = enabled,
        colors = colors ?: ButtonDefaults.filledTonalButtonColors(),
        elevation = elevation,
        border = border,
        contentPadding = contentPadding ?: ButtonDefaults.ContentPadding,
        interactionSource = interactionSource,
        content = content,
    )
}

@Composable
fun FilledTonalButton(
    onClick: () -> Unit,
    shapes: ButtonShapes,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = ButtonDefaults.filledTonalButtonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (usesLensLook()) {
        LensButton(LensButtonStyle.QUIET, onClick, modifier, enabled, colors, contentPadding, interactionSource, content)
        return
    }
    MaterialFilledTonalButton(
        onClick = onClick,
        shapes = shapes,
        modifier = modifier,
        enabled = enabled,
        colors = colors ?: ButtonDefaults.filledTonalButtonColors(),
        elevation = elevation,
        border = border,
        contentPadding = contentPadding ?: ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        interactionSource = interactionSource,
        content = content,
    )
}

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.outlinedShape,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled),
    contentPadding: PaddingValues? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (usesLensLook()) {
        LensButton(LensButtonStyle.QUIET, onClick, modifier, enabled, colors, contentPadding, interactionSource, content)
        return
    }
    MaterialOutlinedButton(
        onClick = onClick,
        shape = shape,
        modifier = modifier,
        enabled = enabled,
        colors = colors ?: ButtonDefaults.outlinedButtonColors(),
        elevation = elevation,
        border = border,
        contentPadding = contentPadding ?: ButtonDefaults.ContentPadding,
        interactionSource = interactionSource,
        content = content,
    )
}

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    shapes: ButtonShapes,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled),
    contentPadding: PaddingValues? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (usesLensLook()) {
        LensButton(LensButtonStyle.QUIET, onClick, modifier, enabled, colors, contentPadding, interactionSource, content)
        return
    }
    MaterialOutlinedButton(
        onClick = onClick,
        shapes = shapes,
        modifier = modifier,
        enabled = enabled,
        colors = colors ?: ButtonDefaults.outlinedButtonColors(),
        elevation = elevation,
        border = border,
        contentPadding = contentPadding ?: ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        interactionSource = interactionSource,
        content = content,
    )
}

@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.textShape,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (usesLensLook()) {
        LensButton(LensButtonStyle.PLAIN, onClick, modifier, enabled, colors, contentPadding, interactionSource, content)
        return
    }
    MaterialTextButton(
        onClick = onClick,
        shape = shape,
        modifier = modifier,
        enabled = enabled,
        colors = colors ?: ButtonDefaults.textButtonColors(),
        elevation = elevation,
        border = border,
        contentPadding = contentPadding ?: ButtonDefaults.TextButtonContentPadding,
        interactionSource = interactionSource,
        content = content,
    )
}

@Composable
fun TextButton(
    onClick: () -> Unit,
    shapes: ButtonShapes,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (usesLensLook()) {
        LensButton(LensButtonStyle.PLAIN, onClick, modifier, enabled, colors, contentPadding, interactionSource, content)
        return
    }
    MaterialTextButton(
        onClick = onClick,
        shapes = shapes,
        modifier = modifier,
        enabled = enabled,
        colors = colors ?: ButtonDefaults.textButtonColors(),
        elevation = elevation,
        border = border,
        contentPadding = contentPadding ?: ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        interactionSource = interactionSource,
        content = content,
    )
}
