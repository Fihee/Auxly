package com.metrolist.shared.karaoke.mic

import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Process
import com.metrolist.opus.VoiceStream
import com.metrolist.shared.settings.PhoneMicSource
import com.metrolist.shared.youtube.playback.AndroidContextProvider
import kotlin.concurrent.thread

internal actual val canBePhoneMic: Boolean
    get() =
        VoiceStream.isAvailable() &&
            AndroidContextProvider.applicationContext.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)

internal actual fun openMicInput(source: PhoneMicSource): MicInput? {
    val stream = VoiceStream.openInput(deviceId(source)) ?: return null
    return object : MicInput {
        override fun read(samples: ShortArray): Boolean = stream.read(samples)

        override fun close() = stream.close()
    }
}

/** 0 lets Android choose, also when the chosen microphone is not connected. */
private fun deviceId(source: PhoneMicSource): Int {
    val types =
        when (source) {
            PhoneMicSource.AUTOMATIC -> return 0
            PhoneMicSource.BUILT_IN -> setOf(AudioDeviceInfo.TYPE_BUILTIN_MIC)
            PhoneMicSource.HEADSET -> HEADSET_TYPES
        }
    val audio = AndroidContextProvider.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    return audio.getDevices(AudioManager.GET_DEVICES_INPUTS).firstOrNull { it.type in types }?.id ?: 0
}

private val HEADSET_TYPES =
    setOf(AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE)

internal actual fun openVoiceOutput(): VoiceOutput? {
    val stream = VoiceStream.openOutput() ?: return null
    return object : VoiceOutput {
        override val gaps: Int get() = stream.gaps()
        override val failed: Boolean get() = stream.hasFailed()

        override fun setCushion(frames: Int) = stream.setCushion(frames)

        override fun push(samples: ShortArray) = stream.push(samples)

        override fun close() = stream.close()
    }
}

internal actual fun holdLowLatencyWifi(): () -> Unit {
    val wifi = AndroidContextProvider.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return {}

    @Suppress("DEPRECATION")
    val mode = if (Build.VERSION.SDK_INT >= 29) WifiManager.WIFI_MODE_FULL_LOW_LATENCY else WifiManager.WIFI_MODE_FULL_HIGH_PERF
    val lock = wifi.createWifiLock(mode, "Auxly:PhoneMic")
    lock.acquire()
    return lock::release
}

internal actual fun startAudioThread(
    name: String,
    block: () -> Unit,
) {
    val _ =
        thread(name = name, isDaemon = true) {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            block()
        }
}
