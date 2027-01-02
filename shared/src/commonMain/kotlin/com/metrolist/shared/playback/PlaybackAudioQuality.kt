package com.metrolist.shared.playback

import androidx.compose.runtime.snapshotFlow
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackBandwidthMeter
import com.metrolist.shared.youtube.playback.PlaybackNetworkState
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.transformLatest

// YouTube's audio formats below 100 kbps: AAC-HE 48k, Opus 50k and 70k, and the two ultralow ones.
private val reducedAudioItags = setOf(139, 249, 250, 599, 600)

private const val STALL_MS = 2_500L
private const val MIN_PLAYED_MS = 1_000L
private const val MAX_LOWER_ATTEMPTS = 3

// Loading the replacement costs up to 15 seconds of silence on a slow connection, which a shorter rest does not win back.
private const val MIN_REMAINING_MS = 60_000L

/** The quality stored as [setting], or automatic when the stored name is unknown. */
fun audioQualityOf(setting: String): AudioQuality = AudioQuality.entries.firstOrNull { it.name == setting } ?: AudioQuality.AUTO

/** The quality the user chose for [network]. Mobile data follows the general setting until it gets its own. */
fun selectedAudioQuality(network: PlaybackNetworkState = PlaybackNetworkStateStore.current): AudioQuality {
    val settings = Settings.shared
    return audioQualityOf(settings.mobileAudioQuality.takeIf { network.isCellular && it.isNotEmpty() } ?: settings.audioQuality)
}

/** The quality to stream now: automatic quality drops to low while the connection cannot carry more. */
fun playbackAudioQuality(): AudioQuality =
    selectedAudioQuality().let { if (it == AudioQuality.AUTO && PlaybackBandwidthMeter.isSlow) AudioQuality.LOW else it }

/** Saved files outlast the connection they were fetched on, so they use the general setting. */
fun downloadAudioQuality(): AudioQuality = audioQualityOf(Settings.shared.audioQuality)

/** The quality a song already on the device must have, or null when any saves a transfer on mobile data or a slow connection. */
fun capturedAudioQuality(): AudioQuality? =
    playbackAudioQuality().takeUnless { PlaybackNetworkStateStore.current.isCellular || PlaybackBandwidthMeter.isSlow }

fun playbackAudioQualityChanges(): Flow<AudioQuality> =
    combine(
        snapshotFlow { Settings.shared.audioQuality to Settings.shared.mobileAudioQuality },
        PlaybackNetworkStateStore.state,
        PlaybackBandwidthMeter.slow,
    ) { _, _, _ -> playbackAudioQuality() }.distinctUntilChanged()

/** Whether the song cache would keep replaying this stream below the general quality setting, even on a good connection. */
fun PlaybackResource.isBelowSavedAudioQuality(): Boolean = itag in reducedAudioItags && downloadAudioQuality() != AudioQuality.LOW

/** Replaces a song that stalls because the connection cannot carry it with its low quality stream. */
object SlowConnectionAudio {
    private fun canLower(resource: PlaybackResource): Boolean =
        resource.itag != null && resource.itag !in reducedAudioItags && !resource.hasVideo && !resource.isMuxedProgressive &&
            !resource.isLive && resource.clientName != "local"

    private fun isNearEnd(
        resource: PlaybackResource,
        positionMs: Long,
    ): Boolean = resource.durationSeconds?.let { it > 0L && it * 1_000L - positionMs < MIN_REMAINING_MS } == true

    /** [stalled] tells whether playback waits for data. [lower] returns false when another stall should try again. */
    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun observe(
        resources: StateFlow<PlaybackResource?>,
        stalled: Flow<Boolean>,
        positionMs: () -> Long,
        lower: suspend (PlaybackResource) -> Boolean,
    ) {
        resources.collectLatest { resource ->
            if (resource == null || !canLower(resource)) return@collectLatest
            repeat(MAX_LOWER_ATTEMPTS) {
                stalled
                    .distinctUntilChanged()
                    .transformLatest { waiting ->
                        if (!waiting) return@transformLatest
                        delay(STALL_MS)
                        if (positionMs() < MIN_PLAYED_MS || !PlaybackNetworkStateStore.current.connected) return@transformLatest
                        PlaybackBandwidthMeter.reportStall()
                        if (playbackAudioQuality() == AudioQuality.LOW && !isNearEnd(resource, positionMs())) emit(Unit)
                    }.first()
                if (lower(resource)) return@collectLatest
            }
        }
    }
}
