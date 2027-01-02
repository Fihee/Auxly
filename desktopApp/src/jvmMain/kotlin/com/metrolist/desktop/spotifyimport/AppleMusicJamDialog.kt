package com.metrolist.desktop.spotifyimport

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.metrolist.desktop.utils.prepareDesktopWebViewDataDirectory
import com.metrolist.desktop.web.rememberDesktopBrowser
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.apple_music_jam_title
import com.metrolist.shared.ui.components.AppleMusicJamFrame
import org.jetbrains.compose.resources.stringResource

@Composable
@Suppress("FunctionName")
internal fun AppleMusicJamDialog(
    url: String,
    onClose: () -> Unit,
) {
    ProviderBrowserWindow(stringResource(Res.string.apple_music_jam_title), onClose, showTitle = false) {
        // A persistent profile keeps the Apple sign-in for the next jam.
        val profile = remember { runCatching(::prepareDesktopWebViewDataDirectory).getOrNull() }
        val browser = rememberDesktopBrowser(initialUrl = url, dataDirectory = profile)
        AppleMusicJamFrame(
            isLoading = browser.isLoading,
            onReopen = { browser.loadUrl(url) },
            onClose = onClose,
        ) { modifier -> browser.Content(modifier) }
    }
}
