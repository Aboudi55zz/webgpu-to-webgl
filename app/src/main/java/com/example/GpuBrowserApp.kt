package com.example

import android.app.Application
import com.example.browser.DeviceGpuInspector
import com.example.browser.WebViewPoolManager
import com.example.data.BrowserPreferences
import com.example.data.db.BrowserDatabase
import com.example.data.db.BrowserRepository

class AppContainer(application: Application) {
    val database: BrowserDatabase by lazy { BrowserDatabase.getInstance(application) }
    val repository: BrowserRepository by lazy { BrowserRepository(database.browserDao()) }
    val preferences: BrowserPreferences by lazy { BrowserPreferences(application) }
    val gpuInspector: DeviceGpuInspector by lazy { DeviceGpuInspector(application) }
    val webViewPool: WebViewPoolManager by lazy { WebViewPoolManager() }
}

class GpuBrowserApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) {
            container.webViewPool.hibernateAllInactive()
        }
    }
}
