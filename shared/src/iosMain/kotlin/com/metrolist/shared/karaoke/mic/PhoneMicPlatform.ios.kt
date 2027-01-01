@file:OptIn(ExperimentalForeignApi::class)

package com.metrolist.shared.karaoke.mic

import com.metrolist.shared.settings.PhoneMicSource
import com.metrolist.shared.utils.Logger
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.FloatVar
import kotlinx.cinterop.get
import kotlinx.cinterop.pointed
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import platform.AVFAudio.AVAudioEngine
import platform.AVFAudio.AVAudioEngineConfigurationChangeNotification
import platform.AVFAudio.AVAudioFormat
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionDefaultToSpeaker
import platform.AVFAudio.AVAudioSessionCategoryOptionMixWithOthers
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionModeMeasurement
import platform.AVFAudio.AVAudioSessionPortBuiltInMic
import platform.AVFAudio.AVAudioSessionPortDescription
import platform.AVFAudio.AVAudioSessionPortHeadsetMic
import platform.AVFAudio.AVAudioSessionPortUSBAudio
import platform.AVFAudio.AVAudioSinkNode
import platform.AVFAudio.AVAudioSourceNode
import platform.AVFAudio.IOBufferDuration
import platform.AVFAudio.availableInputs
import platform.AVFAudio.setActive
import platform.AVFAudio.setPreferredIOBufferDuration
import platform.AVFAudio.setPreferredSampleRate
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSQualityOfServiceUserInteractive
import platform.Foundation.NSThread
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.NSEC_PER_SEC
import platform.darwin.dispatch_semaphore_create
import platform.darwin.dispatch_semaphore_signal
import platform.darwin.dispatch_semaphore_wait
import platform.darwin.dispatch_time
import kotlin.concurrent.Volatile

internal actual val canBePhoneMic: Boolean = true

internal actual fun openMicInput(source: PhoneMicSource): MicInput? =
    runCatching { IosMicInput(source) }.onFailure { Logger.w(TAG, "The microphone did not start", it) }.getOrNull()

internal actual fun openVoiceOutput(): VoiceOutput? =
    runCatching { IosVoiceOutput() }.onFailure { Logger.w(TAG, "No speaker for the voice", it) }.getOrNull()

private class IosMicInput(
    source: PhoneMicSource,
) : MicInput {
    private val session = AVAudioSession.sharedInstance()
    private val category = session.category
    private val mode = session.mode
    private val options = session.categoryOptions
    private val bufferDuration = session.IOBufferDuration
    private val voice = VoiceBuffer()
    private val ready = dispatch_semaphore_create(0L)
    private val engine = AVAudioEngine()

    init {
        try {
            check(
                session.setCategory(
                    AVAudioSessionCategoryPlayAndRecord,
                    // Measurement mode leaves the voice unprocessed. Echo cancelling would add delay and cut singing off.
                    mode = AVAudioSessionModeMeasurement,
                    options = AVAudioSessionCategoryOptionMixWithOthers or AVAudioSessionCategoryOptionDefaultToSpeaker,
                    error = null,
                ),
            )
            session.setPreferredSampleRate(MIC_RATE.toDouble(), null)
            session.setPreferredIOBufferDuration(SHORT_BUFFER_SECONDS, null)
            check(session.setActive(true, null))
            session.setPreferredInput(port(source), null)
            val input = engine.inputNode
            val format = input.outputFormatForBus(0u)
            // A Bluetooth headset records at a lower rate and adds too much delay to sing with.
            check(format.sampleRate == MIC_RATE.toDouble() && format.channelCount > 0u)
            val samples = ShortArray(MAX_RENDER_FRAMES)
            val sink =
                AVAudioSinkNode(receiverBlock = { _, frames, buffers ->
                    val source =
                        buffers
                            ?.pointed
                            ?.mBuffers
                            ?.get(0)
                            ?.mData
                            ?.reinterpret<FloatVar>()
                    val count = minOf(frames.toInt(), MAX_RENDER_FRAMES)
                    if (source != null) {
                        for (index in 0 until count) samples[index] = (source[index].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                        voice.push(samples, count)
                        dispatch_semaphore_signal(ready)
                    }
                    0
                })
            engine.attachNode(sink)
            engine.connect(input, sink, null)
            engine.prepare()
            check(engine.startAndReturnError(null))
        } catch (error: IllegalStateException) {
            close()
            throw error
        }
    }

    /** Null lets iOS choose, also when the chosen microphone is not connected. */
    private fun port(source: PhoneMicSource): AVAudioSessionPortDescription? {
        val types =
            when (source) {
                PhoneMicSource.AUTOMATIC -> return null
                PhoneMicSource.BUILT_IN -> listOf(AVAudioSessionPortBuiltInMic)
                PhoneMicSource.HEADSET -> listOf(AVAudioSessionPortHeadsetMic, AVAudioSessionPortUSBAudio)
            }
        return session.availableInputs
            ?.filterIsInstance<AVAudioSessionPortDescription>()
            ?.firstOrNull { it.portType in types }
    }

    override fun read(samples: ShortArray): Boolean {
        while (voice.waiting < MIC_FRAMES) {
            if (dispatch_semaphore_wait(ready, dispatch_time(DISPATCH_TIME_NOW, NSEC_PER_SEC.toLong())) != 0L) return false
        }
        voice.pull(samples, MIC_FRAMES)
        return true
    }

    override fun close() {
        engine.stop()
        session.setPreferredInput(null, null)
        session.setPreferredIOBufferDuration(bufferDuration, null)
        session.setCategory(category, mode = mode, options = options, error = null)
    }
}

private class IosVoiceOutput : VoiceOutput {
    private val session = AVAudioSession.sharedInstance()
    private val bufferDuration = session.IOBufferDuration
    private val buffer = VoiceBuffer()
    private val engine = AVAudioEngine()

    @Volatile override var failed = false
        private set

    override val gaps: Int get() = buffer.gaps

    // The engine stops by itself when the sound output changes, such as after plugging in a speaker.
    private val observer =
        NSNotificationCenter.defaultCenter.addObserverForName(AVAudioEngineConfigurationChangeNotification, engine, null) {
            failed = true
        }

    init {
        try {
            session.setPreferredIOBufferDuration(SHORT_BUFFER_SECONDS, null)
            check(session.setActive(true, null))
            val samples = ShortArray(MAX_RENDER_FRAMES)
            val format = AVAudioFormat(standardFormatWithSampleRate = MIC_RATE.toDouble(), channels = 2u)
            val source =
                AVAudioSourceNode(format, renderBlock = { _, _, frames, output ->
                    val count = minOf(frames.toInt(), MAX_RENDER_FRAMES)
                    buffer.pull(samples, count)
                    output?.pointed?.let { list ->
                        for (channel in 0 until list.mNumberBuffers.toInt()) {
                            val target = list.mBuffers[channel].mData?.reinterpret<FloatVar>() ?: continue
                            for (index in 0 until count) target[index] = samples[index] / 32_768f
                        }
                    }
                    0
                })
            engine.attachNode(source)
            engine.connect(source, engine.mainMixerNode, format)
            engine.prepare()
            check(engine.startAndReturnError(null))
        } catch (error: IllegalStateException) {
            close()
            throw error
        }
    }

    override fun setCushion(frames: Int) {
        buffer.cushion = frames
    }

    override fun push(samples: ShortArray) = buffer.push(samples)

    override fun close() {
        NSNotificationCenter.defaultCenter.removeObserver(observer)
        engine.stop()
        session.setPreferredIOBufferDuration(bufferDuration, null)
    }
}

internal actual fun holdLowLatencyWifi(): () -> Unit = {}

internal actual fun startAudioThread(
    name: String,
    block: () -> Unit,
) {
    val thread = NSThread(block = block)
    thread.name = name
    thread.qualityOfService = NSQualityOfServiceUserInteractive
    thread.start()
}

private const val TAG = "PhoneMic"
private const val SHORT_BUFFER_SECONDS = 0.005
private const val MAX_RENDER_FRAMES = 4_096
