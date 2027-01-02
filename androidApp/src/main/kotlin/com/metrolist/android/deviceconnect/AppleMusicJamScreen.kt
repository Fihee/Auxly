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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.viewinterop.AndroidView
import com.metrolist.android.playlistimport.ProviderLoginWindow
import com.metrolist.android.ui.isTrustedLoginUrl
import com.metrolist.android.ui.openExternalLoginUrl
import com.metrolist.android.ui.webViewSignInBlocked
import com.metrolist.shared.ui.components.AppleMusicJamFrame
import com.metrolist.shared.utils.BlockScreenshots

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
        AppleMusicJamFrame(
            isLoading = isLoading,
            failed = failed,
            onReopen = { webView?.loadUrl(jamUrl) },
            onClose = onClose,
        ) { modifier ->
            AndroidView(
                modifier = modifier,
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
        }
        BackHandler { webView?.takeIf { it.canGoBack() && !failed }?.goBack() ?: onClose() }
    }
}
