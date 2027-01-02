package com.metrolist.shared.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.design.lens.LensDivider
import com.metrolist.shared.ui.design.lens.usesLensLook

/** [textInset] is where the text of a row starts, so the line between rows starts there too. [container] wraps only the visible row, inside the margins and gap added here. */
@Composable
fun GroupedListItem(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isCurrent: Boolean = false,
    textInset: Dp = 68.dp,
    container: @Composable (@Composable () -> Unit) -> Unit = { it() },
    content: @Composable () -> Unit,
) {
    if (usesLensLook()) {
        val selectedColor = MaterialTheme.colorScheme.primaryContainer
        Column(modifier) {
            CompositionLocalProvider(LocalSwipeRowShape provides RectangleShape) {
                container {
                    Box(Modifier.fillMaxWidth().then(if (isSelected) Modifier.background(selectedColor) else Modifier)) { content() }
                }
            }
            if (index < count - 1) LensDivider(Modifier.padding(start = textInset, end = 8.dp))
        }
        return
    }
    val topRadius = if (index == 0) 16.dp else 4.dp
    val bottomRadius = if (index == count - 1) 16.dp else 4.dp

    val shape = RoundedCornerShape(topStart = topRadius, topEnd = topRadius, bottomStart = bottomRadius, bottomEnd = bottomRadius)
    val colors =
        animateCurrentSongColors(
            isCurrent = isCurrent,
            container = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        )

    Box(modifier.padding(bottom = if (index < count - 1) 3.dp else 0.dp)) {
        CompositionLocalProvider(LocalSwipeRowShape provides shape) {
            container {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = if (isCurrent) CircleShape else shape,
                    color = colors.container,
                    content = content,
                )
            }
        }
    }
}
