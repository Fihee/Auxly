package com.metrolist.shared.ui.design.lens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.radio
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.subscribe
import com.metrolist.shared.generated.resources.subscribed
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.tv.tvFocusHighlight
import org.jetbrains.compose.resources.stringResource

/** What an artist's page offers, as separate clear capsules over the photo. The solid one plays. */
@Composable
internal fun LensArtistActions(
    isSubscribed: Boolean,
    showSubscribe: Boolean,
    enabled: Boolean,
    onPhoto: Color,
    behindPhotoText: Color,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onRadio: () -> Unit,
    onSubscribe: () -> Unit,
    modifier: Modifier = Modifier,
    subscribeOverlay: @Composable (Modifier) -> Unit = {},
) {
    val clear = onPhoto.copy(alpha = 0.16f)
    Row(
        modifier = modifier.widthIn(max = 460.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PhotoCapsule(
            icon = MetrolistIcons.Filled.PlayArrow,
            label = stringResource(Res.string.play),
            onClick = onPlay,
            enabled = enabled,
            container = onPhoto,
            content = behindPhotoText,
            modifier = Modifier.weight(1f),
        )
        if (showSubscribe) {
            Box(Modifier.weight(1.3f)) {
                PhotoCapsule(
                    icon = if (isSubscribed) MetrolistIcons.Filled.Check else MetrolistIcons.Filled.Add,
                    label = stringResource(if (isSubscribed) Res.string.subscribed else Res.string.subscribe),
                    onClick = onSubscribe,
                    enabled = enabled,
                    container = clear,
                    content = onPhoto,
                    modifier = Modifier.fillMaxWidth(),
                )
                subscribeOverlay(Modifier.matchParentSize())
            }
        }
        PhotoCircle(MetrolistIcons.Rounded.Shuffle, stringResource(Res.string.shuffle), onShuffle, enabled, clear, onPhoto)
        PhotoCircle(MetrolistIcons.Outlined.Radio, stringResource(Res.string.radio), onRadio, enabled, clear, onPhoto)
    }
}

@Composable
private fun PhotoCapsule(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(LensPillHeight).tvFocusHighlight(CircleShape),
        shape = CircleShape,
        color = container,
        contentColor = content,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LensSwap(icon) { Icon(it, contentDescription = null, modifier = Modifier.size(20.dp)) }
            Text(
                text = label,
                modifier = Modifier.weight(1f, fill = false),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 16.sp),
            )
        }
    }
}

@Composable
private fun PhotoCircle(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
    container: Color,
    content: Color,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(LensPillHeight).tvFocusHighlight(CircleShape),
        shape = CircleShape,
        color = container,
        contentColor = content,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp))
        }
    }
}
