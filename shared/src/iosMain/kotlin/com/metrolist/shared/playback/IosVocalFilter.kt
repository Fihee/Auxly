@file:OptIn(ExperimentalForeignApi::class)

package com.metrolist.shared.playback

import com.metrolist.shared.karaoke.PulledVocalReduction
import com.metrolist.shared.karaoke.StereoSource
import com.metrolist.shared.karaoke.VocalMasks
import kotlinx.cinterop.Arena
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.FloatVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.get
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readValue
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.value
import platform.CoreAudioTypes.AudioBuffer
import platform.CoreAudioTypes.AudioBufferList
import platform.CoreAudioTypes.AudioStreamBasicDescription
import platform.CoreAudioTypes.kAudioFormatFlagIsNonInterleaved
import platform.CoreMedia.CMItemCountVar
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeRange
import platform.MediaToolbox.MTAudioProcessingTapFlagsVar
import platform.MediaToolbox.MTAudioProcessingTapGetSourceAudio
import platform.MediaToolbox.MTAudioProcessingTapRef
import platform.MediaToolbox.kMTAudioProcessingTapFlag_EndOfStream
import platform.MediaToolbox.kMTAudioProcessingTapFlag_StartOfStream

private const val CHANNELS = 2

/** Lowers the lead vocal of a stereo Float32 tap. Runs only on the tap's processing thread. */
internal class IosVocalFilter(
    format: AudioStreamBasicDescription,
    private val maxFrames: Int,
    private val songId: String?,
    private val songOffsetMs: Long,
) : StereoSource {
    private val arena = Arena()
    private val planar = format.mFormatFlags and kAudioFormatFlagIsNonInterleaved != 0u
    private val bufferCount = if (planar) CHANNELS else 1
    private val bufferChannels = CHANNELS / bufferCount
    private val reduction = PulledVocalReduction(format.mSampleRate.toInt(), maxFrames)
    private val samples = FloatArray(maxFrames * CHANNELS)
    private val outputData = List(bufferCount) { arena.allocArray<FloatVar>(maxFrames * bufferChannels) }
    private val sourceBuffers =
        arena
            .allocArray<ByteVar>(
                sizeOf<AudioBufferList>() + sizeOf<AudioBuffer>() * (bufferCount - 1),
            ).reinterpret<AudioBufferList>()
    private val sourceCount = arena.alloc<CMItemCountVar>()
    private val sourceRange = arena.alloc<CMTimeRange>()
    private val sourceFlags = arena.alloc<MTAudioProcessingTapFlagsVar>()
    private var tap: MTAudioProcessingTapRef? = null
    private var readFlags = 0u
    private var failure = 0

    override val started: Boolean get() = sourceFlags.value and kMTAudioProcessingTapFlag_StartOfStream != 0u
    override val ended: Boolean get() = sourceFlags.value and kMTAudioProcessingTapFlag_EndOfStream != 0u

    override var position = 0.0
        private set

    fun update(amount: Float): Boolean = reduction.update(amount)

    fun reset() = reduction.reset()

    fun close() = arena.clear()

    fun read(
        tap: MTAudioProcessingTapRef?,
        frames: Int,
        buffers: CPointer<AudioBufferList>,
        framesOut: CPointer<CMItemCountVar>,
        flagsOut: CPointer<MTAudioProcessingTapFlagsVar>,
    ): Int {
        if (frames !in 1..maxFrames || buffers.pointed.mNumberBuffers.toInt() != bufferCount) return -50
        this.tap = tap
        readFlags = 0u
        reduction.mask = VocalMasks.find(songId)
        val produced = reduction.read(samples, frames, this)
        if (produced < 0) return failure
        repeat(bufferCount) { index ->
            val target = outputData[index]
            if (planar) {
                for (frame in 0 until produced) target[frame] = samples[frame * CHANNELS + index]
            } else {
                for (i in 0 until produced * CHANNELS) target[i] = samples[i]
            }
            buffers.pointed.mBuffers[index].apply {
                mNumberChannels = bufferChannels.toUInt()
                mData = target
                mDataByteSize = (produced * bufferChannels * Float.SIZE_BYTES).toUInt()
            }
        }
        framesOut.pointed.value = produced.toLong()
        // The source ends before the frames that were read ahead have played.
        val flags = readFlags and kMTAudioProcessingTapFlag_EndOfStream.inv()
        flagsOut.pointed.value = if (reduction.ended) flags or kMTAudioProcessingTapFlag_EndOfStream else flags
        return 0
    }

    override fun read(
        samples: FloatArray,
        frames: Int,
    ): Int {
        sourceCount.value = 0L
        sourceFlags.value = 0u
        sourceBuffers.pointed.mNumberBuffers = bufferCount.toUInt()
        repeat(bufferCount) { index ->
            sourceBuffers.pointed.mBuffers[index].apply {
                mNumberChannels = bufferChannels.toUInt()
                mDataByteSize = (frames * bufferChannels * Float.SIZE_BYTES).toUInt()
                mData = null
            }
        }
        val status =
            MTAudioProcessingTapGetSourceAudio(tap, frames.toLong(), sourceBuffers, sourceFlags.ptr, sourceRange.ptr, sourceCount.ptr)
        if (status != 0) return fail(status)
        val received = sourceCount.value
        if (received !in 0L..frames.toLong()) return fail(-50)
        position = (CMTimeGetSeconds(sourceRange.start.readValue()) + songOffsetMs / 1000.0).takeIf { it.isFinite() } ?: position
        readFlags = readFlags or sourceFlags.value
        if (received == 0L) return 0
        val count = received.toInt()
        repeat(bufferCount) { index ->
            val source = sourceBuffers.pointed.mBuffers[index]
            val data = source.mData?.reinterpret<FloatVar>() ?: return fail(-50)
            if (source.mDataByteSize.toLong() < count.toLong() * bufferChannels * Float.SIZE_BYTES) return fail(-50)
            if (planar) {
                for (frame in 0 until count) samples[frame * CHANNELS + index] = data[frame]
            } else {
                for (i in 0 until count * CHANNELS) samples[i] = data[i]
            }
        }
        return count
    }

    private fun fail(status: Int): Int {
        failure = status
        return -1
    }
}
