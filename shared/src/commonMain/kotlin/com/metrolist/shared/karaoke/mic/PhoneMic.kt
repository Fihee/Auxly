package com.metrolist.shared.karaoke.mic

import com.metrolist.shared.deviceconnect.DeviceCrypto
import com.metrolist.shared.deviceconnect.buildLocalDeviceInfo
import com.metrolist.shared.deviceconnect.getLocalIpV4Addresses
import com.metrolist.shared.deviceconnect.jamAddresses
import com.metrolist.shared.karaoke.Karaoke
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.concurrent.Volatile
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

enum class PhoneMicRole { NONE, SPEAKER, MICROPHONE }

enum class PhoneMicError { INVALID_LINK, NO_NETWORK, NO_MICROPHONE, NO_SPEAKER, UNREACHABLE, BUSY, ENDED }

data class PhoneMicState(
    val role: PhoneMicRole = PhoneMicRole.NONE,
    /** What the speaker's QR code holds. Blank on the phone. */
    val link: String = "",
    /** The device on the other end, or null while none is connected. */
    val connectedTo: String? = null,
    val muted: Boolean = false,
    /** True while the phone measures [delayMs]. */
    val measuring: Boolean = false,
    /** From the singer's mouth to the speaker, or null while nobody has heard the test tone. */
    val delayMs: Int? = null,
    val error: PhoneMicError? = null,
)

/** Uses one phone as the karaoke microphone of another device on the same network. */
object PhoneMic {
    private val current = MutableStateFlow(PhoneMicState())
    val state: StateFlow<PhoneMicState> = current.asStateFlow()

    /** What the phone does to the voice before sending it. */
    internal val sound: VoiceSound
        get() =
            with(Settings.shared) {
                VoiceSound(
                    volume = phoneMicVolume.coerceIn(0f, MAX_VOLUME),
                    echo = phoneMicEcho.coerceIn(0f, 1f),
                    reverb = phoneMicReverb.coerceIn(0f, 1f),
                    bass = phoneMicBass.coerceIn(-MAX_TONE, MAX_TONE),
                    treble = phoneMicTreble.coerceIn(-MAX_TONE, MAX_TONE),
                )
            }

    @Volatile private var session: MicSession? = null

    /** Plays the voice of the phone that scans this device's code. */
    fun startSpeaker() {
        if (session?.running == true && current.value.role == PhoneMicRole.SPEAKER) return
        stop()
        val addresses = jamAddresses(getLocalIpV4Addresses().toSet())
        if (addresses.isEmpty()) return fail(PhoneMicError.NO_NETWORK)
        val socket = openSocket() ?: return fail(PhoneMicError.NO_NETWORK)
        val invite = PhoneMicInvite(socket.port, addresses, DeviceCrypto.secureRandomBytes(MIC_SECRET_BYTES))
        current.value = PhoneMicState(PhoneMicRole.SPEAKER, link = invite.toLink())
        start(
            SpeakerSession(socket, invite.secret, buildLocalDeviceInfo().deviceName, ::openVoiceOutput) { name ->
                current.update { it.copy(connectedTo = name) }
                if (name != null) Karaoke.enabled = true
            },
        )
    }

    /** Sends this phone's microphone to the speaker behind [link]. The app needs the microphone permission first. */
    fun startMicrophone(link: String) {
        stop()
        val invite = PhoneMicInvite.parse(link) ?: return fail(PhoneMicError.INVALID_LINK)
        val socket = openSocket() ?: return fail(PhoneMicError.NO_NETWORK)
        current.value = PhoneMicState(PhoneMicRole.MICROPHONE)
        start(
            MicrophoneSession(
                socket,
                invite,
                buildLocalDeviceInfo().deviceName,
                { openMicInput(Settings.shared.phoneMicSource) },
                sound = { if (current.value.muted) null else sound },
                onMeasured = { delay -> current.update { it.copy(measuring = false, delayMs = delay) } },
            ) { name -> current.update { it.copy(connectedTo = name, measuring = true) } },
        )
    }

    /** Plays a short tone on the speaker and times how long the phone takes to hear it. */
    fun measureDelay() {
        val microphone = session as? MicrophoneSession ?: return
        current.update { it.copy(measuring = true) }
        microphone.measureDelay()
    }

    fun setMuted(muted: Boolean) = current.update { it.copy(muted = muted) }

    fun stop() {
        session?.stop()
        session = null
        current.value = PhoneMicState()
    }

    private fun openSocket(): UdpSocket? =
        runCatching { UdpSocket() }.onFailure { Logger.w(TAG, "Phone microphone has no network", it) }.getOrNull()

    private fun start(next: MicSession) {
        session = next
        next.start { error -> if (session === next) fail(error) }
    }

    private fun fail(error: PhoneMicError) {
        session = null
        current.value = PhoneMicState(error = error)
    }

    const val MAX_VOLUME = 2f

    /** In decibels, for bass and treble. */
    const val MAX_TONE = 12f
}

internal abstract class MicSession(
    protected val socket: UdpSocket,
) {
    @Volatile var running = true
        private set

    fun start(onFailed: (PhoneMicError) -> Unit) =
        startAudioThread("phone-mic-network") {
            val releaseWifi = holdLowLatencyWifi()
            val error =
                try {
                    run()
                } catch (error: Exception) {
                    Logger.w(TAG, "Phone microphone stopped", error)
                    if (running) PhoneMicError.ENDED else null
                } finally {
                    releaseWifi()
                    socket.close()
                }
            val wanted = running
            running = false
            if (wanted && error != null) onFailed(error)
        }

    fun stop() {
        running = false
    }

    /** Runs until [running] ends. Returns why it gave up before that. */
    protected abstract fun run(): PhoneMicError?
}

internal class SpeakerSession(
    socket: UdpSocket,
    private val secret: ByteArray,
    private val name: String,
    private val openOutput: () -> VoiceOutput?,
    private val onConnected: (String?) -> Unit,
) : MicSession(socket) {
    private class Phone(
        val cipher: MicCipher,
    ) {
        var address = ""
        var port = 0
        var heard: TimeMark = TimeSource.Monotonic.markNow()
        var hello = -1L
        var nextVoice = -1L
        var lastVoice: TimeMark = TimeSource.Monotonic.markNow()
        var knownGaps = 0
        var lastGap: TimeMark? = null
        var steady: TimeMark = TimeSource.Monotonic.markNow()
    }

    private val usedSalts = mutableListOf<ByteArray>()
    private var phone: Phone? = null
    private var output: VoiceOutput? = null
    private var cushion = MIN_CUSHION
    private var status = 0L

    override fun run(): PhoneMicError? {
        val buffer = ByteArray(MAX_PACKET_BYTES)
        try {
            while (running) {
                val datagram = socket.receive(buffer)
                phone?.let { if (it.heard.elapsedNow() > SILENCE_LIMIT) disconnect() }
                if (datagram == null) continue
                val error = handle(buffer, datagram)
                if (error != null) return error
            }
            phone?.let { send(it.cipher, MicPacketType.HOST_BYE, it.address, it.port) }
            return null
        } finally {
            output?.close()
        }
    }

    private fun handle(
        data: ByteArray,
        from: Datagram,
    ): PhoneMicError? {
        val salt = MicCipher.saltOf(data, from.size) ?: return null
        val known = phone?.takeIf { it.cipher.salt.contentEquals(salt) }
        if (known == null) {
            // A recorded connection must not open again.
            if (data[0].toInt() != MicPacketType.HELLO.ordinal || usedSalts.any { it.contentEquals(salt) }) return null
            val cipher = MicCipher(secret, salt)
            val hello = cipher.open(data, from.size) ?: return null
            if (phone != null) {
                send(cipher, MicPacketType.REFUSED, from.address, from.port)
                return null
            }
            usedSalts += salt
            output = openOutput() ?: return PhoneMicError.NO_SPEAKER
            cushion = MIN_CUSHION
            output?.setCushion(cushion)
            val joined = Phone(cipher)
            phone = joined
            greet(joined, hello, from)
            onConnected(hello.content.decodeToString())
            return null
        }
        val packet = known.cipher.open(data, from.size) ?: return null
        when (packet.type) {
            MicPacketType.HELLO -> {
                if (packet.counter > known.hello) greet(known, packet, from)
            }

            MicPacketType.VOICE -> {
                if (packet.content.size == MIC_FRAMES * 2) play(known, packet)
            }

            MicPacketType.BYE -> {
                disconnect()
            }

            else -> {}
        }
        return if (output?.failed == true && !reopen()) PhoneMicError.NO_SPEAKER else null
    }

    private fun greet(
        phone: Phone,
        hello: MicPacket,
        from: Datagram,
    ) {
        phone.hello = hello.counter
        phone.heard = TimeSource.Monotonic.markNow()
        phone.address = from.address
        phone.port = from.port
        send(phone.cipher, MicPacketType.STATUS, from.address, from.port)
    }

    private fun play(
        phone: Phone,
        packet: MicPacket,
    ) {
        val output = output ?: return
        val now = TimeSource.Monotonic.markNow()
        phone.heard = now
        if (packet.counter < phone.nextVoice) return
        val lost = if (phone.nextVoice < 0) 0 else packet.counter - phone.nextVoice
        phone.nextVoice = packet.counter + 1
        if (lost in 1..MAX_FILLED_PACKETS) repeat(lost.toInt()) { output.push(SILENCE) }
        output.push(
            ShortArray(MIC_FRAMES) {
                ((packet.content[it * 2].toInt() and 0xff) or (packet.content[it * 2 + 1].toInt() shl 8)).toShort()
            },
        )
        val gaps = output.gaps
        val paused = phone.lastVoice.elapsedNow() > VOICE_PAUSE
        phone.lastVoice = now
        if (gaps == phone.knownGaps) {
            if (cushion > MIN_CUSHION && phone.steady.elapsedNow() > STEADY_TIME) {
                cushion -= MIC_FRAMES
                output.setCushion(cushion)
                phone.steady = now
            }
            return
        }
        phone.knownGaps = gaps
        phone.steady = now
        // A muted phone also leaves a gap. Only repeated gaps mean that the Wi-Fi needs a longer cushion.
        if (paused) return
        if (phone.lastGap?.let { it.elapsedNow() < GAP_MEMORY } == true && cushion < MAX_CUSHION) {
            cushion += MIC_FRAMES
            output.setCushion(cushion)
        }
        phone.lastGap = now
    }

    private fun reopen(): Boolean {
        output?.close()
        output = openOutput()
        output?.setCushion(cushion)
        phone?.knownGaps = 0
        return output != null
    }

    private fun disconnect() {
        phone = null
        output?.close()
        output = null
        onConnected(null)
    }

    private fun send(
        cipher: MicCipher,
        type: MicPacketType,
        address: String,
        port: Int,
    ) = socket.trySend(cipher.seal(type, status++, name.encodeToByteArray()), address, port)
}

internal class MicrophoneSession(
    socket: UdpSocket,
    private val invite: PhoneMicInvite,
    private val name: String,
    private val openInput: () -> MicInput?,
    /** Null while the singer is muted. */
    private val sound: () -> VoiceSound?,
    private val onMeasured: (Int?) -> Unit,
    private val onConnected: (String?) -> Unit,
) : MicSession(socket) {
    private val cipher = MicCipher(invite.secret, DeviceCrypto.secureRandomBytes(MIC_SALT_BYTES))

    /** The address that answered. Voice goes nowhere before that. */
    @Volatile private var speaker: String? = null

    @Volatile private var microphoneFailed = false

    /** The tone also tells the singer that the microphone works, so every connection starts with it. */
    @Volatile private var measureNext = true

    fun measureDelay() {
        measureNext = true
    }

    override fun run(): PhoneMicError? {
        val buffer = ByteArray(MAX_PACKET_BYTES)
        var hello = 0L
        var lastHello: TimeMark? = null
        var heard: TimeMark = TimeSource.Monotonic.markNow()
        var lastStatus = -1L
        var refused = false
        while (running) {
            if (microphoneFailed) return bye(PhoneMicError.NO_MICROPHONE)
            if (lastHello == null || lastHello.elapsedNow() > HELLO_INTERVAL) {
                lastHello = TimeSource.Monotonic.markNow()
                val packet = cipher.seal(MicPacketType.HELLO, hello++, name.encodeToByteArray())
                (speaker?.let(::listOf) ?: invite.addresses).forEach { socket.trySend(packet, it, invite.port) }
            }
            val packet = socket.receive(buffer)?.let { from -> cipher.open(buffer, from.size)?.let { from to it } }
            if (packet != null && packet.second.counter > lastStatus) {
                val (from, reply) = packet
                when (reply.type) {
                    MicPacketType.STATUS -> {
                        lastStatus = reply.counter
                        heard = TimeSource.Monotonic.markNow()
                        if (speaker == null) {
                            speaker = from.address
                            onConnected(reply.content.decodeToString())
                            startAudioThread("phone-mic-capture", ::capture)
                        }
                    }

                    MicPacketType.REFUSED -> {
                        refused = true
                    }

                    MicPacketType.HOST_BYE -> {
                        return PhoneMicError.ENDED
                    }

                    else -> {}
                }
            }
            if (heard.elapsedNow() > if (speaker == null) CONNECT_LIMIT else LOST_LIMIT) {
                return when {
                    speaker != null -> PhoneMicError.ENDED
                    refused -> PhoneMicError.BUSY
                    else -> PhoneMicError.UNREACHABLE
                }
            }
        }
        return bye(null)
    }

    private fun bye(error: PhoneMicError?): PhoneMicError? {
        speaker?.let { socket.trySend(cipher.seal(MicPacketType.BYE, 0, ByteArray(0)), it, invite.port) }
        return error
    }

    private fun capture() {
        val input = openInput()
        if (input == null) {
            microphoneFailed = true
            return
        }
        val samples = ShortArray(MIC_FRAMES)
        val content = ByteArray(MIC_FRAMES * 2)
        val effects = VoiceEffects()
        var counter = 0L
        var meter: DelayMeter? = null
        try {
            while (running) {
                if (!input.read(samples)) {
                    microphoneFailed = true
                    return
                }
                val address = speaker ?: continue
                if (measureNext) {
                    measureNext = false
                    meter = DelayMeter()
                }
                val measuring = meter
                if (measuring == null) {
                    effects.apply(samples, sound() ?: continue)
                } else if (measuring.next(samples)) {
                    meter = null
                    startAudioThread("phone-mic-delay") { onMeasured(measuring.result()) }
                }
                for (index in samples.indices) {
                    val value = samples[index].toInt()
                    content[index * 2] = value.toByte()
                    content[index * 2 + 1] = (value shr 8).toByte()
                }
                socket.trySend(cipher.seal(MicPacketType.VOICE, counter++, content), address, invite.port)
            }
        } finally {
            input.close()
        }
    }
}

/** A lost packet is normal. The silence limits notice a connection that is gone. */
private fun UdpSocket.trySend(
    data: ByteArray,
    address: String,
    port: Int,
) {
    val _ = runCatching { send(data, address, port) }
}

private const val TAG = "PhoneMic"
private const val MAX_PACKET_BYTES = 1_024
private const val MIN_CUSHION = 2 * MIC_FRAMES
private const val MAX_CUSHION = 12 * MIC_FRAMES
private const val MAX_FILLED_PACKETS = 20L
private val SILENCE = ShortArray(MIC_FRAMES)
private val HELLO_INTERVAL: Duration = 500.milliseconds
private val SILENCE_LIMIT: Duration = 3.seconds
private val LOST_LIMIT: Duration = 5.seconds
private val CONNECT_LIMIT: Duration = 8.seconds
private val VOICE_PAUSE: Duration = 300.milliseconds
private val GAP_MEMORY: Duration = 10.seconds
private val STEADY_TIME: Duration = 60.seconds
