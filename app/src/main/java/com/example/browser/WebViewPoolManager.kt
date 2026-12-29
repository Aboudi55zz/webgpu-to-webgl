package com.example.browser

import android.os.Build
import android.view.ViewGroup
import android.webkit.WebView

/**
 * Manages live WebView instances to prevent GPU adapter context exhaustion.
 * In Single Active GPU Context mode, switching tabs pauses, detaches, and destroys
 * inactive WebViews so their VRAM and GPU adapter slots are released immediately.
 */
class WebViewPoolManager {

    private val activeViews = LinkedHashMap<String, WebView>()
    private var currentActiveTabId: String? = null

    fun register(tabId: String, webView: WebView) {
        val existing = activeViews[tabId]
        if (existing != null && existing !== webView) {
            destroyWebViewSafely(existing)
        }
        activeViews[tabId] = webView
        currentActiveTabId = tabId
    }

    fun get(tabId: String): WebView? = activeViews[tabId]

    fun activeTabIds(): Set<String> = activeViews.keys.toSet()

    fun activeCount(): Int = activeViews.size

    fun setActiveTab(tabId: String, singleGpuContextMode: Boolean): Int {
        currentActiveTabId = tabId
        var released = 0
        val entries = activeViews.entries.toList()
        for ((id, view) in entries) {
            if (id != tabId) {
                if (singleGpuContextMode) {
                    destroyWebViewSafely(view)
                    activeViews.remove(id)
                    released++
                } else {
                    view.onPause()
                    view.pauseTimers()
                }
            }
        }
        activeViews[tabId]?.let {
            it.onResume()
            it.resumeTimers()
        }
        return released
    }

    fun destroyTab(tabId: String): Boolean {
        val view = activeViews.remove(tabId) ?: return false
        destroyWebViewSafely(view)
        if (currentActiveTabId == tabId) {
            currentActiveTabId = null
        }
        return true
    }

    fun hibernateAllInactive(keepTabId: String? = currentActiveTabId): Int {
        var released = 0
        val entries = activeViews.entries.toList()
        for ((id, view) in entries) {
            if (id != keepTabId) {
                destroyWebViewSafely(view)
                activeViews.remove(id)
                released++
            }
        }
        return released
    }

    fun clearActiveCache(clearDiskFiles: Boolean = true) {
        activeViews.values.forEach { webView ->
            runCatching { webView.clearCache(clearDiskFiles) }
        }
    }

    fun releaseAll() {
        val views = activeViews.values.toList()
        activeViews.clear()
        currentActiveTabId = null
        views.forEach { destroyWebViewSafely(it) }
    }

    private fun destroyWebViewSafely(webView: WebView) {
        runCatching {
            webView.stopLoading()
            webView.onPause()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.removeJavascriptInterface(GpuBridge.BRIDGE_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                webView.webChromeClient = null
            }
            webView.clearHistory()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
    }
}
