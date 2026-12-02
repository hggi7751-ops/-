package com.example.domain.analyzer

import com.example.domain.model.ChannelAnalysisResult
import com.example.domain.model.ChannelScore
import com.example.domain.model.DnsServerResult
import com.example.domain.model.NearbyNetwork
import com.example.domain.model.NetworkHealthReport
import com.example.domain.model.OptimizationRecommendation
import com.example.domain.model.RecommendationSeverity
import com.example.domain.model.SignalQuality
import com.example.domain.model.SpeedPingResult
import com.example.domain.model.WifiBand
import com.example.domain.model.WifiConnectionSnapshot
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ChannelAnalyzer {

    val preferred24GhzChannels = setOf(1, 6, 11)
    val standard5GhzChannels = listOf(36, 40, 44, 48, 52, 56, 60, 64, 100, 104, 108, 112, 116, 120, 124, 128, 132, 136, 140, 144, 149, 153, 157, 161, 165)
    val nonDfs5GhzChannels = setOf(36, 40, 44, 48, 149, 153, 157, 161, 165)

    fun frequencyToBand(frequencyMhz: Int): WifiBand {
        return when (frequencyMhz) {
            in 2400..2500 -> WifiBand.BAND_2_4_GHZ
            in 4900..5900 -> WifiBand.BAND_5_GHZ
            in 5925..7125 -> WifiBand.BAND_6_GHZ
            else -> WifiBand.UNKNOWN
        }
    }

    fun frequencyToChannel(frequencyMhz: Int): Int {
        return when {
            frequencyMhz == 2484 -> 14
            frequencyMhz in 2412..2472 -> ((frequencyMhz - 2412) / 5) + 1
            frequencyMhz in 5170..5825 -> ((frequencyMhz - 5000) / 5)
            frequencyMhz in 5955..7115 -> ((frequencyMhz - 5950) / 5)
            else -> 0
        }
    }

    fun rssiToPercent(rssiDbm: Int): Int {
        if (rssiDbm <= -100) return 0
        if (rssiDbm >= -45) return 100
        return (((rssiDbm + 100).toFloat() / 55f) * 100f).roundToInt().coerceIn(0, 100)
    }

    fun rssiToQuality(rssiDbm: Int, isConnected: Boolean): SignalQuality {
        if (!isConnected) return SignalQuality.DISCONNECTED
        return when {
            rssiDbm >= -55 -> SignalQuality.EXCELLENT
            rssiDbm >= -67 -> SignalQuality.GOOD
            rssiDbm >= -76 -> SignalQuality.FAIR
            else -> SignalQuality.WEAK
        }
    }

    fun analyze(
        networks: List<NearbyNetwork>,
        currentSnapshot: WifiConnectionSnapshot,
        timestampMs: Long,
        scanThrottledNotice: Boolean
    ): ChannelAnalysisResult {
        val otherNetworks = networks.filterNot { it.isCurrentNetwork }
        val nets24 = otherNetworks.filter { it.band == WifiBand.BAND_2_4_GHZ }
        val nets5 = otherNetworks.filter { it.band == WifiBand.BAND_5_GHZ }

        val scores24 = (1..13).map { candidate ->
            var interference = 0f
            var coCount = 0
            var adjCount = 0
            for (ap in nets24) {
                val dist = abs(ap.channel - candidate)
                val halfSpan = if (ap.channelWidthMhz >= 40) 4 else 2
                val strengthWeight = ((ap.rssiDbm + 100).coerceIn(5, 65) / 65f)
                when {
                    dist == 0 -> {
                        coCount++
                        interference += 26f * strengthWeight
                    }
                    dist <= halfSpan -> {
                        adjCount++
                        // Adjacent channel interference (ACI) carries an extra RF noise penalty
                        val overlapFactor = (1f - (dist.toFloat() / (halfSpan + 1f)))
                        interference += 28f * strengthWeight * overlapFactor
                    }
                }
            }
            // Slight bonus preference for standard non-overlapping 1, 6, 11 channels
            val isPreferred = candidate in preferred24GhzChannels
            val clampedInterference = interference.roundToInt().coerceIn(0, 100)
            val quality = (100 - clampedInterference - if (isPreferred) 0 else 8).coerceIn(0, 100)
            ChannelScore(
                channel = candidate,
                band = WifiBand.BAND_2_4_GHZ,
                interferenceScore = clampedInterference,
                qualityScore = quality,
                coChannelCount = coCount,
                adjacentChannelCount = adjCount,
                isNonOverlappingPreferred = isPreferred
            )
        }

        val scores5 = standard5GhzChannels.map { candidate ->
            var interference = 0f
            var coCount = 0
            var adjCount = 0
            for (ap in nets5) {
                val chDiff = abs(ap.channel - candidate)
                val channelSpan = when (ap.channelWidthMhz) {
                    160 -> 14
                    80 -> 6
                    40 -> 2
                    else -> 0
                }
                val strengthWeight = ((ap.rssiDbm + 100).coerceIn(5, 65) / 65f)
                when {
                    chDiff == 0 -> {
                        coCount++
                        interference += 24f * strengthWeight
                    }
                    chDiff <= channelSpan -> {
                        adjCount++
                        interference += 18f * strengthWeight
                    }
                }
            }
            val isDfs = candidate !in nonDfs5GhzChannels
            val clampedInterference = interference.roundToInt().coerceIn(0, 100)
            val quality = (100 - clampedInterference - if (isDfs) 5 else 0).coerceIn(0, 100)
            ChannelScore(
                channel = candidate,
                band = WifiBand.BAND_5_GHZ,
                interferenceScore = clampedInterference,
                qualityScore = quality,
                coChannelCount = coCount,
                adjacentChannelCount = adjCount,
                isNonOverlappingPreferred = !isDfs,
                isDfsChannel = isDfs
            )
        }

        val best24 = scores24
            .filter { it.isNonOverlappingPreferred }
            .sortedByDescending { it.qualityScore }
            .take(3)

        val best5 = scores5
            .sortedWith(compareByDescending<ChannelScore> { !it.isDfsChannel }.thenByDescending { it.qualityScore })
            .take(3)

        val currentScore = when (currentSnapshot.band) {
            WifiBand.BAND_2_4_GHZ -> scores24.find { it.channel == currentSnapshot.channel }
            WifiBand.BAND_5_GHZ -> scores5.find { it.channel == currentSnapshot.channel }
            else -> null
        }

        return ChannelAnalysisResult(
            networks = networks.sortedByDescending { it.rssiDbm },
            channelScores24Ghz = scores24,
            channelScores5Ghz = scores5,
            best24GhzChannels = best24,
            best5GhzChannels = best5,
            currentChannelScore = currentScore,
            lastScanTimestampMs = timestampMs,
            scanThrottledNotice = scanThrottledNotice
        )
    }
}

object OptimizationAdvisor {

    fun buildHealthReport(
        snapshot: WifiConnectionSnapshot,
        analysis: ChannelAnalysisResult,
        dnsResults: List<DnsServerResult>,
        speedResult: SpeedPingResult
    ): NetworkHealthReport {
        if (!snapshot.isConnected) {
            return NetworkHealthReport(
                overallScore = 0,
                recommendations = listOf(
                    OptimizationRecommendation(
                        id = "not_connected",
                        title = "الجهاز غير متصل بشبكة واي فاي",
                        description = "اتصل بشبكة الواي فاي أولاً لعرض قوة الإشارة وتحليل تداخل القنوات وتقديم التوصيات.",
                        actionHint = "افتح إعدادات الواي فاي للاتصال بالشبكة.",
                        severity = RecommendationSeverity.CRITICAL
                    )
                )
            )
        }

        val recommendations = mutableListOf<OptimizationRecommendation>()
        var score = 100

        // 1. Signal strength check
        when (snapshot.signalQuality) {
            SignalQuality.WEAK -> {
                score -= 35
                recommendations += OptimizationRecommendation(
                    id = "weak_signal",
                    title = "إشارة الواي فاي ضعيفة (${snapshot.rssiDbm} dBm)",
                    description = "الإشارة أضعف من -76 dBm مما يؤدي لتقطّع الاتصال وهبوط السرعة وزيادة إعادة إرسال الحزم.",
                    actionHint = "اقترب من الراوتر، تجنب العوائق المعدنية والخرسانية، أو أضف نقطة تقوية (Mesh).",
                    severity = RecommendationSeverity.CRITICAL
                )
            }
            SignalQuality.FAIR -> {
                score -= 18
                recommendations += OptimizationRecommendation(
                    id = "fair_signal",
                    title = "جودة الإشارة متوسطة (${snapshot.rssiDbm} dBm)",
                    description = "الإشارة مقبولة للتصفح، لكنها قد تسبب تذبذباً في الألعاب أو مكالمات الفيديو.",
                    actionHint = "ارفع الراوتر في مكان مكشوف بمنتصف المنزل بعيداً عن أجهزة الميكروويف.",
                    severity = RecommendationSeverity.WARNING
                )
            }
            else -> Unit
        }

        // 2. Band recommendation (2.4 GHz vs 5 GHz)
        val has5GhzNeighbor = analysis.networks.any { it.band == WifiBand.BAND_5_GHZ }
        if (snapshot.band == WifiBand.BAND_2_4_GHZ) {
            score -= 10
            val extraHint = if (has5GhzNeighbor) "تتوفر شبكات 5 GHz في محيطك." else "إذا كان الراوتر يدعم 5 GHz ففعّله."
            recommendations += OptimizationRecommendation(
                id = "prefer_5ghz",
                title = "أنت متصل على نطاق 2.4 GHz المزدحم",
                description = "نطاق 2.4 GHz يتميز بمدى أوسع لكنه يعاني من تشويش عالٍ وسرعات محدودة مقارنة بنطاق 5 GHz. $extraHint",
                actionHint = "في إعدادات الراوتر، افصل اسم شبكة 5 GHz واتصل بها عندما تكون قريباً من الراوتر.",
                severity = RecommendationSeverity.TIP
            )
        }

        // 3. Channel interference check
        val currentChannelScore = analysis.currentChannelScore
        if (snapshot.band == WifiBand.BAND_2_4_GHZ && snapshot.channel in 1..13) {
            val best24 = analysis.best24GhzChannels.firstOrNull()
            if (snapshot.channel !in ChannelAnalyzer.preferred24GhzChannels) {
                score -= 20
                val bestText = best24?.let { "القناة ${it.channel}" } ?: "إحدى القنوات 1 أو 6 أو 11"
                recommendations += OptimizationRecommendation(
                    id = "non_standard_channel",
                    title = "القناة الحالية (${snapshot.channel}) تسبب تداخلاً جانبياً",
                    description = "استخدام قنوات غير (1، 6، 11) في نطاق 2.4 GHz يؤدي لتصادم الطيف مع الشبكات المجاورة دون تنسيق.",
                    actionHint = "غيّر القناة في الراوتر إلى $bestText مع عرض نطاق 20 MHz.",
                    severity = RecommendationSeverity.CRITICAL
                )
            } else if (currentChannelScore != null && best24 != null &&
                best24.channel != snapshot.channel &&
                (best24.qualityScore - currentChannelScore.qualityScore) >= 15
            ) {
                score -= 15
                recommendations += OptimizationRecommendation(
                    id = "congested_channel",
                    title = "القناة ${snapshot.channel} مزدحمة (${currentChannelScore.coChannelCount} شبكة مطابقة)",
                    description = "يوجد تداخل ملحوظ على قناتك الحالية يقلل من كفاءة نقل البيانات.",
                    actionHint = "بدّل قناة الراوتر إلى القناة ${best24.channel} (نسبة الصفاء ${best24.qualityScore}%).",
                    severity = RecommendationSeverity.WARNING
                )
            }
        } else if (snapshot.band == WifiBand.BAND_5_GHZ && currentChannelScore != null) {
            val best5 = analysis.best5GhzChannels.firstOrNull()
            if (best5 != null && best5.channel != snapshot.channel &&
                (best5.qualityScore - currentChannelScore.qualityScore) >= 18
            ) {
                score -= 12
                recommendations += OptimizationRecommendation(
                    id = "congested_5ghz",
                    title = "تتوفر قناة 5 GHz أقل ازدحاماً (القناة ${best5.channel})",
                    description = "قناتك الحالية (${snapshot.channel}) تشهد نشاطاً من شبكات مجاورة.",
                    actionHint = "اختر القناة ${best5.channel} من إعدادات الـ 5 GHz في الراوتر.",
                    severity = RecommendationSeverity.TIP
                )
            }
        }

        // 4. DNS optimization check
        val currentDns = dnsResults.firstOrNull { it.isCurrentNetworkDns && it.isReachable }
        val bestPublicDns = dnsResults.filter { !it.isCurrentNetworkDns && it.isReachable }
            .minByOrNull { it.latencyMs ?: Int.MAX_VALUE }
        if (currentDns?.latencyMs != null && bestPublicDns?.latencyMs != null &&
            currentDns.latencyMs - bestPublicDns.latencyMs >= 15
        ) {
            score -= 8
            recommendations += OptimizationRecommendation(
                id = "dns_upgrade",
                title = "تحسين استجابة DNS قد يسرّع تصفحك",
                description = "استجابة DNS الحالي (${currentDns.latencyMs} ms) أبطأ من ${bestPublicDns.name} (${bestPublicDns.latencyMs} ms).",
                actionHint = "فعّل Private DNS في أندرويد باستخدام: ${bestPublicDns.privateDnsHostname}",
                severity = RecommendationSeverity.TIP
            )
        }

        // 5. Ping / Jitter check
        if (speedResult.completedTimestampMs > 0 && speedResult.jitterMs > 25) {
            score -= 12
            recommendations += OptimizationRecommendation(
                id = "high_jitter",
                title = "تذبذب مرتفع في زمن الاستجابة (Jitter ${speedResult.jitterMs} ms)",
                description = "ارتفاع التذبذب يسبب تأخراً متقطعاً في الألعاب والمكالمات الصوتية.",
                actionHint = "فعّل وضع الأداء المنخفض التأخير من البطاقة أعلاه، وتأكد من تفعيل QoS في الراوتر.",
                severity = RecommendationSeverity.WARNING
            )
        }

        if (recommendations.isEmpty()) {
            recommendations += OptimizationRecommendation(
                id = "all_optimal",
                title = "إعدادات الاتصال ممتازة ومستقرة",
                description = "قوة الإشارة ممتازة والقناة المختارة خالية من التداخل الحرج.",
                actionHint = "استمر في استخدام هذا النطاق والقناة، وتأكد دورياً من تحديث نظام الراوتر (Firmware).",
                severity = RecommendationSeverity.OPTIMAL
            )
        }

        return NetworkHealthReport(
            overallScore = score.coerceIn(10, 100),
            recommendations = recommendations
        )
    }
}
