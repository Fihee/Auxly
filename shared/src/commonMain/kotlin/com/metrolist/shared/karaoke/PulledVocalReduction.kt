package com.metrolist.shared.karaoke

/** Interleaved stereo audio that is read on demand. */
interface StereoSource {
    /** True when the last [read] began at a new position, as after a seek. */
    val started: Boolean

    /** True when the last [read] reached the end of the stream. */
    val ended: Boolean

    /** Where in the song the last [read] began, in seconds. */
    val position: Double

    /** Returns how many of the requested [frames] were read, or a negative value on failure. */
    fun read(
        samples: FloatArray,
        frames: Int,
    ): Int
}

/**
 * Runs [VocalReducer] for players that ask for an exact number of frames. It reads ahead of the player by the filter's
 * delay, so the sound stays in time with the playback position.
 */
class PulledVocalReduction(
    sampleRate: Int,
    maxFrames: Int,
) {
    private val reducer = VocalReducer(sampleRate)
    private val chunk = FloatArray(maxFrames * 2)
    private var engaged = false
    private var leaving = false
    private var sourceEnded = false
    private var playedUnfiltered = false

    /** True once every frame of an ended source was returned. */
    val ended: Boolean get() = sourceEnded && reducer.available == 0

    /** The song's mask, or null to lower only what both channels share. */
    var mask: VocalMask? = null

    /** Returns false when the caller can play its source directly. */
    fun update(reduction: Float): Boolean {
        reducer.reduction = reduction
        if (!engaged && reduction > 0f) {
            reducer.reset()
            if (playedUnfiltered) reducer.fadeIn()
            engaged = true
            leaving = false
            sourceEnded = false
        }
        playedUnfiltered = !engaged
        return engaged
    }

    /** Drops audio read ahead before a seek. */
    fun reset() {
        reducer.reset()
        leaving = false
        sourceEnded = false
        playedUnfiltered = false
        if (reducer.reduction == 0f) engaged = false
    }

    /** Fills [samples] with up to [frames] frames. Returns the count, or the negative value of a failed read. */
    fun read(
        samples: FloatArray,
        frames: Int,
        source: StereoSource,
    ): Int {
        // The player can ask again after the end when it seeks back.
        if (ended) reset()
        while (reducer.available < frames && !sourceEnded && !leaving) {
            val received = source.read(chunk, minOf(frames, chunk.size / 2))
            if (received < 0) return received
            if (source.started) reducer.reset()
            reducer.locate(mask, source.position)
            reducer.write(chunk, received)
            sourceEnded = source.ended
            leaving = reducer.isTransparent
            if (sourceEnded || leaving) reducer.finish()
            if (received == 0) break
        }
        val produced = reducer.read(samples, frames)
        if (!leaving || reducer.available > 0) return produced
        engaged = false
        leaving = false
        if (produced == frames || sourceEnded) return produced
        val received = source.read(chunk, frames - produced)
        if (received < 0) return received
        chunk.copyInto(samples, produced * 2, 0, received * 2)
        sourceEnded = source.ended
        return produced + received
    }
}
