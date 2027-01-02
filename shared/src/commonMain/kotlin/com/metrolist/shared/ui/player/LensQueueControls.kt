package com.metrolist.shared.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.collapse
import com.metrolist.shared.generated.resources.unlike
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.ui.components.VintagePlayerControls
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.LensPlayerIcons
import org.jetbrains.compose.resources.stringResource

/** The song title, [small] when it stands beside the small cover. */
@Composable
internal fun lensPlayerTitleStyle(small: Boolean): TextStyle =
    if (small) {
        MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
    } else {
        MaterialTheme.typography.titleLarge.copy(
            fontSize = 21.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.01).em,
        )
    }

@Composable
internal fun lensPlayerArtistStyle(small: Boolean): TextStyle =
    if (small) {
        MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 20.sp)
    } else {
        MaterialTheme.typography.bodyLarge.copy(fontSize = 19.sp, lineHeight = 25.sp)
    }

internal val LensSmallCoverSize = 62.dp
internal val LensSmallCoverShape = RoundedCornerShape(10.dp)

/** The bar that the player is pulled down by. A tap closes the player too. */
@Composable
internal fun LensGrabBar(
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(width = 80.dp, height = 40.dp)
                .focusedPlayerBorder(CircleShape, color = color)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = stringResource(Res.string.collapse),
                    role = Role.Button,
                    onClick = onClick,
                ),
    ) {
        Box(Modifier.width(42.dp).height(5.dp).background(color.copy(alpha = 0.6f), CircleShape))
    }
}

/** The song above the queue and the lyrics, with the [cover] in the size it shrinks to. */
@Composable
internal fun LensSongHeader(
    title: String,
    artist: String,
    color: Color,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    onShowCover: () -> Unit,
    horizontalPadding: Dp,
    cover: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding).padding(top = 4.dp, bottom = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .clip(LensSmallCoverShape)
                    .clickable(onClickLabel = stringResource(Res.string.collapse), role = Role.Button, onClick = onShowCover),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            cover()
            Column(Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)) {
                Text(
                    text = title,
                    color = color,
                    style = lensPlayerTitleStyle(small = true),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = artist,
                    color = color.copy(alpha = 0.85f),
                    style = lensPlayerArtistStyle(small = true),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        LensIconButton(
            icon = if (isLiked) LensPlayerIcons.StarFilled else LensPlayerIcons.Star,
            label = stringResource(if (isLiked) Res.string.unlike else Res.string.action_like),
            color = color,
            contentAlpha = 1f,
            iconSize = 25.dp,
            onClick = onToggleLike,
            modifier = Modifier.offset(x = 11.dp),
        )
    }
}

/** Everything below the cover stays in reach while the queue takes the place of the cover. */
@Composable
internal fun LensQueueControls(
    seekBar: @Composable () -> Unit,
    isPlaying: Boolean,
    isLoading: Boolean,
    transport: PlayerTransport,
    volume: (@Composable (Modifier) -> Unit)?,
    bottomRow: @Composable (PaddingValues) -> Unit,
    bottomPadding: Dp,
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            seekBar()
            VintagePlayerControls(
                text = vintagePlayerControlsText(),
                isPlaying = isPlaying,
                isLoading = isLoading,
                onSkipPrevious = transport::skipPrevious,
                onTogglePlay = transport::togglePlay,
                onSkipNext = transport::skipNext,
                onLongSkipPrevious = transport::skipToPreviousTrack,
                onLongSkipNext = transport::skipToNextTrack,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                sideButtonColor = MaterialTheme.colorScheme.onSurface,
                buttonSize = 68.dp,
                playButtonSize = 76.dp,
                iconSize = 42.dp,
                playIconSize = 44.dp,
                spacing = 34.dp,
                playIcon = PlayerType.LENS.playIcon,
                pauseIcon = PlayerType.LENS.pauseIcon,
                previousIcon = PlayerType.LENS.previousIcon,
                nextIcon = PlayerType.LENS.nextIcon,
            )
            volume?.invoke(Modifier.padding(top = 8.dp))
        }
        bottomRow(PaddingValues(start = 24.dp, end = 24.dp, top = 28.dp, bottom = bottomPadding + 20.dp))
    }
}
