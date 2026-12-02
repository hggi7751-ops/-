package com.example

import com.example.domain.analyzer.ChannelAnalyzer
import com.example.domain.analyzer.OptimizationAdvisor
import com.example.domain.model.NearbyNetwork
import com.example.domain.model.SignalQuality
import com.example.domain.model.SpeedPingResult
import com.example.domain.model.WifiBand
import com.example.domain.model.WifiConnectionSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelAnalyzerTest {

    @Test
    fun `frequencyToChannel maps 2_4GHz and 5GHz accurately`() {
        assertEquals(1, ChannelAnalyzer.frequencyToChannel(2412))
        assertEquals(6, ChannelAnalyzer.frequencyToChannel(2437))
        assertEquals(11, ChannelAnalyzer.frequencyToChannel(2462))
        assertEquals(36, ChannelAnalyzer.frequencyToChannel(5180))
        assertEquals(149, ChannelAnalyzer.frequencyToChannel(5745))
    }

    @Test
    fun `channel analyzer prefers least congested non-overlapping channel`() {
        val current = WifiConnectionSnapshot(
            isWifiEnabled = true,
            isConnected = true,
            ssid = "MyHome",
            bssid = "00:11:22:33:44:55",
            rssiDbm = -58,
            signalPercent = 76,
            signalQuality = SignalQuality.GOOD,
            frequencyMhz = 2412,
            channel = 1,
            band = WifiBand.BAND_2_4_GHZ
        )
        val neighbors = listOf(
            NearbyNetwork("NeighborA", "AA:BB:CC:DD:EE:01", -52, 2412, 1, WifiBand.BAND_2_4_GHZ, 20, "WPA2", false),
            NearbyNetwork("NeighborB", "AA:BB:CC:DD:EE:02", -55, 2422, 3, WifiBand.BAND_2_4_GHZ, 20, "WPA2", false),
            NearbyNetwork("NeighborC", "AA:BB:CC:DD:EE:03", -60, 2437, 6, WifiBand.BAND_2_4_GHZ, 20, "WPA2", false),
            NearbyNetwork("MyHome", "00:11:22:33:44:55", -58, 2412, 1, WifiBand.BAND_2_4_GHZ, 20, "WPA3", true)
        )

        val result = ChannelAnalyzer.analyze(neighbors, current, 1000L, false)
        assertEquals(11, result.best24GhzChannels.first().channel)
        assertTrue(result.best24GhzChannels.first().qualityScore > 85)
    }

    @Test
    fun `advisor flags non-standard overlapping 2_4GHz channel`() {
        val current = WifiConnectionSnapshot(
            isWifiEnabled = true,
            isConnected = true,
            ssid = "MyHome",
            rssiDbm = -62,
            signalPercent = 69,
            signalQuality = SignalQuality.GOOD,
            frequencyMhz = 2422,
            channel = 3,
            band = WifiBand.BAND_2_4_GHZ
        )
        val analysis = ChannelAnalyzer.analyze(emptyList(), current, 1000L, false)
        val report = OptimizationAdvisor.buildHealthReport(current, analysis, emptyList(), SpeedPingResult())

        assertTrue(report.recommendations.any { it.id == "non_standard_channel" })
    }
}
