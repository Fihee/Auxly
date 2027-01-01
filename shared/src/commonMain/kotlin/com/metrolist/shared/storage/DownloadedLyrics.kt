package com.metrolist.shared.storage

import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.state.observeDownloadedSongIds
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.time.Clock

private const val TAG = "DownloadedLyrics"
private const val SONG_BATCH_SIZE = 500

/** Saves lyrics for downloaded songs so they also work without internet, including songs downloaded earlier. */
suspend fun saveLyricsForDownloads(
    database: MusicDatabase,
    lyricsRepository: LyricsRepository,
) {
    PlaybackNetworkStateStore.state.map { it.connected }.distinctUntilChanged().collectLatest { connected ->
        if (!connected) return@collectLatest
        // A song whose sources failed is tried again after a reconnect or restart, not after every finished download.
        val attempted = mutableSetOf<String>()
        database.observeDownloadedSongIds().distinctUntilChanged().conflate().collect { ids ->
            for (batch in ids.filterNot(attempted::contains).chunked(SONG_BATCH_SIZE)) {
                attempted += batch
                saveMissingLyrics(batch, database, lyricsRepository)
            }
        }
    }
}

private suspend fun saveMissingLyrics(
    ids: List<String>,
    database: MusicDatabase,
    lyricsRepository: LyricsRepository,
) {
    try {
        val saved = database.dao().savedLyricsIds(ids, Clock.System.now().toEpochMilliseconds()).toSet()
        val songs = database.dao().getSongsByIds(ids.filterNot(saved::contains)).map { it.toSongItem() }
        for (song in songs) {
            if (!song.isPodcast) saveLyrics(song, lyricsRepository)
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Logger.w(TAG, "Could not read downloads without lyrics", error)
    }
}

private suspend fun saveLyrics(
    song: SongItem,
    lyricsRepository: LyricsRepository,
) {
    try {
        val lyrics =
            lyricsRepository.getLyrics(
                videoId = song.id,
                title = song.title,
                artist = song.artists.joinToString { it.name },
                duration = song.duration?.times(1_000L),
                album = song.album?.name,
                isVideoContext = song.isVideoSong,
            ) ?: return
        // Romanization runs on the device but downloads its dictionaries on first use.
        lyricsRepository.enrichLyricsEntries(song.id, LyricsUtils.parseLyrics(lyrics.lyrics), allowRemoteTranslation = false)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Logger.w(TAG, "Could not save lyrics for ${song.id}", error)
    }
}
