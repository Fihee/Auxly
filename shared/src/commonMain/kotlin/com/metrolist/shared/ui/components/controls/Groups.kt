package com.metrolist.shared.ui.components.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** The corners of row [index] in a card of [count] rows that touch each other. */
internal fun lensGroupShape(
    index: Int,
    count: Int,
    radius: Dp = 22.dp,
): Shape {
    val top = if (index == 0) radius else 0.dp
    val bottom = if (index == count - 1) radius else 0.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/** One row of a Lens card. A hairline, [dividerInset] from the start, parts it from the row above. */
@Composable
internal fun Modifier.lensGroupRow(
    index: Int,
    count: Int,
    dividerInset: Dp = 20.dp,
): Modifier {
    val line = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
    return clip(lensGroupShape(index, count))
        .background(lensFill())
        .drawWithContent {
            drawContent()
            if (index > 0) {
                val inset = dividerInset.toPx()
                val start = if (layoutDirection == LayoutDirection.Ltr) inset else 0f
                drawRect(line, Offset(start, 0f), Size(size.width - inset, 0.7.dp.toPx()))
            }
        }
}
