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

    /** Where the song ends, or [Long.MAX_VALUE] until the decoder got there. */
    @Volatile internal var endFrame = Long.MAX_VALUE

    fun has(piece: Int): Boolean = pieces.getOrNull(piece) != null

    internal val pieceCount: Int get() = pieces.count { it != null }

    /** True when no part of the song needs the model any more. */
    internal val isComplete: Boolean
        get() = endFrame != Long.MAX_VALUE && (0..((endFrame - 1) / PIECE_FRAMES).toInt()).all(::has)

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
            for (bin in firstBin(band) until firstBin(band + 1)) target[bin] = share
        }
        return true
    }

    /** The ready pieces with 16 steps per share, which cannot be told apart from the original. */
    internal fun encode(): ByteArray {
        val current = pieces
        val header = HEADER_BYTES + current.size
        val bytes = ByteArray(header + current.count { it != null } * SAVED_PIECE_BYTES)
        bytes.putLong(0, FORMAT)
        bytes.putLong(8, sampleRate.toLong())
        bytes.putLong(16, endFrame)
        var position = header
        current.forEachIndexed { piece, shares ->
            if (shares == null) return@forEachIndexed
            bytes[HEADER_BYTES + piece] = 1
            for (i in shares.indices) {
                val step = ((shares[i].toInt() and 0xff) * 15 + 127) / 255
                val at = position + i / 2
                bytes[at] = (bytes[at].toInt() or (step shl (i % 2 * 4))).toByte()
            }
            position += SAVED_PIECE_BYTES
        }
        return bytes
    }

    internal companion object {
        // Change it with the model or the bands, so that masks saved by an older version are not used.
        private const val FORMAT = 0x41554D41534B0003L
        private const val HEADER_BYTES = 24

        /** Null when [bytes] are not a mask of this version. */
        fun decode(bytes: ByteArray): VocalMask? {
            if (bytes.size < HEADER_BYTES || bytes.getLong(0) != FORMAT) return null
            val sampleRate = bytes.getLong(8).toInt()
            val endFrame = bytes.getLong(16)
            if (sampleRate !in 8_000..384_000 || endFrame <= 0L) return null
            // Every piece takes one byte of the list, and the ready ones their shares too.
            var count = 0
            var end = HEADER_BYTES
            while (end < bytes.size) {
                end += 1 + bytes[HEADER_BYTES + count] * SAVED_PIECE_BYTES
                count++
            }
            if (end != bytes.size) return null
            val mask = VocalMask(sampleRate)
            mask.endFrame = endFrame
            var position = HEADER_BYTES + count
            val pieces = arrayOfNulls<ByteArray>(count)
            for (piece in 0 until count) {
                if (bytes[HEADER_BYTES + piece].toInt() == 0) continue
                pieces[piece] =
                    ByteArray(PIECE_ROWS * BANDS) { i ->
                        (((bytes[position + i / 2].toInt() shr (i % 2 * 4)) and 15) * 17).toByte()
                    }
                position += SAVED_PIECE_BYTES
            }
            mask.pieces = pieces
            return mask
        }

        /** The transform the rows were measured with. */
        const val TRANSFORM = 4096
        const val ROW_FRAMES = 1024
        const val PIECE_ROWS = 121
        const val PIECE_FRAMES = PIECE_ROWS * ROW_FRAMES

        // Above about 5.5 kHz, four bins share a value without a measurable loss. The last bands are what the model
        // does not hear, see HighNotes.
        private const val NARROW_BANDS = 512
        private const val WIDE_BAND_BINS = 4
        private const val WIDE_BANDS = 20
        private const val HIGH_BANDS = 8
        private const val HIGH_BAND_BINS = 102
        const val BANDS = NARROW_BANDS + WIDE_BANDS + HIGH_BANDS
        const val HEARD_BINS = NARROW_BANDS + WIDE_BANDS * WIDE_BAND_BINS
        const val BINS = HEARD_BINS + HIGH_BANDS * HIGH_BAND_BINS
        private const val SAVED_PIECE_BYTES = (PIECE_ROWS * BANDS + 1) / 2

        fun firstBin(band: Int): Int =
            when {
                band <= NARROW_BANDS -> band
                band <= NARROW_BANDS + WIDE_BANDS -> NARROW_BANDS + (band - NARROW_BANDS) * WIDE_BAND_BINS
                else -> HEARD_BINS + (band - NARROW_BANDS - WIDE_BANDS) * HIGH_BAND_BINS
            }
    }
}

/** Keeps finished masks between plays. */
interface VocalMaskStorage {
    fun read(songId: String): ByteArray?

    fun write(
        songId: String,
        bytes: ByteArray,
    )
}

/** About six hours of songs. The system can free it at any time. */
internal const val MAX_SAVED_MASK_BYTES = 150_000_000L

// The ID becomes a file name.
internal fun isSavableSongId(songId: String): Boolean =
    songId.length in 1..100 && songId.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' || it == '_' }

private fun ByteArray.putLong(
    at: Int,
    value: Long,
) {
    for (i in 0 until 8) this[at + i] = (value ushr (8 * i)).toByte()
}

private fun ByteArray.getLong(at: Int): Long = (0 until 8).fold(0L) { value, i -> value or ((this[at + i].toLong() and 0xff) shl (8 * i)) }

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

    /** Frees every other song, at about 1.4 MB per minute of music. */
    internal fun retain(songIds: Collection<String>) {
        masks = masks.filterKeys { it in songIds }
    }
}
