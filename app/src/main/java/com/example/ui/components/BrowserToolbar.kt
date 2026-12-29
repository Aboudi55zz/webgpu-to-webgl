package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.browser.BrowserTab
import com.example.browser.GpuLoadLevel
import com.example.browser.SslState
import com.example.ui.theme.GpuTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun BrowserToolbar(
    activeTab: BrowserTab,
    addressInput: String,
    isEditingAddress: Boolean,
    onAddressChange: (String) -> Unit,
    onAddressFocusChange: (Boolean) -> Unit,
    onSubmitAddress: () -> Unit,
    onReloadOrStop: () -> Unit,
    onFreeGpu: () -> Unit,
    onToggleDesktop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val scheme = MaterialTheme.colorScheme
    val gpuColors = GpuTheme.colors

    val borderColor = when {
        isEditingAddress -> scheme.primary
        activeTab.gpuLevel == GpuLoadLevel.ERROR -> gpuColors.error
        else -> scheme.outlineVariant
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                color = scheme.surfaceContainer,
                border = BorderStroke(if (isEditingAddress) 1.5.dp else 1.dp, borderColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val sslIcon = when (activeTab.sslState) {
                        SslState.HOME -> Icons.Rounded.Search
                        SslState.SECURE -> Icons.Outlined.Lock
                        SslState.INSECURE, SslState.WARNING -> Icons.Outlined.LockOpen
                    }
                    val sslTint = when (activeTab.sslState) {
                        SslState.SECURE -> gpuColors.ready
                        SslState.INSECURE, SslState.WARNING -> gpuColors.warning
                        SslState.HOME -> scheme.onSurfaceVariant
                    }
                    Icon(
                        imageVector = sslIcon,
                        contentDescription = if (activeTab.sslState == SslState.SECURE) {
                            stringResource(R.string.cd_ssl_secure)
                        } else {
                            stringResource(R.string.cd_ssl_insecure)
                        },
                        tint = sslTint,
                        modifier = Modifier.size(18.dp)
                    )

                    // URL input stays LTR so domains and paths read properly
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            val displayText = if (isEditingAddress) {
                                addressInput
                            } else if (activeTab.isHome) {
                                ""
                            } else {
                                activeTab.url
                            }
                            if (displayText.isEmpty()) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                    Text(
                                        text = stringResource(R.string.url_hint),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            BasicTextField(
                                value = displayText,
                                onValueChange = onAddressChange,
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.5.sp,
                                    color = scheme.onSurface
                                ),
                                cursorBrush = SolidColor(scheme.primary),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Go
                                ),
                                keyboardActions = KeyboardActions(
                                    onGo = {
                                        focusManager.clearFocus()
                                        onSubmitAddress()
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("url_input")
                                    .onFocusChanged { onAddressFocusChange(it.isFocused) }
                            )
                        }
                    }

                    if (isEditingAddress && addressInput.isNotEmpty()) {
                        IconButton(
                            onClick = { onAddressChange("") },
                            modifier = Modifier.testTag("clear_url_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "مسح العنوان",
                                modifier = Modifier.size(18.dp),
                                tint = scheme.onSurfaceVariant
                            )
                        }
                    } else if (!activeTab.isHome) {
                        IconButton(
                            onClick = onReloadOrStop,
                            modifier = Modifier.testTag("reload_stop_button")
                        ) {
                            Icon(
                                imageVector = if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                contentDescription = stringResource(
                                    if (activeTab.isLoading) R.string.action_stop else R.string.action_reload
                                ),
                                modifier = Modifier.size(20.dp),
                                tint = scheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (!activeTab.isHome) {
                IconButton(
                    onClick = onToggleDesktop,
                    modifier = Modifier.testTag("desktop_mode_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DesktopWindows,
                        contentDescription = stringResource(R.string.cd_desktop_mode),
                        tint = if (activeTab.desktopMode) scheme.primary else scheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Surface(
                onClick = onFreeGpu,
                shape = RoundedCornerShape(14.dp),
                color = if (activeTab.gpuLevel == GpuLoadLevel.ERROR) {
                    gpuColors.errorContainer
                } else {
                    scheme.primaryContainer
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("free_gpu_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (activeTab.compatibilityMode) Icons.Rounded.Shield else Icons.Rounded.Memory,
                        contentDescription = stringResource(R.string.action_free_gpu),
                        tint = if (activeTab.gpuLevel == GpuLoadLevel.ERROR) gpuColors.error else scheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "GPU",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (activeTab.gpuLevel == GpuLoadLevel.ERROR) gpuColors.error else scheme.onPrimaryContainer
                    )
                }
            }
        }

        AnimatedVisibility(visible = activeTab.isLoading) {
            LinearProgressIndicator(
                progress = { (activeTab.progress.coerceIn(5, 100)) / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = scheme.primary,
                trackColor = scheme.surfaceContainerHigh
            )
        }
    }
}
