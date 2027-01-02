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

/** The corners of a row in a card of rows that touch each other. */
fun lensGroupShape(
    first: Boolean,
    last: Boolean,
    radius: Dp = 22.dp,
): Shape {
    val top = if (first) radius else 0.dp
    val bottom = if (last) radius else 0.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/** One row of a Lens card. A hairline, [dividerInset] from the start, parts it from the row above. */
@Composable
fun Modifier.lensGroupRow(
    first: Boolean,
    last: Boolean,
    dividerInset: Dp = 20.dp,
): Modifier {
    val line = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
    return clip(lensGroupShape(first, last))
        .background(lensFill())
        .drawWithContent {
            drawContent()
            if (!first) {
                val inset = dividerInset.toPx()
                val start = if (layoutDirection == LayoutDirection.Ltr) inset else 0f
                drawRect(line, Offset(start, 0f), Size(size.width - inset, maxOf(0.7.dp.toPx(), 1f)))
            }
        }
}
