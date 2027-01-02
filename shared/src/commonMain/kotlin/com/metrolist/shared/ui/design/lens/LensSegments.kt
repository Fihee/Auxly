package com.metrolist.shared.ui.design.lens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.tv.tvFocusHighlight

internal class LensSegment(
    val key: Any,
    val label: String,
    val description: String,
    val onClick: () -> Unit,
)

/** Choices of which one is always made, in one clear capsule. A single drop of glass slides to the chosen one. */
@Composable
internal fun LensSegments(
    segments: List<LensSegment>,
    selectedKey: Any?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val currentKey = rememberUpdatedState(selectedKey)
    val highlight = rememberLensHighlight { currentKey.value }
    val track = scheme.surfaceContainerHigh
    Row(
        modifier =
            modifier
                // Drawn, not clipped, so the drop may swell past the capsule while it moves.
                .drawBehind { drawRoundRect(track, cornerRadius = CornerRadius(size.height / 2)) }
                .height(40.dp)
                .padding(3.dp)
                .selectableGroup()
                .lensHighlight(highlight, scheme.onSurface.copy(alpha = 0.18f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        segments.forEach { segment ->
            val selected = segment.key == selectedKey
            Box(
                modifier =
                    Modifier
                        .fillMaxHeight()
                        .lensHighlightItem(highlight, segment.key)
                        .tvFocusHighlight(CircleShape)
                        .clip(CircleShape)
                        .selectable(selected, role = Role.Tab, onClick = segment.onClick)
                        .semantics { contentDescription = segment.description }
                        .padding(horizontal = 15.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = segment.label,
                    color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
