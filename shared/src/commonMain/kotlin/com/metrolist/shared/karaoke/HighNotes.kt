package com.metrolist.shared.karaoke

import kotlin.io.encoding.Base64
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10

/**
 * Finds the voice's share of the notes above the model's range. Hi-hats and the "s" of a singer share that range, so it
 * compares how loud the voice is below with how loud the song is above, whether that changes suddenly, and whether both
 * channels share it. A very small neural network weighs these. See scripts/karaoke-model/high_notes.py, which writes its
 * weights.
 *
 * [heard] and [unheard] are the edges of the bands below and above the limit, in bins of a [VocalMask].
 */
internal class HighNotes(
    private val heard: IntArray,
    val unheard: IntArray,
    private val inputWeights: FloatArray,
    private val inputOffsets: FloatArray,
    private val outputWeights: FloatArray,
    private val outputOffsets: FloatArray,
) {
    private val heardBands = heard.size - 1
    private val bands = unheard.size - 1

    /** For each row the heard bands of the voice and the music, then the whole song above and what both channels share. */
    private val rowValues = 2 * heardBands + 2 * bands
    private val values = FloatArray((VocalMask.PIECE_ROWS + 2 * REACH) * rowValues)
    private val inputs = FloatArray(2 * heardBands + 4 * bands)
    private val shares = FloatArray(bands)
    private val hidden = FloatArray(inputOffsets.size)

    /**
     * Takes the spectra of one row, from -[REACH] + 1 to [VocalMask.PIECE_ROWS] + [REACH] - 1. Left is packed as the real
     * part and right as the imaginary part. Rows outside the piece need no voice.
     */
    fun add(
        row: Int,
        songReal: FloatArray,
        songImaginary: FloatArray,
        voicePower: FloatArray?,
        musicPower: FloatArray?,
    ) {
        var at = (row + REACH) * rowValues
        for (power in arrayOf(voicePower, musicPower)) {
            for (band in 0 until heardBands) {
                var sum = 0f
                if (power != null) for (bin in heard[band] until heard[band + 1]) sum += power[bin]
                // The powers of both packed halves together are twice those of the channels.
                values[at++] = level(0.5f * sum)
            }
        }
        for (band in 0 until bands) {
            var total = 0f
            var common = 0f
            for (bin in unheard[band] until unheard[band + 1]) {
                val mirror = VocalMask.TRANSFORM - bin
                val leftReal = songReal[bin] + songReal[mirror]
                val leftImaginary = songImaginary[bin] - songImaginary[mirror]
                val rightReal = songImaginary[bin] + songImaginary[mirror]
                val rightImaginary = songReal[mirror] - songReal[bin]
                total += leftReal * leftReal + leftImaginary * leftImaginary + rightReal * rightReal + rightImaginary * rightImaginary
                common += leftReal * rightReal + leftImaginary * rightImaginary
            }
            values[at + band] = level(0.25f * total)
            values[at + bands + band] = 2f * common / (total + 4e-9f)
        }
    }

    /** Returns the voice's share of every unheard band until the next call. All rows of the piece and around it must be there. */
    fun find(row: Int): FloatArray {
        val now = (row + REACH) * rowValues
        // The audio before the first row reaches back one row only.
        val before = row.coerceAtLeast(1) * rowValues + 2 * heardBands
        val after = (row + 2 * REACH) * rowValues + 2 * heardBands
        var sum = 0f
        for (i in 0 until 2 * heardBands) sum += exp(values[now + i] * LN_10) - FLOOR
        val reference = level(sum)
        for (i in 0 until 2 * heardBands + bands) inputs[i] = values[now + i] - reference
        for (band in 0 until bands) {
            val at = 2 * heardBands + bands + band
            val level = values[now + 2 * heardBands + band]
            inputs[at] = values[now + at]
            inputs[at + bands] = values[before + band] - level
            inputs[at + 2 * bands] = values[after + band] - level
        }
        for (i in hidden.indices) hidden[i] = weigh(inputs, inputWeights, inputOffsets, i).coerceAtLeast(0f)
        for (band in 0 until bands) shares[band] = 1f / (1f + exp(-weigh(hidden, outputWeights, outputOffsets, band)))
        return shares
    }

    private fun weigh(
        source: FloatArray,
        weights: FloatArray,
        offsets: FloatArray,
        target: Int,
    ): Float {
        var sum = offsets[target]
        for (i in source.indices) sum += source[i] * weights[target * source.size + i]
        return sum
    }

    private fun level(power: Float): Float = log10(power.coerceAtLeast(0f) + FLOOR)

    companion object {
        /** How many rows before and after show whether a sound is sudden. */
        const val REACH = 2
        private const val FLOOR = 1e-5f
        private val LN_10 = ln(10f)
    }
}

/** Turns 16-bit numbers in Base64 into weights, where one step is worth [step]. */
internal fun decode(
    step: Float,
    text: String,
): FloatArray {
    val bytes = Base64.decode(text)
    return FloatArray(bytes.size / 2) { ((bytes[2 * it + 1].toInt() shl 8) or (bytes[2 * it].toInt() and 0xff)) * step }
}
