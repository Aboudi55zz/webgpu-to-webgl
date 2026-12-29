package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Color
import android.view.View
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.GpuBrowserApp
import com.example.browser.AdapterProbeStatus
import com.example.browser.AppDestination
import com.example.browser.AppThemeMode
import com.example.browser.BrowserSettings
import com.example.browser.BrowserTab
import com.example.browser.DeviceMemorySnapshot
import com.example.browser.GpuBannerState
import com.example.browser.GpuBridge
import com.example.browser.GpuDiagnosticReport
import com.example.browser.GpuLoadLevel
import com.example.browser.HOME_URL
import com.example.browser.SearchEngine
import com.example.browser.SslState
import com.example.browser.UrlUtils
import com.example.browser.WebGpuGuardScripts
import com.example.data.db.BookmarkEntity
import com.example.data.db.GpuEventEntity
import com.example.data.db.HistoryEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

data class BrowserUiState(
    val tabs: List<BrowserTab> = listOf(BrowserTab()),
    val activeTabId: String = tabs.first().id,
    val destination: AppDestination = AppDestination.BROWSER,
    val addressInput: String = "",
    val isEditingAddress: Boolean = false,
    val gpuBanner: GpuBannerState? = null,
    val sslWarningUrl: String? = null,
    val diagnosticReport: GpuDiagnosticReport = GpuDiagnosticReport(),
    val memorySnapshot: DeviceMemorySnapshot = DeviceMemorySnapshot(),
    val activeGpuContextCount: Int = 0,
    val snackbarMessage: String? = null
) {
    val activeTab: BrowserTab
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as GpuBrowserApp
    private val repository = app.container.repository
    private val preferences = app.container.preferences
    private val inspector = app.container.gpuInspector
    val webViewPool = app.container.webViewPool

    private val initialTab = BrowserTab()
    private val _uiState = MutableStateFlow(
        BrowserUiState(
            tabs = listOf(initialTab),
            activeTabId = initialTab.id,
            diagnosticReport = inspector.inspectSystemCapabilities(hardwareAccelerated = true),
            memorySnapshot = inspector.readMemorySnapshot()
        )
    )
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    val settings: StateFlow<BrowserSettings> = preferences.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = BrowserSettings()
        )

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.bookmarks
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val history: StateFlow<List<HistoryEntity>> = repository.history
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val gpuEvents: StateFlow<List<GpuEventEntity>> = repository.gpuEvents
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val isCurrentPageBookmarked: StateFlow<Boolean> = combine(_uiState, bookmarks) { state, saved ->
        val url = state.activeTab.url
        url != HOME_URL && saved.any { it.url == url }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    private var probeWebView: WebView? = null

    init {
        refreshSystemSnapshot()
        viewModelScope.launch {
            while (true) {
                delay(4000)
                refreshMemorySnapshotOnly()
            }
        }
    }

    fun selectDestination(destination: AppDestination) {
        _uiState.update { it.copy(destination = destination) }
        if (destination == AppDestination.DIAGNOSTICS || destination == AppDestination.TABS) {
            refreshSystemSnapshot()
        }
    }

    fun onAddressInputChange(text: String) {
        _uiState.update { it.copy(addressInput = text, isEditingAddress = true) }
    }

    fun onAddressFocusChange(focused: Boolean) {
        _uiState.update { state ->
            state.copy(
                isEditingAddress = focused,
                addressInput = if (focused) {
                    if (state.activeTab.isHome) "" else state.activeTab.url
                } else {
                    if (state.activeTab.isHome) "" else state.activeTab.url
                }
            )
        }
    }

    fun submitAddress(rawInput: String? = null) {
        val text = rawInput ?: _uiState.value.addressInput
        val resolved = UrlUtils.resolveUserInput(text, settings.value.searchEngine)
        navigateActiveTab(resolved)
    }

    fun navigateActiveTab(rawUrl: String) {
        val safeUrl = if (UrlUtils.isAllowedWebUrl(rawUrl)) rawUrl else HOME_URL
        val activeId = _uiState.value.activeTabId
        if (safeUrl == HOME_URL) {
            webViewPool.destroyTab(activeId)
        }
        _uiState.update { state ->
            val updated = state.tabs.map { tab ->
                if (tab.id == activeId) {
                    tab.copy(
                        url = safeUrl,
                        title = if (safeUrl == HOME_URL) "الصفحة الرئيسية" else UrlUtils.extractDomain(safeUrl),
                        isLoading = safeUrl != HOME_URL,
                        progress = if (safeUrl == HOME_URL) 0 else 10,
                        sslState = UrlUtils.detectSslState(safeUrl),
                        gpuLevel = GpuLoadLevel.NONE,
                        isHibernated = false,
                        hasActiveWebView = safeUrl != HOME_URL,
                        lastActiveAt = System.currentTimeMillis(),
                        lastGpuMessage = null,
                        reloadNonce = tab.reloadNonce + 1
                    )
                } else tab
            }
            state.copy(
                tabs = updated,
                destination = AppDestination.BROWSER,
                addressInput = if (safeUrl == HOME_URL) "" else safeUrl,
                isEditingAddress = false,
                gpuBanner = if (state.gpuBanner?.tabId == activeId) null else state.gpuBanner,
                activeGpuContextCount = webViewPool.activeCount()
            )
        }
    }

    fun openUrlInNewTab(rawUrl: String) {
        val safeUrl = if (UrlUtils.isAllowedWebUrl(rawUrl)) rawUrl else HOME_URL
        val currentSettings = settings.value
        val newTab = BrowserTab(
            url = safeUrl,
            title = if (safeUrl == HOME_URL) "الصفحة الرئيسية" else UrlUtils.extractDomain(safeUrl),
            sslState = UrlUtils.detectSslState(safeUrl),
            isLoading = safeUrl != HOME_URL,
            hasActiveWebView = safeUrl != HOME_URL,
            compatibilityMode = currentSettings.vramSaverMode,
            desktopMode = currentSettings.defaultDesktopMode
        )

        val released = if (currentSettings.singleGpuContextMode) {
            webViewPool.hibernateAllInactive(keepTabId = null)
        } else 0

        _uiState.update { state ->
            val marked = state.tabs.map { tab ->
                if (released > 0 || currentSettings.singleGpuContextMode) {
                    tab.copy(isHibernated = !tab.isHome, hasActiveWebView = false)
                } else tab
            }
            state.copy(
                tabs = marked + newTab,
                activeTabId = newTab.id,
                destination = AppDestination.BROWSER,
                addressInput = if (safeUrl == HOME_URL) "" else safeUrl,
                isEditingAddress = false,
                gpuBanner = null,
                activeGpuContextCount = webViewPool.activeCount()
            )
        }
    }

    fun switchToTab(tabId: String) {
        val target = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        val released = webViewPool.setActiveTab(tabId, settings.value.singleGpuContextMode)
        _uiState.update { state ->
            val updated = state.tabs.map { tab ->
                when {
                    tab.id == tabId -> tab.copy(
                        isHibernated = false,
                        hasActiveWebView = !tab.isHome,
                        lastActiveAt = System.currentTimeMillis()
                    )
                    settings.value.singleGpuContextMode -> tab.copy(
                        isHibernated = !tab.isHome,
                        hasActiveWebView = false
                    )
                    else -> tab
                }
            }
            state.copy(
                tabs = updated,
                activeTabId = tabId,
                destination = AppDestination.BROWSER,
                addressInput = if (target.isHome) "" else target.url,
                isEditingAddress = false,
                activeGpuContextCount = webViewPool.activeCount(),
                snackbarMessage = if (released > 0) {
                    "تم تعليق $released تبويب بالخلفية لتحرير ذاكرة GPU"
                } else state.snackbarMessage
            )
        }
    }

    fun closeTab(tabId: String) {
        webViewPool.destroyTab(tabId)
        _uiState.update { state ->
            val remaining = state.tabs.filterNot { it.id == tabId }
            val nextTabs = if (remaining.isEmpty()) listOf(BrowserTab()) else remaining
            val nextActiveId = if (state.activeTabId == tabId) {
                nextTabs.last().id
            } else {
                state.activeTabId
            }
            val nextActiveTab = nextTabs.first { it.id == nextActiveId }
            state.copy(
                tabs = nextTabs,
                activeTabId = nextActiveId,
                addressInput = if (nextActiveTab.isHome) "" else nextActiveTab.url,
                gpuBanner = if (state.gpuBanner?.tabId == tabId) null else state.gpuBanner,
                activeGpuContextCount = webViewPool.activeCount()
            )
        }
    }

    fun hibernateTab(tabId: String) {
        val destroyed = webViewPool.destroyTab(tabId)
        _uiState.update { state ->
            val updated = state.tabs.map { tab ->
                if (tab.id == tabId) {
                    tab.copy(isHibernated = true, hasActiveWebView = false, isLoading = false)
                } else tab
            }
            state.copy(
                tabs = updated,
                activeGpuContextCount = webViewPool.activeCount(),
                snackbarMessage = if (destroyed) "تم تعليق التبويب وتحرير سياق GPU الخاص به" else "التبويب معلّق بالفعل"
            )
        }
        refreshMemorySnapshotOnly()
    }

    fun hibernateOtherTabs() {
        val keepId = _uiState.value.activeTabId
        val released = webViewPool.hibernateAllInactive(keepTabId = keepId)
        _uiState.update { state ->
            val updated = state.tabs.map { tab ->
                if (tab.id != keepId && !tab.isHome) {
                    tab.copy(isHibernated = true, hasActiveWebView = false, isLoading = false)
                } else tab
            }
            state.copy(
                tabs = updated,
                activeGpuContextCount = webViewPool.activeCount(),
                snackbarMessage = if (released > 0) {
                    "تم تحرير $released سياق رسوميات في التبويبات الخلفية"
                } else {
                    "لا توجد تبويبات خلفية نشطة على GPU"
                }
            )
        }
        refreshMemorySnapshotOnly()
    }

    fun closeHeavyGpuTabs() {
        val activeId = _uiState.value.activeTabId
        val heavyIds = _uiState.value.tabs
            .filter { it.isHeavyGpu || it.gpuLevel == GpuLoadLevel.ERROR }
            .filter { it.id != activeId || _uiState.value.tabs.size > 1 }
            .map { it.id }

        if (heavyIds.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "لا توجد تبويبات ثقيلة رسومياً لإغلاقها") }
            return
        }
        heavyIds.forEach { webViewPool.destroyTab(it) }
        _uiState.update { state ->
            val remaining = state.tabs.filterNot { it.id in heavyIds }
            val nextTabs = if (remaining.isEmpty()) listOf(BrowserTab()) else remaining
            val nextActiveId = if (state.activeTabId in heavyIds) nextTabs.last().id else state.activeTabId
            val nextTab = nextTabs.first { it.id == nextActiveId }
            state.copy(
                tabs = nextTabs,
                activeTabId = nextActiveId,
                addressInput = if (nextTab.isHome) "" else nextTab.url,
                gpuBanner = null,
                activeGpuContextCount = webViewPool.activeCount(),
                snackbarMessage = "تم إغلاق ${heavyIds.size} تبويب ثقيل وتحرير ذاكرة البطاقة"
            )
        }
        refreshMemorySnapshotOnly()
    }

    fun freeGpuMemoryAndReload(enableCompat: Boolean = false) {
        val activeId = _uiState.value.activeTabId
        val released = webViewPool.hibernateAllInactive(keepTabId = activeId)
        webViewPool.clearActiveCache(clearDiskFiles = false)
        val activeTab = _uiState.value.activeTab

        _uiState.update { state ->
            val updated = state.tabs.map { tab ->
                when {
                    tab.id == activeId -> tab.copy(
                        compatibilityMode = enableCompat || tab.compatibilityMode,
                        gpuLevel = if (tab.gpuLevel == GpuLoadLevel.ERROR) GpuLoadLevel.NONE else tab.gpuLevel,
                        adapterRetries = tab.adapterRetries + 1,
                        isHibernated = false,
                        reloadNonce = if (!tab.isHome) tab.reloadNonce + 1 else tab.reloadNonce
                    )
                    !tab.isHome -> tab.copy(isHibernated = true, hasActiveWebView = false)
                    else -> tab
                }
            }
            state.copy(
                tabs = updated,
                gpuBanner = null,
                activeGpuContextCount = webViewPool.activeCount(),
                snackbarMessage = if (enableCompat) {
                    "تم تفعيل وضع التوافق (طاقة منخفضة) وتحرير الذاكرة"
                } else {
                    "تم تحرير الذاكرة ($released سياق مغلق) وإعادة المحاولة"
                }
            )
        }

        if (!activeTab.isHome) {
            webViewPool.get(activeId)?.let { wv ->
                wv.clearCache(false)
                wv.reload()
            }
            viewModelScope.launch {
                repository.markEventsResolvedForUrl(activeTab.url)
                repository.logGpuEvent(
                    url = activeTab.url,
                    eventType = if (enableCompat) "COMPAT_RELOAD" else "GPU_FLUSH_RETRY",
                    message = if (enableCompat) {
                        "إعادة تحميل بوضع التوافق (low-power) لتقليل استهلاك VRAM"
                    } else {
                        "تحرير $released تبويب بالخلفية وإعادة طلب محوّل WebGPU"
                    },
                    resolved = true
                )
            }
        }
        refreshMemorySnapshotOnly()
    }

    fun dismissGpuBanner() {
        _uiState.update { it.copy(gpuBanner = null) }
    }

    fun goBackInActiveTab(): Boolean {
        val activeTab = _uiState.value.activeTab
        val wv = webViewPool.get(activeTab.id)
        if (!activeTab.isHome && wv != null && wv.canGoBack()) {
            wv.goBack()
            return true
        }
        if (!activeTab.isHome) {
            navigateActiveTab(HOME_URL)
            return true
        }
        return false
    }

    fun goForwardInActiveTab() {
        webViewPool.get(_uiState.value.activeTabId)?.let {
            if (it.canGoForward()) it.goForward()
        }
    }

    fun reloadOrStopActiveTab() {
        val tab = _uiState.value.activeTab
        val wv = webViewPool.get(tab.id) ?: return
        if (tab.isLoading) {
            wv.stopLoading()
            updateTab(tab.id) { it.copy(isLoading = false) }
        } else {
            wv.reload()
        }
    }

    fun toggleDesktopMode() {
        val activeId = _uiState.value.activeTabId
        val next = !_uiState.value.activeTab.desktopMode
        updateTab(activeId) { it.copy(desktopMode = next, reloadNonce = it.reloadNonce + 1) }
        _uiState.update {
            it.copy(snackbarMessage = if (next) "تم تفعيل وضع سطح المكتب" else "تم العودة إلى وضع الهاتف")
        }
    }

    fun toggleCompatibilityModeOnActiveTab() {
        val activeTab = _uiState.value.activeTab
        val next = !activeTab.compatibilityMode
        updateTab(activeTab.id) {
            it.copy(compatibilityMode = next, reloadNonce = it.reloadNonce + 1)
        }
        webViewPool.get(activeTab.id)?.reload()
        _uiState.update {
            it.copy(
                snackbarMessage = if (next) {
                    "وضع التوافق مفعّل لهذا التبويب (low-power VRAM)"
                } else {
                    "تم إيقاف وضع التوافق لهذا التبويب"
                }
            )
        }
    }

    fun onWebViewAttached(tabId: String, webView: WebView) {
        webViewPool.register(tabId, webView)
        updateTab(tabId) { it.copy(hasActiveWebView = true, isHibernated = false) }
        _uiState.update { state ->
            state.copy(
                activeGpuContextCount = webViewPool.activeCount(),
                diagnosticReport = state.diagnosticReport.copy(
                    hardwareAccelerated = webView.isHardwareAccelerated
                )
            )
        }
    }

    fun onPageStarted(tabId: String, url: String) {
        if (!UrlUtils.isAllowedWebUrl(url)) return
        _uiState.update { state ->
            val updated = state.tabs.map { tab ->
                if (tab.id == tabId) {
                    tab.copy(
                        url = url,
                        isLoading = true,
                        progress = 10,
                        sslState = UrlUtils.detectSslState(url),
                        gpuLevel = if (tab.gpuLevel == GpuLoadLevel.ERROR) GpuLoadLevel.NONE else tab.gpuLevel
                    )
                } else tab
            }
            val isActive = state.activeTabId == tabId
            state.copy(
                tabs = updated,
                addressInput = if (isActive && !state.isEditingAddress) url else state.addressInput
            )
        }
    }

    fun onPageProgress(tabId: String, progress: Int) {
        updateTab(tabId) { it.copy(progress = progress, isLoading = progress in 1..99) }
    }

    fun onPageTitle(tabId: String, title: String) {
        if (title.isBlank()) return
        updateTab(tabId) { it.copy(title = title.take(120)) }
    }

    fun onPageFinished(tabId: String, url: String, title: String?, canBack: Boolean, canForward: Boolean) {
        updateTab(tabId) {
            it.copy(
                url = if (UrlUtils.isAllowedWebUrl(url)) url else it.url,
                title = title?.takeIf { t -> t.isNotBlank() }?.take(120) ?: it.title,
                isLoading = false,
                progress = 100,
                canGoBack = canBack,
                canGoForward = canForward,
                sslState = UrlUtils.detectSslState(url)
            )
        }
        val tab = _uiState.value.tabs.firstOrNull { it.id == tabId }
        if (UrlUtils.isAllowedWebUrl(url) && url != HOME_URL) {
            viewModelScope.launch {
                repository.recordVisit(
                    title = title ?: tab?.title ?: UrlUtils.extractDomain(url),
                    url = url,
                    hadGpuUsage = tab?.isHeavyGpu == true
                )
            }
        }
    }

    fun onScrollChanged(tabId: String, scrollY: Int) {
        updateTab(tabId) { it.copy(scrollY = scrollY) }
    }

    fun onSslWarning(url: String?) {
        _uiState.update { it.copy(sslWarningUrl = url) }
    }

    fun onRenderProcessGone(tabId: String, didCrash: Boolean) {
        webViewPool.destroyTab(tabId)
        val tabUrl = _uiState.value.tabs.firstOrNull { it.id == tabId }?.url ?: HOME_URL
        viewModelScope.launch {
            repository.logGpuEvent(
                url = tabUrl,
                eventType = "RENDER_PROCESS_GONE",
                message = if (didCrash) {
                    "توقف محرك الرسم بسبب نفاد الذاكرة أو عطل GPU وتم عزله بأمان"
                } else {
                    "أنهى النظام عملية الرسم لتحرير الذاكرة"
                },
                resolved = false
            )
        }
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(
                            isHibernated = true,
                            hasActiveWebView = false,
                            isLoading = false,
                            gpuLevel = GpuLoadLevel.ERROR,
                            lastGpuMessage = "انقطعت عملية الرسوميات"
                        )
                    } else tab
                },
                activeGpuContextCount = webViewPool.activeCount(),
                gpuBanner = GpuBannerState(
                    tabId = tabId,
                    title = "تم استرداد عطل في محرك الرسوميات",
                    message = "حررنا الذاكرة وعزلنا الخطأ دون إغلاق المتصفح. اضغط لإعادة المحاولة.",
                    technicalDetail = if (didCrash) "onRenderProcessGone(crash)" else "onRenderProcessGone(killed)",
                    isError = true
                )
            )
        }
    }

    fun onGpuBridgeEvent(tabId: String, eventType: String, detail: String) {
        val tabUrl = _uiState.value.tabs.firstOrNull { it.id == tabId }?.url ?: HOME_URL
        when (eventType) {
            "webgpu_active" -> {
                updateTab(tabId) {
                    it.copy(gpuLevel = GpuLoadLevel.WEBGPU, lastGpuMessage = detail.ifBlank { "يستخدم WebGPU" })
                }
            }
            "polyfill_active" -> {
                updateTab(tabId) {
                    it.copy(
                        gpuLevel = GpuLoadLevel.POLYFILL,
                        lastGpuMessage = detail.ifBlank { "جسر WebGPU → WebGL2 نشط" }
                    )
                }
                if (_uiState.value.gpuBanner?.tabId == tabId) {
                    _uiState.update { it.copy(gpuBanner = null) }
                }
                viewModelScope.launch {
                    repository.logGpuEvent(tabUrl, "POLYFILL_ACTIVE", detail, resolved = true)
                }
            }
            "polyfill_limit" -> {
                viewModelScope.launch {
                    repository.logGpuEvent(tabUrl, "POLYFILL_LIMIT", detail, resolved = false)
                }
            }
            "webgl_active" -> {
                updateTab(tabId) {
                    val nextLevel = if (it.gpuLevel == GpuLoadLevel.WEBGPU || it.gpuLevel == GpuLoadLevel.POLYFILL) {
                        it.gpuLevel
                    } else {
                        GpuLoadLevel.WEBGL
                    }
                    it.copy(gpuLevel = nextLevel, lastGpuMessage = "يستخدم $detail")
                }
            }
            "webgl_restored" -> {
                updateTab(tabId) {
                    it.copy(gpuLevel = GpuLoadLevel.WEBGL, lastGpuMessage = "تمت استعادة سياق WebGL")
                }
                if (_uiState.value.gpuBanner?.tabId == tabId) {
                    _uiState.update { it.copy(gpuBanner = null) }
                }
            }
            "adapter_recovered" -> {
                updateTab(tabId) {
                    it.copy(
                        gpuLevel = GpuLoadLevel.WEBGPU,
                        adapterRetries = it.adapterRetries + 1,
                        lastGpuMessage = detail
                    )
                }
                viewModelScope.launch {
                    repository.logGpuEvent(tabUrl, "ADAPTER_RECOVERED", detail, resolved = true)
                }
                _uiState.update {
                    it.copy(snackbarMessage = "تم استرداد محوّل WebGPU تلقائياً")
                }
            }
            "adapter_error", "adapter_error_dom", "webgl_lost" -> {
                updateTab(tabId) {
                    it.copy(gpuLevel = GpuLoadLevel.ERROR, lastGpuMessage = detail)
                }
                viewModelScope.launch {
                    repository.logGpuEvent(tabUrl, eventType.uppercase(), detail, resolved = false)
                }
                if (tabId == _uiState.value.activeTabId) {
                    _uiState.update {
                        it.copy(
                            gpuBanner = GpuBannerState(
                                tabId = tabId,
                                title = "تعذّر الوصول إلى محوّل الرسوميات WebGPU",
                                message = "اضغط لتحرير التبويبات الثقيلة بالخلفية وإعادة المحاولة أو التشغيل بوضع التوافق.",
                                technicalDetail = detail,
                                isError = true
                            )
                        )
                    }
                }
            }
        }
    }

    fun toggleBookmarkForActiveTab() {
        val tab = _uiState.value.activeTab
        if (tab.isHome) return
        viewModelScope.launch {
            if (isCurrentPageBookmarked.value) {
                repository.removeBookmarkByUrl(tab.url)
                _uiState.update { it.copy(snackbarMessage = "تمت إزالة الإشارة المرجعية") }
            } else {
                repository.addBookmark(tab.title, tab.url)
                _uiState.update { it.copy(snackbarMessage = "تم حفظ الصفحة في الإشارات") }
            }
        }
    }

    fun removeBookmark(id: Long) {
        viewModelScope.launch { repository.removeBookmarkById(id) }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { repository.deleteHistoryItem(id) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _uiState.update { it.copy(snackbarMessage = "تم مسح سجل التصفح") }
        }
    }

    fun clearGpuEvents() {
        viewModelScope.launch {
            repository.clearGpuEvents()
            _uiState.update { it.copy(snackbarMessage = "تم مسح سجل أحداث GPU") }
        }
    }

    fun clearBrowserCache() {
        webViewPool.clearActiveCache(clearDiskFiles = true)
        _uiState.update { it.copy(snackbarMessage = "تم مسح ذاكرة التخزين المؤقت") }
        refreshMemorySnapshotOnly()
    }

    fun refreshSystemSnapshot() {
        val activeHw = _uiState.value.diagnosticReport.hardwareAccelerated
        val fresh = inspector.inspectSystemCapabilities(hardwareAccelerated = activeHw)
        _uiState.update { state ->
            state.copy(
                memorySnapshot = inspector.readMemorySnapshot(),
                activeGpuContextCount = webViewPool.activeCount(),
                diagnosticReport = state.diagnosticReport.copy(
                    webViewPackage = fresh.webViewPackage,
                    webViewVersion = fresh.webViewVersion,
                    vulkanSupported = fresh.vulkanSupported,
                    vulkanVersion = fresh.vulkanVersion,
                    glesVersion = fresh.glesVersion,
                    totalRamMb = fresh.totalRamMb,
                    availableRamMb = fresh.availableRamMb,
                    lowMemory = fresh.lowMemory
                )
            )
        }
    }

    private fun refreshMemorySnapshotOnly() {
        _uiState.update {
            it.copy(
                memorySnapshot = inspector.readMemorySnapshot(),
                activeGpuContextCount = webViewPool.activeCount()
            )
        }
    }

    fun runWebGpuProbe(context: Context) {
        refreshSystemSnapshot()
        _uiState.update {
            it.copy(
                diagnosticReport = it.diagnosticReport.copy(probeStatus = AdapterProbeStatus.PROBING)
            )
        }

        // Release previous probe view safely
        destroyProbeWebView()

        val activeWv = webViewPool.get(_uiState.value.activeTabId)
        if (activeWv != null && !_uiState.value.activeTab.isHome) {
            activeWv.evaluateJavascript(WebGpuGuardScripts.PROBE_SCRIPT, null)
            return
        }

        // Create a temporary hardware-accelerated headless probe WebView
        runCatching {
            val wv = WebView(context).apply {
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                setBackgroundColor(Color.TRANSPARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                addJavascriptInterface(
                    GpuBridge(
                        tabId = "probe",
                        onEvent = { _, _, _ -> },
                        onProbe = { json -> handleProbeJson(json, true) }
                    ),
                    GpuBridge.BRIDGE_NAME
                )
                loadDataWithBaseURL(
                    "https://localhost.gpu.probe/",
                    "<!doctype html><html><head><meta charset='utf-8'></head><body></body></html>",
                    "text/html",
                    "utf-8",
                    null
                )
            }
            probeWebView = wv
            viewModelScope.launch {
                delay(550)
                probeWebView?.evaluateJavascript(WebGpuGuardScripts.PROBE_SCRIPT, null)
                delay(4500)
                if (_uiState.value.diagnosticReport.probeStatus == AdapterProbeStatus.PROBING) {
                    _uiState.update {
                        it.copy(
                            diagnosticReport = it.diagnosticReport.copy(
                                probeStatus = AdapterProbeStatus.ERROR,
                                webGpuError = "انتهت مهلة فحص محوّل الرسوميات"
                            )
                        )
                    }
                    destroyProbeWebView()
                }
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    diagnosticReport = it.diagnosticReport.copy(
                        probeStatus = AdapterProbeStatus.ERROR,
                        webGpuError = err.message ?: "فشل إنشاء بيئة الفحص"
                    )
                )
            }
        }
    }

    fun handleProbeJson(json: String, cleanupProbeView: Boolean = false) {
        val obj = runCatching { JSONObject(json) }.getOrNull() ?: return
        val apiPresent = obj.optBoolean("webGpuApiPresent", false)
        val adapterObtained = obj.optBoolean("adapterObtained", false)
        val isFallback = obj.optBoolean("isFallbackAdapter", false)
        val errorMsg = obj.optString("webGpuError", "").takeIf { it.isNotBlank() }

        val status = when {
            adapterObtained && !isFallback -> AdapterProbeStatus.READY
            adapterObtained && isFallback -> AdapterProbeStatus.FALLBACK_ONLY
            !apiPresent -> AdapterProbeStatus.UNAVAILABLE
            else -> AdapterProbeStatus.ERROR
        }

        val mem = inspector.readMemorySnapshot()
        _uiState.update { state ->
            state.copy(
                memorySnapshot = mem,
                diagnosticReport = state.diagnosticReport.copy(
                    probeStatus = status,
                    webGpuApiPresent = apiPresent,
                    adapterObtained = adapterObtained,
                    isFallbackAdapter = isFallback,
                    adapterVendor = obj.optString("adapterVendor", "—"),
                    adapterArchitecture = obj.optString("adapterArchitecture", "—"),
                    adapterDevice = obj.optString("adapterDevice", "—"),
                    adapterDescription = obj.optString("adapterDescription", "—"),
                    webGpuError = errorMsg,
                    webGl2Supported = obj.optBoolean("webGl2Supported", false),
                    webGl1Supported = obj.optBoolean("webGl1Supported", false),
                    glVendor = obj.optString("glVendor", "—"),
                    glRenderer = obj.optString("glRenderer", "—"),
                    maxTextureSize = obj.optInt("maxTextureSize", 0),
                    hardwareConcurrency = obj.optInt("hardwareConcurrency", 0),
                    deviceMemoryGb = obj.optDouble("deviceMemoryGb", 0.0),
                    totalRamMb = mem.totalRamMb,
                    availableRamMb = mem.availableRamMb,
                    lowMemory = mem.lowMemory,
                    lastCheckedAt = System.currentTimeMillis()
                )
            )
        }
        if (cleanupProbeView) {
            destroyProbeWebView()
        }
    }

    fun setSingleGpuContextMode(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setSingleGpuContextMode(enabled)
            if (enabled) {
                hibernateOtherTabs()
            }
        }
    }

    fun setAutoAdapterRetry(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoAdapterRetry(enabled) }
    }

    fun setEnableWebGpuPolyfill(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setEnableWebGpuPolyfill(enabled)
            val activeId = _uiState.value.activeTabId
            updateTab(activeId) { it.copy(reloadNonce = it.reloadNonce + 1) }
            webViewPool.get(activeId)?.reload()
        }
    }

    fun setForceWebGpuPolyfill(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setForceWebGpuPolyfill(enabled)
            val activeId = _uiState.value.activeTabId
            updateTab(activeId) { it.copy(reloadNonce = it.reloadNonce + 1) }
            webViewPool.get(activeId)?.reload()
            _uiState.update {
                it.copy(
                    snackbarMessage = if (enabled) {
                        "تم إجبار محرك التوافق WebGPU → WebGL2"
                    } else {
                        "تمت العودة للوضع التلقائي (أصلي ثم WebGL2)"
                    }
                )
            }
        }
    }

    fun forceBridgeAndReloadActiveTab() {
        viewModelScope.launch {
            preferences.setEnableWebGpuPolyfill(true)
            preferences.setForceWebGpuPolyfill(true)
            freeGpuMemoryAndReload(enableCompat = true)
        }
    }

    fun setAutoHibernateHeavyTabs(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoHibernateHeavyTabs(enabled) }
    }

    fun setVramSaverMode(enabled: Boolean) {
        viewModelScope.launch { preferences.setVramSaverMode(enabled) }
    }

    fun setDefaultDesktopMode(enabled: Boolean) {
        viewModelScope.launch { preferences.setDefaultDesktopMode(enabled) }
    }

    fun setSearchEngine(engine: SearchEngine) {
        viewModelScope.launch { preferences.setSearchEngine(engine) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _uiState.update { state ->
            state.copy(tabs = state.tabs.map { if (it.id == tabId) transform(it) else it })
        }
    }

    private fun destroyProbeWebView() {
        probeWebView?.let { wv ->
            runCatching {
                wv.stopLoading()
                wv.removeJavascriptInterface(GpuBridge.BRIDGE_NAME)
                wv.destroy()
            }
        }
        probeWebView = null
    }

    override fun onCleared() {
        destroyProbeWebView()
        webViewPool.releaseAll()
        super.onCleared()
    }
}
