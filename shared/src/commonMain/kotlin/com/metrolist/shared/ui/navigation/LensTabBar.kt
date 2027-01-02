package com.metrolist.shared.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.components.focusOutline
import com.metrolist.shared.ui.design.lens.lensGlassBorder
import com.metrolist.shared.ui.design.lens.lensGlassColor
import com.metrolist.shared.ui.design.lens.lensGlassElevation
import com.metrolist.shared.ui.theme.spatialMotion

private val LensTabBarHeight = 62.dp
private val LensTabBarPadding = 4.dp

/** Five tabs fit a phone. Wider windows keep the tabs within reach of one another. */
private val LensTabBarMaxWidth = 480.dp

/** The Lens tab bar: one glass capsule, with a lighter drop that slides to the chosen tab. */
@Composable
internal fun <T> LensTabBar(
    items: List<AdaptiveNavigationItem<T>>,
    selectedKey: T?,
    onSelect: (T) -> Unit,
    itemModifier: @Composable (T) -> Modifier,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = items.indexOfFirst { it.key == selectedKey }
    val dropPosition = remember { Animatable(selectedIndex.coerceAtLeast(0).toFloat()) }
    val dropMotion = spatialMotion(spring<Float>(dampingRatio = 0.78f, stiffness = 420f))
    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) dropPosition.animateTo(selectedIndex.toFloat(), dropMotion)
    }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val dropColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.13f)
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = lensTabBarBottomGap()),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = LensTabBarMaxWidth).fillMaxWidth().height(LensTabBarHeight),
            shape = CircleShape,
            color = lensGlassColor(),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = lensGlassBorder(),
            shadowElevation = lensGlassElevation(),
        ) {
            Row(
                modifier =
                    Modifier
                        .padding(LensTabBarPadding)
                        .selectableGroup()
                        .drawBehind {
                            if (selectedIndex < 0) return@drawBehind
                            val width = size.width / items.size
                            val x = dropPosition.value * width
                            drawRoundRect(
                                color = dropColor,
                                topLeft = Offset(if (isRtl) size.width - x - width else x, 0f),
                                size = Size(width, size.height),
                                cornerRadius = CornerRadius(size.height / 2),
                            )
                        },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    LensTab(
                        item = item,
                        selected = item.key == selectedKey,
                        onClick = { onSelect(item.key) },
                        modifier = Modifier.weight(1f).fillMaxHeight().then(itemModifier(item.key)),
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
        Spacer(Modifier.height(2.dp))
        Text(
            text = item.label,
            color = color,
            fontSize = 11.sp,
            lineHeight = 13.sp,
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
