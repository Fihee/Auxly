@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.PlaylistSongSort
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.allowsReordering
import com.metrolist.shared.ui.design.lens.usesLensLook

data class PlaylistOrderControlsText(
    val sortLabels: Map<PlaylistSongSort, String>,
    val sortOptions: String,
    val reorder: String,
    val lock: String = reorder,
)

/** The space around the order controls in the row above the songs, which is tighter in Lens. */
@Composable
fun orderControlsPadding(): Modifier = if (usesLensLook()) Modifier else Modifier.padding(vertical = 8.dp)

@Composable
fun PlaylistOrderControls(
    text: PlaylistOrderControlsText,
    sort: PlaylistSongSort,
    sortDirection: SortDirection,
    reorderMode: Boolean,
    canReorder: Boolean,
    onSortChange: (PlaylistSongSort) -> Unit,
    onSortDirectionChange: (SortDirection) -> Unit,
    onReorderModeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lens = usesLensLook()
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = if (lens) 44.dp else SplitButtonDefaults.MediumContainerHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SortSplitButton(
            options = text.sortLabels.keys.toList(),
            selectedOption = sort,
            optionLabel = { text.sortLabels.getValue(it) },
            onOptionSelected = onSortChange,
            direction = sortDirection,
            onDirectionChange = onSortDirectionChange,
            modifier = Modifier.weight(1f),
            enabled = !reorderMode,
            directionEnabled = !reorderMode && sort != PlaylistSongSort.ORIGINAL,
            menuDescription = text.sortOptions,
            takesFocus = true,
        )
        if (canReorder) {
            ReorderToggleButton(
                reorderMode = reorderMode,
                canReorder = sort.allowsReordering(),
                onReorderModeChange = onReorderModeChange,
                reorderLabel = text.reorder,
                lockLabel = text.lock,
            )
        }
    }
}
