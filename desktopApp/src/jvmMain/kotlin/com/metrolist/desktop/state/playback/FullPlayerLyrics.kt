/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state.playback

import com.metrolist.desktop.state.app.UiState
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings

/** Opens the lyrics by themselves in a full player with room beside it, unless the user closed them there. */
internal object FullPlayerLyrics {
    private var openedByItself = false
    private var closedWithoutLyrics = false
    private var userChoiceSongId: String? = null

    /** Called again whenever the song, its lyrics or the free room change. */
    fun update(
        song: SongItem?,
        hasRoom: Boolean,
    ) {
        if (!hasRoom || song == null) {
            leave()
            return
        }
        if (!Settings.shared.opensLyricsInFullPlayer || UiState.showPersistentPlayerDrawer && !UiState.playerPanels.canShowBoth) return
        val isMissing = LyricsState.currentLyricsSongId == song.id && LyricsState.isLyricsMissing
        if (isMissing) {
            if (UiState.showLyricsDrawer && userChoiceSongId != song.id) {
                UiState.showLyricsDrawer = false
                closedWithoutLyrics = true
            }
            return
        }
        if (UiState.showLyricsDrawer) return
        if (LyricsState.currentLyricsSongId != song.id) LyricsState.fetchLyrics(song)
        // After a song without lyrics, the next one shows its pane once it has something to put there.
        if (closedWithoutLyrics && LyricsState.currentLyrics.isNullOrBlank()) return
        closedWithoutLyrics = false
        openedByItself = true
        UiState.showLyricsDrawer = true
    }

    /** Remembers what the user chose with the lyrics button of the full player. */
    fun onUserToggle(visible: Boolean) {
        openedByItself = false
        closedWithoutLyrics = false
        if (!PlayerState.isExpanded) return
        userChoiceSongId = PlayerState.currentTrack?.id
        Settings.shared.opensLyricsInFullPlayer = visible
    }

    /** Keeps lyrics that opened by themselves from staying open beside the pages. */
    fun leave() {
        if (openedByItself) UiState.showLyricsDrawer = false
        openedByItself = false
        closedWithoutLyrics = false
    }
}
