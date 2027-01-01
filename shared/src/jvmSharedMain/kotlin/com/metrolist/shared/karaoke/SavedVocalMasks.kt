package com.metrolist.shared.karaoke

import java.io.File
import java.io.IOException
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream

/** Keeps finished masks under the cache folder [root], so a song that plays again needs no model. */
class SavedVocalMasks(
    root: File,
) : VocalMaskStorage {
    private val directory = File(root, "karaoke-masks")

    override fun read(songId: String): ByteArray? {
        val file = file(songId) ?: return null
        return try {
            InflaterInputStream(file.inputStream()).use { it.readBytes() }.also {
                // Newest, so the trim keeps it.
                file.setLastModified(System.currentTimeMillis())
            }
        } catch (_: IOException) {
            null
        }
    }

    @Synchronized
    override fun write(
        songId: String,
        bytes: ByteArray,
    ) {
        val target = file(songId) ?: return
        directory.mkdirs()
        val temp = File.createTempFile("mask", ".tmp", directory)
        try {
            val deflater = Deflater(Deflater.BEST_SPEED)
            try {
                DeflaterOutputStream(temp.outputStream(), deflater).use { it.write(bytes) }
            } finally {
                deflater.end()
            }
            if (!temp.renameTo(target)) {
                target.delete()
                temp.renameTo(target)
            }
        } finally {
            temp.delete()
        }
        trim()
    }

    fun size(): Long = files().sumOf(File::length)

    /** False when a file could not be deleted. */
    @Synchronized
    fun clear(): Boolean = files().map { it.delete() || !it.exists() }.all { it }

    private fun trim() {
        var size = 0L
        files().sortedByDescending(File::lastModified).forEach {
            size += it.length()
            if (size > MAX_SAVED_MASK_BYTES) it.delete()
        }
    }

    private fun files() = directory.listFiles().orEmpty().filter(File::isFile)

    private fun file(songId: String) = songId.takeIf(::isSavableSongId)?.let { File(directory, it) }
}
