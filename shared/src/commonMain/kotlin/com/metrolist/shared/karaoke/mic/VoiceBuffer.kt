package com.metrolist.shared.karaoke.mic

import kotlin.concurrent.Volatile

/**
 * Holds the voice between the network and the speaker. One thread pushes and one pulls. It starts once the cushion is
 * full, and drops what piles up beyond it, because the two devices' clocks drift apart. voice_stream.c does the same on Android.
 */
internal class VoiceBuffer {
    private val samples = ShortArray(CAPACITY)

    @Volatile private var written = 0

    @Volatile private var read = 0

    @Volatile var cushion = 0

    @Volatile var gaps = 0
        private set

    val waiting: Int get() = written - read

    private var started = false
    private var lowest = Int.MAX_VALUE
    private var watched = 0

    fun push(
        voice: ShortArray,
        frames: Int = voice.size,
    ) {
        val end = written
        if (end - read + frames > CAPACITY) return
        for (index in 0 until frames) samples[(end + index) and MASK] = voice[index]
        written = end + frames
    }

    fun pull(
        out: ShortArray,
        frames: Int,
    ) {
        var start = read
        var waiting = written - start
        val wanted = cushion + frames
        if (!started) {
            if (waiting < wanted) {
                out.fill(0, 0, frames)
                return
            }
            start += waiting - wanted
            waiting = wanted
            started = true
            lowest = Int.MAX_VALUE
            watched = 0
        }
        lowest = minOf(lowest, waiting)
        watched += frames
        if (watched >= MIC_RATE) {
            if (lowest > wanted + MIC_FRAMES) {
                start += lowest - wanted
                waiting -= lowest - wanted
            }
            lowest = Int.MAX_VALUE
            watched = 0
        }
        val ready = minOf(waiting, frames)
        for (index in 0 until ready) out[index] = samples[(start + index) and MASK]
        if (ready < frames) {
            out.fill(0, ready, frames)
            started = false
            gaps++
        }
        read = start + ready
    }

    private companion object {
        const val CAPACITY = 1 shl 15
        const val MASK = CAPACITY - 1
    }
}
