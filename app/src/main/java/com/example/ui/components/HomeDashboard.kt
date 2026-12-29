package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.browser.AdapterProbeStatus
import com.example.browser.BrowserSettings
import com.example.browser.DeviceMemorySnapshot
import com.example.browser.GpuDiagnosticReport
import com.example.browser.QuickSite
import com.example.browser.UrlUtils
import com.example.data.db.BookmarkEntity
import com.example.ui.theme.GpuTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun HomeDashboard(
    report: GpuDiagnosticReport,
    memory: DeviceMemorySnapshot,
    settings: BrowserSettings,
    activeGpuContexts: Int,
    bookmarks: List<BookmarkEntity>,
    onOpenUrl: (String) -> Unit,
    onRunProbe: () -> Unit,
    onFreeGpu: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val gpuColors = GpuTheme.colors
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_gpu_hero)
    } else {
        null
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero card with generated GPU wafer art
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = scheme.surfaceContainer,
                border = BorderStroke(1.dp, scheme.outlineVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                ) {
                    AsyncImage(
                        model = R.drawable.img_gpu_hero,
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xE60B1017),
                                        Color(0xB80B1017),
                                        Color(0x330B1017)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill(
                                label = when {
                                    settings.forceWebGpuPolyfill -> "جسر WebGPU → WebGL2 إجباري"
                                    settings.enableWebGpuPolyfill -> "جسر WebGPU → WebGL2 تلقائي"
                                    else -> "عزل سياق GPU مفعّل"
                                },
                                backgroundColor = Color(0xCC0C3629),
                                contentColor = Color(0xFF6EE7B7),
                                icon = Icons.Rounded.Shield
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "محرك تشغيل WebGPU مفعّل",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color(0xFFEAF2FA)
                            )
                            Text(
                                text = "يجرّب المحوّل الأصلي أولاً، وإذا لم يدعم هاتفك WebGPU ينتقل تلقائياً إلى جسر WebGL2 المدمج.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1),
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        }

        // Live GPU & Memory Telemetry Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = scheme.surfaceContainerLow,
                border = BorderStroke(1.dp, scheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "حالة محوّل الرسوميات والذاكرة",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        val (statusLabel, statusBg, statusFg) = when (report.probeStatus) {
                            AdapterProbeStatus.READY -> Triple("جاهز", gpuColors.readyContainer, gpuColors.ready)
                            AdapterProbeStatus.FALLBACK_ONLY -> Triple("بديل", gpuColors.warningContainer, gpuColors.warning)
                            AdapterProbeStatus.PROBING -> Triple("جاري الفحص", scheme.primaryContainer, scheme.primary)
                            AdapterProbeStatus.UNAVAILABLE, AdapterProbeStatus.ERROR -> Triple("تنبيه", gpuColors.errorContainer, gpuColors.error)
                            AdapterProbeStatus.NOT_TESTED -> Triple("غير مفحوص", scheme.surfaceContainerHigh, scheme.onSurfaceVariant)
                        }
                        StatusPill(label = statusLabel, backgroundColor = statusBg, contentColor = statusFg)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            title = "سياقات GPU النشطة",
                            value = "$activeGpuContexts / ${if (settings.singleGpuContextMode) "1" else "∞"}",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            title = "الذاكرة المتاحة",
                            value = if (memory.totalRamMb > 0) "${memory.availableRamMb} MB" else "—",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            title = "Vulkan",
                            value = if (report.vulkanSupported) report.vulkanVersion else "—",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (memory.totalRamMb > 0) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "استهلاك RAM النظام",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${(memory.usedPercent * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = if (memory.lowMemory) gpuColors.error else scheme.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(
                                progress = { memory.usedPercent },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = if (memory.usedPercent > 0.85f) gpuColors.error else scheme.primary,
                                trackColor = scheme.surfaceContainerHigh
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onRunProbe()
                                onOpenDiagnostics()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("home_probe_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.action_run_probe),
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(start = 6.dp),
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onFreeGpu,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("home_free_gpu_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.primary)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "تحرير",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Quick WebGPU & WebGL Test Sites
        item {
            Text(
                text = "مواقع اختبار WebGPU ورسوميات سريعة",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }

        val siteRows = UrlUtils.DEFAULT_QUICK_SITES.chunked(2)
        items(siteRows.size) { rowIndex ->
            val row = siteRows[rowIndex]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { site ->
                    QuickSiteCard(
                        site = site,
                        onClick = { onOpenUrl(site.url) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        // Saved Bookmarks
        if (bookmarks.isNotEmpty()) {
            item {
                Text(
                    text = "الإشارات المحفوظة",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp)
                )
            }
            val bmRows = bookmarks.take(6).chunked(2)
            items(bmRows.size) { idx ->
                val pair = bmRows[idx]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { bm ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenUrl(bm.url) },
                            shape = RoundedCornerShape(16.dp),
                            color = scheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, scheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmark,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bm.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = bm.domain,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = scheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = scheme.primary,
                maxLines = 1
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickSiteCard(
    site: QuickSite,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val gpuColors = GpuTheme.colors
    val tagColor = when (site.tag) {
        "تجربة فورية" -> gpuColors.ready
        "WebGPU" -> gpuColors.webGpu
        "WebGL2", "Shaders" -> gpuColors.warning
        else -> gpuColors.ready
    }
    val tagBg = when (site.tag) {
        "تجربة فورية" -> gpuColors.readyContainer
        "WebGPU" -> gpuColors.webGpuContainer
        "WebGL2", "Shaders" -> gpuColors.warningContainer
        else -> gpuColors.readyContainer
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("quick_site_${site.title.lowercase().replace(' ', '_')}"),
        shape = RoundedCornerShape(18.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (site.tag == "WebGPU") Icons.Rounded.Bolt else Icons.Rounded.Language,
                    contentDescription = null,
                    tint = tagColor,
                    modifier = Modifier.size(20.dp)
                )
                StatusPill(
                    label = site.tag,
                    backgroundColor = tagBg,
                    contentColor = tagColor
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = site.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = site.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
