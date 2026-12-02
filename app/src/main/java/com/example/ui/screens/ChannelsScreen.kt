package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.analyzer.ChannelAnalyzer
import com.example.domain.model.ChannelScore
import com.example.domain.model.NearbyNetwork
import com.example.domain.model.WifiBand
import com.example.ui.components.ChannelSpectrumCanvas
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryMonoStyle
import com.example.ui.viewmodel.WifiOptimizerUiState

@Composable
fun ChannelsScreen(
    uiState: WifiOptimizerUiState,
    onTriggerScan: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val defaultBand = if (uiState.connectionSnapshot.band == WifiBand.BAND_5_GHZ) {
        WifiBand.BAND_5_GHZ
    } else {
        WifiBand.BAND_2_4_GHZ
    }
    var selectedBand by rememberSaveable { mutableStateOf(defaultBand) }

    val analysis = uiState.channelAnalysis
    val networksInBand = analysis.networks.filter { it.band == selectedBand }
    val bestChannels = if (selectedBand == WifiBand.BAND_2_4_GHZ) {
        analysis.best24GhzChannels
    } else {
        analysis.best5GhzChannels
    }
    val topRecommendedChannel = bestChannels.firstOrNull()?.channel
    val currentChannel = if (uiState.connectionSnapshot.band == selectedBand) {
        uiState.connectionSnapshot.channel
    } else 0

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
            // Header & Scan CTA
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "محلل تداخل القنوات",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "اكتشف الازدحام الطيفي واختر القناة الأقل تشويشاً",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            if (uiState.hasScanPermission) onTriggerScan() else onRequestPermissions()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("scan_channels_button")
                    ) {
                        if (uiState.isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("جاري الفحص")
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (uiState.hasScanPermission) "فحص الآن" else "تفعيل")
                        }
                    }
                }
            }

            // Band Filter Chips
            item {
                val count24 = analysis.networks.count { it.band == WifiBand.BAND_2_4_GHZ }
                val count5 = analysis.networks.count { it.band == WifiBand.BAND_5_GHZ }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = selectedBand == WifiBand.BAND_2_4_GHZ,
                        onClick = { selectedBand = WifiBand.BAND_2_4_GHZ },
                        label = { Text("2.4 GHz ($count24)") },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("band_24_chip"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    FilterChip(
                        selected = selectedBand == WifiBand.BAND_5_GHZ,
                        onClick = { selectedBand = WifiBand.BAND_5_GHZ },
                        label = { Text("5 GHz ($count5)") },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("band_5_chip"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            if (analysis.scanThrottledNotice) {
                item {
                    Surface(
                        color = SignalAmber.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SignalAmber.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "يقوم نظام أندرويد بتنظيم تكرار المسح (Wi-Fi Scan Throttling). يتم عرض آخر نتائج فحص دقيقة متاحة.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SignalAmber,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Spectrum Graph Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "مخطط الطيف الترددي (${selectedBand.label})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (topRecommendedChannel != null) {
                                Surface(
                                    color = SignalEmerald.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "الأمثل: قناة $topRecommendedChannel",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SignalEmerald,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        ChannelSpectrumCanvas(
                            networks = analysis.networks,
                            selectedBand = selectedBand,
                            currentChannel = currentChannel,
                            recommendedChannel = topRecommendedChannel
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            LegendDot("شبكتك", SignalCyan)
                            LegendDot("القناة الموصى بها", SignalEmerald)
                            LegendDot("شبكات مجاورة", SignalAmber)
                        }
                    }
                }
            }

            // Top Recommended Channels
            if (uiState.hasScanPermission && bestChannels.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "أفضل القنوات المقترحة للراوتر",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Surface(
                                onClick = onOpenGuide,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("open_channel_guide_link")
                            ) {
                                Text(
                                    text = "لماذا 1، 6، 11؟",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            bestChannels.forEachIndexed { idx, score ->
                                BestChannelCard(
                                    score = score,
                                    rank = idx + 1,
                                    isCurrent = score.channel == currentChannel,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Nearby Networks Header
            item {
                Text(
                    text = "الشبكات المكتشفة في نطاق ${selectedBand.label} (${networksInBand.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (!uiState.hasScanPermission) {
                item {
                    EmptyNetworksState(
                        title = "الصلاحية مطلوبة لفحص القنوات",
                        subtitle = "امنح صلاحية الموقع ليتمكن التطبيق من عرض الشبكات المجاورة وتحليل تداخلها.",
                        buttonText = "منح الصلاحية",
                        onAction = onRequestPermissions
                    )
                }
            } else if (networksInBand.isEmpty()) {
                item {
                    EmptyNetworksState(
                        title = "لا توجد شبكات في نطاق ${selectedBand.label}",
                        subtitle = "اضغط على «فحص الآن» لتحديث قائمة الشبكات المحيطة أو جرّب تبديل النطاق.",
                        buttonText = "فحص الآن",
                        onAction = onTriggerScan
                    )
                }
            } else {
                items(networksInBand, key = { "${it.bssid}_${it.frequencyMhz}" }) { net ->
                    NearbyNetworkCard(network = net)
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun BestChannelCard(
    score: ChannelScore,
    rank: Int,
    isCurrent: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = when {
        score.qualityScore >= 80 -> SignalEmerald
        score.qualityScore >= 55 -> SignalCyan
        else -> SignalAmber
    }
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (rank == 1) 1.5.dp else 1.dp,
            color = if (rank == 1) accent else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CH ${score.channel}",
                    style = TelemetryMonoStyle.copy(fontSize = 17.sp),
                    color = accent
                )
                if (rank == 1) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "الأفضل",
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = "صفاء ${score.qualityScore}%",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (isCurrent) "قناتك الحالية" else "مطابق: ${score.coChannelCount} • مجاور: ${score.adjacentChannelCount}",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                color = if (isCurrent) SignalCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (score.isDfsChannel) {
                Text(
                    text = "قناة DFS",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                    color = SignalAmber
                )
            }
        }
    }
}

@Composable
private fun NearbyNetworkCard(network: NearbyNetwork) {
    val percent = ChannelAnalyzer.rssiToPercent(network.rssiDbm)
    val signalColor = when {
        network.rssiDbm >= -55 -> SignalEmerald
        network.rssiDbm >= -68 -> SignalCyan
        network.rssiDbm >= -78 -> SignalAmber
        else -> SignalCoral
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (network.isCurrentNetwork) 1.5.dp else 1.dp,
            color = if (network.isCurrentNetwork) SignalCyan else MaterialTheme.colorScheme.outlineVariant
        )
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
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = network.ssid,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (network.isCurrentNetwork) {
                            Surface(
                                color = SignalCyan.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "متصل",
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                                    color = SignalCyan,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${network.bssid} • ${network.securityLabel}",
                        style = TelemetryMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${network.rssiDbm} dBm",
                        style = TelemetryMonoStyle.copy(fontSize = 14.sp),
                        color = signalColor
                    )
                    Text(
                        text = "CH ${network.channel} • ${network.channelWidthMhz}MHz",
                        style = TelemetryMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LinearProgressIndicator(
                progress = { percent / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = signalColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyNetworksState(
    title: String,
    subtitle: String,
    buttonText: String,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.WifiFind,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onAction,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(buttonText)
            }
        }
    }
}
