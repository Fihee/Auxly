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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset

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

/** The room a page keeps beside its rows. A flat row fills it, so that its text lines up with the headings. */
private val PageMargin = 16.dp

/** What a flat settings row lights up in when it is pressed or focused. */
val LensFlatRowShape: Shape = RoundedCornerShape(14.dp)

/** One flat row of a Lens page, as wide as the page, with a hairline below it that is as wide as the text. */
@Composable
fun Modifier.lensFlatRow(divider: Boolean = true): Modifier {
    val line = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.13f)
    return layout { measurable, constraints ->
        val margin = PageMargin.roundToPx()
        val placeable = measurable.measure(constraints.offset(horizontal = margin * 2))
        layout(placeable.width - margin * 2, placeable.height) { placeable.place(-margin, 0) }
    }.drawWithContent {
        drawContent()
        if (divider) {
            val margin = PageMargin.toPx()
            val height = maxOf(0.7.dp.toPx(), 1f)
            drawRect(line, Offset(margin, size.height - height), Size(size.width - margin * 2, height))
        }
    }
}
