@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.android.deviceconnect

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.viewinterop.AndroidView
import com.metrolist.android.playlistimport.ProviderLoginWindow
import com.metrolist.android.ui.isTrustedLoginUrl
import com.metrolist.android.ui.openExternalLoginUrl
import com.metrolist.android.ui.webViewSignInBlocked
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.apple_music_jam_load_failed
import com.metrolist.shared.generated.resources.apple_music_jam_title
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.ui.components.AppleMusicJamHint
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.utils.BlockScreenshots
import org.jetbrains.compose.resources.stringResource

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun AppleMusicJamScreen(
    jamUrl: String,
    onClose: () -> Unit,
) {
    if (webViewSignInBlocked(onClose)) return
    BlockScreenshots()
    var webView by remember { mutableStateOf<WebView?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }

    ProviderLoginWindow(onDismissRequest = onClose) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(Res.string.apple_music_jam_title)) },
                    navigationIcon = {
                        IconButton(onClick = onClose, shapes = IconButtonDefaults.shapes()) {
                            Icon(MetrolistIcons.Filled.Close, contentDescription = stringResource(Res.string.close))
                        }
                    },
                )
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                AppleMusicJamHint { webView?.loadUrl(jamUrl) }
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context ->
                            WebView(context).apply {
                                webView = this
                                CookieManager.getInstance().setAcceptCookie(true)
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                webViewClient =
                                    object : WebViewClient() {
                                        override fun onPageStarted(
                                            view: WebView,
                                            url: String?,
                                            favicon: Bitmap?,
                                        ) {
                                            isLoading = true
                                            failed = false
                                        }

                                        override fun onPageFinished(
                                            view: WebView,
                                            url: String?,
                                        ) {
                                            isLoading = false
                                        }

                                        override fun onReceivedError(
                                            view: WebView,
                                            request: WebResourceRequest,
                                            error: WebResourceError,
                                        ) {
                                            if (request.isForMainFrame) failed = true
                                        }

                                        override fun shouldOverrideUrlLoading(
                                            view: WebView,
                                            request: WebResourceRequest,
                                        ): Boolean {
                                            val target = request.url.toString()
                                            if (!request.isForMainFrame || isTrustedLoginUrl(target, jamUrl)) return false
                                            openExternalLoginUrl(view.context, target)
                                            return true
                                        }
                                    }
                                webChromeClient = WebChromeClient()
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    allowFileAccess = false
                                    allowContentAccess = false
                                }
                                loadUrl(jamUrl)
                            }
                        },
                        onRelease = {
                            it.stopLoading()
                            it.destroy()
                            webView = null
                        },
                    )
                    if (isLoading && !failed) ContainedLoadingIndicator(Modifier.align(Alignment.Center))
                    if (failed) {
                        Surface(Modifier.fillMaxSize()) {
                            Column(
                                Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                            ) {
                                Text(stringResource(Res.string.apple_music_jam_load_failed), color = MaterialTheme.colorScheme.error)
                                Button(onClick = { webView?.loadUrl(jamUrl) }, shapes = ButtonDefaults.shapes()) {
                                    Text(stringResource(Res.string.retry))
                                }
                            }
                        }
                    }
                }
            }
        }
        BackHandler { webView?.takeIf { it.canGoBack() && !failed }?.goBack() ?: onClose() }
    }
}
