package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DiagnosticEntity
import com.example.domain.model.DnsServerResult
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryMonoStyle
import com.example.ui.viewmodel.WifiOptimizerUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DiagnosticsScreen(
    uiState: WifiOptimizerUiState,
    onStartSpeedTest: () -> Unit,
    onCancelSpeedTest: () -> Unit,
    onRunDnsBenchmark: () -> Unit,
    onOpenNetworkSettings: () -> Unit,
    onDeleteHistoryEntry: (Int) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val speed = uiState.speedPingResult
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    val fastestReachableDns = uiState.dnsResults
        .filter { it.isReachable && it.latencyMs != null }
        .minByOrNull { it.latencyMs ?: Int.MAX_VALUE }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "مختبر السرعة و DNS",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "قياس فعلي لسرعة التحميل، البنغ، التذبذب، وأسرع خادم DNS",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Speed & Ping Lab Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                                Icon(Icons.Filled.Speed, contentDescription = null, tint = SignalCyan)
                                Text(
                                    text = "اختبار السرعة والاستجابة",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Button(
                                onClick = { if (speed.isRunning) onCancelSpeedTest() else onStartSpeedTest() },
                                colors = if (speed.isRunning) {
                                    ButtonDefaults.buttonColors(containerColor = SignalCoral)
                                } else {
                                    ButtonDefaults.buttonColors()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("speed_test_action_button")
                            ) {
                                Icon(
                                    imageVector = if (speed.isRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (speed.isRunning) "إيقاف" else "بدء الاختبار")
                            }
                        }

                        // Big Speed Number
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (speed.downloadMbps > 0f) "%.1f".format(speed.downloadMbps) else "--.-",
                                style = TelemetryMonoStyle.copy(fontSize = 44.sp),
                                color = if (speed.downloadMbps > 0f) SignalEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Mbps سرعة التحميل",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (speed.isRunning || speed.progress > 0f) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                LinearProgressIndicator(
                                    progress = { speed.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = SignalCyan,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                                if (speed.stageLabel.isNotBlank()) {
                                    Text(
                                        text = speed.stageLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        // Ping / Jitter / Loss Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricMiniCard(
                                label = "متوسط Ping",
                                value = if (speed.pingAvgMs > 0) "${speed.pingAvgMs} ms" else "--",
                                accent = SignalCyan,
                                modifier = Modifier.weight(1f)
                            )
                            MetricMiniCard(
                                label = "التذبذب Jitter",
                                value = if (speed.pingAvgMs > 0) "${speed.jitterMs} ms" else "--",
                                accent = if (speed.jitterMs > 25) SignalAmber else SignalEmerald,
                                modifier = Modifier.weight(1f)
                            )
                            MetricMiniCard(
                                label = "فقدان الحزم",
                                value = if (speed.completedTimestampMs > 0 || speed.isRunning) "${speed.packetLossPercent}%" else "--",
                                accent = if (speed.packetLossPercent > 0) SignalCoral else SignalEmerald,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        speed.errorMessage?.let { err ->
                            Surface(
                                color = SignalCoral.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SignalCoral,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            // DNS Latency Benchmark Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Dns, contentDescription = null, tint = SignalEmerald)
                                Column {
                                    Text(
                                        text = "فحص أسرع خادم DNS",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "اختيار DNS أسرع يقلل تأخر فتح المواقع والتطبيقات",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = onRunDnsBenchmark,
                                enabled = !uiState.isDnsBenchmarking,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("run_dns_benchmark_button")
                            ) {
                                if (uiState.isDnsBenchmarking) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Text("فحص")
                                }
                            }
                        }

                        val maxLatency = uiState.dnsResults.mapNotNull { it.latencyMs }.maxOrNull()?.coerceAtLeast(50) ?: 100
                        uiState.dnsResults.forEach { server ->
                            DnsResultRow(
                                server = server,
                                isFastest = fastestReachableDns?.primaryIp == server.primaryIp && !server.isCurrentNetworkDns,
                                maxLatency = maxLatency,
                                onCopyHostname = {
                                    clipboard.setText(AnnotatedString(server.privateDnsHostname))
                                    Toast.makeText(
                                        context,
                                        "تم نسخ عنوان Private DNS: ${server.privateDnsHostname}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenNetworkSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("open_private_dns_settings_button")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("فتح إعدادات الشبكة لتفعيل Private DNS")
                        }
                    }
                }
            }

            // Diagnostic History Header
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
                        Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "سجل القياسات المحفوظة",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    if (uiState.diagnosticHistory.isNotEmpty()) {
                        TextButton(
                            onClick = onClearHistory,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_history_button")
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("مسح الكل")
                        }
                    }
                }
            }

            if (uiState.diagnosticHistory.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "لا توجد اختبارات محفوظة بعد. شغّل اختبار السرعة لحفظ النتائج ومقارنتها بعد تعديل قناة الراوتر.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(uiState.diagnosticHistory, key = { it.id }) { entry ->
                    HistoryEntryCard(
                        entry = entry,
                        onDelete = { onDeleteHistoryEntry(entry.id) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun MetricMiniCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = TelemetryMonoStyle.copy(fontSize = 15.sp),
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DnsResultRow(
    server: DnsServerResult,
    isFastest: Boolean,
    maxLatency: Int,
    onCopyHostname: () -> Unit
) {
    val latency = server.latencyMs
    val barFraction = if (latency != null) (latency.toFloat() / maxLatency.toFloat()).coerceIn(0.08f, 1f) else 0f
    val barColor = when {
        latency == null -> MaterialTheme.colorScheme.outline
        isFastest || latency <= 30 -> SignalEmerald
        latency <= 70 -> SignalCyan
        else -> SignalAmber
    }

    Surface(
        color = if (isFastest) SignalEmerald.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        shape = RoundedCornerShape(14.dp),
        border = if (isFastest) BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.5f)) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = server.name,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp)
                    )
                    if (isFastest) {
                        Surface(
                            color = SignalEmerald.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "الأسرع",
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                color = SignalEmerald,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${server.primaryIp} • ${server.privateDnsHostname}",
                    style = TelemetryMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (latency != null) {
                    LinearProgressIndicator(
                        progress = { barFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(50)),
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (latency != null) "$latency ms" else "--",
                    style = TelemetryMonoStyle.copy(fontSize = 13.sp),
                    color = barColor
                )
                if (!server.isCurrentNetworkDns) {
                    IconButton(
                        onClick = onCopyHostname,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "نسخ Private DNS",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryEntryCard(
    entry: DiagnosticEntity,
    onDelete: () -> Unit
) {
    val formatter = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
    val formattedDate = formatter.format(Date(entry.timestampMs))

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${entry.ssid} (${entry.bandLabel} • CH ${entry.channel})",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp)
                )
                Text(
                    text = "${"%.1f".format(entry.downloadMbps)} Mbps • Ping ${entry.pingAvgMs} ms • ${entry.rssiDbm} dBm",
                    style = TelemetryMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    color = SignalCyan
                )
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "حذف السجل",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
