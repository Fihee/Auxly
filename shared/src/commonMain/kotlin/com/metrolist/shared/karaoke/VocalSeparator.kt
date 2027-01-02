package com.metrolist.shared.karaoke

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** The neural network that finds the voice. See docs/karaoke-model.md. */
interface VocalModel {
    /** True when [run] can leave out the frequencies from [VocalSeparator.LIGHT_BINS] on. */
    val hasLightSize: Boolean get() = false

    /**
     * Both arrays hold [VocalSeparator.MODEL_VALUES] values in the order part, frequency, time. Only the lowest [bins]
     * frequencies of each part count, which are all of them or [VocalSeparator.LIGHT_BINS].
     */
    fun run(
        input: FloatArray,
        output: FloatArray,
        bins: Int,
    )

    /** True lets the model run slower on the processor's low-power cores, where the system has them. */
    fun relax(relaxed: Boolean) = Unit

    fun close()
}

/** Turns one piece of a song into a piece of its [VocalMask]. Reuses large buffers, so it is not thread-safe. */
internal class VocalSeparator(
    private val model: VocalModel,
) {
    private val modelFft = Fft(MODEL_TRANSFORM)
    private val modelWindow = FloatArray(MODEL_TRANSFORM) { (0.5 - 0.5 * cos(2 * PI * it / MODEL_TRANSFORM)).toFloat() }
    private val maskFft = Fft(VocalMask.TRANSFORM)
    private val maskWindow = FloatArray(VocalMask.TRANSFORM) { sin(PI * (it + 0.5) / VocalMask.TRANSFORM).toFloat() }
    private val real = FloatArray(MODEL_TRANSFORM)
    private val imaginary = FloatArray(MODEL_TRANSFORM)
    private val songReal = FloatArray(VocalMask.TRANSFORM)
    private val songImaginary = FloatArray(VocalMask.TRANSFORM)
    private val spectrum = FloatArray(MODEL_VALUES)
    private val voice = FloatArray((INPUT_FRAMES + MODEL_TRANSFORM) * 2)
    private val voicePower = FloatArray(VocalMask.HEARD_BINS)
    private val musicPower = FloatArray(VocalMask.HEARD_BINS)

    /**
     * [samples] are [INPUT_FRAMES] interleaved stereo frames that start [CONTEXT_FRAMES] before the piece. The result
     * belongs in [VocalMask.put]. [light] saves about a quarter of the work and leaves about 0.4 dB more of the voice.
     */
    fun separate(
        samples: FloatArray,
        relaxed: Boolean,
        light: Boolean = false,
    ): ByteArray {
        require(samples.size == INPUT_FRAMES * 2)
        val lighter = light && model.hasLightSize
        val bins = if (lighter) LIGHT_BINS else MODEL_BINS
        analyze(samples)
        model.relax(relaxed)
        model.run(spectrum, spectrum, bins)
        synthesize(bins)
        val heardBins = minOf(VocalMask.HEARD_BINS, bins * VocalMask.TRANSFORM / MODEL_TRANSFORM)
        return measure(samples, heardBins, if (lighter) LIGHT_HIGH_NOTES else FULL_HIGH_NOTES)
    }

    private fun analyze(samples: FloatArray) {
        for (column in 0 until COLUMNS) {
            val start = column * HOP - MODEL_TRANSFORM / 2
            for (i in 0 until MODEL_TRANSFORM) {
                // Mirrored at both ends, as in training.
                val position = start + i
                val frame =
                    when {
                        position < 0 -> -position
                        position >= INPUT_FRAMES -> 2 * (INPUT_FRAMES - 1) - position
                        else -> position
                    }
                real[i] = samples[2 * frame] * modelWindow[i]
                imaginary[i] = samples[2 * frame + 1] * modelWindow[i]
            }
            modelFft.forward(real, imaginary)
            for (bin in 0 until MODEL_BINS) {
                val at = bin * COLUMNS + column
                // The model never saw the lowest bins.
                val scale = if (bin < 3) 0f else 0.5f
                val mirror = if (bin == 0) 0 else MODEL_TRANSFORM - bin
                spectrum[at] = scale * (real[bin] + real[mirror])
                spectrum[PART + at] = scale * (imaginary[bin] - imaginary[mirror])
                spectrum[2 * PART + at] = scale * (imaginary[bin] + imaginary[mirror])
                spectrum[3 * PART + at] = scale * (real[mirror] - real[bin])
            }
        }
    }

    /** The voice as audio. Its first frame is half a transform before the samples. */
    private fun synthesize(bins: Int) {
        voice.fill(0f)
        // Six Hann windows overlap at every frame that is used.
        val scale = VOICE_GAIN / (MODEL_TRANSFORM * 6 * 0.375f)
        for (column in 0 until COLUMNS) {
            real.fill(0f)
            imaginary.fill(0f)
            for (bin in 1 until bins) {
                val at = bin * COLUMNS + column
                val leftReal = spectrum[at]
                val leftImaginary = spectrum[PART + at]
                val rightReal = spectrum[2 * PART + at]
                val rightImaginary = spectrum[3 * PART + at]
                real[bin] = leftReal - rightImaginary
                imaginary[bin] = leftImaginary + rightReal
                real[MODEL_TRANSFORM - bin] = leftReal + rightImaginary
                imaginary[MODEL_TRANSFORM - bin] = rightReal - leftImaginary
            }
            // Swapping the parts turns the forward transform into the inverse.
            modelFft.forward(imaginary, real)
            var position = column * HOP * 2
            for (i in 0 until MODEL_TRANSFORM) {
                val gain = modelWindow[i] * scale
                voice[position++] += real[i] * gain
                voice[position++] += imaginary[i] * gain
            }
        }
    }

    private fun measure(
        samples: FloatArray,
        heardBins: Int,
        highNotes: HighNotes,
    ): ByteArray {
        // The rows right before and after the piece show whether a sound in its first or last row is sudden.
        val shares = ByteArray(VocalMask.PIECE_ROWS * VocalMask.BANDS)
        for (row in 1 - HighNotes.REACH until VocalMask.PIECE_ROWS + HighNotes.REACH) {
            val start = CONTEXT_FRAMES + row * VocalMask.ROW_FRAMES - VocalMask.TRANSFORM / 2
            transform(songReal, songImaginary) { samples[2 * start + it] }
            if (row !in 0 until VocalMask.PIECE_ROWS) {
                highNotes.add(row, songReal, songImaginary, null, null)
                continue
            }
            val voiceStart = start + MODEL_TRANSFORM / 2
            transform(real, imaginary) { voice[2 * voiceStart + it] }
            measurePower()
            highNotes.add(row, songReal, songImaginary, voicePower, musicPower)
            val offset = row * VocalMask.BANDS
            for (band in 0 until VocalMask.BANDS) {
                val end = VocalMask.firstBin(band + 1)
                if (end <= heardBins) shares[offset + band] = encode(share(VocalMask.firstBin(band), end).pow(SHARE_EXPONENT))
            }
        }
        for (row in 0 until VocalMask.PIECE_ROWS) {
            val highShares = highNotes.find(row)
            var highBand = 0
            for (band in 0 until VocalMask.BANDS) {
                if (VocalMask.firstBin(band + 1) <= heardBins) continue
                while (VocalMask.firstBin(band) >= highNotes.unheard[highBand + 1]) highBand++
                shares[row * VocalMask.BANDS + band] = encode(highShares[highBand])
            }
        }
        return shares
    }

    private inline fun transform(
        targetReal: FloatArray,
        targetImaginary: FloatArray,
        sample: (Int) -> Float,
    ) {
        for (i in 0 until VocalMask.TRANSFORM) {
            targetReal[i] = sample(2 * i) * maskWindow[i]
            targetImaginary[i] = sample(2 * i + 1) * maskWindow[i]
        }
        maskFft.forward(targetReal, targetImaginary)
    }

    /** The music is what the voice leaves of the song. */
    private fun measurePower() {
        for (bin in voicePower.indices) {
            val mirror = (VocalMask.TRANSFORM - bin) and (VocalMask.TRANSFORM - 1)
            voicePower[bin] = square(real[bin]) + square(imaginary[bin]) + square(real[mirror]) + square(imaginary[mirror])
            musicPower[bin] =
                square(songReal[bin] - real[bin]) + square(songImaginary[bin] - imaginary[bin]) +
                square(songReal[mirror] - real[mirror]) + square(songImaginary[mirror] - imaginary[mirror])
        }
    }

    private fun square(value: Float): Float = value * value

    private fun share(
        from: Int,
        to: Int,
    ): Float {
        var share = 0f
        for (bin in from until to) {
            val total = voicePower[bin] + musicPower[bin]
            if (total > SILENCE) share += voicePower[bin] / total / (to - from)
        }
        return share
    }

    private fun encode(share: Float): Byte = (share * 255f + 0.5f).toInt().toByte()

    companion object {
        /** Up to about 6.4 kHz. The original model hears twice as much at twice the work. */
        const val MODEL_BINS = 896

        /** Up to about 4.6 kHz, for devices that are too slow for more. */
        const val LIGHT_BINS = 640
        const val COLUMNS = 128
        private const val PART = MODEL_BINS * COLUMNS
        const val MODEL_VALUES = 4 * PART
        private const val MODEL_TRANSFORM = 6144
        private const val SILENCE = 1e-9f
        private const val HOP = 1024

        /** The model needs to hear this much on either side of a piece. */
        const val CONTEXT_FRAMES = MODEL_TRANSFORM / 2
        const val INPUT_FRAMES = VocalMask.PIECE_FRAMES + 2 * CONTEXT_FRAMES

        // The model's own correction for its slightly quiet output.
        private const val VOICE_GAIN = 1.035f

        // Below 1, unsure notes count more as voice. 0.8 lowers the voice by 1 dB more at no cost to the music.
        private const val SHARE_EXPONENT = 0.8f
    }
}
