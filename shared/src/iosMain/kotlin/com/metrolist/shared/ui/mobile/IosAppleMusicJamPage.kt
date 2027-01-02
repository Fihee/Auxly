@file:Suppress("FunctionName")
@file:OptIn(ExperimentalForeignApi::class)

package com.metrolist.shared.ui.mobile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.ui.components.AppleMusicJamFrame
import com.metrolist.shared.ui.components.signInBlockedByOfflineMode
import com.metrolist.shared.utils.BlockScreenshots
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequest
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration

@Composable
internal fun IosAppleMusicJamPage(
    url: String,
    onClose: () -> Unit,
) {
    if (signInBlockedByOfflineMode(onClose)) return
    BlockScreenshots()
    var webView by remember { mutableStateOf<WKWebView?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    val request = remember(url) { NSURLRequest.requestWithURL(requireNotNull(NSURL.URLWithString(url))) }
    val delegate =
        remember {
            IosLoginDelegate().apply {
                onStart = {
                    isLoading = true
                    failed = false
                }
                onFinish = { isLoading = false }
                onError = {
                    isLoading = false
                    failed = true
                }
            }
        }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false),
    ) {
        AppleMusicJamFrame(
            isLoading = isLoading,
            failed = failed,
            onReopen = { webView?.loadRequest(request) },
            onClose = onClose,
        ) { modifier ->
            UIKitView(
                factory = {
                    WKWebView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0), configuration = WKWebViewConfiguration()).apply {
                        navigationDelegate = delegate
                        UIDelegate = delegate
                        allowsBackForwardNavigationGestures = true
                        webView = this
                        loadRequest(request)
                    }
                },
                modifier = modifier,
                onRelease = {
                    it.stopLoading()
                    it.navigationDelegate = null
                    it.UIDelegate = null
                    webView = null
                },
            )
        }
    }
}
