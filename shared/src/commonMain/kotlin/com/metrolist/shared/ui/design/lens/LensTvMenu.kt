package com.metrolist.shared.ui.design.lens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.navigation.AdaptiveNavigationItem

val LensTvMenuWidth = 72.dp
private val MenuButtonSize = 44.dp

/**
 * The side menu of the television app: round icons, with the name of the focused one beside it.
 *
 * [header] and [footer] sit at the top and the bottom edge, apart from the pages in the middle.
 */
@Composable
fun <T> LensTvMenu(
    items: List<AdaptiveNavigationItem<T>>,
    selectedKey: T?,
    onSelect: (T) -> Unit,
    itemModifier: @Composable (T) -> Modifier,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {},
    footer: @Composable () -> Unit = {},
) {
    Column(
        modifier =
            modifier
                .width(LensTvMenuWidth)
                .fillMaxHeight()
                .focusGroup()
                .padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) { header() }
        Spacer(Modifier.weight(1f))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEach { item ->
                val selected = item.key == selectedKey
                LensTvMenuButton(
                    icon = if (selected) item.selectedIcon else item.icon,
                    label = item.label,
                    selected = selected,
                    onClick = { onSelect(item.key) },
                    modifier = itemModifier(item.key),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) { footer() }
    }
}

/** One round button of [LensTvMenu]. The focused one turns solid and shows its name. */
@Composable
fun LensTvMenuButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.Tab,
) {
    val scheme = MaterialTheme.colorScheme
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    var focused by remember { mutableStateOf(false) }
    val fill by animateColorAsState(
        when {
            focused -> scheme.onSurface
            selected -> scheme.onSurface.copy(alpha = 0.16f)
            else -> scheme.onSurface.copy(alpha = 0f)
        },
        effects,
    )
    val tint by animateColorAsState(
        when {
            focused -> scheme.surface.copy(alpha = 1f)
            selected -> scheme.onSurface
            else -> scheme.onSurface.copy(alpha = 0.72f)
        },
        effects,
    )
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, MaterialTheme.motionScheme.fastSpatialSpec())
    Box(contentAlignment = Alignment.CenterStart) {
        Box(
            modifier =
                modifier
                    .onFocusChanged { focused = it.isFocused }
                    .size(MenuButtonSize)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }.background(fill, CircleShape)
                    .drawBehind { if (selected && !focused) drawGlassRim(CircleShape, scheme.onSurface, 0.8f) }
                    .clickable(interactionSource = null, indication = null, role = role, onClick = onClick)
                    .semantics {
                        contentDescription = label
                        if (role == Role.Tab) this.selected = selected
                    },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
        // Drawn over the page without taking part in the width of the menu.
        Box(Modifier.size(MenuButtonSize).wrapContentWidth(Alignment.Start, unbounded = true), contentAlignment = Alignment.CenterStart) {
            AnimatedVisibility(
                visible = focused,
                modifier = Modifier.padding(start = MenuButtonSize + 10.dp).clearAndSetSemantics { },
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.surface.copy(alpha = 1f),
                    maxLines = 1,
                    modifier = Modifier.background(scheme.onSurface, CircleShape).padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
    }
}
