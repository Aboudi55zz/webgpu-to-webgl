package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.browser.BrowserSettings
import com.example.browser.HOME_URL
import com.example.data.db.BookmarkEntity
import com.example.ui.components.BrowserToolbar
import com.example.ui.components.GpuRecoveryBanner
import com.example.ui.components.GpuStatusBadge
import com.example.ui.components.HomeDashboard
import com.example.ui.components.WebViewContainer
import com.example.ui.viewmodel.BrowserUiState
import com.example.ui.viewmodel.BrowserViewModel

@Composable
fun BrowserScreen(
    uiState: BrowserUiState,
    settings: BrowserSettings,
    bookmarks: List<BookmarkEntity>,
    isBookmarked: Boolean,
    viewModel: BrowserViewModel,
    onRunProbe: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTab = uiState.activeTab
    val scheme = MaterialTheme.colorScheme

    Column(modifier = modifier.fillMaxSize()) {
        BrowserToolbar(
            activeTab = activeTab,
            addressInput = uiState.addressInput,
            isEditingAddress = uiState.isEditingAddress,
            onAddressChange = viewModel::onAddressInputChange,
            onAddressFocusChange = viewModel::onAddressFocusChange,
            onSubmitAddress = { viewModel.submitAddress() },
            onReloadOrStop = viewModel::reloadOrStopActiveTab,
            onFreeGpu = { viewModel.freeGpuMemoryAndReload(enableCompat = false) },
            onToggleDesktop = viewModel::toggleDesktopMode
        )

        GpuRecoveryBanner(
            banner = uiState.gpuBanner?.takeIf { it.tabId == activeTab.id },
            onFreeAndRetry = { viewModel.freeGpuMemoryAndReload(enableCompat = false) },
            onCompatReload = { viewModel.forceBridgeAndReloadActiveTab() },
            onDismiss = viewModel::dismissGpuBanner
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (activeTab.isHome) {
                HomeDashboard(
                    report = uiState.diagnosticReport,
                    memory = uiState.memorySnapshot,
                    settings = settings,
                    activeGpuContexts = uiState.activeGpuContextCount,
                    bookmarks = bookmarks,
                    onOpenUrl = viewModel::navigateActiveTab,
                    onRunProbe = onRunProbe,
                    onFreeGpu = { viewModel.freeGpuMemoryAndReload(enableCompat = false) },
                    onOpenDiagnostics = { viewModel.selectDestination(com.example.browser.AppDestination.DIAGNOSTICS) }
                )
            } else {
                WebViewContainer(
                    tab = activeTab,
                    settings = settings,
                    poolManager = viewModel.webViewPool,
                    onWebViewAttached = viewModel::onWebViewAttached,
                    onPageStarted = viewModel::onPageStarted,
                    onPageProgress = viewModel::onPageProgress,
                    onPageTitle = viewModel::onPageTitle,
                    onPageFinished = viewModel::onPageFinished,
                    onScrollChanged = viewModel::onScrollChanged,
                    onSslWarning = viewModel::onSslWarning,
                    onRenderProcessGone = viewModel::onRenderProcessGone,
                    onGpuEvent = viewModel::onGpuBridgeEvent,
                    onProbeResult = { json -> viewModel.handleProbeJson(json, false) }
                )
            }
        }

        // Compact quick-action bar when browsing a web page
        if (!activeTab.isHome) {
            HorizontalDivider(color = scheme.outlineVariant)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = scheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { viewModel.goBackInActiveTab() },
                            modifier = Modifier.testTag("browser_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = scheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { viewModel.goForwardInActiveTab() },
                            enabled = activeTab.canGoForward,
                            modifier = Modifier.testTag("browser_forward_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = stringResource(R.string.action_forward),
                                tint = if (activeTab.canGoForward) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.4f)
                            )
                        }
                        IconButton(
                            onClick = { viewModel.navigateActiveTab(HOME_URL) },
                            modifier = Modifier.testTag("browser_home_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = stringResource(R.string.action_home),
                                tint = scheme.onSurface
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GpuStatusBadge(
                            level = activeTab.gpuLevel,
                            isHibernated = activeTab.isHibernated,
                            compatibilityMode = activeTab.compatibilityMode
                        )
                        Surface(
                            onClick = viewModel::toggleCompatibilityModeOnActiveTab,
                            shape = RoundedCornerShape(10.dp),
                            color = if (activeTab.compatibilityMode) scheme.primaryContainer else scheme.surfaceContainer,
                            border = BorderStroke(1.dp, if (activeTab.compatibilityMode) scheme.primary else scheme.outlineVariant),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("toggle_compat_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = "وضع التوافق",
                                    modifier = Modifier.size(15.dp),
                                    tint = if (activeTab.compatibilityMode) scheme.primary else scheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (activeTab.compatibilityMode) "توافق" else "قياسي",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (activeTab.compatibilityMode) scheme.onPrimaryContainer else scheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = viewModel::toggleBookmarkForActiveTab,
                            modifier = Modifier.testTag("bookmark_button")
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = stringResource(
                                    if (isBookmarked) R.string.action_remove_bookmark else R.string.action_bookmark
                                ),
                                tint = if (isBookmarked) scheme.primary else scheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.sslWarningUrl != null) {
        AlertDialog(
            onDismissRequest = { viewModel.onSslWarning(null) },
            title = { Text("تم حظر اتصال غير آمن") },
            text = {
                Text("شهادة الأمان للموقع (${uiState.sslWarningUrl}) غير موثوقة أو منتهية الصلاحية. تم إيقاف التحميل لحماية بياناتك.")
            },
            confirmButton = {
                TextButton(onClick = { viewModel.onSslWarning(null) }) {
                    Text("حسناً")
                }
            }
        )
    }
}
