package com.example.browser

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import org.json.JSONObject

class GpuBridge(
    private val tabId: String,
    private val onEvent: (tabId: String, eventType: String, detail: String) -> Unit,
    private val onProbe: (json: String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onGpuEvent(eventType: String?, detail: String?) {
        val safeType = eventType?.trim()?.take(40) ?: return
        if (safeType !in ALLOWED_EVENTS) return
        val safeDetail = detail?.trim()?.take(280).orEmpty()
        mainHandler.post {
            onEvent(tabId, safeType, safeDetail)
        }
    }

    @JavascriptInterface
    fun onProbeResult(jsonPayload: String?) {
        if (jsonPayload.isNullOrBlank() || jsonPayload.length > MAX_PROBE_LENGTH) return
        // Validate JSON syntax before forwarding
        val valid = runCatching { JSONObject(jsonPayload) }.isSuccess
        if (!valid) return
        mainHandler.post {
            onProbe(jsonPayload)
        }
    }

    companion object {
        const val BRIDGE_NAME = "GpuGuardBridge"
        private const val MAX_PROBE_LENGTH = 8192
        private val ALLOWED_EVENTS = setOf(
            "webgl_active",
            "webgl_lost",
            "webgl_restored",
            "webgpu_active",
            "polyfill_active",
            "polyfill_limit",
            "adapter_recovered",
            "adapter_error",
            "adapter_error_dom"
        )
    }
}
