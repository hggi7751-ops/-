package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.SignalWifi4Bar
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.analyzer.ChannelAnalyzer
import com.example.ui.components.InteractiveChannelOverlapCanvas
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryMonoStyle
import com.example.ui.viewmodel.WifiOptimizerUiState

private enum class GuideSectionTab(val title: String) {
    INTERFERENCE("تحليل القنوات (1، 6، 11)"),
    ROUTER_SETUP("إعدادات الراوتر خطوة بخطوة")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuideScreen(
    uiState: WifiOptimizerUiState,
    onSelectGuideChannel: (Int) -> Unit,
    onOpenRouterAdmin: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by rememberSaveable { mutableStateOf(GuideSectionTab.INTERFERENCE) }
    val gatewayIp = uiState.connectionSnapshot.gatewayIp
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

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
                        text = "الدليل التقني الشامل",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "فهم تداخل القنوات وضبط الراوتر لأقصى سرعة واستقرار وأمان",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Tab Switcher
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GuideSectionTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text(tab.title) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("guide_tab_${tab.name}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }

            if (activeTab == GuideSectionTab.INTERFERENCE) {
                // Interactive Channel Overlap Lab
                item {
                    val selectedCh = uiState.selectedGuideChannel
                    val isOptimalChannel = selectedCh in ChannelAnalyzer.preferred24GhzChannels
                    val overlappingSet = listOf(1, 6, 11).filter { kotlin.math.abs(it - selectedCh) <= 4 }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = null, tint = SignalCyan)
                                Text(
                                    text = "محاكاة تداخل قنوات 2.4 GHz (تفاعلي)",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            Text(
                                text = "اضغط على أي قناة من 1 إلى 11 لمشاهدة كيف تغطي القناة الواحدة نطاق ±2 قناة حولها:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            InteractiveChannelOverlapCanvas(selectedChannel = selectedCh)

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                (1..11).forEach { ch ->
                                    val isPref = ch in ChannelAnalyzer.preferred24GhzChannels
                                    val isSel = ch == selectedCh
                                    Surface(
                                        onClick = { onSelectGuideChannel(ch) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = when {
                                            isSel && isPref -> SignalEmerald
                                            isSel -> SignalCoral
                                            isPref -> SignalEmerald.copy(alpha = 0.16f)
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("guide_channel_chip_$ch")
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$ch",
                                                style = TelemetryMonoStyle.copy(fontSize = 13.sp),
                                                color = when {
                                                    isSel -> Color.Black
                                                    isPref -> SignalEmerald
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            Surface(
                                color = (if (isOptimalChannel) SignalEmerald else SignalCoral).copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = if (isOptimalChannel) {
                                        "القناة $selectedCh مثالية (غير متداخلة): تفصلها مسافة 25 MHz كاملة عن القنوات القياسية الأخرى، مما يمنع التصادم الجانبي."
                                    } else {
                                        "القناة $selectedCh تسبب تداخلاً جانبياً (ACI): تتصادم طيفياً مع القنوات القياسية (${overlappingSet.joinToString(" و ")}) فتضاعف الضوضاء وتبطئ السرعة."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isOptimalChannel) SignalEmerald else SignalCoral,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }

                // Technical Guide Cards for Interference Analysis
                item {
                    GuideArticleCard(
                        icon = Icons.Filled.MenuBook,
                        accent = SignalCyan,
                        title = "1. لماذا القنوات (1، 6، 11) هي الوحيدة المثالية في 2.4 GHz؟",
                        bullets = listOf(
                            "رغم وجود 11–13 قناة في نطاق 2.4 GHz، فإن المسافة بين مركز كل قناة والتي تليها هي 5 MHz فقط (مثلاً القناة 1 عند 2412 MHz والقناة 2 عند 2417 MHz).",
                            "في المقابل، عرض إشارة الواي فاي الواحدة هو 20 MHz (فعلياً 22 MHz)، أي أنها تمتد عبر قرابة 4 قنوات متجاورة.",
                            "بما أن 22 ÷ 5 ≈ 4.4، تحتاج لفصل بمقدار 5 قنوات على الأقل لمنع أي تداخل، وهذا يتحقق حسابياً فقط عبر القنوات 1 و 6 و 11 (2412 / 2437 / 2462 MHz)."
                        )
                    )
                }

                item {
                    GuideArticleCard(
                        icon = Icons.Filled.SignalWifi4Bar,
                        accent = SignalAmber,
                        title = "2. الفرق بين التداخل المشترك (CCI) والتداخل المجاور (ACI)",
                        bullets = listOf(
                            "تداخل نفس القناة (Co-Channel Interference): يحدث عندما تشترك شبكتان على نفس القناة (مثلاً كلاهما على القناة 6). تستخدم الأجهزة بروتوكول CSMA/CA لتنظيم الأدوار بذكاء دون إفساد الحزم.",
                            "تداخل القنوات المتجاورة (Adjacent-Channel Interference): يحدث عند اختيار قناة وسطية مثل 3 أو 4 أو 8. لا تستطيع الشبكات فهم إشارات بعضها، فتراها كضوضاء راديوية (RF Noise) مما يسبب تلف الحزم وإعادة الإرسال وهبوط السرعة للنصف!",
                            "القاعدة الذهبية: مشاركة قناة واحدة مزدحمة (1 أو 6 أو 11) أفضل تقنياً بمراحل من اختيار قناة فرعية فارغة بينها مثل 3 أو 9."
                        )
                    )
                }

                item {
                    GuideArticleCard(
                        icon = Icons.Filled.Tune,
                        accent = SignalEmerald,
                        title = "3. كيف تحلل الشبكات المحيطة وتختار القناة الأنسب؟",
                        bullets = listOf(
                            "افتح تبويب «القنوات» في هذا التطبيق واضغط «فحص الآن» من الغرفة التي تستخدم فيها الإنترنت غالباً.",
                            "انتبه أولاً لقوة الشبكات المجاورة (dBm): الشبكات القوية (-40 إلى -65 dBm) تؤثر بشدة، بينما الشبكات البعيدة (-85 dBm فأقل) تأثيرها طفيف.",
                            "قارن بين القنوات 1 و 6 و 11 واختر القناة ذات أقل عدد من الشبكات القوية وأعلى نسبة صفاء (%).",
                            "احرص على تثبيت عرض النطاق (Channel Width) في 2.4 GHz على 20 MHz فقط؛ استخدام 40 MHz يستهلك ثلثي الطيف ويضاعف التداخل.",
                            "إذا كان الراوتر يدعم 5 GHz: انتقل إليه فوراً لأنه يوفر قنوات غير متداخلة مثل (36، 40، 44، 48) و(149، 153، 157، 161) بسرعات أعلى وتشويش شبه معدوم."
                        )
                    )
                }
            } else {
                // Router Optimization Guide Tab
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Router, contentDescription = null, tint = SignalCyan)
                                Text(
                                    text = "عنوان الدخول إلى الراوتر المكتشف",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Text(
                                text = if (gatewayIp != "-") "بوابة الشبكة الحالية: $gatewayIp" else "العناوين الشائعة: 192.168.1.1 أو 192.168.0.1",
                                style = TelemetryMonoStyle.copy(fontSize = 14.sp),
                                color = SignalCyan
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onOpenRouterAdmin(if (gatewayIp != "-") gatewayIp else "192.168.1.1") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("guide_open_router_button")
                                ) {
                                    Text("فتح لوحة الراوتر")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val ip = if (gatewayIp != "-") gatewayIp else "192.168.1.1"
                                        clipboard.setText(AnnotatedString(ip))
                                        Toast.makeText(context, "تم نسخ عنوان الراوتر: $ip", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("guide_copy_gateway_button")
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ العنوان", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                item {
                    ExpandableStepCard(
                        stepNumber = 1,
                        title = "الدخول الآمن إلى لوحة تحكم الراوتر",
                        icon = Icons.Filled.Router,
                        accent = SignalCyan,
                        initiallyExpanded = true,
                        steps = listOf(
                            "تأكد من اتصالك بشبكة الواي فاي المنزلية، ثم افتح المتصفح على عنوان البوابة (مثل 192.168.1.1 أو 192.168.0.1).",
                            "سجّل الدخول ببيانات الإدارة المكتوبة على الملصق أسفل الراوتر (إن لم تقم بتغييرها مسبقاً).",
                            "لأمان شبكتك: انتقل إلى System / Administration وغيّر كلمة مرور لوحة الإدارة الافتراضية فوراً."
                        )
                    )
                }

                item {
                    ExpandableStepCard(
                        stepNumber = 2,
                        title = "ضبط نطاق التردد (2.4 GHz مقابل 5 GHz)",
                        icon = Icons.Filled.SettingsEthernet,
                        accent = SignalEmerald,
                        initiallyExpanded = true,
                        steps = listOf(
                            "نطاق 2.4 GHz: يمنح تغطية أبعد وقدرة أعلى على اختراق الجدران، لكنه بطيء نسبياً ومزدحم — مناسب لأجهزة المنزل الذكي والغرف البعيدة.",
                            "نطاق 5 GHz: يوفر سرعة أعلى بكثير وزمن استجابة أقل وتشويشاً معدوماً تقريباً، لكن مداه أقصر — مثالي للهواتف والألعاب والبث عالي الدقة في نفس الغرفة أو المجاورة.",
                            "فصل الشبكتين (Disable Band Steering / Smart Connect): إذا لاحظت أن هاتفك يعلق على 2.4 GHz البطيء رغم قربك من الراوتر، افصل اسمي الشبكة (مثل Home_2.4G و Home_5G) واتصل يدوياً بـ 5G للأجهزة السريعة."
                        )
                    )
                }

                item {
                    ExpandableStepCard(
                        stepNumber = 3,
                        title = "تثبيت القناة المثالية وعرض النطاق",
                        icon = Icons.Filled.Tune,
                        accent = SignalCyan,
                        initiallyExpanded = false,
                        steps = listOf(
                            "في إعدادات 2.4 GHz: اجعل Channel Width على 20 MHz فقط، واختر يدوياً القناة الأقل ازدحاماً من (1 أو 6 أو 11) حسب نتيجة محلل القنوات في التطبيق.",
                            "في إعدادات 5 GHz: اختر Channel Width على 80 MHz (أو 40 MHz إذا كانت الجدران كثيرة)، وفضّل القنوات الثابتة (36، 40، 44، 48 أو 149–161) لتفادي انقطاعات قنوات الرادار (DFS).",
                            "تجنّب خيار Auto إذا كان الراوتر يقفز إلى قنوات متداخلة مثل 3 أو 8 أو قنوات DFS المزدحمة."
                        )
                    )
                }

                item {
                    ExpandableStepCard(
                        stepNumber = 4,
                        title = "تحديث نظام تشغيل الراوتر (Firmware Update)",
                        icon = Icons.Filled.SystemUpdate,
                        accent = SignalAmber,
                        initiallyExpanded = false,
                        steps = listOf(
                            "اذهب إلى قسم System Tools > Firmware Upgrade (أو Online Update) وتحقق من وجود إصدار أحدث.",
                            "تحديث الفيرموير يُصلح ثغرات أمنية خطيرة، ويعالج أخطاء تسرب الذاكرة، ويحسّن توافق شريحة الواي فاي واستقرارها مع الهواتف الحديثة.",
                            "قبل التحديث: خذ نسخة احتياطية من الإعدادات (Backup Config)، ويفضّل التحديث عبر كابل شبكة (Ethernet) أو بجانب الراوتر مباشرة، ولا تفصل الكهرباء أبداً أثناء التحديث."
                        )
                    )
                }

                item {
                    ExpandableStepCard(
                        stepNumber = 5,
                        title = "تفعيل معايير الأمان الحديثة (WPA3 / WPA2-AES)",
                        icon = Icons.Filled.Security,
                        accent = SignalEmerald,
                        initiallyExpanded = false,
                        steps = listOf(
                            "اضبط نوع الحماية (Security Mode) على WPA3-Personal (SAE) إذا كانت جميع أجهزتك حديثة، أو WPA2/WPA3 Mixed للتوافق مع الأجهزة الأقدم.",
                            "في حال توفر WPA2 فقط: اختر WPA2-PSK مع خوارزمية التشفير AES (CCMP) حصراً؛ وتجنّب TKIP تماماً لأنها ضعيفة أمنياً وتُقيّد سرعة الواي فاي عند 54 Mbps!",
                            "عطّل ميزة WPS (Wi-Fi Protected Setup) من الإعدادات لأنها عرضة لهجمات التخمين، واستخدم كلمة مرور قوية لا تقل عن 12 حرفاً وأرقاماً ورموزاً."
                        )
                    )
                }

                item {
                    ExpandableStepCard(
                        stepNumber = 6,
                        title = "تحسينات متقدمة للأداء (DNS و QoS و MU-MIMO)",
                        icon = Icons.Filled.SignalWifi4Bar,
                        accent = SignalCyan,
                        initiallyExpanded = false,
                        steps = listOf(
                            "غيّر خادم DNS في إعدادات DHCP/WAN بالراوتر إلى أسرع خادم ظهر لك في مختبر DNS (مثل 1.1.1.1 أو 8.8.8.8).",
                            "فعّل MU-MIMO و Beamforming إن وجدا لتوجيه الإشارة بذكاء نحو الأجهزة المتصلة.",
                            "فعّل QoS (جودة الخدمة) وحدد أولوية للألعاب ومكالمات الفيديو لمنع التحميلات الثقيلة من رفع الـ Ping."
                        )
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun GuideArticleCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    bullets: List<String>
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accent)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium
                )
            }
            bullets.forEach { point ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Text(
                        text = point,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandableStepCard(
    stepNumber: Int,
    title: String,
    icon: ImageVector,
    accent: Color,
    initiallyExpanded: Boolean,
    steps: List<String>
) {
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) accent.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.16f),
                        shape = CircleShape,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "$stepNumber",
                                style = TelemetryMonoStyle.copy(fontSize = 14.sp),
                                color = accent
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp)
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "طي" else "توسيع",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    steps.forEach { step ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
