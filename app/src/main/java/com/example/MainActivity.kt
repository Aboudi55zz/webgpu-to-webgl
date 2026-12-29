package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.browser.AppDestination
import com.example.browser.AppThemeMode
import com.example.ui.screens.BrowserScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TabsScreen
import com.example.ui.theme.GpuBrowserTheme
import com.example.ui.viewmodel.BrowserViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: BrowserViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                GpuBrowserTheme(darkTheme = darkTheme) {
                    GpuBrowserRoot(viewModel = viewModel)
                }
            }
        }
    }
}

private data class NavItem(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val NAV_ITEMS = listOf(
    NavItem(AppDestination.BROWSER, R.string.nav_browser, Icons.Rounded.Language, Icons.Outlined.Language, "nav_browser"),
    NavItem(AppDestination.TABS, R.string.nav_tabs, Icons.Rounded.Tab, Icons.Outlined.Tab, "nav_tabs"),
    NavItem(AppDestination.DIAGNOSTICS, R.string.nav_gpu, Icons.Rounded.Memory, Icons.Outlined.Memory, "nav_gpu"),
    NavItem(AppDestination.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
private fun GpuBrowserRoot(viewModel: BrowserViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val gpuEvents by viewModel.gpuEvents.collectAsStateWithLifecycle()
    val isBookmarked by viewModel.isCurrentPageBookmarked.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // Back navigation handling for secondary screens and WebView history
    BackHandler(enabled = uiState.destination != AppDestination.BROWSER || !uiState.activeTab.isHome) {
        if (uiState.destination != AppDestination.BROWSER) {
            viewModel.selectDestination(AppDestination.BROWSER)
        } else {
            viewModel.goBackInActiveTab()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        NAV_ITEMS.forEach { item ->
                            val selected = uiState.destination == item.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(item.destination) },
                                icon = {
                                    NavIconWithBadge(
                                        item = item,
                                        selected = selected,
                                        tabCount = uiState.tabs.size,
                                        hasGpuError = uiState.activeTab.gpuLevel == com.example.browser.GpuLoadLevel.ERROR
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag(item.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        NAV_ITEMS.forEach { item ->
                            val selected = uiState.destination == item.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(item.destination) },
                                icon = {
                                    NavIconWithBadge(
                                        item = item,
                                        selected = selected,
                                        tabCount = uiState.tabs.size,
                                        hasGpuError = uiState.activeTab.gpuLevel == com.example.browser.GpuLoadLevel.ERROR
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag(item.tag)
                            )
                        }
                    }
                }

                when (uiState.destination) {
                    AppDestination.BROWSER -> BrowserScreen(
                        uiState = uiState,
                        settings = settings,
                        bookmarks = bookmarks,
                        isBookmarked = isBookmarked,
                        viewModel = viewModel,
                        onRunProbe = { viewModel.runWebGpuProbe(context) }
                    )
                    AppDestination.TABS -> TabsScreen(
                        uiState = uiState,
                        settings = settings,
                        onSelectTab = viewModel::switchToTab,
                        onNewTab = { viewModel.openUrlInNewTab(com.example.browser.HOME_URL) },
                        onCloseTab = viewModel::closeTab,
                        onHibernateTab = viewModel::hibernateTab,
                        onHibernateOthers = viewModel::hibernateOtherTabs,
                        onCloseHeavy = viewModel::closeHeavyGpuTabs
                    )
                    AppDestination.DIAGNOSTICS -> DiagnosticsScreen(
                        uiState = uiState,
                        events = gpuEvents,
                        onRunProbe = { viewModel.runWebGpuProbe(context) },
                        onFreeGpu = { viewModel.freeGpuMemoryAndReload(enableCompat = false) },
                        onClearEvents = viewModel::clearGpuEvents
                    )
                    AppDestination.SETTINGS -> SettingsScreen(
                        settings = settings,
                        bookmarks = bookmarks,
                        history = history,
                        viewModel = viewModel,
                        onOpenUrl = viewModel::navigateActiveTab
                    )
                }
            }
        }
    }
}

@Composable
private fun NavIconWithBadge(
    item: NavItem,
    selected: Boolean,
    tabCount: Int,
    hasGpuError: Boolean
) {
    val iconVector = if (selected) item.selectedIcon else item.unselectedIcon
    val label = stringResource(item.labelRes)
    when (item.destination) {
        AppDestination.TABS -> BadgedBox(
            badge = {
                Badge { Text(tabCount.toString()) }
            }
        ) {
            Icon(iconVector, contentDescription = label)
        }
        AppDestination.DIAGNOSTICS -> if (hasGpuError) {
            BadgedBox(badge = { Badge() }) {
                Icon(iconVector, contentDescription = label)
            }
        } else {
            Icon(iconVector, contentDescription = label)
        }
        else -> Icon(iconVector, contentDescription = label)
    }
}
