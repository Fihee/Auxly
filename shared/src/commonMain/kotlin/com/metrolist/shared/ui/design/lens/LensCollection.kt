package com.metrolist.shared.ui.design.lens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.playlist_direction_ascending
import com.metrolist.shared.generated.resources.playlist_direction_descending
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.ui.tv.tvFocusHighlight
import org.jetbrains.compose.resources.stringResource

/** A small capsule as tall as [LensActionButton], for the words beside it. */
@Composable
fun LensCapsule(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val scheme = MaterialTheme.colorScheme
    val textColor = if (selected) scheme.onPrimary else contentColor
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.minimumInteractiveComponentSize().height(36.dp).tvFocusHighlight(CircleShape),
        shape = CircleShape,
        color = if (selected) scheme.primary else scheme.surfaceContainerHigh,
        contentColor = if (enabled) textColor else textColor.copy(alpha = 0.38f),
    ) {
        Row(
            modifier =
                Modifier.padding(
                    start = if (leadingIcon != null) 10.dp else 14.dp,
                    end = if (trailingIcon != null) 9.dp else 14.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                modifier = Modifier.weight(1f, fill = false),
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            if (trailingIcon != null) Icon(trailingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

/** What a list is sorted by, which opens the choices, and a round button that turns the order around. */
@Composable
internal fun LensSortControls(
    label: String,
    ascending: Boolean,
    onLabelClick: () -> Unit,
    onDirectionClick: () -> Unit,
    enabled: Boolean,
    directionEnabled: Boolean,
    labelModifier: Modifier = Modifier,
    directionModifier: Modifier = Modifier,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        LensQuietButton(
            label = label,
            onClick = onLabelClick,
            modifier = Modifier.weight(1f, fill = false).then(labelModifier),
            trailingIcon = MetrolistIcons.Outlined.KeyboardArrowDown,
            enabled = enabled,
        )
        if (directionEnabled) {
            val rotation by animateFloatAsState(if (ascending) 180f else 0f, label = "Sort direction arrow")
            LensActionButton(
                icon = MetrolistIcons.Outlined.ArrowDownward,
                contentDescription =
                    stringResource(if (ascending) Res.string.playlist_direction_descending else Res.string.playlist_direction_ascending),
                onClick = onDirectionClick,
                modifier = directionModifier,
                iconModifier = Modifier.graphicsLayer { rotationZ = rotation },
                quiet = true,
            )
        }
    }
}

/** A gray word that acts on the list below it. It has no background, so that the covers stand out. */
@Composable
internal fun LensQuietButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier =
            modifier
                .tvFocusHighlight(CircleShape)
                .clip(CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = 44.dp)
                .alpha(if (enabled) 1f else 0.38f),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f, fill = false),
            color = color,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailingIcon != null) Icon(trailingIcon, contentDescription = null, modifier = Modifier.size(18.dp), tint = color)
    }
}

/** A round glass button that floats over a page, in place of a floating action button. */
@Composable
fun LensFloatingButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier =
            modifier
                .size(52.dp)
                .navigationPopupSource(CircleShape)
                .tvFocusHighlight(CircleShape)
                .lensGlass(CircleShape),
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription) }
    }
}

/** A word in the accent color, such as Clear beside a heading. */
@Composable
fun LensTextButton(
    label: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .tvFocusHighlight(CircleShape)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description }
                .heightIn(min = 44.dp)
                .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            modifier = Modifier.clearAndSetSemantics {},
            color = MaterialTheme.colorScheme.primary,
            fontSize = 17.sp,
            lineHeight = 22.sp,
            maxLines = 1,
        )
    }
}

/** What a page says when it holds nothing. */
@Composable
fun LensEmptyMessage(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.padding(bottom = 8.dp).size(56.dp), tint = scheme.onSurfaceVariant)
        Text(
            text = title,
            color = scheme.onSurface,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        if (description != null) {
            Text(
                text = description,
                color = scheme.onSurfaceVariant,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}
