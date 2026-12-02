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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.OptimizationRecommendation
import com.example.domain.model.RecommendationSeverity
import com.example.ui.components.RssiSparklineChart
import com.example.ui.components.SignalRadarGauge
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryMonoStyle
import com.example.ui.viewmodel.WifiOptimizerUiState

@Composable
fun HomeScreen(
    uiState: WifiOptimizerUiState,
    onRequestPermissions: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onOpenRouterAdmin: (String) -> Unit,
    onScanChannelsAndNavigate: () -> Unit,
    onRunSpeedTestAndNavigate: () -> Unit,
    onToggleLowLatency: (Boolean) -> Unit,
    onRefreshNow: () -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snap = uiState.connectionSnapshot
    val health = uiState.healthReport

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
            // Top Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "محسن الواي فاي",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (snap.isConnected) "مراقبة فورية لجودة الشبكة والقنوات" else "تحليل وتشخيص اتصال الواي فاي",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onRefreshNow,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("refresh_telemetry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "تحديث البيانات",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (uiState.isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                contentDescription = "تبديل المظهر",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Permission Banner if missing
            if (!uiState.hasScanPermission) {
                item {
                    BannerCard(
                        icon = Icons.Filled.LocationOn,
                        accentColor = SignalAmber,
                        title = "صلاحية الموقع مطلوبة لقراءة الشبكات",
                        description = "يتطلب نظام أندرويد صلاحية الموقع للوصول إلى اسم شبكة الواي فاي وفحص قنوات الشبكات المجاورة. لا يتم جمع أو مشاركة موقعك.",
                        buttonLabel = "منح الصلاحية",
                        buttonTag = "grant_permission_button",
                        onClick = onRequestPermissions
                    )
                }
            } else if (!uiState.isLocationEnabled) {
                item {
                    BannerCard(
                        icon = Icons.Filled.LocationOn,
                        accentColor = SignalAmber,
                        title = "خدمة الموقع (GPS) متوقفة",
                        description = "فعّل خدمة الموقع من إعدادات الهاتف ليتمكن أندرويد من عرض اسم الشبكة ومسح القنوات المجاورة.",
                        buttonLabel = "فتح إعدادات الموقع",
                        buttonTag = "open_location_settings_button",
                        onClick = onOpenLocationSettings
                    )
                }
            }

            // Hero Signal & Health Card
            item {
                val heroGradient = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                    )
                )
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(heroGradient)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (snap.isConnected) SignalCyan.copy(alpha = 0.16f)
                                            else SignalCoral.copy(alpha = 0.16f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (snap.isConnected) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                                        contentDescription = null,
                                        tint = if (snap.isConnected) SignalCyan else SignalCoral
                                    )
                                }
                                Column {
                                    Text(
                                        text = if (snap.isConnected) snap.ssid else "غير متصل بالواي فاي",
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (snap.isConnected) {
                                            "${snap.wifiStandardLabel} • ${snap.band.label} • قناة ${if (snap.channel > 0) snap.channel else "-"}"
                                        } else {
                                            if (snap.isWifiEnabled) "الواي فاي مفعّل — اختر شبكة للاتصال" else "الواي فاي متوقف حالياً"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (snap.isConnected) {
                                HealthScoreChip(score = health.overallScore)
                            }
                        }

                        if (snap.isConnected) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                SignalRadarGauge(
                                    signalPercent = snap.signalPercent,
                                    rssiDbm = snap.rssiDbm,
                                    quality = snap.signalQuality,
                                    isConnected = snap.isConnected
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CompactStatRow(
                                        label = "سرعة الربط (Rx/Tx)",
                                        value = "${snap.rxLinkSpeedMbps}/${snap.txLinkSpeedMbps} Mbps"
                                    )
                                    CompactStatRow(
                                        label = "التردد الفعلي",
                                        value = "${snap.frequencyMhz} MHz"
                                    )
                                    CompactStatRow(
                                        label = "عنوان IP",
                                        value = snap.ipAddress
                                    )
                                    CompactStatRow(
                                        label = "البوابة (الراوتر)",
                                        value = snap.gatewayIp
                                    )
                                }
                            }

                            RssiSparklineChart(samples = uiState.rssiHistory)
                        } else {
                            OutlinedButton(
                                onClick = onOpenWifiSettings,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("open_wifi_settings_button")
                            ) {
                                Icon(Icons.Filled.Settings, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("فتح إعدادات الواي فاي للاتصال")
                            }
                        }
                    }
                }
            }

            // Quick Action Controls
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "أدوات التحسين السريعة",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionTile(
                            title = "محلل القنوات",
                            subtitle = if (uiState.channelAnalysis.networks.isNotEmpty()) {
                                "${uiState.channelAnalysis.networks.size} شبكة مكتشفة"
                            } else "كشف التداخل",
                            icon = Icons.Filled.Radar,
                            accent = SignalCyan,
                            testTag = "quick_scan_channels_button",
                            onClick = onScanChannelsAndNavigate,
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            title = "اختبار السرعة",
                            subtitle = if (uiState.speedPingResult.downloadMbps > 0f) {
                                "${"%.1f".format(uiState.speedPingResult.downloadMbps)} Mbps"
                            } else "السرعة والبنغ",
                            icon = Icons.Filled.Speed,
                            accent = SignalEmerald,
                            testTag = "quick_speed_test_button",
                            onClick = onRunSpeedTestAndNavigate,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Low Latency WifiLock Toggle Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (uiState.isLowLatencyLockActive) SignalEmerald.copy(alpha = 0.6f)
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = null,
                                    tint = if (uiState.isLowLatencyLockActive) SignalEmerald else MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = "وضع الاستجابة السريعة (Low-Latency Lock)",
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp)
                                    )
                                    Text(
                                        text = if (uiState.isLowLatencyLockActive) {
                                            "مفعّل: يقلل وضع توفير طاقة الواي فاي لتثبيت البنغ"
                                        } else {
                                            "يمنع خمول شريحة الواي فاي أثناء الألعاب والمكالمات"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = uiState.isLowLatencyLockActive,
                                onCheckedChange = onToggleLowLatency,
                                modifier = Modifier.testTag("low_latency_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = SignalEmerald
                                )
                            )
                        }
                    }

                    // Router Admin & System Network Shortcuts
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onOpenRouterAdmin(snap.gatewayIp) },
                            enabled = snap.isConnected && snap.gatewayIp != "-",
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("open_router_admin_button")
                        ) {
                            Icon(Icons.Filled.Router, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("لوحة الراوتر", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = onOpenWifiSettings,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("system_network_panel_button")
                        ) {
                            Icon(Icons.Filled.Dns, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إعدادات الشبكة", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // Network Details Card
            if (snap.isConnected) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.NetworkCheck, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "تفاصيل الشبكة الحالية",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            DetailRow("عنوان BSSID", snap.bssid)
                            DetailRow(
                                "خوادم DNS النشطة",
                                snap.activeDnsServers.joinToString(", ").ifBlank { "-" }
                            )
                        }
                    }
                }
            }

            // Smart Optimization Recommendations
            item {
                Text(
                    text = "توصيات تحسين الاتصال الذكية",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            items(health.recommendations, key = { it.id }) { rec ->
                RecommendationCard(recommendation = rec)
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun HealthScoreChip(score: Int) {
    val color = when {
        score >= 85 -> SignalEmerald
        score >= 65 -> SignalCyan
        score >= 45 -> SignalAmber
        else -> SignalCoral
    }
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$score%",
                style = TelemetryMonoStyle.copy(fontSize = 18.sp),
                color = color
            )
            Text(
                text = "جودة الشبكة",
                style = MaterialTheme.typography.labelMedium,
                color = color
            )
        }
    }
}

@Composable
private fun CompactStatRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = TelemetryMonoStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = TelemetryMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BannerCard(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    description: String,
    buttonLabel: String,
    buttonTag: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = accentColor.copy(alpha = 0.12f)),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accentColor)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(buttonTag)
            ) {
                Text(buttonLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RecommendationCard(recommendation: OptimizationRecommendation) {
    val (color, icon) = when (recommendation.severity) {
        RecommendationSeverity.CRITICAL -> SignalCoral to Icons.Filled.ErrorOutline
        RecommendationSeverity.WARNING -> SignalAmber to Icons.Filled.WarningAmber
        RecommendationSeverity.TIP -> SignalCyan to Icons.Filled.TipsAndUpdates
        RecommendationSeverity.OPTIMAL -> SignalEmerald to Icons.Filled.CheckCircle
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                Text(
                    text = recommendation.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = recommendation.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                color = color.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "الإجراء المقترح: ${recommendation.actionHint}",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = color,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}
