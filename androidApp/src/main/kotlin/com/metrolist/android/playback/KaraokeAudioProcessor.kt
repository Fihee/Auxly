package com.metrolist.android.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.metrolist.shared.karaoke.Pcm16VocalReduction
import java.nio.ByteBuffer

/**
 * Lowers the lead vocal while karaoke is on. It holds back about 100 ms of audio but never adds or drops a frame, so
 * the playback position stays exact.
 */
@OptIn(UnstableApi::class)
internal class KaraokeAudioProcessor(
    private val splice: AutomixSpliceAudioProcessor?,
) : BaseAudioProcessor() {
    private var reduction: Pcm16VocalReduction? = null
    private var samples = ShortArray(0)
    private var holdsAudio = false
    private var songId: String? = null
    private var streamStartSeconds = 0.0
    private var streamFrames = 0L
    private var pendingInput = AudioProcessor.EMPTY_BUFFER
    private var pendingOutput = AudioProcessor.EMPTY_BUFFER
    private val passthrough = PassthroughView()

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        // Bypass formats without a stereo PCM16 signal instead of failing sink configuration.
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (pendingOutput.hasRemaining()) return
        consumePassthrough()
        if (!inputBuffer.hasRemaining()) return
        val reduction = reduction
        val seconds = (splice?.streamStartSeconds ?: streamStartSeconds) + streamFrames.toDouble() / inputAudioFormat.sampleRate
        streamFrames += inputBuffer.remaining() / inputAudioFormat.bytesPerFrame
        if (reduction == null || !reduction.update(songId, seconds)) {
            pendingInput = inputBuffer
            pendingOutput = passthrough.of(inputBuffer)
            return
        }
        val count = inputBuffer.remaining() / 2
        if (samples.size < count) samples = ShortArray(count)
        // Media3 PCM buffers use native byte order, which the short views inherit.
        inputBuffer.asShortBuffer().get(samples, 0, count)
        inputBuffer.position(inputBuffer.limit())
        emit(reduction, reduction.process(samples, count))
        holdsAudio = reduction.isActive
    }

    override fun getOutput(): ByteBuffer {
        if (pendingInput !== AudioProcessor.EMPTY_BUFFER) {
            super.getOutput()
            return pendingOutput
        }
        // The held tail shares the output buffer, so it waits until the previous output was read.
        if (holdsAudio && super.isEnded()) {
            holdsAudio = false
            reduction?.let { emit(it, it.finish()) }
        }
        return super.getOutput()
    }

    override fun isEnded(): Boolean = super.isEnded() && !holdsAudio && !pendingOutput.hasRemaining()

    override fun onQueueEndOfStream() {
        if (!pendingOutput.hasRemaining()) consumePassthrough()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        pendingInput = AudioProcessor.EMPTY_BUFFER
        pendingOutput = AudioProcessor.EMPTY_BUFFER
        holdsAudio = false
        songId = streamMetadata.playbackResource()?.videoId
        streamStartSeconds = streamMetadata.positionOffsetUs / 1_000_000.0
        streamFrames = 0L
        val format = inputAudioFormat
        if (reduction?.sampleRate != format.sampleRate) {
            reduction = if (format.sampleRate > 0) Pcm16VocalReduction(format.sampleRate, format.channelCount) else null
        }
        reduction?.reset()
    }

    override fun onReset() {
        pendingInput = AudioProcessor.EMPTY_BUFFER
        pendingOutput = AudioProcessor.EMPTY_BUFFER
        passthrough.reset()
        holdsAudio = false
        reduction = null
        samples = ShortArray(0)
    }

    private fun consumePassthrough() {
        if (pendingInput === AudioProcessor.EMPTY_BUFFER) return
        pendingInput.position(pendingInput.limit())
        pendingInput = AudioProcessor.EMPTY_BUFFER
        pendingOutput = AudioProcessor.EMPTY_BUFFER
    }

    private fun emit(
        reduction: Pcm16VocalReduction,
        count: Int,
    ) {
        if (count == 0) return
        val output = replaceOutputBuffer(count * 2)
        output.asShortBuffer().put(reduction.output, 0, count)
        output.position(count * 2)
        output.flip()
    }
}
