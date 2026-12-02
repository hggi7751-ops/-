package com.example.domain.model

enum class WifiBand(val label: String, val shortLabel: String) {
    BAND_2_4_GHZ("2.4 GHz", "2.4G"),
    BAND_5_GHZ("5 GHz", "5G"),
    BAND_6_GHZ("6 GHz", "6G"),
    UNKNOWN("غير معروف", "-")
}

enum class SignalQuality(val arabicLabel: String) {
    EXCELLENT("ممتازة"),
    GOOD("جيدة جداً"),
    FAIR("متوسطة"),
    WEAK("ضعيفة"),
    DISCONNECTED("غير متصل")
}

enum class RecommendationSeverity {
    CRITICAL,
    WARNING,
    TIP,
    OPTIMAL
}

data class WifiConnectionSnapshot(
    val isWifiEnabled: Boolean = false,
    val isConnected: Boolean = false,
    val ssid: String = "",
    val bssid: String = "",
    val rssiDbm: Int = -100,
    val signalPercent: Int = 0,
    val signalQuality: SignalQuality = SignalQuality.DISCONNECTED,
    val frequencyMhz: Int = 0,
    val channel: Int = 0,
    val band: WifiBand = WifiBand.UNKNOWN,
    val linkSpeedMbps: Int = 0,
    val txLinkSpeedMbps: Int = 0,
    val rxLinkSpeedMbps: Int = 0,
    val wifiStandardLabel: String = "Wi-Fi",
    val ipAddress: String = "-",
    val gatewayIp: String = "-",
    val activeDnsServers: List<String> = emptyList(),
    val isHiddenOrUnavailableSsid: Boolean = false
)

data class NearbyNetwork(
    val ssid: String,
    val bssid: String,
    val rssiDbm: Int,
    val frequencyMhz: Int,
    val channel: Int,
    val band: WifiBand,
    val channelWidthMhz: Int,
    val securityLabel: String,
    val isCurrentNetwork: Boolean
)

data class ChannelScore(
    val channel: Int,
    val band: WifiBand,
    val interferenceScore: Int, // 0 = clean, 100 = heavily congested
    val qualityScore: Int, // 100 = best, 0 = worst
    val coChannelCount: Int,
    val adjacentChannelCount: Int,
    val isNonOverlappingPreferred: Boolean,
    val isDfsChannel: Boolean = false
)

data class ChannelAnalysisResult(
    val networks: List<NearbyNetwork> = emptyList(),
    val channelScores24Ghz: List<ChannelScore> = emptyList(),
    val channelScores5Ghz: List<ChannelScore> = emptyList(),
    val best24GhzChannels: List<ChannelScore> = emptyList(),
    val best5GhzChannels: List<ChannelScore> = emptyList(),
    val currentChannelScore: ChannelScore? = null,
    val lastScanTimestampMs: Long = 0L,
    val scanThrottledNotice: Boolean = false
)

data class DnsServerResult(
    val name: String,
    val primaryIp: String,
    val privateDnsHostname: String,
    val isCurrentNetworkDns: Boolean = false,
    val latencyMs: Int? = null,
    val isReachable: Boolean = false,
    val isTesting: Boolean = false
)

data class SpeedPingResult(
    val isRunning: Boolean = false,
    val progress: Float = 0f,
    val stageLabel: String = "",
    val downloadMbps: Float = 0f,
    val pingMinMs: Int = 0,
    val pingAvgMs: Int = 0,
    val pingMaxMs: Int = 0,
    val jitterMs: Int = 0,
    val packetLossPercent: Int = 0,
    val errorMessage: String? = null,
    val completedTimestampMs: Long = 0L
)

data class OptimizationRecommendation(
    val id: String,
    val title: String,
    val description: String,
    val actionHint: String,
    val severity: RecommendationSeverity
)

data class NetworkHealthReport(
    val overallScore: Int,
    val recommendations: List<OptimizationRecommendation>
)
