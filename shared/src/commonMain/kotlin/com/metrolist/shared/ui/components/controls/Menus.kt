@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components.controls

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.MenuGroupShapes
import androidx.compose.material3.MenuItemColors
import androidx.compose.material3.MenuItemShapes
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SelectableMenuItemColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.design.lens.lensPopupGlass
import com.metrolist.shared.ui.design.lens.usesLensLook
import com.metrolist.shared.ui.icons.MetrolistIcons
import androidx.compose.material3.DropdownMenuGroup as MaterialDropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem as MaterialDropdownMenuItem
import androidx.compose.material3.SelectableDropdownMenuItem as MaterialSelectableDropdownMenuItem

// Material's menu parts by the same names and parameters. In the Lens look a group is a pane of glass and its rows lie on it.

val LensMenuShape = RoundedCornerShape(26.dp)
private val LensMenuItemShape = RoundedCornerShape(18.dp)

@Composable
fun DropdownMenuGroup(
    shapes: MenuGroupShapes,
    modifier: Modifier = Modifier,
    containerColor: Color = MenuDefaults.groupStandardContainerColor,
    tonalElevation: Dp = MenuDefaults.TonalElevation,
    shadowElevation: Dp = MenuDefaults.ShadowElevation,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = MenuDefaults.DropdownMenuGroupContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!usesLensLook()) {
        MaterialDropdownMenuGroup(
            shapes,
            modifier,
            containerColor,
            tonalElevation,
            shadowElevation,
            border,
            contentPadding,
            interactionSource,
            content,
        )
        return
    }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Box(Modifier.lensPopupGlass(LensMenuShape).clip(LensMenuShape)) {
            Column(modifier.widthIn(min = 200.dp).width(IntrinsicSize.Max).padding(8.dp), content = content)
        }
    }
}

@Composable
private fun LensMenuRow(
    text: @Composable () -> Unit,
    modifier: Modifier,
    action: Modifier,
    interactionSource: MutableInteractionSource,
    enabled: Boolean,
    marked: Boolean?,
    leadingIcon: @Composable (() -> Unit)?,
    trailing: @Composable (() -> Unit)?,
    supportingText: @Composable (() -> Unit)?,
) {
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(LensMenuItemShape)
                .background(if (pressed || hovered) lensFill() else Color.Transparent)
                .then(action)
                .alpha(if (enabled) 1f else 0.4f)
                .heightIn(min = 46.dp)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (marked != null) {
            Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                if (marked) Icon(MetrolistIcons.Filled.Check, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(10.dp))
        }
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f, fill = false)) {
            ProvideTextStyle(MaterialTheme.typography.bodyLarge, text)
            if (supportingText != null) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                    ProvideTextStyle(MaterialTheme.typography.bodySmall, supportingText)
                }
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
fun DropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
    colors: MenuItemColors = MenuDefaults.itemColors(),
    contentPadding: PaddingValues = MenuDefaults.DropdownMenuItemContentPadding,
    interactionSource: MutableInteractionSource? = null,
) {
    if (usesLensLook()) {
        val source = interactionSource ?: remember { MutableInteractionSource() }
        val action = Modifier.clickable(source, null, enabled, role = Role.Button, onClick = onClick)
        LensMenuRow(text, modifier, action, source, enabled, null, leadingIcon, trailingIcon, null)
    } else {
        MaterialDropdownMenuItem(
            text = text,
            onClick = onClick,
            modifier = modifier,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            enabled = enabled,
            colors = colors,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
        )
    }
}

@Composable
fun DropdownMenuItem(
    onClick: () -> Unit,
    text: @Composable () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
    colors: MenuItemColors = MenuDefaults.itemColors(),
    contentPadding: PaddingValues = MenuDefaults.DropdownMenuSelectableItemContentPadding,
    interactionSource: MutableInteractionSource? = null,
) {
    if (usesLensLook()) {
        val source = interactionSource ?: remember { MutableInteractionSource() }
        val action = Modifier.clickable(source, null, enabled, role = Role.Button, onClick = onClick)
        LensMenuRow(text, modifier, action, source, enabled, null, leadingIcon, trailingContent, supportingText)
    } else {
        MaterialDropdownMenuItem(
            onClick = onClick,
            text = text,
            shape = shape,
            modifier = modifier,
            leadingIcon = leadingIcon,
            trailingContent = trailingContent,
            supportingText = supportingText,
            enabled = enabled,
            colors = colors,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
        )
    }
}

@Composable
fun SelectableDropdownMenuItem(
    selected: Boolean,
    onClick: () -> Unit,
    text: @Composable () -> Unit,
    shapes: MenuItemShapes,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    selectedLeadingIcon: @Composable (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
    colors: SelectableMenuItemColors = MenuDefaults.selectableItemColors(),
    contentPadding: PaddingValues = MenuDefaults.DropdownMenuSelectableItemContentPadding,
    interactionSource: MutableInteractionSource? = null,
) {
    if (usesLensLook()) {
        val source = interactionSource ?: remember { MutableInteractionSource() }
        val action = Modifier.selectable(selected, source, null, enabled, Role.RadioButton, onClick)
        LensMenuRow(text, modifier, action, source, enabled, selected, leadingIcon, trailingContent, supportingText)
    } else {
        MaterialSelectableDropdownMenuItem(
            selected = selected,
            onClick = onClick,
            text = text,
            shapes = shapes,
            modifier = modifier,
            leadingIcon = leadingIcon,
            selectedLeadingIcon = selectedLeadingIcon,
            trailingContent = trailingContent,
            supportingText = supportingText,
            enabled = enabled,
            colors = colors,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
        )
    }
}
