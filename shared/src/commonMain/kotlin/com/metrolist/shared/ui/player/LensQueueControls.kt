package com.metrolist.shared.ui.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.ui.components.VintagePlayerControls

/** The seek bar and playback buttons stay in reach while the queue covers the player. */
@Composable
internal fun LensQueueControls(
    seekBar: @Composable () -> Unit,
    isPlaying: Boolean,
    isLoading: Boolean,
    transport: PlayerTransport,
    bottomPadding: Dp,
) {
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = bottomPadding + 12.dp)) {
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
            modifier = Modifier.fillMaxWidth(),
            sideButtonColor = MaterialTheme.colorScheme.onSurface,
            buttonSize = 64.dp,
            iconSize = 44.dp,
            previousIcon = PlayerType.LENS.previousIcon,
            nextIcon = PlayerType.LENS.nextIcon,
        )
    }
}
