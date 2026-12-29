package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.browser.AppThemeMode
import com.example.browser.BrowserSettings
import com.example.browser.SearchEngine
import com.example.data.db.BookmarkEntity
import com.example.data.db.HistoryEntity
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.BrowserViewModel

@Composable
fun SettingsScreen(
    settings: BrowserSettings,
    bookmarks: List<BookmarkEntity>,
    history: List<HistoryEntity>,
    viewModel: BrowserViewModel,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    var showBookmarksDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "إعدادات المتصفح وحماية GPU",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "تحكم في سلوك إدارة سياقات الرسوميات، محرك البحث، المظهر، والسجل.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }
        }

        // GPU Protection Group
        item {
            SettingsCard(
                title = "حماية WebGPU وإدارة الذاكرة",
                icon = Icons.Rounded.Memory
            ) {
                ToggleRow(
                    title = "محرك توافق WebGPU → WebGL2 التلقائي",
                    subtitle = "يشغّل واجهات WebGPU وألعابها الخفيفة عبر WebGL2 تلقائياً على الهواتف غير المدعومة",
                    checked = settings.enableWebGpuPolyfill,
                    onCheckedChange = viewModel::setEnableWebGpuPolyfill,
                    tag = "switch_enable_polyfill"
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                ToggleRow(
                    title = "إجبار وضع محاكاة WebGL2",
                    subtitle = "استخدام جسر WebGL2 مباشرةً حتى لو حاول الموقع فتح WebGPU الأصلي وفشل",
                    checked = settings.forceWebGpuPolyfill,
                    onCheckedChange = viewModel::setForceWebGpuPolyfill,
                    tag = "switch_force_polyfill"
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                ToggleRow(
                    title = "عزل سياق GPU واحد نشط",
                    subtitle = "تدمير WebView للتبويبات الخلفية تلقائياً لتحرير VRAM فوراً",
                    checked = settings.singleGpuContextMode,
                    onCheckedChange = viewModel::setSingleGpuContextMode,
                    tag = "switch_single_gpu"
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                ToggleRow(
                    title = "إعادة محاولة طلب المحوّل تلقائياً",
                    subtitle = "يجرب low-power و forceFallbackAdapter عند فشل requestAdapter",
                    checked = settings.autoAdapterRetry,
                    onCheckedChange = viewModel::setAutoAdapterRetry,
                    tag = "switch_auto_retry"
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                ToggleRow(
                    title = "وضع توفير ذاكرة الرسوميات (VRAM)",
                    subtitle = "تفعيل وضع التوافق الخفيف تلقائياً على التبويبات الجديدة",
                    checked = settings.vramSaverMode,
                    onCheckedChange = viewModel::setVramSaverMode,
                    tag = "switch_vram_saver"
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                ToggleRow(
                    title = "وضع سطح المكتب الافتراضي",
                    subtitle = "طلب نسخة سطح المكتب عند فتح تبويبات جديدة",
                    checked = settings.defaultDesktopMode,
                    onCheckedChange = viewModel::setDefaultDesktopMode,
                    tag = "switch_desktop_default"
                )
            }
        }

        // Search Engine & Theme Group
        item {
            SettingsCard(
                title = "المظهر ومحرك البحث",
                icon = Icons.Rounded.Palette
            ) {
                Text(
                    text = "سمة الواجهة",
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(mode.labelAr) },
                            modifier = Modifier.testTag("theme_chip_${mode.storageKey}")
                        )
                    }
                }
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                Text(
                    text = "محرك البحث",
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchEngine.entries.forEach { engine ->
                        FilterChip(
                            selected = settings.searchEngine == engine,
                            onClick = { viewModel.setSearchEngine(engine) },
                            label = { Text(engine.labelAr) },
                            modifier = Modifier.testTag("search_chip_${engine.storageKey}")
                        )
                    }
                }
            }
        }

        // Data & History Group
        item {
            SettingsCard(
                title = "الإشارات والسجل والتخزين المؤقت",
                icon = Icons.Rounded.Language
            ) {
                ActionRow(
                    icon = Icons.Rounded.Bookmark,
                    title = "الإشارات المرجعية",
                    subtitle = "${bookmarks.size} موقع محفوظ محلياً",
                    onClick = { showBookmarksDialog = true },
                    tag = "open_bookmarks_row"
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                ActionRow(
                    icon = Icons.Rounded.History,
                    title = "سجل التصفح",
                    subtitle = "${history.size} زيارة مسجلة محلياً",
                    onClick = { showHistoryDialog = true },
                    tag = "open_history_row"
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = viewModel::clearBrowserCache,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("clear_cache_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(R.string.action_clear_cache),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(start = 6.dp),
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = viewModel::clearHistory,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("clear_history_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(R.string.action_clear_history),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(start = 6.dp),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    if (showBookmarksDialog) {
        AlertDialog(
            onDismissRequest = { showBookmarksDialog = false },
            title = { Text("الإشارات المرجعية (${bookmarks.size})") },
            text = {
                if (bookmarks.isEmpty()) {
                    Text("لا توجد إشارات محفوظة بعد.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(bookmarks, key = { it.id }) { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showBookmarksDialog = false
                                        onOpenUrl(bm.url)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bm.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        bm.domain,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                IconButton(onClick = { viewModel.removeBookmark(bm.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBookmarksDialog = false }) { Text("إغلاق") }
            }
        )
    }

    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = { Text("سجل التصفح (${history.size})") },
            text = {
                if (history.isEmpty()) {
                    Text("سجل التصفح فارغ.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(history.take(50), key = { it.id }) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showHistoryDialog = false
                                        onOpenUrl(entry.url)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        entry.domain + if (entry.hadGpuUsage) " • GPU" else "",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteHistoryItem(entry.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistoryDialog = false }) { Text("إغلاق") }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(20.dp))
                Text(text = title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}
