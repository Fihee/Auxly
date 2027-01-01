package com.metrolist.shared.karaoke

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** In-place transform for a [size] of 2^n or 3 * 2^n, with tables computed once. Not thread-safe. */
internal class Fft(
    private val size: Int,
) {
    private val parts = if (size % 3 == 0) 3 else 1
    private val length = size / parts
    private val cosines = FloatArray(length / 2) { cos(2.0 * PI * it / length).toFloat() }
    private val sines = FloatArray(length / 2) { -sin(2.0 * PI * it / length).toFloat() }
    private val reversed = IntArray(length)
    private val partReal = Array(if (parts == 1) 0 else parts) { FloatArray(length) }
    private val partImaginary = Array(partReal.size) { FloatArray(length) }
    private val turnReal = FloatArray(if (parts == 1) 0 else length * 2) { cos(2.0 * PI * it / size).toFloat() }
    private val turnImaginary = FloatArray(turnReal.size) { -sin(2.0 * PI * it / size).toFloat() }

    init {
        require(length >= 2 && length and (length - 1) == 0) { "Unsupported transform size $size" }
        for (i in 1 until length) reversed[i] = (reversed[i shr 1] shr 1) or (if (i and 1 != 0) length shr 1 else 0)
    }

    fun forward(
        real: FloatArray,
        imaginary: FloatArray,
    ) {
        if (parts == 1) return transform(real, imaginary)
        for (part in 0 until parts) {
            val re = partReal[part]
            val im = partImaginary[part]
            for (i in 0 until length) {
                re[i] = real[3 * i + part]
                im[i] = imaginary[3 * i + part]
            }
            transform(re, im)
        }
        for (i in 0 until length) {
            val aReal = partReal[0][i]
            val aImaginary = partImaginary[0][i]
            val bReal = partReal[1][i] * turnReal[i] - partImaginary[1][i] * turnImaginary[i]
            val bImaginary = partReal[1][i] * turnImaginary[i] + partImaginary[1][i] * turnReal[i]
            val cReal = partReal[2][i] * turnReal[2 * i] - partImaginary[2][i] * turnImaginary[2 * i]
            val cImaginary = partReal[2][i] * turnImaginary[2 * i] + partImaginary[2][i] * turnReal[2 * i]
            val sumReal = bReal + cReal
            val sumImaginary = bImaginary + cImaginary
            val middleReal = aReal - 0.5f * sumReal
            val middleImaginary = aImaginary - 0.5f * sumImaginary
            val crossReal = HALF_SQRT_3 * (bImaginary - cImaginary)
            val crossImaginary = HALF_SQRT_3 * (cReal - bReal)
            real[i] = aReal + sumReal
            imaginary[i] = aImaginary + sumImaginary
            real[i + length] = middleReal + crossReal
            imaginary[i + length] = middleImaginary + crossImaginary
            real[i + 2 * length] = middleReal - crossReal
            imaginary[i + 2 * length] = middleImaginary - crossImaginary
        }
    }

    private fun transform(
        real: FloatArray,
        imaginary: FloatArray,
    ) {
        for (i in 0 until length) {
            val j = reversed[i]
            if (i < j) {
                real[i] = real[j].also { real[j] = real[i] }
                imaginary[i] = imaginary[j].also { imaginary[j] = imaginary[i] }
            }
        }
        var half = 1
        while (half < length) {
            val stride = length / (2 * half)
            var block = 0
            while (block < length) {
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

    private companion object {
        val HALF_SQRT_3 = (sqrt(3.0) / 2).toFloat()
    }
}
