package com.metrolist.shared.ui.player

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.control_with_shortcut
import com.metrolist.shared.ui.components.PlayerControlTooltip
import org.jetbrains.compose.resources.stringResource

/** An icon of the desktop Lens player with its name and [shortcut] in a tooltip. */
@Composable
fun DesktopLensButton(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    shortcut: String? = null,
    iconSize: Dp = 24.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    var focused by remember { mutableStateOf(false) }
    PlayerControlTooltip(
        label = if (shortcut != null) stringResource(Res.string.control_with_shortcut, label, shortcut) else label,
        interactionSource = interactionSource,
        focused = focused,
    ) {
        LensIconButton(
            icon = icon,
            label = label,
            color = color,
            onClick = onClick,
            modifier = modifier.onFocusChanged { focused = it.isFocused },
            selected = selected,
            circleSize = 40.dp,
            iconSize = iconSize,
            interactionSource = interactionSource,
        )
    }
}

/** The Lens volume bar, which also follows the mouse wheel. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DesktopLensVolume(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    color: Color,
    modifier: Modifier = Modifier,
) {
    LensVolumeBar(
        volume = volume,
        onVolumeChange = onVolumeChange,
        color = color,
        onToggleMute = onToggleMute,
        modifier =
            modifier.onPointerEvent(PointerEventType.Scroll) { event ->
                val delta =
                    event.changes
                        .firstOrNull()
                        ?.scrollDelta
                        ?.y ?: 0f
                onVolumeChange((volume - delta * 0.05f).coerceIn(0f, 1f))
                event.changes.forEach { it.consume() }
            },
    )
}
