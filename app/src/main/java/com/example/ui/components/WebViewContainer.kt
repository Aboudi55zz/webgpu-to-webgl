package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.browser.BrowserSettings
import com.example.browser.BrowserTab
import com.example.browser.GpuBridge
import com.example.browser.UrlUtils
import com.example.browser.WebGpuDemoPage
import com.example.browser.WebGpuGuardScripts
import com.example.browser.WebViewPoolManager

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewContainer(
    tab: BrowserTab,
    settings: BrowserSettings,
    poolManager: WebViewPoolManager,
    onWebViewAttached: (String, WebView) -> Unit,
    onPageStarted: (String, String) -> Unit,
    onPageProgress: (String, Int) -> Unit,
    onPageTitle: (String, String) -> Unit,
    onPageFinished: (String, String, String?, Boolean, Boolean) -> Unit,
    onScrollChanged: (String, Int) -> Unit,
    onSslWarning: (String?) -> Unit,
    onRenderProcessGone: (String, Boolean) -> Unit,
    onGpuEvent: (String, String, String) -> Unit,
    onProbeResult: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val loadedUrlRef = remember(tab.id) { mutableListOf("") }
    val loadedNonceRef = remember(tab.id) { mutableListOf(-1) }
    val desktopRef = remember(tab.id) { mutableListOf(tab.desktopMode) }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = {
            val existing = poolManager.get(tab.id)
            val webView = existing ?: WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                // Hardware layer is required for WebGPU / WebGL GPU adapter access
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                configureSecureGpuSettings(this, tab.desktopMode)

                addJavascriptInterface(
                    GpuBridge(
                        tabId = tab.id,
                        onEvent = onGpuEvent,
                        onProbe = onProbeResult
                    ),
                    GpuBridge.BRIDGE_NAME
                )

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onPageProgress(tab.id, newProgress)
                    }

                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        if (!title.isNullOrBlank()) {
                            onPageTitle(tab.id, title)
                        }
                    }

                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        val msg = consoleMessage?.message() ?: return false
                        val lower = msg.lowercase()
                        if (lower.contains("couldn't access a graphics adapter") ||
                            lower.contains("couldn’t access a graphics adapter") ||
                            lower.contains("no available adapters") ||
                            lower.contains("webgl context lost")
                        ) {
                            onGpuEvent(tab.id, "adapter_error", msg.take(260))
                        }
                        return false
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val target = request?.url?.toString() ?: return true
                        return !UrlUtils.isAllowedWebUrl(target)
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        if (url != null) {
                            onPageStarted(tab.id, url)
                        }
                        view?.evaluateJavascript(
                            WebGpuGuardScripts.buildGuardScript(
                                autoRetry = settings.autoAdapterRetry,
                                compatibilityMode = tab.compatibilityMode || settings.vramSaverMode,
                                enablePolyfill = settings.enableWebGpuPolyfill,
                                forcePolyfill = settings.forceWebGpuPolyfill
                            ),
                            null
                        )
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (view != null) {
                            view.evaluateJavascript(
                                WebGpuGuardScripts.buildGuardScript(
                                    autoRetry = settings.autoAdapterRetry,
                                    compatibilityMode = tab.compatibilityMode || settings.vramSaverMode,
                                    enablePolyfill = settings.enableWebGpuPolyfill,
                                    forcePolyfill = settings.forceWebGpuPolyfill
                                ),
                                null
                            )
                            onPageFinished(
                                tab.id,
                                url ?: tab.url,
                                view.title,
                                view.canGoBack(),
                                view.canGoForward()
                            )
                            if (tab.scrollY > 0) {
                                view.scrollTo(0, tab.scrollY)
                            }
                        }
                    }

                    override fun onReceivedSslError(
                        view: WebView?,
                        handler: SslErrorHandler?,
                        error: SslError?
                    ) {
                        // Never silently proceed on invalid SSL certificates
                        handler?.cancel()
                        onSslWarning(error?.url ?: tab.url)
                    }

                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: RenderProcessGoneDetail?
                    ): Boolean {
                        val didCrash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            detail?.didCrash() ?: true
                        } else {
                            true
                        }
                        onRenderProcessGone(tab.id, didCrash)
                        return true
                    }
                }

                setOnScrollChangeListener { _, _, scrollY, _, _ ->
                    onScrollChanged(tab.id, scrollY)
                }
            }

            onWebViewAttached(tab.id, webView)
            if (loadedUrlRef[0] != tab.url && UrlUtils.isAllowedWebUrl(tab.url)) {
                loadedUrlRef[0] = tab.url
                loadedNonceRef[0] = tab.reloadNonce
                loadTabTarget(webView, tab, settings)
            }
            webView
        },
        update = { webView ->
            if (desktopRef[0] != tab.desktopMode) {
                desktopRef[0] = tab.desktopMode
                applyUserAgent(webView, tab.desktopMode)
                loadTabTarget(webView, tab, settings)
            }
            if ((loadedUrlRef[0] != tab.url || loadedNonceRef[0] != tab.reloadNonce) &&
                UrlUtils.isAllowedWebUrl(tab.url)
            ) {
                val urlChanged = loadedUrlRef[0] != tab.url
                loadedUrlRef[0] = tab.url
                loadedNonceRef[0] = tab.reloadNonce
                if (urlChanged || tab.url == WebGpuDemoPage.DEMO_URL) {
                    loadTabTarget(webView, tab, settings)
                }
            }
        }
    )

    DisposableEffect(tab.id, settings.singleGpuContextMode) {
        onDispose {
            if (settings.singleGpuContextMode) {
                poolManager.destroyTab(tab.id)
            } else {
                poolManager.get(tab.id)?.onPause()
            }
        }
    }
}

private fun loadTabTarget(
    webView: WebView,
    tab: BrowserTab,
    settings: BrowserSettings
) {
    if (tab.url == WebGpuDemoPage.DEMO_URL) {
        val guardJs = WebGpuGuardScripts.buildGuardScript(
            autoRetry = settings.autoAdapterRetry,
            compatibilityMode = tab.compatibilityMode || settings.vramSaverMode,
            enablePolyfill = settings.enableWebGpuPolyfill,
            forcePolyfill = settings.forceWebGpuPolyfill
        )
        val injectedHtml = WebGpuDemoPage.DEMO_HTML.replace(
            "<head>",
            "<head><script>$guardJs</script>"
        )
        webView.loadDataWithBaseURL(
            WebGpuDemoPage.DEMO_URL,
            injectedHtml,
            "text/html",
            "utf-8",
            null
        )
    } else {
        webView.loadUrl(tab.url)
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configureSecureGpuSettings(webView: WebView, desktopMode: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        runCatching {
            webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
        }
    }
    webView.settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        databaseEnabled = true
        allowFileAccess = false
        allowContentAccess = false
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        useWideViewPort = true
        loadWithOverviewMode = true
        builtInZoomControls = true
        displayZoomControls = false
        mediaPlaybackRequiresUserGesture = false
        cacheMode = WebSettings.LOAD_DEFAULT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            offscreenPreRaster = true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            safeBrowsingEnabled = true
        }
    }
    applyUserAgent(webView, desktopMode)
}

private fun applyUserAgent(webView: WebView, desktopMode: Boolean) {
    webView.settings.userAgentString = if (desktopMode) {
        DESKTOP_USER_AGENT
    } else {
        WebSettings.getDefaultUserAgent(webView.context)
    }
}
