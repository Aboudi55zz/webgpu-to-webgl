package com.example.browser

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.webkit.WebView

class DeviceGpuInspector(private val context: Context) {

    fun readMemorySnapshot(): DeviceMemorySnapshot {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return DeviceMemorySnapshot()
        val info = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(info)
        val mb = 1024L * 1024L
        return DeviceMemorySnapshot(
            totalRamMb = info.totalMem / mb,
            availableRamMb = info.availMem / mb,
            lowMemory = info.lowMemory
        )
    }

    fun inspectSystemCapabilities(hardwareAccelerated: Boolean): GpuDiagnosticReport {
        val memory = readMemorySnapshot()
        val pm = context.packageManager

        val webViewPkg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { WebView.getCurrentWebViewPackage() }.getOrNull()
        } else {
            null
        }

        val vulkanSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL)
        } else {
            false
        }

        val vulkanVersion = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && vulkanSupported) {
            val features = runCatching { pm.systemAvailableFeatures }.getOrNull().orEmpty()
            val vulkanFeature = features.firstOrNull {
                it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION
            }
            if (vulkanFeature != null) formatVulkanVersion(vulkanFeature.version) else "مدعوم"
        } else {
            "غير متوفر"
        }

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val glesVersion = activityManager?.deviceConfigurationInfo?.glEsVersion ?: "غير معروف"

        return GpuDiagnosticReport(
            probeStatus = AdapterProbeStatus.NOT_TESTED,
            webViewPackage = webViewPkg?.packageName ?: "Android WebView",
            webViewVersion = webViewPkg?.versionName ?: "غير معروف",
            hardwareAccelerated = hardwareAccelerated,
            vulkanSupported = vulkanSupported,
            vulkanVersion = vulkanVersion,
            glesVersion = "OpenGL ES $glesVersion",
            totalRamMb = memory.totalRamMb,
            availableRamMb = memory.availableRamMb,
            lowMemory = memory.lowMemory
        )
    }

    private fun formatVulkanVersion(version: Int): String {
        val major = (version ushr 22) and 0x7F
        val minor = (version ushr 12) and 0x3FF
        val patch = version and 0xFFF
        return if (major > 0) "$major.$minor.$patch" else "1.0+"
    }
}
