package com.metrolist.shared.karaoke.mic

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** The singer's sound controls. [echo] and [reverb] go from 0 to 1, [bass] and [treble] are in decibels. */
internal data class VoiceSound(
    val volume: Float,
    val echo: Float,
    val reverb: Float,
    val bass: Float,
    val treble: Float,
)

/** A karaoke machine's sound controls. Everything works sample by sample, so the voice itself is never delayed. */
internal class VoiceEffects {
    private var sound: VoiceSound? = null
    private val bass = Shelf(high = false, frequency = 200f)
    private val treble = Shelf(high = true, frequency = 4_000f)
    private val echo = DelayLine(MIC_RATE * ECHO_MS / 1_000)
    private val combs = COMB_FRAMES.map { Comb(it) }
    private val diffusers = DIFFUSER_FRAMES.map { DelayLine(it) }

    fun apply(
        samples: ShortArray,
        next: VoiceSound,
    ) {
        if (next != sound) {
            bass.setGain(next.bass)
            treble.setGain(next.treble)
            sound = next
        }
        for (index in samples.indices) {
            val voice = treble.next(bass.next(samples[index] / FULL_SCALE)) * next.volume
            val repeated = echo.oldest
            // Louder echo also repeats more often, like the one knob of a karaoke machine.
            echo.push(voice + repeated * (0.25f + 0.35f * next.echo))
            var room = 0f
            for (comb in combs) room += comb.next(voice)
            room /= combs.size
            for (line in diffusers) {
                val delayed = line.oldest
                val fed = room + delayed * 0.5f
                line.push(fed)
                room = delayed - fed * 0.5f
            }
            val mixed = voice + repeated * 0.7f * next.echo + room * 1.2f * next.reverb
            samples[index] = (limit(mixed) * FULL_SCALE).toInt().toShort()
        }
    }

    /** Rounds loud peaks off, because a clipped voice crackles. */
    private fun limit(value: Float): Float {
        val size = abs(value)
        if (size <= KNEE) return value
        val over = (size - KNEE) / (1f - KNEE)
        val rounded = KNEE + (1f - KNEE) * over / (1f + over)
        return if (value < 0f) -rounded else rounded
    }

    private class DelayLine(
        frames: Int,
    ) {
        private val values = FloatArray(frames)
        private var position = 0
        val oldest: Float get() = values[position]

        fun push(value: Float) {
            values[position] = value
            position = if (position + 1 == values.size) 0 else position + 1
        }
    }

    private class Comb(
        frames: Int,
    ) {
        private val line = DelayLine(frames)
        private var soft = 0f

        fun next(value: Float): Float {
            val delayed = line.oldest
            soft += (delayed - soft) * 0.7f
            line.push(value + soft * 0.78f)
            return delayed
        }
    }

    private class Shelf(
        private val high: Boolean,
        frequency: Float,
    ) {
        private val angle = 2 * PI.toFloat() * frequency / MIC_RATE
        private var b0 = 1f
        private var b1 = 0f
        private var b2 = 0f
        private var a1 = 0f
        private var a2 = 0f
        private var first = 0f
        private var second = 0f

        /** The shelf filters of the Audio EQ Cookbook with a slope of 1. */
        fun setGain(decibels: Float) {
            val gain = 10f.pow(decibels / 40f)
            val turn = if (high) -cos(angle) else cos(angle)
            val width = 2 * sqrt(gain) * sin(angle) / 2 * sqrt(2f)
            val scale = gain + 1 + (gain - 1) * turn + width
            b0 = gain * (gain + 1 - (gain - 1) * turn + width) / scale
            b1 = 2 * gain * (gain - 1 - (gain + 1) * turn) / scale * if (high) -1 else 1
            b2 = gain * (gain + 1 - (gain - 1) * turn - width) / scale
            a1 = -2 * (gain - 1 + (gain + 1) * turn) / scale * if (high) -1 else 1
            a2 = (gain + 1 + (gain - 1) * turn - width) / scale
        }

        fun next(value: Float): Float {
            val result = b0 * value + first
            first = b1 * value - a1 * result + second
            second = b2 * value - a2 * result
            return result
        }
    }

    private companion object {
        const val FULL_SCALE = 32_767f
        const val KNEE = 0.7f
        const val ECHO_MS = 260
        val COMB_FRAMES = listOf(1_426, 1_781, 1_973, 2_098)
        val DIFFUSER_FRAMES = listOf(240, 82)
    }
}
