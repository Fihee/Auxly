package com.metrolist.shared.karaoke

/**
 * Runs [VocalReducer] on a PCM16 stream only while karaoke changes the sound. Callers pass their own buffer through
 * while [isActive] is false, so an unused karaoke mode costs nothing.
 */
class Pcm16VocalReduction(
    val sampleRate: Int,
    channelCount: Int,
    private val targetReduction: () -> Float = { Karaoke.reduction },
) {
    private val supported = channelCount == 2
    private var reducer: VocalReducer? = null
    private var floats = FloatArray(0)
    private var atStreamStart = true

    var output = ShortArray(0)
        private set

    val isActive: Boolean get() = reducer != null

    /** Returns whether the next chunk, which plays [songId] from [seconds], must go through [process]. */
    fun update(
        songId: String?,
        seconds: Double,
    ): Boolean {
        if (!supported) return false
        val target = targetReduction()
        val current = reducer
        if (current != null) {
            current.reduction = target
        } else if (target > 0f) {
            reducer =
                VocalReducer(sampleRate).apply {
                    reduction = target
                    reset()
                    if (!atStreamStart) fadeIn()
                }
        }
        atStreamStart = false
        reducer?.locate(VocalMasks.find(songId), seconds)
        return reducer != null
    }

    /** Takes [count] interleaved samples and returns how many are ready in [output]. Zero is normal at the start. */
    fun process(
        samples: ShortArray,
        count: Int,
    ): Int {
        val current = checkNotNull(reducer)
        if (floats.size < count) floats = FloatArray(count)
        for (i in 0 until count) floats[i] = samples[i] / PCM16_SCALE
        current.write(floats, count / 2)
        if (current.isTransparent) {
            current.finish()
            reducer = null
        }
        return take(current)
    }

    /** Ends the stream and returns how many held samples are ready in [output]. */
    fun finish(): Int {
        val current = reducer ?: return 0
        current.finish()
        return take(current).also { reset() }
    }

    /** Drops held audio after a seek or at a new stream. */
    fun reset() {
        atStreamStart = true
        val target = if (supported) targetReduction() else 0f
        if (target == 0f) {
            reducer = null
        } else {
            reducer?.reduction = target
            reducer?.reset()
        }
    }

    private fun take(source: VocalReducer): Int {
        val count = source.available * 2
        if (floats.size < count) floats = FloatArray(count)
        if (output.size < count) output = ShortArray(count)
        source.read(floats, count / 2)
        for (i in 0 until count) {
            val sample = floats[i] * PCM16_SCALE
            output[i] = (if (sample < 0f) sample - 0.5f else sample + 0.5f).toInt().coerceIn(-32768, 32767).toShort()
        }
        return count
    }

    private companion object {
        const val PCM16_SCALE = 32768f
    }
}
