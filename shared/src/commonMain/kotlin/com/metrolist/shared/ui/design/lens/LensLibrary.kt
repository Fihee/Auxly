package com.metrolist.shared.ui.design.lens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.playlist_direction_ascending
import com.metrolist.shared.generated.resources.playlist_direction_descending
import com.metrolist.shared.generated.resources.sort_options
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.ui.components.focusOutline
import com.metrolist.shared.ui.icons.LensIcons
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.ExpressiveSelectionMenu
import com.metrolist.shared.ui.menu.trackPressPosition
import org.jetbrains.compose.resources.stringResource

/** A line of the Library list, or of another list of pages to open. */
@Composable
internal fun LensLibraryRow(
    icon: ImageVector?,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .focusOutline(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onClick)
                    .heightIn(min = 54.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(25.dp), tint = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.width(14.dp))
            }
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 19.sp,
                lineHeight = 24.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                LensIcons.Forward,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LensDivider()
    }
}

@Composable
internal fun LensDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier, thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

/** The way back from one kind of library item to the whole Library. */
@Composable
internal fun LensLibraryBack(
    title: String,
    onBack: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        LensActionButton(
            MetrolistIcons.AutoMirrored.Filled.KeyboardArrowLeft,
            stringResource(Res.string.back),
            onBack,
            Modifier.graphicsLayer { translationX = -6.dp.toPx() },
        )
        LensSectionHeading(title, Modifier.padding(start = if (usesLensTvLook()) 6.dp else 0.dp))
    }
}

/** What the items below are sorted by, which opens the choices, and the buttons for them on the right. */
@Composable
internal fun <T> LensSortRow(
    options: List<T>,
    selectedOption: T,
    title: String,
    optionLabel: @Composable (T) -> String,
    onOptionSelected: (T) -> Unit,
    direction: SortDirection,
    onDirectionChange: (SortDirection) -> Unit,
    directionEnabled: Boolean,
    large: Boolean,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var menuOffset by remember { mutableStateOf(IntOffset.Zero) }
    val ascending = direction == SortDirection.ASCENDING

    fun turnAround() = onDirectionChange(if (ascending) SortDirection.DESCENDING else SortDirection.ASCENDING)

    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).trackPressPosition { menuOffset = it.round() }) {
            Row(
                modifier =
                    Modifier
                        .focusOutline(RoundedCornerShape(8.dp))
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClickLabel = stringResource(Res.string.sort_options), role = Role.Button) { expanded = true }
                        .heightIn(min = 44.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (large) {
                    LensSectionHeading(title, Modifier.weight(1f, fill = false), maxLines = 1)
                } else {
                    Text(
                        text = title,
                        modifier = Modifier.weight(1f, fill = false),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    MetrolistIcons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ExpressiveSelectionMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                anchorOffset = menuOffset,
                options = options,
                selectedOption = selectedOption,
                optionLabel = optionLabel,
                // Without its own button, the order turns around when the same choice is made again.
                onOptionSelected = { option ->
                    if (large && directionEnabled && option == selectedOption) turnAround() else onOptionSelected(option)
                },
            )
        }
        Row(Modifier.trimTouchArea(0.dp, 6.dp), horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
            if (directionEnabled && !large) {
                val rotation by animateFloatAsState(if (ascending) 180f else 0f)
                LensActionButton(
                    MetrolistIcons.Outlined.ArrowDownward,
                    stringResource(if (ascending) Res.string.playlist_direction_descending else Res.string.playlist_direction_ascending),
                    ::turnAround,
                    iconModifier = Modifier.graphicsLayer { rotationZ = rotation },
                    quiet = true,
                )
            }
            actions()
        }
    }
}
