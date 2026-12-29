package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.browser.GpuDiagnosticReport
import com.example.data.db.GpuEventEntity
import com.example.ui.components.StatusPill
import com.example.ui.theme.GpuTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.BrowserUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DiagnosticsScreen(
    uiState: BrowserUiState,
    events: List<GpuEventEntity>,
    onRunProbe: () -> Unit,
    onFreeGpu: () -> Unit,
    onClearEvents: () -> Unit,
    modifier: Modifier = Modifier
) {
    val report = uiState.diagnosticReport
    val scheme = MaterialTheme.colorScheme
    val gpuColors = GpuTheme.colors
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_adapter_shield)
    } else {
        null
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Shield Artwork Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = scheme.surfaceContainerLow,
                border = BorderStroke(1.dp, scheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AsyncImage(
                        model = R.drawable.img_adapter_shield,
                        contentDescription = stringResource(R.string.cd_adapter_shield),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val (title, pillLabel, pillBg, pillFg) = probePresentation(report.probeStatus, gpuColors, scheme)
                        StatusPill(label = pillLabel, backgroundColor = pillBg, contentColor = pillFg)
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = when (report.probeStatus) {
                                AdapterProbeStatus.READY -> "المحوّل الرسومي متاح ويعمل داخل WebView بنجاح."
                                AdapterProbeStatus.FALLBACK_ONLY -> "يعمل عبر محوّل احتياطي (Fallback) لتفادي التوقف."
                                AdapterProbeStatus.UNAVAILABLE -> "إصدار WebView على هذا الجهاز لا يعرض navigator.gpu."
                                AdapterProbeStatus.ERROR -> report.webGpuError ?: "تعذّر الوصول لمحوّل WebGPU."
                                AdapterProbeStatus.PROBING -> "جاري اختبار محوّل WebGPU و WebGL2 داخل محرك المتصفح..."
                                AdapterProbeStatus.NOT_TESTED -> "اضغط فحص المحوّل لإجراء اختبار فعلي مباشر على جهازك."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRunProbe,
                    enabled = report.probeStatus != AdapterProbeStatus.PROBING,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("run_gpu_probe_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (report.probeStatus == AdapterProbeStatus.PROBING) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = scheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = if (report.probeStatus == AdapterProbeStatus.PROBING) "جاري الفحص…" else stringResource(R.string.action_run_probe),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 8.dp),
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onFreeGpu,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("diag_free_gpu_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CleaningServices,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "تحرير GPU",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }
        }

        // Adapter & WebGL Specs Card
        item {
            DiagnosticSectionCard(title = "تفاصيل المحوّل ومحرك العرض") {
                SpecRow("واجهة WebGPU (navigator.gpu)", if (report.webGpuApiPresent) "متوفرة" else "غير متوفرة", report.webGpuApiPresent)
                SpecRow("الحصول على محوّل (requestAdapter)", if (report.adapterObtained) "نجح" else "لم يُختبر / فشل", report.adapterObtained)
                if (report.adapterVendor != "—") {
                    SpecRow("مُصنّع المحوّل", report.adapterVendor, mono = true)
                }
                if (report.adapterArchitecture != "—") {
                    SpecRow("المعمارية", report.adapterArchitecture, mono = true)
                }
                SpecRow("WebGL2", if (report.webGl2Supported) "مدعوم" else "غير متاح", report.webGl2Supported)
                SpecRow("معالج الرسوميات (Renderer)", report.glRenderer, mono = true)
                SpecRow("أقصى حجم نسيج (Texture)", if (report.maxTextureSize > 0) "${report.maxTextureSize} px" else "—", mono = true)
            }
        }

        // System Hardware Card
        item {
            DiagnosticSectionCard(title = "عتاد الجهاز و Android WebView") {
                SpecRow("حزمة WebView", report.webViewPackage, mono = true)
                SpecRow("إصدار WebView", report.webViewVersion, mono = true)
                SpecRow("التسريع العتادي (HW Accel)", if (report.hardwareAccelerated) "مفعّل" else "معطّل", report.hardwareAccelerated)
                SpecRow("دعم Vulkan", if (report.vulkanSupported) report.vulkanVersion else "غير مدعوم", report.vulkanSupported)
                SpecRow("OpenGL ES", report.glesVersion, mono = true)
                SpecRow("الذاكرة المتاحة / الكلية", "${uiState.memorySnapshot.availableRamMb} / ${uiState.memorySnapshot.totalRamMb} MB", mono = true)
                SpecRow("سياقات GPU النشطة بالمتصفح", "${uiState.activeGpuContextCount}", mono = true)
            }
        }

        // Transparent Technical Guidance Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = scheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "كيف يشغّل المتصفح ألعاب WebGPU؟",
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface
                        )
                        Text(
                            text = "• أولاً يطلب محوّل WebGPU الأصلي بالتسريع العتادي مع عزل التبويبات الخلفية (سياق واحد نشط) لمنع نفاد VRAM.\n• عند غياب WebGPU أو فشل requestAdapter()، يفعّل تلقائياً جسر WebGPU → WebGL2 المدمج (مع تحويل مبدئي لشيدرات WGSL البسيطة إلى GLSL ES 3.00 واحتياطي Canvas 2D).\n• حدود مهمة بصراحة: الألعاب البسيطة ومشاهد الرسم القياسية تعمل عبر الجسر، أما ألعاب 3D الثقيلة جداً التي تعتمد على WGSL Compute Shaders متقدمة فما زالت تتطلب دعماً أصلياً من Android System WebView وبطاقة الرسوميات.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurface.copy(alpha = 0.88f)
                        )
                    }
                }
            }
        }

        // Recovery Events Log
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Memory, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "سجل أحداث واسترداد GPU",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                if (events.isNotEmpty()) {
                    IconButton(
                        onClick = onClearEvents,
                        modifier = Modifier.testTag("clear_gpu_events_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "مسح سجل الأحداث",
                            tint = scheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (events.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, scheme.outlineVariant)
                ) {
                    Text(
                        text = "لا توجد أخطاء أو عمليات استرداد مسجلة حتى الآن. سيظهر هنا كل حدث متعلق بمحوّل WebGPU أو فقدان سياق WebGL.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(events.take(25), key = { it.id }) { event ->
                EventLogRow(event = event)
            }
        }
    }
}

@Composable
private fun DiagnosticSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun SpecRow(
    label: String,
    value: String,
    highlightOk: Boolean? = null,
    mono: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val gpuColors = GpuTheme.colors
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.weight(0.55f)
            )
            Text(
                text = value,
                style = if (mono) {
                    MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                } else {
                    MaterialTheme.typography.labelLarge
                },
                color = when (highlightOk) {
                    true -> gpuColors.ready
                    false -> gpuColors.error
                    null -> scheme.onSurface
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(0.45f)
            )
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
    }
}

@Composable
private fun EventLogRow(event: GpuEventEntity) {
    val scheme = MaterialTheme.colorScheme
    val gpuColors = GpuTheme.colors
    val formatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    val timeText = formatter.format(Date(event.timestamp))

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = if (event.resolved) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = if (event.resolved) gpuColors.ready else gpuColors.error,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = event.eventType,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = if (event.resolved) gpuColors.ready else gpuColors.error
                    )
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = scheme.onSurfaceVariant
                    )
                }
                Text(
                    text = event.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurface
                )
                Text(
                    text = event.url,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private data class ProbePresentation(
    val title: String,
    val pillLabel: String,
    val pillBg: androidx.compose.ui.graphics.Color,
    val pillFg: androidx.compose.ui.graphics.Color
)

private fun probePresentation(
    status: AdapterProbeStatus,
    gpuColors: com.example.ui.theme.GpuSemanticColors,
    scheme: androidx.compose.material3.ColorScheme
): ProbePresentation = when (status) {
    AdapterProbeStatus.READY -> ProbePresentation(
        "محوّل WebGPU يعمل",
        "متوافق",
        gpuColors.readyContainer,
        gpuColors.ready
    )
    AdapterProbeStatus.FALLBACK_ONLY -> ProbePresentation(
        "محوّل احتياطي فقط",
        "Fallback",
        gpuColors.warningContainer,
        gpuColors.warning
    )
    AdapterProbeStatus.PROBING -> ProbePresentation(
        "جاري فحص العتاد…",
        "اختبار",
        scheme.primaryContainer,
        scheme.primary
    )
    AdapterProbeStatus.UNAVAILABLE -> ProbePresentation(
        "WebGPU غير متاح",
        "تحديث مطلوب",
        gpuColors.warningContainer,
        gpuColors.warning
    )
    AdapterProbeStatus.ERROR -> ProbePresentation(
        "خطأ في الوصول للمحوّل",
        "خطأ",
        gpuColors.errorContainer,
        gpuColors.error
    )
    AdapterProbeStatus.NOT_TESTED -> ProbePresentation(
        "جاهز لإجراء الفحص",
        "غير مفحوص",
        scheme.surfaceContainerHigh,
        scheme.onSurfaceVariant
    )
}
