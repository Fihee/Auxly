@file:Suppress("FunctionName")

package com.metrolist.shared.ui.components

import androidx.compose.runtime.Composable
import com.metrolist.shared.deviceconnect.AppleMusicJamWindow

/** Shows Apple's web page for a jam. Apple handles sign-in, the host's approval and playback control there. */
typealias AppleMusicJamPage = @Composable (url: String, onClose: () -> Unit) -> Unit

/** Mount once at the root of each app. [AppleMusicJamWindow] opens it from anywhere. */
@Composable
fun AppleMusicJamHost(page: AppleMusicJamPage) {
    AppleMusicJamWindow.link?.let { page(it, AppleMusicJamWindow::close) }
}
