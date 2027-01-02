package com.metrolist.shared.youtube.playback

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Estimates throughput in bits per second. */
object PlaybackBandwidthMeter : SynchronizedObject() {
    private const val DEFAULT_BROADBAND_BPS = 20 * 1_000_000L
    private const val DEFAULT_CELLULAR_BPS = 3 * 1_000_000L
    private const val MIN_SAMPLE_DURATION_MS = 20L
    private const val MIN_SAMPLE_BYTES = 8 * 1024L

    private const val ALPHA = 0.25

    private const val MAX_RECENT_SAMPLES = 64
    private const val MIN_RECENT_TRANSFER_MS = 1_000L

    // Automatic audio needs about 130 to 160 kbps, so the gap keeps the state from flipping around that.
    private const val SLOW_BELOW_BPS = 200_000L
    private const val FAST_FROM_BPS = 400_000L
    private const val MIN_SPEED_BYTES = 64 * 1024L

    // Without new measurements a slow connection gets another chance after this long.
    private val SLOW_EXPIRY = 10.minutes

    private val _slow = MutableStateFlow(false)
    private var slowSince: TimeSource.Monotonic.ValueTimeMark? = null
    private var measuredOnCellular = false

    private var currentEstimateBps: Long = DEFAULT_BROADBAND_BPS
    private var sampleCount: Int = 0
    private val recentSamples = ArrayDeque<RecentSample>()

    private class RecentSample(
        val at: TimeSource.Monotonic.ValueTimeMark,
        val bytes: Long,
        val durationMs: Long,
    )

    val estimatedBandwidthBps: Long
        get() =
            synchronized(this) {
                forgetOtherNetwork()
                if (sampleCount == 0) {
                    val networkState = PlaybackNetworkStateStore.current
                    if (networkState.isCellular || !networkState.connected) {
                        DEFAULT_CELLULAR_BPS
                    } else {
                        DEFAULT_BROADBAND_BPS
                    }
                } else {
                    currentEstimateBps
                }
            }

    /** Changes when a measurement shows that the connection became too slow for automatic audio quality, or fast enough. */
    val slow: StateFlow<Boolean> = _slow.asStateFlow()

    /** Like [slow], but also false once its evidence is old or from the other kind of network. */
    val isSlow: Boolean
        get() =
            synchronized(this) {
                forgetOtherNetwork()
                val since = slowSince ?: return@synchronized false
                (since.elapsedNow() < SLOW_EXPIRY).also { if (!it) setSlow(false) }
            }

    /** Playback ran out of data. Counts as a slow connection unless recent transfers were fast, as after a short signal loss. */
    fun reportStall() =
        synchronized(this) {
            forgetOtherNetwork()
            if ((recentSpeedBps() ?: 0L) < FAST_FROM_BPS) setSlow(true)
        }

    private fun setSlow(value: Boolean) {
        slowSince = if (value) TimeSource.Monotonic.markNow() else null
        _slow.value = value
    }

    /** Speeds measured on Wi-Fi say nothing about mobile data, and the other way around. */
    private fun forgetOtherNetwork() {
        val isCellular = PlaybackNetworkStateStore.current.isCellular
        if (measuredOnCellular == isCellular) return
        measuredOnCellular = isCellular
        sampleCount = 0
        recentSamples.clear()
        setSlow(false)
    }

    /** The speed of all recent transfers together. Transfers that ran side by side shared the connection. */
    private fun recentSpeedBps(): Long? {
        val now = TimeSource.Monotonic.markNow()
        var bytes = 0L
        var busyMs = 0L
        var coveredFromMs = Long.MAX_VALUE
        recentSamples
            .map { Triple((now - it.at).inWholeMilliseconds, it.durationMs, it.bytes) }
            .filter { (age) -> age <= 30_000L }
            .sortedBy { (age) -> age }
            .forEach { (age, duration, size) ->
                bytes += size
                // Newest first, so only the part before the time already covered is new.
                val start = age + duration
                val end = if (coveredFromMs == Long.MAX_VALUE) age else maxOf(age, coveredFromMs)
                if (start > end) busyMs += start - end
                coveredFromMs = if (coveredFromMs == Long.MAX_VALUE) start else maxOf(coveredFromMs, start)
            }
        return if (bytes < MIN_SPEED_BYTES) null else bytes * 8_000L / busyMs.coerceAtLeast(1L)
    }

    fun recordSample(
        bytes: Long,
        durationMs: Long,
    ) {
        if (bytes < MIN_SAMPLE_BYTES || durationMs < MIN_SAMPLE_DURATION_MS) return

        val instantBps = ((bytes * 8.0 * 1000.0) / durationMs).toLong().coerceAtLeast(100_000L)

        synchronized(this) {
            forgetOtherNetwork()
            if (sampleCount == 0) {
                currentEstimateBps = instantBps
            } else {
                currentEstimateBps = ((ALPHA * instantBps) + ((1.0 - ALPHA) * currentEstimateBps)).toLong()
            }
            sampleCount++
            recentSamples.addLast(RecentSample(TimeSource.Monotonic.markNow(), bytes, durationMs))
            if (recentSamples.size > MAX_RECENT_SAMPLES) recentSamples.removeFirst()
            val speedBps = recentSpeedBps() ?: return@synchronized
            if (speedBps < SLOW_BELOW_BPS) {
                setSlow(true)
            } else if (speedBps >= FAST_FROM_BPS) {
                setSlow(false)
            }
        }
    }

    /** Returns null with less than one second of transfer time; unlike EMA, drops stale fast samples. */
    fun recentBandwidthBps(window: Duration = 30.seconds): Long? =
        synchronized(this) {
            val samples = recentSamples.filter { it.at.elapsedNow() <= window }
            val transferMs = samples.sumOf { it.durationMs }
            if (transferMs < MIN_RECENT_TRANSFER_MS) null else samples.sumOf { it.bytes } * 8_000L / transferMs
        }

    fun reset(initialEstimateBps: Long? = null) {
        synchronized(this) {
            sampleCount = if (initialEstimateBps != null) 1 else 0
            recentSamples.clear()
            setSlow(false)
            currentEstimateBps = initialEstimateBps ?: DEFAULT_BROADBAND_BPS
        }
    }
}
