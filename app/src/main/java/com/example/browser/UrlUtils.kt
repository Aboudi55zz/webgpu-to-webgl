package com.example.browser

import android.net.Uri
import java.util.Locale

object UrlUtils {

    private val BLOCKED_SCHEMES = setOf(
        "javascript", "file", "content", "data", "vbscript", "blob", "intent", "market"
    )

    val DEFAULT_QUICK_SITES: List<QuickSite> = listOf(
        QuickSite(
            title = "لعبة اختبار WebGPU",
            subtitle = "يعمل عبر WebGPU أو WebGL2",
            url = WebGpuDemoPage.DEMO_URL,
            tag = "تجربة فورية"
        ),
        QuickSite(
            title = "WebGPU Report",
            subtitle = "فحص شامل لدعم المحوّل",
            url = "https://webgpureport.org/",
            tag = "WebGPU"
        ),
        QuickSite(
            title = "WebGPU Samples",
            subtitle = "أمثلة رسم رسمية مباشرة",
            url = "https://webgpu.github.io/webgpu-samples/",
            tag = "WebGPU"
        ),
        QuickSite(
            title = "Three.js",
            subtitle = "مشاهد 3D عبر WebGL / GPU",
            url = "https://threejs.org/examples/",
            tag = "WebGL2"
        ),
        QuickSite(
            title = "Shadertoy",
            subtitle = "اختبارات شيدر للبطاقة",
            url = "https://www.shadertoy.com/",
            tag = "Shaders"
        ),
        QuickSite(
            title = "ويكيبيديا",
            subtitle = "تصفح خفيف وسريع",
            url = "https://ar.wikipedia.org/",
            tag = "خفيف"
        )
    )

    fun resolveUserInput(rawInput: String, searchEngine: SearchEngine): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return HOME_URL
        if (trimmed.equals(HOME_URL, ignoreCase = true)) return HOME_URL

        val lower = trimmed.lowercase(Locale.ROOT)
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return if (isAllowedWebUrl(trimmed)) trimmed else HOME_URL
        }

        val schemeColonIndex = lower.indexOf(':')
        if (schemeColonIndex > 0) {
            val candidateScheme = lower.substring(0, schemeColonIndex)
            if (candidateScheme in BLOCKED_SCHEMES) {
                return searchEngine.searchPrefix + Uri.encode(trimmed)
            }
        }

        val looksLikeDomain = !trimmed.contains(' ') &&
            trimmed.contains('.') &&
            trimmed.substringAfterLast('.').length in 2..12 &&
            !trimmed.startsWith('.')

        return if (looksLikeDomain) {
            "https://$trimmed"
        } else {
            searchEngine.searchPrefix + Uri.encode(trimmed)
        }
    }

    fun isAllowedWebUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        if (url == HOME_URL) return true
        val parsed = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase(Locale.ROOT) ?: return false
        if (scheme != "http" && scheme != "https") return false
        return !parsed.host.isNullOrBlank()
    }

    fun extractDomain(url: String): String {
        if (url == HOME_URL) return "الرئيسية"
        val parsed = runCatching { Uri.parse(url) }.getOrNull()
        val host = parsed?.host?.removePrefix("www.")
        return if (!host.isNullOrBlank()) host else url.take(40)
    }

    fun detectSslState(url: String): SslState = when {
        url == HOME_URL -> SslState.HOME
        url.startsWith("https://", ignoreCase = true) -> SslState.SECURE
        else -> SslState.INSECURE
    }
}
