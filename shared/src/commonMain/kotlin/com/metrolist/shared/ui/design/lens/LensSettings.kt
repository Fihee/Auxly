package com.metrolist.shared.ui.design.lens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The space between the page edge and a settings row, which has the rest of the margin inside it. */
@Composable
internal fun settingsRowMargin(): Dp = if (usesLensLook()) 8.dp else 16.dp

@Composable
internal fun settingsRowPadding(): Dp = if (usesLensLook()) 8.dp else 16.dp

/** Lens rows lie on the page itself, with a thin line between them. */
@Composable
internal fun Modifier.settingsRowDivider(
    visible: Boolean,
    start: Dp = 8.dp,
): Modifier {
    if (!visible || !usesLensLook()) return this
    val color = MaterialTheme.colorScheme.outlineVariant
    return drawBehind {
        drawLine(color, Offset(start.toPx(), size.height), Offset(size.width - 8.dp.toPx(), size.height), 0.5.dp.toPx())
    }
}

/** A few short choices, all in sight and one tap away. */
@Composable
internal fun LensChoicePills(
    labels: List<String>,
    selectedIndex: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.38f).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val colors = MaterialTheme.colorScheme
            val container by animateColorAsState(if (selected) colors.onSurface else colors.surfaceContainerHigh, label = "choicePill")
            val content by animateColorAsState(
                if (selected) colors.surface.copy(alpha = 1f) else colors.onSurface,
                label = "choicePillText",
            )
            LensChoicePill(label, container, content, selected, enabled) { onSelect(index) }
        }
    }
}

@Composable
private fun LensChoicePill(
    label: String,
    container: Color,
    content: Color,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        modifier =
            Modifier
                .clip(CircleShape)
                .background(container)
                .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 44.dp)
                .wrapContentHeight()
                .padding(horizontal = 16.dp),
        color = content,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
    )
}
