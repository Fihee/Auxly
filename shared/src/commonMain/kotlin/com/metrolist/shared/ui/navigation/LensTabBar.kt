package com.metrolist.shared.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.components.focusOutline
import com.metrolist.shared.ui.design.lens.LensBarSideGap
import com.metrolist.shared.ui.design.lens.lensGlass
import com.metrolist.shared.ui.design.lens.lensHighlight
import com.metrolist.shared.ui.design.lens.lensHighlightItem
import com.metrolist.shared.ui.design.lens.rememberLensHighlight

private val LensTabBarHeight = 62.dp
private val LensTabBarPadding = 4.dp

/** Five tabs fit a phone. Wider windows keep the tabs within reach of one another. */
private val LensTabBarMaxWidth = 480.dp

/** The Lens tab bar: one glass capsule, with a drop that slides to the chosen tab. */
@Composable
internal fun <T> LensTabBar(
    items: List<AdaptiveNavigationItem<T>>,
    selectedKey: T?,
    onSelect: (T) -> Unit,
    itemModifier: @Composable (T) -> Modifier,
    modifier: Modifier = Modifier,
) {
    val selected = rememberUpdatedState(selectedKey)
    val highlight = rememberLensHighlight { selected.value }
    // Dark glass is gray, so the chosen tab sinks into it. Light glass has the same darker drop.
    val darkGlass = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val dropColor = Color.Black.copy(alpha = if (darkGlass) 0.62f else 0.13f)
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = LensBarSideGap, end = LensBarSideGap, top = 2.dp, bottom = lensTabBarBottomGap()),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .widthIn(max = LensTabBarMaxWidth)
                    .fillMaxWidth()
                    .height(LensTabBarHeight)
                    .lensGlass(CircleShape)
                    // The bar itself takes the touches that miss a tab.
                    .pointerInput(Unit) {},
        ) {
            Row(
                modifier =
                    Modifier
                        .padding(LensTabBarPadding)
                        .selectableGroup()
                        .lensHighlight(highlight, dropColor),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    LensTab(
                        item = item,
                        selected = item.key == selectedKey,
                        onClick = { onSelect(item.key) },
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .lensHighlightItem(highlight, item.key)
                                .then(itemModifier(item.key)),
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> LensTab(
    item: AdaptiveNavigationItem<T>,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color =
        animateColorAsState(
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            label = "lensTab",
        ).value
    Column(
        modifier =
            modifier
                .clip(CircleShape)
                .focusOutline(CircleShape)
                .selectable(
                    selected = selected,
                    onClick = onClick,
                    role = Role.Tab,
                    // The sliding drop already answers the press.
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(imageVector = item.selectedIcon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(1.dp))
        Text(
            text = item.label,
            color = color,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A gesture bar needs little room of its own, so the capsule reaches into it. Navigation buttons stay clear. */
@Composable
private fun lensTabBarBottomGap(): Dp {
    val inset = with(LocalDensity.current) { WindowInsets.navigationBars.getBottom(this).toDp() }
    return if (inset <= 34.dp) maxOf(12.dp, inset - 10.dp) else inset + 8.dp
}
