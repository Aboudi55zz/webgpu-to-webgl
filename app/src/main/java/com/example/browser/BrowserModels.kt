package com.example.browser

import java.util.UUID

const val HOME_URL = "about:home"

enum class AppDestination {
    BROWSER,
    TABS,
    DIAGNOSTICS,
    SETTINGS
}

enum class GpuLoadLevel {
    NONE,
    WEBGL,
    POLYFILL,
    WEBGPU,
    ERROR
}

enum class SslState {
    HOME,
    SECURE,
    INSECURE,
    WARNING
}

enum class AdapterProbeStatus {
    NOT_TESTED,
    PROBING,
    READY,
    FALLBACK_ONLY,
    UNAVAILABLE,
    ERROR
}

enum class AppThemeMode(val storageKey: String, val labelAr: String) {
    DARK("dark", "داكن"),
    LIGHT("light", "فاتح"),
    SYSTEM("system", "النظام");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: DARK
    }
}

enum class SearchEngine(val storageKey: String, val labelAr: String, val searchPrefix: String) {
    DUCKDUCKGO("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q="),
    GOOGLE("google", "Google", "https://www.google.com/search?q="),
    BING("bing", "Bing", "https://www.bing.com/search?q=");

    companion object {
        fun fromKey(key: String?): SearchEngine =
            entries.firstOrNull { it.storageKey == key } ?: DUCKDUCKGO
    }
}

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val url: String = HOME_URL,
    val title: String = "الصفحة الرئيسية",
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val sslState: SslState = SslState.HOME,
    val gpuLevel: GpuLoadLevel = GpuLoadLevel.NONE,
    val isHibernated: Boolean = false,
    val hasActiveWebView: Boolean = false,
    val compatibilityMode: Boolean = false,
    val desktopMode: Boolean = false,
    val scrollY: Int = 0,
    val lastActiveAt: Long = System.currentTimeMillis(),
    val lastGpuMessage: String? = null,
    val adapterRetries: Int = 0,
    val reloadNonce: Int = 0
) {
    val isHome: Boolean get() = url == HOME_URL
    val isHeavyGpu: Boolean get() = gpuLevel == GpuLoadLevel.WEBGPU || gpuLevel == GpuLoadLevel.WEBGL || gpuLevel == GpuLoadLevel.POLYFILL
}

data class GpuBannerState(
    val tabId: String,
    val title: String,
    val message: String,
    val technicalDetail: String? = null,
    val isError: Boolean = true
)

data class GpuDiagnosticReport(
    val probeStatus: AdapterProbeStatus = AdapterProbeStatus.NOT_TESTED,
    val webGpuApiPresent: Boolean = false,
    val adapterObtained: Boolean = false,
    val isFallbackAdapter: Boolean = false,
    val adapterVendor: String = "—",
    val adapterArchitecture: String = "—",
    val adapterDevice: String = "—",
    val adapterDescription: String = "—",
    val webGpuError: String? = null,
    val webGl2Supported: Boolean = false,
    val webGl1Supported: Boolean = false,
    val glVendor: String = "—",
    val glRenderer: String = "—",
    val maxTextureSize: Int = 0,
    val webViewPackage: String = "—",
    val webViewVersion: String = "—",
    val hardwareAccelerated: Boolean = false,
    val vulkanSupported: Boolean = false,
    val vulkanVersion: String = "—",
    val glesVersion: String = "—",
    val totalRamMb: Long = 0,
    val availableRamMb: Long = 0,
    val lowMemory: Boolean = false,
    val hardwareConcurrency: Int = 0,
    val deviceMemoryGb: Double = 0.0,
    val lastCheckedAt: Long = 0L
)

data class DeviceMemorySnapshot(
    val totalRamMb: Long = 0,
    val availableRamMb: Long = 0,
    val lowMemory: Boolean = false
) {
    val usedPercent: Float
        get() = if (totalRamMb <= 0L) 0f else ((totalRamMb - availableRamMb).toFloat() / totalRamMb.toFloat()).coerceIn(0f, 1f)
}

data class BrowserSettings(
    val singleGpuContextMode: Boolean = true,
    val autoAdapterRetry: Boolean = true,
    val enableWebGpuPolyfill: Boolean = true,
    val forceWebGpuPolyfill: Boolean = false,
    val autoHibernateHeavyTabs: Boolean = true,
    val vramSaverMode: Boolean = false,
    val defaultDesktopMode: Boolean = false,
    val searchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
    val themeMode: AppThemeMode = AppThemeMode.DARK
)

data class QuickSite(
    val title: String,
    val subtitle: String,
    val url: String,
    val tag: String
)
