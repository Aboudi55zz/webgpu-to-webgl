package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.browser.AppThemeMode
import com.example.browser.BrowserSettings
import com.example.browser.SearchEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.browserDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "gpu_browser_settings"
)

class BrowserPreferences(private val context: Context) {

    private object Keys {
        val SINGLE_GPU_CONTEXT = booleanPreferencesKey("single_gpu_context_mode")
        val AUTO_ADAPTER_RETRY = booleanPreferencesKey("auto_adapter_retry")
        val ENABLE_WEBGPU_POLYFILL = booleanPreferencesKey("enable_webgpu_polyfill")
        val FORCE_WEBGPU_POLYFILL = booleanPreferencesKey("force_webgpu_polyfill")
        val AUTO_HIBERNATE_HEAVY = booleanPreferencesKey("auto_hibernate_heavy_tabs")
        val VRAM_SAVER_MODE = booleanPreferencesKey("vram_saver_mode")
        val DEFAULT_DESKTOP_MODE = booleanPreferencesKey("default_desktop_mode")
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settingsFlow: Flow<BrowserSettings> = context.browserDataStore.data.map { prefs ->
        BrowserSettings(
            singleGpuContextMode = prefs[Keys.SINGLE_GPU_CONTEXT] ?: true,
            autoAdapterRetry = prefs[Keys.AUTO_ADAPTER_RETRY] ?: true,
            enableWebGpuPolyfill = prefs[Keys.ENABLE_WEBGPU_POLYFILL] ?: true,
            forceWebGpuPolyfill = prefs[Keys.FORCE_WEBGPU_POLYFILL] ?: false,
            autoHibernateHeavyTabs = prefs[Keys.AUTO_HIBERNATE_HEAVY] ?: true,
            vramSaverMode = prefs[Keys.VRAM_SAVER_MODE] ?: false,
            defaultDesktopMode = prefs[Keys.DEFAULT_DESKTOP_MODE] ?: false,
            searchEngine = SearchEngine.fromKey(prefs[Keys.SEARCH_ENGINE]),
            themeMode = AppThemeMode.fromKey(prefs[Keys.THEME_MODE])
        )
    }

    suspend fun setSingleGpuContextMode(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.SINGLE_GPU_CONTEXT] = enabled }
    }

    suspend fun setAutoAdapterRetry(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.AUTO_ADAPTER_RETRY] = enabled }
    }

    suspend fun setEnableWebGpuPolyfill(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.ENABLE_WEBGPU_POLYFILL] = enabled }
    }

    suspend fun setForceWebGpuPolyfill(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.FORCE_WEBGPU_POLYFILL] = enabled }
    }

    suspend fun setAutoHibernateHeavyTabs(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.AUTO_HIBERNATE_HEAVY] = enabled }
    }

    suspend fun setVramSaverMode(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.VRAM_SAVER_MODE] = enabled }
    }

    suspend fun setDefaultDesktopMode(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.DEFAULT_DESKTOP_MODE] = enabled }
    }

    suspend fun setSearchEngine(engine: SearchEngine) {
        context.browserDataStore.edit { it[Keys.SEARCH_ENGINE] = engine.storageKey }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.browserDataStore.edit { it[Keys.THEME_MODE] = mode.storageKey }
    }
}
