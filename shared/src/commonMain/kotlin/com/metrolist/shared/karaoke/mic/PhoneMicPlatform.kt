package com.metrolist.shared.karaoke.mic

import com.metrolist.shared.settings.PhoneMicSource

/** Whether this device can send its microphone to another one. Every device can be the speaker. */
internal expect val canBePhoneMic: Boolean

internal interface MicInput {
    /** Waits for the next [MIC_FRAMES] mono samples. False when the microphone stopped. */
    fun read(samples: ShortArray): Boolean

    fun close()
}

/** Plays the voice next to the song, with as little delay as the device allows. */
internal interface VoiceOutput {
    /** How often the speaker ran out of voice. */
    val gaps: Int

    /** The sound device went away, so this output stays silent. */
    val failed: Boolean

    /** Sets how many frames wait ahead of the speaker to hide uneven Wi-Fi. */
    fun setCushion(frames: Int)

    fun push(samples: ShortArray)

    fun close()
}

/** Null when the device has no usable microphone. */
internal expect fun openMicInput(source: PhoneMicSource): MicInput?

/** Null when the device has no usable speaker. */
internal expect fun openVoiceOutput(): VoiceOutput?

internal class Datagram(
    val size: Int,
    val address: String,
    val port: Int,
)

/** An IPv4 UDP socket on a free port. Throws when the network refuses it. */
internal expect class UdpSocket() {
    val port: Int

    fun send(
        data: ByteArray,
        address: String,
        port: Int,
    )

    /** Waits about a quarter of a second. Null when nothing arrived. */
    fun receive(buffer: ByteArray): Datagram?

    fun close()
}

/** Keeps Wi-Fi from sleeping between packets until the returned function runs. */
internal expect fun holdLowLatencyWifi(): () -> Unit

internal expect fun startAudioThread(
    name: String,
    block: () -> Unit,
)
