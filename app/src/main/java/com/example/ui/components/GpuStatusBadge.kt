package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.ModeNight
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.browser.GpuLoadLevel
import com.example.ui.theme.GpuTheme

@Composable
fun GpuStatusBadge(
    level: GpuLoadLevel,
    isHibernated: Boolean = false,
    compatibilityMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = GpuTheme.colors
    val scheme = MaterialTheme.colorScheme

    val (label, bg, fg, icon) = when {
        isHibernated -> Quad("معلّق", scheme.surfaceContainerHigh, scheme.onSurfaceVariant, Icons.Rounded.ModeNight)
        level == GpuLoadLevel.ERROR -> Quad("خطأ محوّل", colors.errorContainer, colors.error, Icons.Rounded.ErrorOutline)
        level == GpuLoadLevel.WEBGPU -> Quad("WebGPU", colors.webGpuContainer, colors.webGpu, Icons.Rounded.Bolt)
        level == GpuLoadLevel.POLYFILL -> Quad("WebGPU→GL2", colors.readyContainer, colors.ready, Icons.Rounded.Shield)
        level == GpuLoadLevel.WEBGL -> Quad("WebGL", colors.warningContainer, colors.warning, Icons.Rounded.Layers)
        compatibilityMode -> Quad("توافق", scheme.primaryContainer, scheme.primary, Icons.Rounded.Shield)
        else -> return
    }

    StatusPill(label = label, backgroundColor = bg, contentColor = fg, icon = icon, modifier = modifier)
}

@Composable
fun StatusPill(
    label: String,
    backgroundColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = backgroundColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
