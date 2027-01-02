@file:Suppress("FunctionName")
@file:OptIn(ExperimentalForeignApi::class, ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.mobile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.apple_music_jam_load_failed
import com.metrolist.shared.generated.resources.apple_music_jam_title
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.ui.components.AppleMusicJamHint
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.signInBlockedByOfflineMode
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.utils.BlockScreenshots
import kotlinx.cinterop.ExperimentalForeignApi
import org.jetbrains.compose.resources.stringResource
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
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(Res.string.apple_music_jam_title)) },
                    navigationIcon = {
                        IconButton(onClick = onClose, shapes = IconButtonDefaults.shapes()) {
                            Icon(MetrolistIcons.Filled.Close, stringResource(Res.string.close))
                        }
                    },
                )
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                AppleMusicJamHint { webView?.loadRequest(request) }
                Box(Modifier.fillMaxWidth().weight(1f)) {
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
                        modifier = Modifier.fillMaxSize(),
                        onRelease = {
                            it.stopLoading()
                            it.navigationDelegate = null
                            it.UIDelegate = null
                            webView = null
                        },
                    )
                    if (isLoading) ContainedLoadingIndicator(Modifier.align(Alignment.Center))
                    if (failed) {
                        Surface(Modifier.fillMaxSize()) {
                            Column(
                                Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                            ) {
                                Text(stringResource(Res.string.apple_music_jam_load_failed), color = MaterialTheme.colorScheme.error)
                                Button(onClick = { webView?.loadRequest(request) }, shapes = ButtonDefaults.shapes()) {
                                    Text(stringResource(Res.string.retry))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
