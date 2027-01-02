package com.metrolist.shared.ui.components.controls

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.dismiss
import com.metrolist.shared.ui.design.lens.lensGlass
import com.metrolist.shared.ui.design.lens.usesLensLook
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource
import androidx.compose.material3.Snackbar as MaterialSnackbar
import androidx.compose.material3.SnackbarHost as MaterialSnackbarHost

private val LensMessageShape = RoundedCornerShape(26.dp)

@Composable
fun SnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    snackbar: @Composable (SnackbarData) -> Unit = { Snackbar(it) },
) {
    MaterialSnackbarHost(hostState, modifier, snackbar)
}

/** A short message. In the Lens look it is a glass capsule with its action beside the text. */
@Composable
fun Snackbar(
    snackbarData: SnackbarData,
    modifier: Modifier = Modifier,
    actionOnNewLine: Boolean = false,
    shape: Shape = SnackbarDefaults.shape,
    containerColor: Color = SnackbarDefaults.color,
    contentColor: Color = SnackbarDefaults.contentColor,
    actionColor: Color = SnackbarDefaults.actionColor,
    actionContentColor: Color = SnackbarDefaults.actionContentColor,
    dismissActionContentColor: Color = SnackbarDefaults.dismissActionContentColor,
) {
    if (!usesLensLook()) {
        MaterialSnackbar(
            snackbarData = snackbarData,
            modifier = modifier,
            actionOnNewLine = actionOnNewLine,
            shape = shape,
            containerColor = containerColor,
            contentColor = contentColor,
            actionColor = actionColor,
            actionContentColor = actionContentColor,
            dismissActionContentColor = dismissActionContentColor,
        )
        return
    }
    val visuals = snackbarData.visuals
    LensMessage(
        modifier = modifier,
        action = visuals.actionLabel?.let { label -> { TextButton(onClick = snackbarData::performAction) { Text(label) } } },
        onDismiss = if (visuals.withDismissAction) snackbarData::dismiss else null,
    ) { Text(visuals.message) }
}

@Composable
fun Snackbar(
    modifier: Modifier = Modifier,
    action: @Composable (() -> Unit)? = null,
    dismissAction: @Composable (() -> Unit)? = null,
    actionOnNewLine: Boolean = false,
    shape: Shape = SnackbarDefaults.shape,
    containerColor: Color = SnackbarDefaults.color,
    contentColor: Color = SnackbarDefaults.contentColor,
    content: @Composable () -> Unit,
) {
    if (usesLensLook()) {
        LensMessage(modifier, action, trailing = dismissAction, content = content)
    } else {
        MaterialSnackbar(modifier, action, dismissAction, actionOnNewLine, shape, containerColor, contentColor, content = content)
    }
}

@Composable
private fun LensMessage(
    modifier: Modifier,
    action: @Composable (() -> Unit)?,
    onDismiss: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Row(
            modifier =
                modifier
                    .padding(12.dp)
                    .widthIn(max = 480.dp)
                    .lensGlass(LensMessageShape)
                    .heightIn(min = 52.dp)
                    .padding(start = 20.dp, end = if (action == null && onDismiss == null && trailing == null) 20.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                Row(Modifier.weight(1f, fill = false).padding(vertical = 12.dp)) { content() }
            }
            action?.invoke()
            trailing?.invoke()
            if (onDismiss != null) {
                IconButton(onClick = onDismiss) { Icon(MetrolistIcons.Filled.Close, stringResource(Res.string.dismiss)) }
            }
        }
    }
}
