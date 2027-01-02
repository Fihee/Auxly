/*
 * Licensed under GPL-3.0
 *
 * The method (cut what both channels share, note by note, in the voice range, following the song slowly) and its
 * tuning come from OpenMusix, native/vocal/vocal_filter.cpp at c0fc7d1eb5a8b53d2e068b794eacfa0dc65659e8,
 * https://github.com/sam73368/OpenMusix, GPL-3.0.
 */

package com.metrolist.shared.karaoke

import kotlin.math.PI
import kotlin.math.sin

/**
 * Lowers the lead vocal of interleaved stereo audio. It splits the song into short overlapping spectra and removes the
 * voice's share of every note, as the song's [VocalMask] tells. Where that is not ready yet, the song plays unchanged
 * for a few seconds. After that it removes what both channels share, because the singer is almost always mixed equally
 * into them.
 *
 * Every written frame can be read exactly once and in order, after a delay of about 100 ms. Use one instance per audio
 * pipeline; it is not thread-safe and does not allocate once its buffers have grown to the pipeline's chunk size.
 */
class VocalReducer(
    private val sampleRate: Int,
) {
    private val size =
        when {
            sampleRate <= 50_000 -> 4096
            sampleRate <= 100_000 -> 8192
            else -> 16384
        }
    private val hop = size / OVERLAP
    private val bins = size / 2 + 1
    private val fft = Fft(size)
    private val window = FloatArray(size) { sin(PI * it / size).toFloat() }
    private val voiceBand =
        FloatArray(bins) {
            val frequency = it.toFloat() * sampleRate / size
            // Above that it would take the hi-hats, which are in the middle too, along with little of the voice.
            smoothStep(130f, 230f, frequency) * (1f - smoothStep(5000f, 7000f, frequency))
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

    private val maskShares = FloatArray(VocalMask.BINS)
    private val voiceShares = FloatArray(bins)
    private var mask: VocalMask? = null
    private var originSeconds = 0.0
    private var maskTrust = 0f
    private var waitingWindows = 0
    private var fading = false

    /**
     * 0 leaves the song unchanged and 1 lowers the voice as far as possible. Above about 0.8 the music starts to sound
     * damaged. Changes fade over about 60 ms.
     */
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

    /** Drops held audio, as after a seek. The next audio starts at the current [reduction] without a fade if its mask is ready. */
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
        maskTrust = 0f
        waitingWindows = WAIT_SECONDS * sampleRate / hop
        fading = false
        // The first window ends one hop into the song.
        input.add(silence, size - hop)
    }

    /** Starts from the unchanged song, so that turning karaoke on mid-song fades in. */
    fun fadeIn() {
        applied = 0f
        fading = true
    }

    /** Says which song the next written frame belongs to and where in the song it is. */
    fun locate(
        mask: VocalMask?,
        seconds: Double,
    ) {
        this.mask = mask
        originSeconds = seconds - framesWritten.toDouble() / sampleRate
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
        followMask()
        if (waitingWindows > 0) {
            applied = 0f
            fading = true
        } else {
            val step = if (fading) SLOW_FADE_STEP else FADE_STEP
            applied += (reduction - applied).coerceIn(-step, step)
            if (applied == reduction) fading = false
        }
        var totalShared = 0f
        var totalPower = 0f
        for (bin in 0 until bins) {
            totalShared += shared[bin]
            totalPower += power[bin]
        }
        if (totalPower > 0f) monoShare += MONO_FOLLOW * (totalShared / totalPower - monoShare)
        // Everything is shared in a mono recording, so a full cut would muffle the whole song.
        val strength = applied * (1f - maskTrust) * (1f - 0.5f * smoothStep(0.985f, 0.998f, monoShare))
        val maskStrength = applied * maskTrust
        for (bin in 0 until bins) {
            val mirror = (size - bin) and (size - 1)
            val share = if (power[bin] > 0f) shared[bin] / power[bin] else 0f
            val cut = 0.5f * strength * voiceBand[bin] * smoothStep(0.3f, 0.8f, share)
            // cut * (left + right), subtracted from both packed channels.
            val voiceReal = cut * 0.5f * (re[bin] + re[mirror] + im[bin] + im[mirror])
            val voiceImaginary = cut * 0.5f * (im[bin] - im[mirror] + re[mirror] - re[bin])
            val keep = 1f - maskStrength * voiceShares[bin]
            val binReal = re[bin] * keep - voiceReal + voiceImaginary
            val binImaginary = im[bin] * keep - voiceImaginary - voiceReal
            val mirrorReal = re[mirror] * keep - voiceReal - voiceImaginary
            val mirrorImaginary = im[mirror] * keep + voiceImaginary - voiceReal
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

    /** Reads the mask at the middle of the window being written and fades between both methods. */
    private fun followMask() {
        val current = mask
        val middle = ((windows - 1 - LOOKAHEAD) * hop + hop - size / 2).coerceAtLeast(0L)
        val found = current != null && current.read(originSeconds + middle.toDouble() / sampleRate, maskShares)
        if (found) {
            // The song's own decoder can run at another rate than the player.
            val ratio = (sampleRate.toFloat() / size) / (checkNotNull(current).sampleRate.toFloat() / VocalMask.TRANSFORM)
            for (bin in 0 until bins) {
                val position = bin * ratio
                val low = position.toInt()
                voiceShares[bin] =
                    if (low + 1 < VocalMask.BINS) {
                        maskShares[low] + (maskShares[low + 1] - maskShares[low]) * (position - low)
                    } else {
                        0f
                    }
            }
        }
        val target = if (found) 1f else 0f
        if (waitingWindows > 0) {
            // Nothing is removed yet, so the method can change without a fade.
            maskTrust = target
            if (found) waitingWindows = 0 else waitingWindows--
        } else {
            maskTrust += (target - maskTrust).coerceIn(-MASK_FADE_STEP, MASK_FADE_STEP)
        }
    }

    private companion object {
        const val OVERLAP = 4

        // When the cut follows every moment of the voice, the music under it comes and goes and sounds choppy.
        const val FOLLOW = 0.22f
        const val LOOKAHEAD = 1
        const val FADE_STEP = 0.35f

        // The voice leaves within about 300 ms, which sounds intended rather than like a fault.
        const val SLOW_FADE_STEP = 0.08f

        /** The song sounds better unchanged than with the simpler method, as long as the mask comes soon. */
        const val WAIT_SECONDS = 4
        const val MASK_FADE_STEP = 0.1f
        const val MONO_FOLLOW = 0.02f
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
