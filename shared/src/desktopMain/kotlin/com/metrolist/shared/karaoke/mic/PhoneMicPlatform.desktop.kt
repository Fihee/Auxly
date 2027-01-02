package com.metrolist.shared.karaoke.mic

import com.metrolist.shared.playback.ffmpeg.LinuxAudioOutput
import com.metrolist.shared.playback.ffmpeg.WindowsAudioScheduling
import com.metrolist.shared.settings.PhoneMicSource
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.Logger
import java.util.concurrent.atomic.AtomicBoolean
import javax.sound.sampled.AudioFormat
import kotlin.concurrent.thread

internal actual val canBePhoneMic: Boolean = false

internal actual fun openMicInput(source: PhoneMicSource): MicInput? = null

internal actual fun openVoiceOutput(): VoiceOutput? =
    runCatching { DesktopVoiceOutput() }.onFailure { Logger.w("PhoneMic", "No speaker for the voice", it) }.getOrNull()

/** 20 ms. Java Sound lines get twice as much from LinuxAudioOutput, and shorter ones stutter. */
private const val OUTPUT_BUFFER_BYTES = MIC_RATE / 50 * 4

private class DesktopVoiceOutput : VoiceOutput {
    private val buffer = VoiceBuffer()
    private val closed = AtomicBoolean()
    private val sink =
        LinuxAudioOutput.open(
            AudioFormat(MIC_RATE.toFloat(), 16, 2, true, false),
            OUTPUT_BUFFER_BYTES,
            Settings.shared.audioOutputDevice.ifEmpty { null },
        )

    @Volatile override var failed = false
        private set

    override val gaps: Int get() = buffer.gaps

    init {
        sink.start()
        startAudioThread("phone-mic-speaker", ::play)
    }

    override fun setCushion(frames: Int) {
        buffer.cushion = frames
    }

    override fun push(samples: ShortArray) = buffer.push(samples)

    override fun close() = closed.set(true)

    private fun play() {
        val voice = ShortArray(MIC_FRAMES)
        val frames = ByteArray(MIC_FRAMES * 4)
        try {
            while (!closed.get()) {
                awaitVoice()
                buffer.pull(voice, MIC_FRAMES)
                for (index in voice.indices) {
                    val low = voice[index].toByte()
                    val high = (voice[index].toInt() shr 8).toByte()
                    frames[index * 4] = low
                    frames[index * 4 + 1] = high
                    frames[index * 4 + 2] = low
                    frames[index * 4 + 3] = high
                }
                var offset = 0
                while (offset < frames.size && !closed.get()) {
                    val written = sink.write(frames, offset, frames.size - offset)
                    if (written <= 0 && !sink.isOpen) {
                        failed = true
                        return
                    }
                    // PipeWire returns at once when it is full. Java Sound waits by itself.
                    if (written == 0) Thread.sleep(1)
                    offset += written
                }
            }
        } catch (error: Exception) {
            Logger.w("PhoneMic", "The voice output stopped", error)
            failed = true
        } finally {
            sink.close()
        }
    }

    /**
     * The line takes its sound in bursts, so the voice often runs out while the line still holds plenty. Silence for a late
     * packet would be heard although there is time to wait for it.
     */
    private fun awaitVoice() {
        while (buffer.waiting < MIC_FRAMES && sink.bufferSize - sink.available() > sink.bufferSize / 2 && !closed.get()) {
            Thread.sleep(1)
        }
    }
}

internal actual fun holdLowLatencyWifi(): () -> Unit = {}

internal actual fun startAudioThread(
    name: String,
    block: () -> Unit,
) {
    val _ =
        thread(name = name, isDaemon = true, priority = Thread.MAX_PRIORITY) {
            WindowsAudioScheduling.prioritizeCurrentThread()
            block()
        }
}
