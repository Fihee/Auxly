/*
 * Licensed under GPL-3.0
 *
 * The method (cut what both channels share, note by note, in the voice range, following the song slowly) and its
 * tuning come from OpenMusix, native/vocal/vocal_filter.cpp at c0fc7d1eb5a8b53d2e068b794eacfa0dc65659e8,
 * https://github.com/sam73368/OpenMusix, GPL-3.0.
 */

package com.metrolist.shared.karaoke

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lowers the lead vocal of interleaved stereo audio. The singer is almost always mixed equally into both channels, so
 * the filter splits the song into short overlapping spectra and removes only what the channels share.
 *
 * Every written frame can be read exactly once and in order, after a delay of about 70 ms. Use one instance per audio
 * pipeline; it is not thread-safe and does not allocate once its buffers have grown to the pipeline's chunk size.
 */
class VocalReducer(
    sampleRate: Int,
) {
    private val size =
        when {
            sampleRate <= 50_000 -> 2048
            sampleRate <= 100_000 -> 4096
            else -> 8192
        }
    private val hop = size / OVERLAP
    private val bins = size / 2 + 1
    private val fft = Fft(size)
    private val window = FloatArray(size) { sin(PI * it / size).toFloat() }
    private val voiceBand =
        FloatArray(bins) {
            val frequency = it.toFloat() * sampleRate / size
            MAX_CUT * smoothStep(130f, 230f, frequency) * (1f - smoothStep(6000f, 9500f, frequency))
        }

    // Left is packed as the real part and right as the imaginary part, so one transform covers both.
    private val spectraReal = Array(LOOKAHEAD + 1) { FloatArray(size) }
    private val spectraImaginary = Array(LOOKAHEAD + 1) { FloatArray(size) }
    private val real = FloatArray(size)
    private val imaginary = FloatArray(size)
    private val overlap = FloatArray(size * 2)
    private val power = FloatArray(bins)
    private val shared = FloatArray(bins)
    private val input = FrameQueue()
    private val output = FrameQueue()
    private val silence = FloatArray(size * 2)
    private var windows = 0L
    private var framesWritten = 0L
    private var framesProduced = 0L
    private var applied = 0f
    private var monoShare = INITIAL_MONO_SHARE

    /** 0 leaves the song unchanged and 1 lowers the voice as far as possible. Changes fade over about 60 ms. */
    var reduction = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
        }

    /** True when the output equals the input, so the caller can [finish] and stop using the filter. */
    val isTransparent: Boolean get() = reduction == 0f && applied == 0f

    val available: Int get() = output.frames

    init {
        reset()
    }

    /** Drops held audio, as after a seek. The next audio starts at the current [reduction] without a fade. */
    fun reset() {
        input.clear()
        output.clear()
        overlap.fill(0f)
        power.fill(0f)
        shared.fill(0f)
        windows = 0L
        framesWritten = 0L
        framesProduced = 0L
        applied = reduction
        monoShare = INITIAL_MONO_SHARE
        // The first window ends one hop into the song.
        input.add(silence, size - hop)
    }

    /** Starts from the unchanged song, so that turning karaoke on mid-song fades in. */
    fun fadeIn() {
        applied = 0f
    }

    fun write(
        samples: FloatArray,
        frames: Int,
    ) {
        if (frames <= 0) return
        input.add(samples, frames)
        framesWritten += frames
        processWindows()
    }

    /** Makes the held frames readable at the end of a stream. Call [reset] before writing again. */
    fun finish() {
        while (framesProduced < framesWritten) {
            input.add(silence, hop)
            processWindows()
        }
    }

    fun read(
        samples: FloatArray,
        maxFrames: Int,
    ): Int = output.take(samples, maxFrames)

    private fun processWindows() {
        while (input.frames >= size) {
            analyze((windows % spectraReal.size).toInt())
            windows++
            input.drop(hop)
            if (windows <= LOOKAHEAD) continue
            synthesize(((windows - 1 - LOOKAHEAD) % spectraReal.size).toInt())
            // The first blocks end before the song starts.
            if (windows > LOOKAHEAD + OVERLAP - 1) {
                val frames = minOf(hop.toLong(), framesWritten - framesProduced).toInt()
                output.add(overlap, frames)
                framesProduced += frames
            }
            overlap.copyInto(overlap, 0, hop * 2, size * 2)
            overlap.fill(0f, (size - hop) * 2, size * 2)
        }
    }

    private fun analyze(slot: Int) {
        val re = spectraReal[slot]
        val im = spectraImaginary[slot]
        val samples = input.samples
        var position = input.start * 2
        for (i in 0 until size) {
            re[i] = samples[position] * window[i]
            im[i] = samples[position + 1] * window[i]
            position += 2
        }
        fft.forward(re, im)
        for (bin in 0 until bins) {
            val mirror = (size - bin) and (size - 1)
            val leftReal = 0.5f * (re[bin] + re[mirror])
            val leftImaginary = 0.5f * (im[bin] - im[mirror])
            val rightReal = 0.5f * (im[bin] + im[mirror])
            val rightImaginary = 0.5f * (re[mirror] - re[bin])
            val both =
                leftReal * leftReal + leftImaginary * leftImaginary + rightReal * rightReal + rightImaginary * rightImaginary
            val common = 2f * (leftReal * rightReal + leftImaginary * rightImaginary)
            power[bin] += FOLLOW * (both - power[bin])
            shared[bin] += FOLLOW * (common - shared[bin])
        }
    }

    private fun synthesize(slot: Int) {
        val re = spectraReal[slot]
        val im = spectraImaginary[slot]
        applied += (reduction - applied).coerceIn(-FADE_STEP, FADE_STEP)
        var totalShared = 0f
        var totalPower = 0f
        for (bin in 0 until bins) {
            totalShared += shared[bin]
            totalPower += power[bin]
        }
        if (totalPower > 0f) monoShare += MONO_FOLLOW * (totalShared / totalPower - monoShare)
        // Everything is shared in a mono recording, so a full cut would muffle the whole song.
        val strength = applied * (1f - 0.5f * smoothStep(0.985f, 0.998f, monoShare))
        for (bin in 0 until bins) {
            val mirror = (size - bin) and (size - 1)
            val share = if (power[bin] > 0f) shared[bin] / power[bin] else 0f
            val cut = 0.5f * strength * voiceBand[bin] * smoothStep(0.3f, 0.8f, share)
            // cut * (left + right), subtracted from both packed channels.
            val voiceReal = cut * 0.5f * (re[bin] + re[mirror] + im[bin] + im[mirror])
            val voiceImaginary = cut * 0.5f * (im[bin] - im[mirror] + re[mirror] - re[bin])
            val binReal = re[bin] - voiceReal + voiceImaginary
            val binImaginary = im[bin] - voiceImaginary - voiceReal
            val mirrorReal = re[mirror] - voiceReal - voiceImaginary
            val mirrorImaginary = im[mirror] + voiceImaginary - voiceReal
            real[bin] = binReal
            imaginary[bin] = binImaginary
            if (mirror != bin) {
                real[mirror] = mirrorReal
                imaginary[mirror] = mirrorImaginary
            }
        }
        // Swapping the parts turns the forward transform into the inverse.
        fft.forward(imaginary, real)
        val scale = 2f / (OVERLAP * size)
        for (i in 0 until size) {
            val gain = window[i] * scale
            overlap[2 * i] += real[i] * gain
            overlap[2 * i + 1] += imaginary[i] * gain
        }
    }

    private companion object {
        const val OVERLAP = 4

        // A full cut leaves holes that are heard as damage.
        const val MAX_CUT = 0.8f

        // When the cut follows every moment of the voice, the music under it comes and goes and sounds choppy.
        const val FOLLOW = 0.12f
        const val LOOKAHEAD = 2
        const val FADE_STEP = 0.2f
        const val MONO_FOLLOW = 0.01f
        const val INITIAL_MONO_SHARE = 0.8f
    }
}

private fun smoothStep(
    from: Float,
    to: Float,
    value: Float,
): Float {
    val position = ((value - from) / (to - from)).coerceIn(0f, 1f)
    return position * position * (3f - 2f * position)
}

/** Interleaved stereo frames in order, in one array that grows to the largest amount held. */
private class FrameQueue {
    var samples = FloatArray(0)
        private set
    var start = 0
        private set
    var frames = 0
        private set

    fun clear() {
        start = 0
        frames = 0
    }

    fun add(
        source: FloatArray,
        count: Int,
    ) {
        if ((start + frames + count) * 2 > samples.size) {
            val target = if ((frames + count) * 2 > samples.size) FloatArray((frames + count) * 4) else samples
            samples.copyInto(target, 0, start * 2, (start + frames) * 2)
            samples = target
            start = 0
        }
        source.copyInto(samples, (start + frames) * 2, 0, count * 2)
        frames += count
    }

    fun take(
        target: FloatArray,
        maxFrames: Int,
    ): Int {
        val count = minOf(frames, maxFrames)
        samples.copyInto(target, 0, start * 2, (start + count) * 2)
        drop(count)
        return count
    }

    fun drop(count: Int) {
        start += count
        frames -= count
        if (frames == 0) start = 0
    }
}

/** In-place radix-2 transform with tables computed once. */
private class Fft(
    private val size: Int,
) {
    private val cosines = FloatArray(size / 2) { cos(2.0 * PI * it / size).toFloat() }
    private val sines = FloatArray(size / 2) { -sin(2.0 * PI * it / size).toFloat() }
    private val reversed = IntArray(size)

    init {
        for (i in 1 until size) reversed[i] = (reversed[i shr 1] shr 1) or (if (i and 1 != 0) size shr 1 else 0)
    }

    fun forward(
        real: FloatArray,
        imaginary: FloatArray,
    ) {
        for (i in 0 until size) {
            val j = reversed[i]
            if (i < j) {
                real[i] = real[j].also { real[j] = real[i] }
                imaginary[i] = imaginary[j].also { imaginary[j] = imaginary[i] }
            }
        }
        var half = 1
        while (half < size) {
            val stride = size / (2 * half)
            var block = 0
            while (block < size) {
                var twiddle = 0
                for (low in block until block + half) {
                    val high = low + half
                    val cosine = cosines[twiddle]
                    val sine = sines[twiddle]
                    val x = real[high] * cosine - imaginary[high] * sine
                    val y = real[high] * sine + imaginary[high] * cosine
                    real[high] = real[low] - x
                    imaginary[high] = imaginary[low] - y
                    real[low] += x
                    imaginary[low] += y
                    twiddle += stride
                }
                block += 2 * half
            }
            half *= 2
        }
    }
}
