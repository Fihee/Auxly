package com.metrolist.shared.ui.design.lens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.deviceconnect.JamWindow
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.jam_description
import com.metrolist.shared.generated.resources.jam_open
import com.metrolist.shared.generated.resources.recognize_music
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

/** What sits beside the title of every Lens tab: the account button. Null outside Lens. */
val LocalLensTabActions = staticCompositionLocalOf<(@Composable RowScope.() -> Unit)?> { null }

/** The large title at the top of a Lens tab. */
@Composable
fun LensTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.semantics { heading() },
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 34.sp,
        lineHeight = 41.sp,
        letterSpacing = (-0.4).sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The heading of a group inside a Lens page. */
@Composable
fun LensSectionHeading(
    text: String,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = text,
        modifier = modifier.semantics { heading() },
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
        fontWeight = FontWeight.Bold,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Opens the jam that friends join by scanning a code. */
@Composable
fun LensJamCard(modifier: Modifier = Modifier) {
    Surface(
        onClick = JamWindow::open,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(MetrolistIcons.Outlined.Group, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(Res.string.jam_open), fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(Res.string.jam_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                MetrolistIcons.AutoMirrored.Filled.KeyboardArrowRight,
                null,
                Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** A quiet round action in the accent color. */
@Composable
fun LensActionButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize().size(36.dp),
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription, iconModifier.size(20.dp))
        }
    }
}

val LensPillHeight = 48.dp

/** A quiet pill in the accent color: an icon with its label, or the icon alone. */
@Composable
fun LensPillButton(
    label: String?,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(LensPillHeight),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.primary,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (label != null) 12.dp else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription, Modifier.size(20.dp))
            if (label != null) {
                Text(
                    label,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Lets the touch area of the first and last button reach past the layout, so what is drawn lines up with the page edge. */
internal fun Modifier.trimTouchArea(
    start: Dp,
    end: Dp,
): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val startPx = start.roundToPx()
        layout((placeable.width - startPx - end.roundToPx()).coerceAtLeast(0), placeable.height) { placeable.placeRelative(-startPx, 0) }
    }

/** What the floating buttons over Home do in the other look. They lead the row of moods here, so nothing covers the covers. */
@Composable
fun LensHomeActions(
    onShuffle: () -> Unit,
    onRecognizeMusic: (() -> Unit)? = null,
) {
    Row(
        // The buttons are drawn smaller than their touch area; line them up with the page edge and the chips.
        modifier = Modifier.trimTouchArea(6.dp, 6.dp),
        horizontalArrangement = Arrangement.spacedBy((-4).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LensActionButton(MetrolistIcons.Rounded.Shuffle, stringResource(Res.string.shuffle), onShuffle)
        if (onRecognizeMusic != null) {
            LensActionButton(MetrolistIcons.Outlined.AudioCapture, stringResource(Res.string.recognize_music), onRecognizeMusic)
        }
    }
}

/** The round account button at the top of the Lens tabs. */
@Composable
fun lensAccountButtonColors(): IconButtonColors =
    IconButtonDefaults.iconButtonColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.primary,
    )
