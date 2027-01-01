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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.TimeSource

private const val TAG = "Karaoke"

/** How much of the playing song is kept ready. Separating the rest later spares the work for a song that gets skipped. */
private const val AHEAD_SECONDS = 45.0

/** The start of the next song is ready before it plays, so its voice never comes back at the change. */
private const val NEXT_SONG_SECONDS = 15.0

// Done first, so that a skip soon after a song starts finds the next one ready too.
private const val SOON_SECONDS = 10.0
private const val NEXT_SONG_SOON_SECONDS = 5.0

private const val WINDOW_SECONDS = 30.0

// Decoding only what the first piece needs gets the voice out sooner.
private const val FIRST_WINDOW_SECONDS = 6.5
private const val MAX_PIECE_SECONDS = 3.0
private const val IDLE_MS = 500L
private const val SOURCE_RETRY_MS = 5_000L

/** Turning karaoke off and on again within this time continues at once. */
private const val KEEP_MS = 60_000L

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
        var worker: SeparationWorker? = null
        try {
            snapshotFlow { Karaoke.enabled }.collectLatest { enabled ->
                if (!enabled) {
                    Karaoke.isPreparing = false
                    delay(KEEP_MS)
                    VocalMasks.retain(emptySet())
                    worker?.close()
                    worker = null
                    return@collectLatest
                }
                val active = worker ?: SeparationWorker(this@launch, positionMs, source).also { worker = it }
                queue
                    .map { state ->
                        // The previous song stays ready for going back.
                        (state.currentIndex - 1..state.currentIndex + 1).map { state.entries.getOrNull(it)?.song }
                    }.distinctUntilChanged { old, new -> old.map { it?.id } == new.map { it?.id } }
                    .collectLatest { (previous, current, next) -> active.separateAhead(previous, current, next) }
            }
        } finally {
            Karaoke.isPreparing = false
            worker?.close()
        }
    }

private class SeparationWorker(
    scope: CoroutineScope,
    private val positionMs: suspend () -> Long,
    private val source: suspend (SongItem) -> MixFile?,
) {
    private val model = scope.async { openVocalModel() }
    private var separator: VocalSeparator? = null

    // A first guess. It tells which piece can still be ready before the player gets there.
    private var pieceSeconds = 1.0

    private suspend fun separator(): VocalSeparator =
        separator ?: VocalSeparator(checkNotNull(model.await()) { "No vocal model" }).also { separator = it }

    suspend fun close() =
        withContext(NonCancellable) {
            try {
                model.await()?.close()
            } catch (_: CancellationException) {
                // The app closed while the model was loading.
            }
        }

    suspend fun separateAhead(
        previousSong: SongItem?,
        currentSong: SongItem?,
        nextSong: SongItem?,
    ) {
        VocalMasks.retain(listOfNotNull(previousSong?.id, currentSong?.id, nextSong?.id))
        val current = currentSong?.let { SongSeparation(it, ::separator, source) }
        val next = nextSong?.takeIf { it.id != currentSong?.id }?.let { SongSeparation(it, ::separator, source) }
        var slowPieces = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            Automix.waitWhileHot()
            val position = positionMs() / 1000.0
            Karaoke.isPreparing = current != null && !current.failed && !current.isReady(position)
            // Aim where the player will be when the piece is done.
            val from = position + pieceSeconds
            val started = TimeSource.Monotonic.markNow()
            if (current?.advance(from, from + SOON_SECONDS) == true) {
                pieceSeconds = started.elapsedNow().inWholeMilliseconds / 1000.0
                slowPieces = if (pieceSeconds > current.pieceSeconds) slowPieces + 1 else 0
                if (slowPieces >= MAX_SLOW_PIECES) {
                    Logger.w(TAG, "This device is too slow to separate the voice: $pieceSeconds s for a piece")
                    Karaoke.isPreparing = false
                    return
                }
                continue
            }
            if (next?.advance(0.0, NEXT_SONG_SOON_SECONDS) == true) continue
            if (current?.advance(from, from + AHEAD_SECONDS) == true) continue
            if (next?.advance(0.0, NEXT_SONG_SECONDS) != true) delay(IDLE_MS)
        }
    }
}

/** One song's separation. It keeps only the part of the song around the next piece decoded. */
private class SongSeparation(
    val song: SongItem,
    private val separator: suspend () -> VocalSeparator,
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
            mask ?: VocalMask(decode(file, from - MAX_PIECE_SECONDS, FIRST_WINDOW_SECONDS).sampleRate).also {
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
        val song = ready ?: decode(file, start.toDouble() / mask.sampleRate, if (piece == first) FIRST_WINDOW_SECONDS else WINDOW_SECONDS)
        if (start + VocalSeparator.CONTEXT_FRAMES >= endFrame) return false
        check(song.sampleRate == mask.sampleRate)
        mask.put(piece, separator().separate(song.read(start, VocalSeparator.INPUT_FRAMES)))
        return true
    }

    private suspend fun decode(
        file: MixFile,
        from: Double,
        seconds: Double,
    ): SongPcm {
        // Free the old part first, so two never share the memory.
        pcm = null
        val context = currentCoroutineContext()
        // A decoder can start a little late after a seek.
        val start = (from - 0.1).coerceAtLeast(0.0)
        val decoded = decodeAutomixTrack(file, null, AutomixWindow(start, seconds)) { !context.isActive }
        context.ensureActive()
        if (decoded.endFrame < (start + seconds - 0.5) * decoded.sampleRate) endFrame = decoded.endFrame
        pcm = decoded
        return decoded
    }
}
