package com.metrolist.shared.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.controls.lensFill
import com.metrolist.shared.ui.components.controls.lensGroupRow
import com.metrolist.shared.ui.components.controls.lensGroupShape
import com.metrolist.shared.ui.components.controls.lensPress
import com.metrolist.shared.ui.design.lens.usesLensLook
import com.metrolist.shared.ui.design.lens.usesLensTvLook
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.ui.theme.resizeMotion
import com.metrolist.shared.ui.tv.tvFocusHighlight

data class PlayerMenuAction(
    val icon: ImageVector,
    val title: String,
    val description: String? = null,
    val enabled: Boolean = true,
    val selected: Boolean? = null,
    val prominent: Boolean = false,
    val onLongClick: (() -> Unit)? = null,
    val isLoading: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
fun PlayerMenuActionGroup(
    actions: List<PlayerMenuAction>,
    modifier: Modifier = Modifier,
) {
    if (actions.isEmpty()) return

    val lens = usesLensLook()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (lens) 0.dp else 2.dp),
    ) {
        actions.forEachIndexed { index, action ->
            val shape =
                when {
                    lens -> lensGroupShape(index == 0, index == actions.lastIndex)
                    actions.size == 1 -> RoundedCornerShape(28.dp)
                    index == 0 -> RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                    index == actions.lastIndex -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 28.dp, bottomEnd = 28.dp)
                    else -> RoundedCornerShape(6.dp)
                }
            Card(
                onClick = action.onClick,
                enabled = action.enabled,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .then(if (lens) Modifier.lensGroupRow(index == 0, index == actions.lastIndex, LensRowDividerInset) else Modifier)
                        .animateContentSize(resizeMotion())
                        .alpha(if (action.enabled) 1f else 0.6f)
                        .tvFocusHighlight(if (usesLensTvLook()) LensTileShape else shape)
                        .navigationPopupSource(shape)
                        .then(
                            action.selected?.let {
                                Modifier.semantics {
                                    role = Role.Switch
                                    toggleableState = ToggleableState(it)
                                }
                            } ?: Modifier,
                        ),
                shape = shape,
                colors =
                    CardDefaults.cardColors(
                        containerColor = if (lens) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
                        disabledContainerColor = if (lens) Color.Transparent else Color.Unspecified,
                    ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = if (lens) 14.dp else 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerMenuActionIcon(action, Modifier.size(24.dp))
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = action.title,
                            style = if (lens) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        action.description?.let { description ->
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    action.selected?.let { selected ->
                        Spacer(Modifier.width(16.dp))
                        ExpressiveSwitch(checked = selected, onCheckedChange = null, enabled = action.enabled)
                    }
                }
            }
        }
    }
}

// Past the icon and its gap, so the line starts where the labels do.
private val LensRowDividerInset = 60.dp

private val LensTileShape = RoundedCornerShape(22.dp)

@Composable
fun PlayerMenuPrimaryActions(
    actions: List<PlayerMenuAction>,
    modifier: Modifier = Modifier,
) {
    if (actions.isEmpty()) return

    val appColorScheme = LocalPlayerAppColorScheme.current ?: MaterialTheme.colorScheme

    val lens = usesLensLook()
    // Intrinsic height keeps every tile as tall as the one whose label wraps.
    Row(
        modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(if (lens) 8.dp else 2.dp),
    ) {
        actions.forEachIndexed { index, action ->
            val shape = if (lens) LensTileShape else connectedRowShape(index, actions.size)
            Surface(
                shape = shape,
                color = if (lens) lensFill() else appColorScheme.secondaryContainer,
                contentColor = if (lens) MaterialTheme.colorScheme.onSurface else appColorScheme.onSecondaryContainer,
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 80.dp)
                        .playerMenuActionClickable(action, shape),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    PlayerMenuActionIcon(action, Modifier.size(26.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = action.title,
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Two short actions side by side as one connected pill, like a split button.
 * Falls back to full-width rows when a label would need more than two lines at half width.
 */
@Composable
fun PlayerMenuActionPair(
    actions: List<PlayerMenuAction>,
    modifier: Modifier = Modifier,
) {
    if (actions.isEmpty()) return

    val labelStyle = MaterialTheme.typography.titleSmall
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val gap = if (usesLensLook()) 8.dp else 2.dp
        val labelWidth = (maxWidth - gap * (actions.size - 1)) / actions.size - PAIR_LABEL_INSET
        val labelsFit =
            labelWidth > 0.dp &&
                actions.all { action ->
                    !textMeasurer
                        .measure(
                            text = action.title,
                            style = labelStyle,
                            maxLines = 2,
                            constraints = Constraints(maxWidth = with(density) { labelWidth.roundToPx() }),
                        ).hasVisualOverflow
                }
        if (labelsFit) {
            PlayerMenuActionPairRow(actions, labelStyle, gap)
        } else {
            PlayerMenuActionGroup(actions)
        }
    }
}

// Horizontal padding on both sides, the icon and the gap after it.
private val PAIR_LABEL_INSET = 18.dp * 2 + 22.dp + 12.dp

@Composable
private fun PlayerMenuActionPairRow(
    actions: List<PlayerMenuAction>,
    labelStyle: TextStyle,
    gap: Dp,
) {
    val lens = usesLensLook()
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        actions.forEachIndexed { index, action ->
            val shape = if (lens) LensTileShape else connectedRowShape(index, actions.size)
            Surface(
                shape = shape,
                color = if (lens) lensFill() else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 56.dp)
                        .alpha(if (action.enabled) 1f else 0.6f)
                        .playerMenuActionClickable(action, shape),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerMenuActionIcon(action, Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = action.title,
                        style = labelStyle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun connectedRowShape(
    index: Int,
    count: Int,
): RoundedCornerShape =
    when {
        count == 1 -> RoundedCornerShape(28.dp)
        index == 0 -> RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp, topEnd = 6.dp, bottomEnd = 6.dp)
        index == count - 1 -> RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 28.dp, bottomEnd = 28.dp)
        else -> RoundedCornerShape(6.dp)
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.playerMenuActionClickable(
    action: PlayerMenuAction,
    shape: Shape,
): Modifier {
    val lens = usesLensLook()
    val source = remember { MutableInteractionSource() }
    return semantics { role = Role.Button }
        .then(if (lens) Modifier.lensPress(source) else Modifier)
        .tvFocusHighlight(shape, outlined = true)
        .navigationPopupSource(shape)
        .clip(shape)
        .then(
            if (action.onLongClick != null) {
                Modifier.combinedClickable(
                    interactionSource = source,
                    indication = LocalIndication.current,
                    enabled = action.enabled,
                    onClick = action.onClick,
                    onLongClick = action.onLongClick,
                )
            } else {
                Modifier.clickable(source, LocalIndication.current, enabled = action.enabled, onClick = action.onClick)
            },
        )
}

@Composable
fun PlayerMenuActionIcon(
    action: PlayerMenuAction,
    modifier: Modifier = Modifier,
) {
    if (action.isLoading) {
        ContainedLoadingIndicator(modifier)
    } else {
        Icon(action.icon, contentDescription = null, modifier = modifier)
    }
}
