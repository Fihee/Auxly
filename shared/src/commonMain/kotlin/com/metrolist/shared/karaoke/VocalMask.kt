package com.metrolist.shared.karaoke

import kotlin.concurrent.Volatile

/**
 * How much of each note of a song is voice, as found by [VocalSeparator]. It holds no audio, so a player can apply it at
 * any level and a small timing difference between two decoders does no harm.
 *
 * One worker writes pieces in any order while the audio thread reads.
 */
class VocalMask(
    val sampleRate: Int,
) {
    @Volatile private var pieces = arrayOfNulls<ByteArray>(0)

    fun has(piece: Int): Boolean = pieces.getOrNull(piece) != null

    internal fun put(
        piece: Int,
        shares: ByteArray,
    ) {
        require(shares.size == PIECE_ROWS * BANDS)
        // The audio thread may be reading the old array.
        pieces = pieces.copyOf(maxOf(pieces.size, piece + 1)).also { it[piece] = shares }
    }

    /** Reads the voice's share of each of the first [BINS] bins at [seconds]. Returns false where the song is not separated yet. */
    internal fun read(
        seconds: Double,
        target: FloatArray,
    ): Boolean {
        val position = seconds * sampleRate / ROW_FRAMES
        if (position < 0.0) return false
        val row = position.toInt()
        val current = pieces
        val first = current.getOrNull(row / PIECE_ROWS) ?: return false
        val second = current.getOrNull((row + 1) / PIECE_ROWS) ?: return false
        val firstOffset = row % PIECE_ROWS * BANDS
        val secondOffset = (row + 1) % PIECE_ROWS * BANDS
        val weight = (position - row).toFloat()
        for (band in 0 until BANDS) {
            val a = first[firstOffset + band].toInt() and 0xff
            val b = second[secondOffset + band].toInt() and 0xff
            val share = (a + (b - a) * weight) / 255f
            if (band < NARROW_BANDS) {
                target[band] = share
            } else {
                val bin = NARROW_BANDS + (band - NARROW_BANDS) * WIDE_BAND_BINS
                for (i in bin until bin + WIDE_BAND_BINS) target[i] = share
            }
        }
        return true
    }

    internal companion object {
        /** The transform the rows were measured with. */
        const val TRANSFORM = 4096
        const val ROW_FRAMES = 1024
        const val PIECE_ROWS = 121
        const val PIECE_FRAMES = PIECE_ROWS * ROW_FRAMES

        // Above about 5.5 kHz, four bins share a value, which halves the size without a measurable loss.
        const val NARROW_BANDS = 512
        const val WIDE_BAND_BINS = 4
        const val BANDS = 736
        const val BINS = NARROW_BANDS + (BANDS - NARROW_BANDS) * WIDE_BAND_BINS
    }
}

/** The masks of the songs that play now and next. Audio threads look them up by song ID. */
object VocalMasks {
    @Volatile private var masks = emptyMap<String, VocalMask>()

    fun find(songId: String?): VocalMask? = if (songId == null) null else masks[songId]

    internal fun put(
        songId: String,
        mask: VocalMask,
    ) {
        masks = masks + (songId to mask)
    }

    /** Frees every other song, at about 2 MB per minute of music. */
    internal fun retain(songIds: Collection<String>) {
        masks = masks.filterKeys { it in songIds }
    }
}
