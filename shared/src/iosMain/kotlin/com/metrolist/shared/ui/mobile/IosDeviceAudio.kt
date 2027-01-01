package com.metrolist.shared.ui.mobile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.metrolist.shared.playback.IosKeyValueObservation
import com.metrolist.shared.ui.player.DeviceVolume
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.CoroutineScope
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.outputVolume
import platform.AVKit.AVRoutePickerView
import platform.CoreGraphics.CGRectMake
import platform.MediaPlayer.MPVolumeView
import platform.UIKit.UIButton
import platform.UIKit.UIControlEventTouchUpInside
import platform.UIKit.UIControlEventValueChanged
import platform.UIKit.UISlider
import platform.UIKit.UIView
import platform.UIKit.UIViewController

// iOS lets apps change the device volume only through the slider inside MPVolumeView, so an off-screen one does it.
@OptIn(ExperimentalForeignApi::class)
private class IosDeviceVolume : DeviceVolume {
    private val session = AVAudioSession.sharedInstance()
    private val volumeView = MPVolumeView(frame = CGRectMake(-1000.0, -1000.0, 200.0, 40.0))

    override var level by mutableFloatStateOf(session.outputVolume)
        private set

    /** Starts following the volume and returns the function that stops it. */
    fun open(
        parent: UIView,
        scope: CoroutineScope,
    ): () -> Unit {
        val observation = IosKeyValueObservation(session, listOf("outputVolume"), scope) { level = session.outputVolume }
        parent.addSubview(volumeView)
        level = session.outputVolume
        return {
            observation.close()
            volumeView.removeFromSuperview()
        }
    }

    override fun changeLevel(level: Float) {
        val slider = volumeView.subviews.firstNotNullOfOrNull { it as? UISlider } ?: return
        slider.setValue(level.coerceIn(0f, 1f), animated = false)
        slider.sendActionsForControlEvents(UIControlEventValueChanged)
    }
}

@Composable
internal fun rememberIosDeviceVolume(presenter: UIViewController): DeviceVolume {
    val scope = rememberCoroutineScope()
    val volume = remember { IosDeviceVolume() }
    DisposableEffect(volume, presenter) {
        val close = volume.open(presenter.view, scope)
        onDispose { close() }
    }
    return volume
}

// The system list opens only from AVRoutePickerView's own button. It stays invisible under the player's button and is pressed for it.
@OptIn(ExperimentalForeignApi::class)
@Composable
internal fun rememberIosOutputPicker(presenter: UIViewController): () -> Unit {
    val picker =
        remember(presenter) {
            AVRoutePickerView(frame = CGRectMake(0.0, 0.0, 1.0, 1.0)).apply {
                alpha = 0.0
                userInteractionEnabled = false
            }
        }
    DisposableEffect(picker) {
        presenter.view.addSubview(picker)
        onDispose { picker.removeFromSuperview() }
    }
    return {
        // An iPad points the list at this spot, which moves when the screen turns.
        val (width, height) = presenter.view.bounds.useContents { size.width to size.height }
        picker.layer.frame = CGRectMake(width / 2.0, height - 80.0, 1.0, 1.0)
        picker.subviews.firstNotNullOfOrNull { it as? UIButton }?.sendActionsForControlEvents(UIControlEventTouchUpInside)
    }
}
