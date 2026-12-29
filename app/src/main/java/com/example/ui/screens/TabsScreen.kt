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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.ModeNight
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.browser.BrowserSettings
import com.example.browser.BrowserTab
import com.example.browser.HOME_URL
import com.example.browser.UrlUtils
import com.example.ui.components.GpuStatusBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.GpuTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.BrowserUiState

@Composable
fun TabsScreen(
    uiState: BrowserUiState,
    settings: BrowserSettings,
    onSelectTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onCloseTab: (String) -> Unit,
    onHibernateTab: (String) -> Unit,
    onHibernateOthers: () -> Unit,
    onCloseHeavy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val gpuColors = GpuTheme.colors
    val heavyCount = uiState.tabs.count { it.isHeavyGpu }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = scheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewTab,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.action_new_tab)) },
                containerColor = scheme.primary,
                contentColor = scheme.onPrimary,
                modifier = Modifier.testTag("fab_new_tab")
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "مدير التبويبات وسياقات GPU",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "تحكم مباشر في التبويبات التي تستهلك ذاكرة بطاقة الرسوميات لمنع تعذّر الوصول إلى WebGPU.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            // Live context counter card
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
                                    tint = scheme.primary
                                )
                                Column {
                                    Text(
                                        text = "${uiState.activeGpuContextCount} سياق GPU نشط الآن",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "${uiState.tabs.size} تبويب مفتوح • $heavyCount ثقيل رسومياً",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusPill(
                                label = if (settings.singleGpuContextMode) "عزل تلقائي" else "يدوي",
                                backgroundColor = if (settings.singleGpuContextMode) gpuColors.readyContainer else scheme.surfaceContainerHigh,
                                contentColor = if (settings.singleGpuContextMode) gpuColors.ready else scheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onHibernateOthers,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("hibernate_others_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CleaningServices,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "تعليق الخلفية",
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(start = 6.dp),
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = onCloseHeavy,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("close_heavy_tabs_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (heavyCount > 0) gpuColors.error else scheme.outline)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    tint = if (heavyCount > 0) gpuColors.error else scheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "إغلاق الثقيلة",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (heavyCount > 0) gpuColors.error else scheme.onSurface,
                                    modifier = Modifier.padding(start = 6.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            items(uiState.tabs, key = { it.id }) { tab ->
                TabCard(
                    tab = tab,
                    isActive = tab.id == uiState.activeTabId,
                    onClick = { onSelectTab(tab.id) },
                    onHibernate = { onHibernateTab(tab.id) },
                    onClose = { onCloseTab(tab.id) }
                )
            }
        }
    }
}

@Composable
private fun TabCard(
    tab: BrowserTab,
    isActive: Boolean,
    onClick: () -> Unit,
    onHibernate: () -> Unit,
    onClose: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val gpuColors = GpuTheme.colors
    val borderColor = when {
        isActive -> scheme.primary
        tab.gpuLevel == com.example.browser.GpuLoadLevel.ERROR -> gpuColors.error
        else -> scheme.outlineVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("tab_card_${tab.id}"),
        shape = RoundedCornerShape(18.dp),
        color = if (isActive) scheme.primaryContainer.copy(alpha = 0.25f) else scheme.surfaceContainerLow,
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isActive) scheme.primaryContainer else scheme.surfaceContainerHigh,
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    imageVector = if (tab.url == HOME_URL) Icons.Rounded.Home else Icons.Rounded.Language,
                    contentDescription = null,
                    tint = if (isActive) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = tab.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = UrlUtils.extractDomain(tab.url),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isActive) {
                        StatusPill(
                            label = "نشط",
                            backgroundColor = gpuColors.readyContainer,
                            contentColor = gpuColors.ready
                        )
                    }
                    GpuStatusBadge(
                        level = tab.gpuLevel,
                        isHibernated = tab.isHibernated,
                        compatibilityMode = tab.compatibilityMode
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!tab.isHome && !tab.isHibernated && !isActive) {
                    IconButton(
                        onClick = onHibernate,
                        modifier = Modifier.testTag("hibernate_tab_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ModeNight,
                            contentDescription = stringResource(R.string.action_hibernate_tab),
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_tab_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close_tab),
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
