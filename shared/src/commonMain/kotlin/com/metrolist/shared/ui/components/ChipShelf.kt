package com.metrolist.shared.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.chip_content_description
import com.metrolist.shared.ui.design.lens.LensSegment
import com.metrolist.shared.ui.design.lens.LensSegments
import com.metrolist.shared.ui.design.lens.usesLensLook
import com.metrolist.shared.ui.design.lens.usesLensTvLook
import com.metrolist.shared.ui.tv.tvFocusHighlight
import com.metrolist.shared.ui.utils.carouselScroll
import org.jetbrains.compose.resources.stringResource

private val ChipShelfHeight = 48.dp

/** Stands for the choice of everything, which has no option of its own. */
private object AllSegment

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ChipShelf(
    options: List<T>,
    selectedOption: T?,
    onSelectionChange: (T?) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    allLabel: String? = null,
    pinnedLabel: String? = null,
    onPinnedClick: () -> Unit = {},
    selectionRequired: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    leadingContent: (@Composable () -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState(),
    trailingContent: (@Composable () -> Unit)? = null,
) {
    // A choice that is always made slides in one capsule; filters that can all be off stay apart.
    val segmented = usesLensLook() && (selectionRequired || allLabel != null) && pinnedLabel == null
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = ChipShelfHeight)
                .then(if (segmented) Modifier else Modifier.clipToBounds())
                .selectableGroup()
                .carouselScroll(scrollState)
                .horizontalScroll(scrollState)
                .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leadingContent?.invoke()
        if (segmented) {
            val all =
                allLabel?.let {
                    LensSegment(AllSegment, it, stringResource(Res.string.chip_content_description, it)) { onSelectionChange(null) }
                }
            val choices =
                options.map { option ->
                    val text = label(option)
                    LensSegment(option ?: AllSegment, text, stringResource(Res.string.chip_content_description, text)) {
                        onSelectionChange(option)
                    }
                }
            LensSegments(listOfNotNull(all) + choices, selectedOption ?: AllSegment)
            trailingContent?.invoke()
            return@Row
        }
        pinnedLabel?.let { text ->
            ShelfChip(
                text = text,
                selected = true,
                onClick = onPinnedClick,
            )
        }
        allLabel?.let { text ->
            ShelfChip(
                text = text,
                selected = selectedOption == null,
                onClick = { onSelectionChange(null) },
            )
        }
        options.forEach { option ->
            val selected = selectedOption == option
            ShelfChip(
                text = label(option),
                selected = selected,
                onClick = {
                    onSelectionChange(
                        if (selected && !selectionRequired) null else option,
                    )
                },
            )
        }
        trailingContent?.invoke()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShelfChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val chipDescription = stringResource(Res.string.chip_content_description, text)
    ExpressiveFilterChip(
        selected = selected,
        onClick = onClick,
        modifier =
            Modifier.clearAndSetSemantics {
                contentDescription = chipDescription
                role = Role.Button
                this.selected = selected
                onClick {
                    onClick()
                    true
                }
            },
        label = {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val lens = usesLensLook()
    val labelLineHeight = MaterialTheme.typography.labelLarge.lineHeight
    val chipHeight =
        with(LocalDensity.current) {
            val contentPadding = ButtonDefaults.ExtraSmallContentPadding
            maxOf(
                if (lens) 36.dp else ButtonDefaults.ExtraSmallContainerHeight,
                labelLineHeight.toDp() + contentPadding.calculateTopPadding() + contentPadding.calculateBottomPadding(),
            )
        }
    ToggleButton(
        checked = selected,
        onCheckedChange = { onClick() },
        enabled = enabled,
        shapes = if (lens) ToggleButtonShapes(CircleShape, CircleShape, CircleShape) else ToggleButtonDefaults.shapesFor(chipHeight),
        colors =
            ToggleButtonDefaults.colors(
                containerColor = if (lens) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface,
                checkedContainerColor = if (lens) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primaryContainer,
                checkedContentColor =
                    if (lens) {
                        MaterialTheme.colorScheme.surface.copy(
                            alpha = 1f,
                        )
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
            ),
        contentPadding = if (lens) PaddingValues(horizontal = 16.dp, vertical = 8.dp) else ButtonDefaults.ExtraSmallContentPadding,
        modifier =
            modifier
                .heightIn(min = chipHeight)
                .tvFocusHighlight(if (lens) CircleShape else ToggleButtonDefaults.shape, solid = !selected)
                .semantics { this.selected = selected },
    ) {
        label()
    }
}
