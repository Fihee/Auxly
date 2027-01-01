package com.metrolist.android.ui.player

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.media.MediaRouter2
import android.os.Build
import android.provider.Settings
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.metrolist.shared.ui.player.DeviceVolume
import timber.log.Timber
import kotlin.math.roundToInt

private class AndroidDeviceVolume(
    private val audioManager: AudioManager,
) : DeviceVolume {
    private val maxSteps = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

    override var level by mutableFloatStateOf(readLevel())
        private set

    override fun changeLevel(level: Float) {
        val step = (level.coerceIn(0f, 1f) * maxSteps).roundToInt()
        if (step == audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) return
        try {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
        } catch (error: SecurityException) {
            Timber.w(error, "Do Not Disturb blocked the volume change")
        }
        refresh()
    }

    fun refresh() {
        level = readLevel()
    }

    private fun readLevel(): Float = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxSteps
}

/** Null on devices with a fixed volume, such as some TVs and docks. */
@Composable
internal fun rememberAndroidDeviceVolume(): DeviceVolume? {
    val context = LocalContext.current
    val volume =
        remember(context) {
            context.getSystemService(AudioManager::class.java)?.takeUnless { it.isVolumeFixed }?.let(::AndroidDeviceVolume)
        } ?: return null
    DisposableEffect(context, volume) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) = volume.refresh()
            }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(VOLUME_CHANGED_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)
        volume.refresh()
        onDispose { context.unregisterReceiver(receiver) }
    }
    return volume
}

// Android 11 introduced the system's output list. Older versions keep the app's own cast list.
@get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.R)
internal val supportsOutputPicker: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

@RequiresApi(Build.VERSION_CODES.R)
internal fun openOutputPicker(context: Context) {
    when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
            if (!MediaRouter2.getInstance(context).showSystemOutputSwitcher()) openVolumePanel(context)
        }

        // Android 12 and 13 open the same list only through this broadcast, which androidx.mediarouter uses too.
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val intent =
                Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG")
                    .setPackage("com.android.systemui")
                    .putExtra("package_name", context.packageName)
            if (context.packageManager.queryBroadcastReceivers(intent, 0).isEmpty()) {
                openVolumePanel(context)
            } else {
                context.sendBroadcast(intent)
            }
        }

        else -> {
            val intent =
                Intent("com.android.settings.panel.action.MEDIA_OUTPUT")
                    .putExtra("com.android.settings.panel.extra.PACKAGE_NAME", context.packageName)
            if (!start(context, intent)) openVolumePanel(context)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.R)
private fun openVolumePanel(context: Context) {
    start(context, Intent(Settings.Panel.ACTION_VOLUME))
}

private fun start(
    context: Context,
    intent: Intent,
): Boolean =
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (error: ActivityNotFoundException) {
        Timber.w(error, "No sound output panel")
        false
    }

// Hidden in the SDK, but sent since the first Android version for every volume change.
private const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
