package com.example.browser

object WebGpuGuardScripts {

    /**
     * Delegates to the full WebGPU-to-WebGL2 Compatibility Runtime + Guard script.
     * Supports native WebGPU retry/fallback first, and transparently falls back to
     * WebGL2 (or 2D Canvas) whenever a phone's WebView lacks WebGPU adapter support.
     */
    fun buildGuardScript(
        autoRetry: Boolean,
        compatibilityMode: Boolean,
        enablePolyfill: Boolean = true,
        forcePolyfill: Boolean = false
    ): String {
        return WebGpuPolyfillScript.buildRuntimeScript(
            enablePolyfill = enablePolyfill,
            forcePolyfill = forcePolyfill,
            autoRetry = autoRetry,
            compatibilityMode = compatibilityMode
        )
    }

    /**
     * Real asynchronous hardware diagnostic script executed inside WebView.
     * Reports genuine navigator.gpu & WebGL2/WebGL1 state back via GpuGuardBridge.onProbeResult.
     */
    val PROBE_SCRIPT: String = """
        (async function() {
            var result = {
                webGpuApiPresent: false,
                adapterObtained: false,
                isFallbackAdapter: false,
                adapterVendor: '—',
                adapterArchitecture: '—',
                adapterDevice: '—',
                adapterDescription: '—',
                webGpuError: '',
                webGl2Supported: false,
                webGl1Supported: false,
                glVendor: '—',
                glRenderer: '—',
                maxTextureSize: 0,
                hardwareConcurrency: navigator.hardwareConcurrency || 0,
                deviceMemoryGb: navigator.deviceMemory || 0
            };

            try {
                var c = document.createElement('canvas');
                var gl = c.getContext('webgl2');
                if (gl) {
                    result.webGl2Supported = true;
                } else {
                    gl = c.getContext('webgl') || c.getContext('experimental-webgl');
                }
                if (gl) {
                    result.webGl1Supported = true;
                    result.maxTextureSize = gl.getParameter(gl.MAX_TEXTURE_SIZE) || 0;
                    var dbg = gl.getExtension('WEBGL_debug_renderer_info');
                    if (dbg) {
                        result.glVendor = String(gl.getParameter(dbg.UNMASKED_VENDOR_WEBGL) || '—');
                        result.glRenderer = String(gl.getParameter(dbg.UNMASKED_RENDERER_WEBGL) || '—');
                    } else {
                        result.glVendor = String(gl.getParameter(gl.VENDOR) || '—');
                        result.glRenderer = String(gl.getParameter(gl.RENDERER) || '—');
                    }
                    var loseExt = gl.getExtension('WEBGL_lose_context');
                    if (loseExt) loseExt.loseContext();
                }
            } catch (e) {
                result.webGpuError = 'WebGL probe error: ' + String(e && e.message || e);
            }

            try {
                if (typeof navigator !== 'undefined' && navigator.gpu) {
                    result.webGpuApiPresent = true;
                    var adapter = null;
                    try { adapter = await navigator.gpu.requestAdapter(); } catch (e1) { result.webGpuError = String(e1 && e1.message || e1); }
                    if (!adapter) {
                        try { adapter = await navigator.gpu.requestAdapter({ powerPreference: 'low-power' }); } catch (e2) {}
                    }
                    if (!adapter) {
                        try { adapter = await navigator.gpu.requestAdapter({ forceFallbackAdapter: true }); } catch (e3) {}
                    }
                    if (adapter) {
                        result.adapterObtained = true;
                        result.isFallbackAdapter = Boolean(adapter.isFallbackAdapter || adapter.__isPolyfillAdapter);
                        var info = adapter.info || (adapter.requestAdapterInfo ? await adapter.requestAdapterInfo().catch(function(){ return null; }) : null);
                        if (info) {
                            result.adapterVendor = String(info.vendor || '—');
                            result.adapterArchitecture = String(info.architecture || '—');
                            result.adapterDevice = String(info.device || '—');
                            result.adapterDescription = String(info.description || '—');
                        }
                    } else if (!result.webGpuError) {
                        result.webGpuError = "WebGPU couldn't access a graphics adapter";
                    }
                } else {
                    result.webGpuError = 'WebGPU الأصلي غير متاح — يعمل جسر التوافق WebGL2 تلقائياً داخل التبويبات';
                }
            } catch (e) {
                result.webGpuError = String(e && e.message || e);
            }

            try {
                if (window.GpuGuardBridge && typeof window.GpuGuardBridge.onProbeResult === 'function') {
                    window.GpuGuardBridge.onProbeResult(JSON.stringify(result));
                }
            } catch (_) {}
        })();
    """.trimIndent()
}
