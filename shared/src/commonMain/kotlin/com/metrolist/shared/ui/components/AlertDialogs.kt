package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.ui.components.controls.DialogActionRole
import com.metrolist.shared.ui.components.controls.LocalDialogActionRole
import com.metrolist.shared.ui.design.lens.lensPopupGlass
import com.metrolist.shared.ui.design.lens.usesLensLook
import com.metrolist.shared.ui.theme.currentAppearanceLocals
import androidx.compose.material3.AlertDialog as MaterialAlertDialog
import androidx.compose.material3.BasicAlertDialog as MaterialBasicAlertDialog

// Native dialog layers replace density and touch configuration, so restore the app values.

@Composable
fun BasicAlertDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    val appearanceLocals = currentAppearanceLocals()
    MaterialBasicAlertDialog(
        onDismissRequest,
        modifier.popupMotion(),
        properties,
    ) {
        CompositionLocalProvider(*appearanceLocals, content = content)
    }
}

@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties(),
    outlineActions: Boolean = true,
) {
    if (usesLensLook()) {
        LensAlertDialog(onDismissRequest, confirmButton, modifier, dismissButton, icon, title, text, properties, outlineActions)
        return
    }
    val appearanceLocals = currentAppearanceLocals()
    val scaled = { slot: @Composable () -> Unit -> @Composable { CompositionLocalProvider(*appearanceLocals, content = slot) } }
    // Material buttons only draw a faint focus layer; outline the focused action for remotes and keyboards.
    val action = { slot: @Composable () -> Unit ->
        @Composable {
            CompositionLocalProvider(*appearanceLocals) {
                Box(if (outlineActions) Modifier.materialFocusOutline(CircleShape) else Modifier) { slot() }
            }
        }
    }
    MaterialAlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = action(confirmButton),
        modifier = modifier.popupMotion(),
        dismissButton = dismissButton?.let(action),
        icon = icon?.let(scaled),
        title = title?.let(scaled),
        text = text?.let(scaled),
        shape = shape,
        containerColor = containerColor,
        iconContentColor = iconContentColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        tonalElevation = tonalElevation,
        properties = properties,
    )
}

private val LensDialogShape = RoundedCornerShape(34.dp)

@Composable
private fun LensAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier,
    dismissButton: @Composable (() -> Unit)?,
    icon: @Composable (() -> Unit)?,
    title: @Composable (() -> Unit)?,
    text: @Composable (() -> Unit)?,
    properties: DialogProperties,
    outlineActions: Boolean,
) {
    BasicAlertDialog(onDismissRequest, modifier, properties) {
        DialogSurface {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 20.dp)) {
                if (icon != null) {
                    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
                        Box(Modifier.padding(bottom = 12.dp)) { icon() }
                    }
                }
                if (title != null) {
                    ProvideTextStyle(dialogTitleStyle()) {
                        Box(Modifier.padding(horizontal = 4.dp)) { title() }
                    }
                }
                if (text != null) {
                    ProvideTextStyle(MaterialTheme.typography.bodyLarge) {
                        Box(Modifier.weight(1f, fill = false).padding(start = 4.dp, end = 4.dp, top = if (title != null) 10.dp else 0.dp)) {
                            text()
                        }
                    }
                }
                DialogActions(Modifier.padding(top = 20.dp), confirmButton, dismissButton, outlineActions)
            }
        }
    }
}

/** The title of a dialog that lays out its own content. */
@Composable
fun dialogTitleStyle(): TextStyle =
    if (usesLensLook()) {
        MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
    } else {
        MaterialTheme.typography.headlineSmall
    }

/** The window of a dialog: glass in the Lens look and a plain card in the other. */
@Composable
fun DialogSurface(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.extraLarge,
    color: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: @Composable () -> Unit,
) {
    val sized = modifier.widthIn(min = 280.dp, max = 560.dp)
    if (usesLensLook()) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Box(sized.lensPopupGlass(LensDialogShape).clip(LensDialogShape), propagateMinConstraints = true) { content() }
        }
    } else {
        Surface(modifier = sized, shape = shape, color = color, content = content)
    }
}

/** The buttons of a dialog. In the Lens look they share the width, or stack when a label needs more room. */
@Composable
fun DialogActions(
    modifier: Modifier = Modifier,
    confirm: @Composable () -> Unit,
    dismiss: @Composable (() -> Unit)? = null,
    outlineActions: Boolean = true,
) {
    if (!usesLensLook()) {
        FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            dismiss?.invoke()
            confirm()
        }
        return
    }
    val outline = if (outlineActions) Modifier.materialFocusOutline(CircleShape) else Modifier
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            CompositionLocalProvider(LocalDialogActionRole provides DialogActionRole.CONFIRM) {
                Box(outline, propagateMinConstraints = true) { confirm() }
            }
            if (dismiss != null) {
                CompositionLocalProvider(LocalDialogActionRole provides DialogActionRole.DISMISS) {
                    Box(outline, propagateMinConstraints = true) { dismiss() }
                }
            }
        },
    ) { measurables, constraints ->
        val gap = 10.dp.roundToPx()
        val width = constraints.maxWidth
        val half = (width - gap) / 2
        // An action can be left out by drawing nothing, and then the other takes the whole width.
        val shown = measurables.filter { it.maxIntrinsicWidth(Constraints.Infinity) > 0 }
        if (shown.size == 2 && shown.all { it.maxIntrinsicWidth(Constraints.Infinity) <= half }) {
            val (confirmAction, dismissAction) = shown.map { it.measure(Constraints(minWidth = half, maxWidth = half)) }
            val height = maxOf(confirmAction.height, dismissAction.height)
            layout(width, height) {
                dismissAction.placeRelative(0, (height - dismissAction.height) / 2)
                confirmAction.placeRelative(width - half, (height - confirmAction.height) / 2)
            }
        } else {
            val actions = shown.map { it.measure(Constraints(minWidth = width, maxWidth = width)) }
            layout(width, actions.sumOf { it.height } + gap * (actions.size - 1).coerceAtLeast(0)) {
                var y = 0
                actions.forEach {
                    it.placeRelative(0, y)
                    y += it.height + gap
                }
            }
        }
    }
}
