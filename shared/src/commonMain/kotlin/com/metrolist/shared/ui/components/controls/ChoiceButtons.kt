@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components.controls

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.design.lens.usesLensLook
import androidx.compose.material3.ToggleButton as MaterialToggleButton

/** The room between choices of one group: Material joins them, the Lens look keeps separate pills. */
@Composable
fun choiceSpacing(): Dp = if (usesLensLook()) 8.dp else ButtonGroupDefaults.ConnectedSpaceBetween

/** One choice of a group. In the Lens look every choice is a pill and [shapes] and [colors] are not used. */
@Composable
fun ToggleButton(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shapes: ToggleButtonShapes,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ToggleButtonColors = ToggleButtonDefaults.colors(),
    content: @Composable RowScope.() -> Unit,
) {
    if (!usesLensLook()) {
        MaterialToggleButton(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
            shapes = shapes,
            colors = colors,
            content = content,
        )
        return
    }
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val container by animateColorAsState(if (checked) scheme.onSurface else lensFill(), label = "choiceFill")
    val ink by animateColorAsState(if (checked) scheme.surface else scheme.onSurface, label = "choiceInk")
    Surface(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.lensPress(interactionSource).alpha(if (enabled) 1f else 0.4f),
        enabled = enabled,
        shape = CircleShape,
        color = container,
        contentColor = ink,
        interactionSource = interactionSource,
    ) {
        ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)) {
            Row(
                modifier = Modifier.heightIn(min = 40.dp).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}
