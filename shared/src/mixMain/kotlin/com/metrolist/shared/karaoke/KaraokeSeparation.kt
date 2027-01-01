package com.metrolist.shared.karaoke

import androidx.compose.runtime.snapshotFlow
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.playback.MAX_ANALYZED_SECONDS
import com.metrolist.shared.playback.MusicQueueState
import com.metrolist.shared.playback.automix.Automix
import com.metrolist.shared.playback.automix.AutomixWindow
import com.metrolist.shared.playback.automix.MixFile
import com.metrolist.shared.playback.automix.SongPcm
import com.metrolist.shared.playback.automix.decodeAutomixTrack
import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.TimeSource

private const val TAG = "Karaoke"

/** How much of the playing song is kept ready. Separating the rest later spares the work for a song that gets skipped. */
private const val AHEAD_SECONDS = 45.0

/** The start of the next song is ready before it plays, so its voice never comes back at the change. */
private const val NEXT_SONG_SECONDS = 15.0
private const val WINDOW_SECONDS = 30.0
private const val IDLE_MS = 500L
private const val SOURCE_RETRY_MS = 5_000L

// A device that needs longer than the music lasts can never catch up.
private const val MAX_SLOW_PIECES = 4

/**
 * While karaoke is on, separates the playing song piece by piece ahead of the player, then the start of the next one.
 * [positionMs] is where playback is, and [source] returns a complete local copy of a song or null when there is none yet.
 */
fun startKaraokeSeparation(
    scope: CoroutineScope,
    queue: StateFlow<MusicQueueState>,
    positionMs: suspend () -> Long,
    source: suspend (SongItem) -> MixFile?,
): Job =
    scope.launch(Dispatchers.Default) {
        snapshotFlow { Karaoke.enabled }.collectLatest { enabled ->
            if (!enabled) {
                VocalMasks.retain(emptySet())
                Karaoke.isPreparing = false
                return@collectLatest
            }
            val model = openVocalModel() ?: return@collectLatest
            try {
                val separator = VocalSeparator(model)
                queue
                    .map { state ->
                        listOfNotNull(
                            state.entries.getOrNull(state.currentIndex),
                            state.entries.getOrNull(state.currentIndex + 1),
                        )
                    }.map { entries -> entries.map { it.song } }
                    .distinctUntilChanged { old, new -> old.map { it.id } == new.map { it.id } }
                    .collectLatest { songs -> separateAhead(songs, separator, positionMs, source) }
            } finally {
                Karaoke.isPreparing = false
                model.close()
            }
        }
    }

private suspend fun separateAhead(
    songs: List<SongItem>,
    separator: VocalSeparator,
    positionMs: suspend () -> Long,
    source: suspend (SongItem) -> MixFile?,
) {
    VocalMasks.retain(songs.map { it.id })
    val current = songs.firstOrNull()?.let { SongSeparation(it, separator, source) }
    val next = songs.getOrNull(1)?.takeIf { it.id != current?.song?.id }?.let { SongSeparation(it, separator, source) }
    val clock = TimeSource.Monotonic
    var pieceSeconds = 0.0
    var slowPieces = 0
    while (true) {
        currentCoroutineContext().ensureActive()
        Automix.waitWhileHot()
        val position = positionMs() / 1000.0
        // Aim where the player will be when the piece is done.
        val from = position + pieceSeconds
        val started = clock.markNow()
        val worked = current?.advance(from, from + AHEAD_SECONDS) == true
        if (worked) {
            pieceSeconds = started.elapsedNow().inWholeMilliseconds / 1000.0
            slowPieces = if (pieceSeconds > checkNotNull(current).pieceSeconds) slowPieces + 1 else 0
            if (slowPieces >= MAX_SLOW_PIECES) {
                Logger.w(TAG, "This device is too slow to separate the voice: $pieceSeconds s for a piece")
                Karaoke.isPreparing = false
                return
            }
        }
        Karaoke.isPreparing = current != null && !current.failed && !current.isReady(position)
        if (!worked && next?.advance(0.0, NEXT_SONG_SECONDS) != true) delay(IDLE_MS)
    }
}

/** One song's separation. It keeps only the part of the song around the next piece decoded. */
private class SongSeparation(
    val song: SongItem,
    private val separator: VocalSeparator,
    private val source: suspend (SongItem) -> MixFile?,
) {
    private var file: MixFile? = null
    private var sourceTriedAt: TimeSource.Monotonic.ValueTimeMark? = null
    private var mask = VocalMasks.find(song.id)
    private var pcm: SongPcm? = null
    private var endFrame = Long.MAX_VALUE
    var failed = song.isPodcast || (song.duration ?: 1L) !in 1L..MAX_ANALYZED_SECONDS
        private set

    val pieceSeconds: Double get() = mask?.let { VocalMask.PIECE_FRAMES.toDouble() / it.sampleRate } ?: Double.MAX_VALUE

    fun isReady(seconds: Double): Boolean {
        val mask = mask ?: return false
        val frame = (seconds * mask.sampleRate).toLong()
        return frame >= endFrame || mask.has((frame / VocalMask.PIECE_FRAMES).toInt())
    }

    /** Separates the first missing piece between [from] and [to]. Returns false when there is nothing to do yet. */
    suspend fun advance(
        from: Double,
        to: Double,
    ): Boolean {
        if (failed) return false
        return try {
            val file = file ?: findSource() ?: return false
            separateMissing(file, from, to)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            currentCoroutineContext().ensureActive()
            Logger.w(TAG, "Separating ${song.id} failed", error)
            failed = true
            false
        }
    }

    private suspend fun findSource(): MixFile? {
        if (sourceTriedAt?.let { it.elapsedNow().inWholeMilliseconds < SOURCE_RETRY_MS } == true) return null
        return source(song).also {
            file = it
            sourceTriedAt = TimeSource.Monotonic.markNow()
        }
    }

    private suspend fun separateMissing(
        file: MixFile,
        from: Double,
        to: Double,
    ): Boolean {
        val mask =
            mask ?: VocalMask(decode(file, from).sampleRate).also {
                mask = it
                VocalMasks.put(song.id, it)
            }
        val first = (from * mask.sampleRate / VocalMask.PIECE_FRAMES).toInt()
        val last = (to * mask.sampleRate / VocalMask.PIECE_FRAMES).toInt()
        val piece = (first..last).firstOrNull { !mask.has(it) } ?: return false
        val start = piece.toLong() * VocalMask.PIECE_FRAMES - VocalSeparator.CONTEXT_FRAMES
        if (start + VocalSeparator.CONTEXT_FRAMES >= endFrame) return false
        val end = start + VocalSeparator.INPUT_FRAMES
        val ready = pcm?.takeIf { start.coerceAtLeast(0L) >= it.startFrame && minOf(end, endFrame) <= it.endFrame }
        val song = ready ?: decode(file, start.toDouble() / mask.sampleRate)
        if (start + VocalSeparator.CONTEXT_FRAMES >= endFrame) return false
        check(song.sampleRate == mask.sampleRate)
        mask.put(piece, separator.separate(song.read(start, VocalSeparator.INPUT_FRAMES)))
        return true
    }

    private suspend fun decode(
        file: MixFile,
        from: Double,
    ): SongPcm {
        // Free the old part first, so two never share the memory.
        pcm = null
        val context = currentCoroutineContext()
        // A decoder can start a little late after a seek.
        val start = (from - 0.1).coerceAtLeast(0.0)
        val decoded = decodeAutomixTrack(file, null, AutomixWindow(start, WINDOW_SECONDS)) { !context.isActive }
        context.ensureActive()
        if (decoded.endFrame < (start + WINDOW_SECONDS - 0.5) * decoded.sampleRate) endFrame = decoded.endFrame
        pcm = decoded
        return decoded
    }
}
