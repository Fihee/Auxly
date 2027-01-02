package com.metrolist.shared.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import com.metrolist.shared.api.artwork.AppleCoverQuery
import com.metrolist.shared.api.artwork.AppleCoverResult
import com.metrolist.shared.api.artwork.searchAppleCover
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isLive
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.model.originalThumbnailUrl
import com.metrolist.shared.playback.MusicQueueState
import com.metrolist.shared.settings.CoverArtSource
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.ArtworkUrlCache
import com.metrolist.shared.utils.isGoogleArtworkUrl
import com.metrolist.shared.utils.isYouTubeVideoArtworkUrl
import com.metrolist.shared.utils.retainedArtworkUrl
import com.metrolist.shared.youtube.logging.YtLogger
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.concurrent.Volatile
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * Still covers from the source picked in the settings, keyed by the YouTube cover they replace.
 * Only the current and the next song are looked up. Everything else shows a cover that is already known.
 */
object ChosenCovers {
    private const val TAG = "ChosenCovers"
    private const val MAX_COVERS = 500
    private const val MAX_MISSES = 500

    // Apple allows about 20 searches a minute and refuses some at random.
    private val SEARCH_INTERVAL = 3.seconds
    private val RETRY_DELAYS = listOf(Duration.ZERO, 3.seconds, 8.seconds, 20.seconds)
    private val COVER_LIFETIME = 90.days
    private val MISS_LIFETIME = 7.days

    @Serializable
    private data class Cover(
        val url: String,
        val foundAt: Long,
    )

    @Serializable
    private data class Covers(
        val covers: Map<String, Cover> = emptyMap(),
        // Named anew when matching finds more, so that songs without a cover are looked up again.
        @SerialName("misses2") val misses: Map<String, Long> = emptyMap(),
    )

    private data class Target(
        val songId: String,
        val original: String,
        val query: AppleCoverQuery,
    ) {
        val key = retainedArtworkUrl(original)
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val keys = ArtworkUrlCache()
    private var loaded = false
    private var misses = emptyMap<String, Long>()
    private var lastSearch: TimeMark? = null
    private var covers by mutableStateOf(emptyMap<String, Cover>())

    @Volatile
    private var originals = emptyMap<String, String>()
    private val _revision = MutableStateFlow(0L)

    /** Changes whenever [urlFor] may give another answer, for the parts of the app that don't read Compose state. */
    val revision: StateFlow<Long> = _revision.asStateFlow()

    /** The cover to show in place of [url], or [url] itself. */
    fun urlFor(url: String): String {
        val known = covers
        if (known.isEmpty() || !url.isReplaceable(Settings.shared.coverArtSource)) return url
        return known[keys.get(url, null) { retainedArtworkUrl(url) }]?.url ?: url
    }

    /** The YouTube cover that [url] replaced. */
    internal fun originalFor(url: String): String? = originals[url]

    /** Looks up covers for the songs of [queue] as they come up. Runs until cancelled. */
    suspend fun follow(queue: Flow<MusicQueueState>) {
        withContext(Dispatchers.Default) {
            load()
            var source = Settings.shared.coverArtSource
            combine(
                combine(queue, SongMetadataState.revision) { state, _ -> state }
                    .map { state ->
                        listOf(state.currentIndex, state.currentIndex + 1).mapNotNull { index ->
                            state.entries
                                .getOrNull(index)
                                ?.song
                                ?.let(SongMetadataState::apply)
                                ?.toTarget()
                        }
                    }.distinctUntilChanged(),
                snapshotFlow { Settings.shared.coverArtSource }.distinctUntilChanged(),
                PlaybackNetworkStateStore.state.map { it.connected }.distinctUntilChanged(),
            ) { targets, selected, connected -> Triple(targets, selected, connected) }
                .collectLatest { (targets, selected, connected) ->
                    if (selected != source) {
                        source = selected
                        _revision.update { it + 1 }
                    }
                    if (!connected) return@collectLatest
                    // Skipping through the queue should not search for every song on the way.
                    delay(400.milliseconds)
                    for (target in targets) {
                        if (target.original.isReplaceable(selected)) find(target)
                    }
                }
        }
    }

    private fun String.isReplaceable(source: CoverArtSource): Boolean =
        when (source) {
            // YouTube Music's square covers are the album covers already. Only video pictures need a better one.
            CoverArtSource.AUTOMATIC -> isYouTubeVideoArtworkUrl(this)

            CoverArtSource.APPLE_MUSIC -> isYouTubeVideoArtworkUrl(this) || isGoogleArtworkUrl(this)

            CoverArtSource.YOUTUBE_MUSIC -> false
        }

    private fun SongItem.toTarget(): Target? {
        if (isLocal || isUploaded || isPodcast || isLive || id.startsWith("local_")) return null
        val original = originalThumbnailUrl?.takeIf { it.isNotBlank() } ?: return null
        val names = (canonicalArtists ?: artists).map { it.name }.filter { it.isNotBlank() }
        val seconds = duration?.takeIf { it > 0 } ?: return null
        if (names.isEmpty()) return null
        return Target(
            songId = id,
            original = original,
            query = AppleCoverQuery(canonicalTitle ?: title, names, album?.name, seconds * 1000, isVideoSong),
        )
    }

    private suspend fun find(target: Target) {
        if (target.key in covers || target.songId in misses) return
        for (retryDelay in RETRY_DELAYS) {
            delay(retryDelay)
            lastSearch?.let { delay(SEARCH_INTERVAL - it.elapsedNow()) }
            lastSearch = TimeSource.Monotonic.markNow()
            when (val result = searchAppleCover(GlobalYouTube.client, target.query)) {
                is AppleCoverResult.Found -> {
                    store(covers + (target.key to Cover(result.url, now())), misses)
                    return
                }

                AppleCoverResult.NoMatch -> {
                    store(covers, misses + (target.songId to now()))
                    return
                }

                AppleCoverResult.Unavailable -> {
                    Unit
                }
            }
        }
    }

    private suspend fun load() {
        mutex.withLock {
            if (loaded) return
            loaded = true
            val stored = Settings.shared.coverArtCacheJson.ifBlank { return }
            val saved =
                try {
                    json.decodeFromString<Covers>(stored)
                } catch (error: IllegalArgumentException) {
                    YtLogger.w(TAG, "Discarding unreadable cover cache (${error::class.simpleName})")
                    return
                }
            val now = now()
            publish(
                saved.covers.filterValues { now - it.foundAt < COVER_LIFETIME.inWholeMilliseconds },
                saved.misses.filterValues { now - it < MISS_LIFETIME.inWholeMilliseconds },
            )
        }
    }

    private suspend fun store(
        covers: Map<String, Cover>,
        misses: Map<String, Long>,
    ) {
        mutex.withLock {
            publish(covers.newest(MAX_COVERS) { it.foundAt }, misses.newest(MAX_MISSES) { it })
            Settings.shared.coverArtCacheJson = json.encodeToString(Covers(this.covers, this.misses))
        }
    }

    private fun publish(
        covers: Map<String, Cover>,
        misses: Map<String, Long>,
    ) {
        this.misses = misses
        if (covers == this.covers) return
        originals = covers.entries.associate { (original, cover) -> cover.url to original }
        Snapshot.withMutableSnapshot { this.covers = covers }
        _revision.update { it + 1 }
    }

    private fun <T> Map<String, T>.newest(
        limit: Int,
        time: (T) -> Long,
    ): Map<String, T> = if (size <= limit) this else entries.sortedByDescending { time(it.value) }.take(limit).associate { it.toPair() }

    private fun now(): Long = Clock.System.now().toEpochMilliseconds()
}
