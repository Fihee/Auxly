package com.metrolist.shared.karaoke.mic

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Finds the whole delay from the singer's mouth to the speaker. The phone sends a short tone in place of its voice and
 * looks for it in what its own microphone hears next. One clock times it all, including the TV's own sound processing.
 */
internal class DelayMeter {
    private val rounds = List(ROUNDS) { ShortArray(LISTEN_FRAMES) }
    private var position = -LEAD_IN_FRAMES

    /** Keeps what the microphone heard and puts the tone or silence in its place. Returns true after the last packet. */
    fun next(samples: ShortArray): Boolean {
        if (position >= 0) {
            val at = position % LISTEN_FRAMES
            samples.copyInto(rounds[position / LISTEN_FRAMES], at)
            for (index in samples.indices) samples[index] = if (at + index < TONE.size) TONE[at + index] else 0
        } else {
            samples.fill(0)
        }
        position += samples.size
        return position >= ROUNDS * LISTEN_FRAMES
    }

    /** In milliseconds, or null when the microphone did not hear the speaker clearly. Takes a moment to compute. */
    fun result(): Int? {
        val heard = rounds.mapNotNull(::findTone).sorted()
        return if (heard.size < 2) null else heard[heard.size / 2] * 1_000 / MIC_RATE
    }

    private fun findTone(sound: ShortArray): Int? {
        val toneEnergy = TONE.sumOf { it.toDouble() * it }
        var energy = TONE.indices.sumOf { sound[it].toDouble() * sound[it] }
        val matches =
            FloatArray(sound.size - TONE.size) { start ->
                var sum = 0L
                for (index in TONE.indices) sum += TONE[index] * sound[start + index]
                val match = abs(sum / sqrt(toneEnergy * (energy + QUIET_ENERGY)))
                val left = sound[start].toDouble()
                val entered = sound[start + TONE.size].toDouble()
                energy = (energy + entered * entered - left * left).coerceAtLeast(0.0)
                match.toFloat()
            }
        val best = matches.max()
        if (best < CLEAR_MATCH) return null
        // A wall can echo louder than the speaker itself, so the first strong match counts.
        val first = matches.indexOfFirst { it >= best * 0.6f }
        return (first until minOf(first + TONE_PEAK_FRAMES, matches.size)).maxBy { matches[it] }
    }

    private companion object {
        const val ROUNDS = 3

        /** 600 ms, in which the speaker's output starts and settles. */
        const val LEAD_IN_FRAMES = 120 * MIC_FRAMES

        /** 520 ms, longer than any delay that is still worth measuring. */
        const val LISTEN_FRAMES = 104 * MIC_FRAMES
        const val TONE_PEAK_FRAMES = 24
        const val CLEAR_MATCH = 0.25f
        const val QUIET_ENERGY = 1e5

        /** 20 ms that rise from 1.5 to 6 kHz, which small speakers play well and music rarely contains. */
        val TONE =
            ShortArray(4 * MIC_FRAMES) { index ->
                val length = 4f * MIC_FRAMES / MIC_RATE
                val time = index.toFloat() / MIC_RATE
                val phase = 2 * PI * (1_500 * time + 4_500 * time * time / (2 * length))
                (11_000 * sin(phase) * (1 - cos(2 * PI * index / (4 * MIC_FRAMES - 1)))).toInt().toShort()
            }
    }
}
