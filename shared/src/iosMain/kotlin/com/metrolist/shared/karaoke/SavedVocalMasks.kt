@file:OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)

package com.metrolist.shared.karaoke

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.usePinned
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileModificationDate
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile

/** Keeps finished masks in the caches folder, so a song that plays again needs no model. */
internal object SavedVocalMasks : VocalMaskStorage {
    private val files get() = NSFileManager.defaultManager
    private val directory =
        NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).first() as String + "/karaoke-masks"

    override fun read(songId: String): ByteArray? {
        if (!isSavableSongId(songId)) return null
        val path = "$directory/$songId"
        val data = files.contentsAtPath(path) ?: return null
        // Newest, so the trim keeps it.
        files.setAttributes(mapOf<Any?, Any?>(NSFileModificationDate to NSDate()), ofItemAtPath = path, error = null)
        return data.bytes?.readBytes(data.length.toInt())
    }

    override fun write(
        songId: String,
        bytes: ByteArray,
    ) {
        if (!isSavableSongId(songId)) return
        files.createDirectoryAtPath(directory, withIntermediateDirectories = true, attributes = null, error = null)
        bytes.usePinned {
            NSData.create(it.addressOf(0), bytes.size.toULong()).writeToFile("$directory/$songId", atomically = true)
        }
        trim()
    }

    private fun trim() {
        var size = 0L
        files
            .contentsOfDirectoryAtPath(directory, error = null)
            .orEmpty()
            .map { "$directory/$it" }
            .map { path ->
                val attributes = files.attributesOfItemAtPath(path, error = null)
                Triple(
                    path,
                    (attributes?.get(NSFileModificationDate) as? NSDate)?.timeIntervalSince1970 ?: 0.0,
                    (attributes?.get(NSFileSize) as? NSNumber)?.longLongValue ?: 0L,
                )
            }.sortedByDescending { it.second }
            .forEach { (path, _, length) ->
                size += length
                if (size > MAX_SAVED_MASK_BYTES) files.removeItemAtPath(path, error = null)
            }
    }
}
