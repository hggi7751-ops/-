package com.example.data.wifi

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.domain.analyzer.ChannelAnalyzer
import com.example.domain.model.ChannelAnalysisResult
import com.example.domain.model.NearbyNetwork
import com.example.domain.model.WifiBand
import com.example.domain.model.WifiConnectionSnapshot
import java.net.Inet4Address
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class WifiTelemetryRepository(private val context: Context) {

    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val locationManager =
        context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val _connectionSnapshot = MutableStateFlow(WifiConnectionSnapshot())
    val connectionSnapshot: StateFlow<WifiConnectionSnapshot> = _connectionSnapshot.asStateFlow()

    private val _channelAnalysis = MutableStateFlow(ChannelAnalysisResult())
    val channelAnalysis: StateFlow<ChannelAnalysisResult> = _channelAnalysis.asStateFlow()

    private val _rssiHistory = MutableStateFlow<List<Int>>(emptyList())
    val rssiHistory: StateFlow<List<Int>> = _rssiHistory.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _isLowLatencyLockActive = MutableStateFlow(false)
    val isLowLatencyLockActive: StateFlow<Boolean> = _isLowLatencyLockActive.asStateFlow()

    private var wifiLock: WifiManager.WifiLock? = null
    private var latestWifiInfoFromCallback: WifiInfo? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var scanReceiverRegistered = false
    private var pollingJob: Job? = null

    private val scanReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val success = intent?.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false) ?: false
            _isScanning.value = false
            refreshScanResults(scanThrottledNotice = !success)
        }
    }

    fun hasScanPermissions(): Boolean {
        val fineLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val nearbyOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.NEARBY_WIFI_DEVICES
            ) == PackageManager.PERMISSION_GRANTED || fineLocation
        } else {
            true
        }
        return fineLocation && nearbyOk
    }

    fun isLocationServiceEnabled(): Boolean {
        return runCatching { LocationManagerCompat.isLocationEnabled(locationManager) }
            .getOrDefault(true)
    }

    fun startMonitoring(scope: CoroutineScope) {
        registerNetworkCallback()
        registerScanReceiver()
        refreshConnectionTelemetry()
        refreshScanResults(scanThrottledNotice = false)

        pollingJob?.cancel()
        pollingJob = scope.launch(Dispatchers.Default) {
            while (isActive) {
                refreshConnectionTelemetry()
                delay(1500L)
            }
        }
    }

    fun stopMonitoring() {
        pollingJob?.cancel()
        pollingJob = null
        unregisterNetworkCallback()
        unregisterScanReceiver()
        setLowLatencyLock(false)
    }

    fun triggerWifiScan(): Boolean {
        if (!hasScanPermissions() || !wifiManager.isWifiEnabled) {
            refreshScanResults(scanThrottledNotice = false)
            return false
        }
        _isScanning.value = true
        @Suppress("DEPRECATION")
        val started = runCatching { wifiManager.startScan() }.getOrDefault(false)
        if (!started) {
            _isScanning.value = false
            refreshScanResults(scanThrottledNotice = true)
        }
        return started
    }

    fun setLowLatencyLock(enable: Boolean) {
        if (enable) {
            if (_isLowLatencyLockActive.value) return
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            runCatching {
                val lock = wifiManager.createWifiLock(mode, "WifiOptimizer:LowLatencyLock").apply {
                    setReferenceCounted(false)
                    acquire()
                }
                wifiLock = lock
                _isLowLatencyLockActive.value = lock.isHeld
            }.onFailure {
                _isLowLatencyLockActive.value = false
            }
        } else {
            runCatching {
                if (wifiLock?.isHeld == true) {
                    wifiLock?.release()
                }
            }
            wifiLock = null
            _isLowLatencyLockActive.value = false
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshConnectionTelemetry() {
        val wifiEnabled = runCatching { wifiManager.isWifiEnabled }.getOrDefault(false)
        val activeNetwork = connectivityManager.activeNetwork
        val capabilities = activeNetwork?.let { connectivityManager.getNetworkCapabilities(it) }
        val isWifiConnected = wifiEnabled &&
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        if (!isWifiConnected) {
            _connectionSnapshot.value = WifiConnectionSnapshot(
                isWifiEnabled = wifiEnabled,
                isConnected = false
            )
            return
        }

        val callbackInfo = latestWifiInfoFromCallback
        val wifiInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            (capabilities?.transportInfo as? WifiInfo) ?: callbackInfo ?: @Suppress("DEPRECATION") wifiManager.connectionInfo
        } else {
            @Suppress("DEPRECATION")
            wifiManager.connectionInfo
        }

        val linkProperties = connectivityManager.getLinkProperties(activeNetwork)
        val rawSsid = wifiInfo?.ssid?.trim('"') ?: ""
        val ssidUnavailable = rawSsid.isBlank() ||
            rawSsid == "<unknown ssid>" ||
            rawSsid.equals("0x", ignoreCase = true)
        val displaySsid = if (ssidUnavailable) {
            if (hasScanPermissions()) "شبكة غير ظاهرة" else "يتطلب صلاحية الموقع"
        } else {
            rawSsid
        }

        val rssi = wifiInfo?.rssi?.takeIf { it > -127 && it < 0 } ?: -95
        val freq = wifiInfo?.frequency ?: 0
        val band = ChannelAnalyzer.frequencyToBand(freq)
        val channel = ChannelAnalyzer.frequencyToChannel(freq)
        val linkSpeed = wifiInfo?.linkSpeed ?: 0
        val txSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            wifiInfo?.txLinkSpeedMbps?.takeIf { it > 0 } ?: linkSpeed
        } else {
            linkSpeed
        }
        val rxSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            wifiInfo?.rxLinkSpeedMbps?.takeIf { it > 0 } ?: linkSpeed
        } else {
            linkSpeed
        }

        val snapshot = WifiConnectionSnapshot(
            isWifiEnabled = wifiEnabled,
            isConnected = true,
            ssid = displaySsid,
            bssid = wifiInfo?.bssid?.takeIf { it != "02:00:00:00:00:00" } ?: "-",
            rssiDbm = rssi,
            signalPercent = ChannelAnalyzer.rssiToPercent(rssi),
            signalQuality = ChannelAnalyzer.rssiToQuality(rssi, true),
            frequencyMhz = freq,
            channel = channel,
            band = band,
            linkSpeedMbps = linkSpeed,
            txLinkSpeedMbps = txSpeed,
            rxLinkSpeedMbps = rxSpeed,
            wifiStandardLabel = resolveWifiStandard(wifiInfo, band),
            ipAddress = extractIpAddress(linkProperties),
            gatewayIp = extractGatewayIp(linkProperties),
            activeDnsServers = extractDnsServers(linkProperties),
            isHiddenOrUnavailableSsid = ssidUnavailable
        )

        _connectionSnapshot.value = snapshot
        val updatedHistory = (_rssiHistory.value + rssi).takeLast(32)
        _rssiHistory.value = updatedHistory
    }

    @SuppressLint("MissingPermission")
    fun refreshScanResults(scanThrottledNotice: Boolean) {
        if (!hasScanPermissions()) {
            _channelAnalysis.value = ChannelAnalysisResult()
            return
        }
        val rawResults = runCatching { wifiManager.scanResults }.getOrDefault(emptyList())
        val currentBssid = _connectionSnapshot.value.bssid
        val currentSsid = _connectionSnapshot.value.ssid

        val mapped = rawResults.mapNotNull { sr ->
            val band = ChannelAnalyzer.frequencyToBand(sr.frequency)
            if (band == WifiBand.UNKNOWN) return@mapNotNull null
            val ssid = extractScanSsid(sr)
            val bssid = sr.BSSID ?: "-"
            val isCurrent = (currentBssid != "-" && bssid.equals(currentBssid, ignoreCase = true)) ||
                (ssid == currentSsid && sr.frequency == _connectionSnapshot.value.frequencyMhz)
            NearbyNetwork(
                ssid = ssid.ifBlank { "شبكة مخفية" },
                bssid = bssid,
                rssiDbm = sr.level,
                frequencyMhz = sr.frequency,
                channel = ChannelAnalyzer.frequencyToChannel(sr.frequency),
                band = band,
                channelWidthMhz = extractChannelWidthMhz(sr),
                securityLabel = extractSecurityLabel(sr.capabilities),
                isCurrentNetwork = isCurrent
            )
        }

        _channelAnalysis.value = ChannelAnalyzer.analyze(
            networks = mapped,
            currentSnapshot = _connectionSnapshot.value,
            timestampMs = System.currentTimeMillis(),
            scanThrottledNotice = scanThrottledNotice
        )
    }

    private fun registerNetworkCallback() {
        if (networkCallback != null) return
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        val callback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    latestWifiInfoFromCallback = capabilities.transportInfo as? WifiInfo
                    refreshConnectionTelemetry()
                }

                override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                    refreshConnectionTelemetry()
                }

                override fun onLost(network: Network) {
                    latestWifiInfoFromCallback = null
                    refreshConnectionTelemetry()
                }
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    refreshConnectionTelemetry()
                }

                override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                    refreshConnectionTelemetry()
                }

                override fun onLost(network: Network) {
                    refreshConnectionTelemetry()
                }
            }
        }

        networkCallback = callback
        runCatching { connectivityManager.registerNetworkCallback(request, callback) }
    }

    private fun unregisterNetworkCallback() {
        networkCallback?.let { cb ->
            runCatching { connectivityManager.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
    }

    private fun registerScanReceiver() {
        if (scanReceiverRegistered) return
        val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(scanReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(scanReceiver, filter)
        }
        scanReceiverRegistered = true
    }

    private fun unregisterScanReceiver() {
        if (!scanReceiverRegistered) return
        runCatching { context.unregisterReceiver(scanReceiver) }
        scanReceiverRegistered = false
    }

    private fun extractScanSsid(sr: ScanResult): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            sr.wifiSsid?.toString()?.trim('"') ?: ""
        } else {
            @Suppress("DEPRECATION")
            sr.SSID ?: ""
        }
    }

    private fun extractChannelWidthMhz(sr: ScanResult): Int {
        return when (sr.channelWidth) {
            ScanResult.CHANNEL_WIDTH_20MHZ -> 20
            ScanResult.CHANNEL_WIDTH_40MHZ -> 40
            ScanResult.CHANNEL_WIDTH_80MHZ -> 80
            ScanResult.CHANNEL_WIDTH_160MHZ,
            ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> 160
            else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                sr.channelWidth == ScanResult.CHANNEL_WIDTH_320MHZ
            ) 320 else 20
        }
    }

    private fun extractSecurityLabel(capabilities: String?): String {
        val cap = capabilities.orEmpty().uppercase()
        return when {
            "SAE" in cap || "WPA3" in cap -> "WPA3"
            "WPA2" in cap || "RSN" in cap -> "WPA2"
            "WPA" in cap -> "WPA"
            "WEP" in cap -> "WEP"
            else -> "مفتوحة"
        }
    }

    private fun resolveWifiStandard(wifiInfo: WifiInfo?, band: WifiBand): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wifiInfo != null) {
            return when (wifiInfo.wifiStandard) {
                ScanResult.WIFI_STANDARD_11BE -> "Wi-Fi 7"
                ScanResult.WIFI_STANDARD_11AX -> if (band == WifiBand.BAND_6_GHZ) "Wi-Fi 6E" else "Wi-Fi 6"
                ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5"
                ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4"
                ScanResult.WIFI_STANDARD_LEGACY -> "Wi-Fi (Legacy)"
                else -> "Wi-Fi"
            }
        }
        return when (band) {
            WifiBand.BAND_5_GHZ -> "Wi-Fi 5/6"
            WifiBand.BAND_2_4_GHZ -> "Wi-Fi 4/6"
            else -> "Wi-Fi"
        }
    }

    private fun extractIpAddress(linkProperties: LinkProperties?): String {
        return linkProperties?.linkAddresses
            ?.firstOrNull { it.address is Inet4Address }
            ?.address?.hostAddress
            ?: linkProperties?.linkAddresses?.firstOrNull()?.address?.hostAddress
            ?: "-"
    }

    private fun extractGatewayIp(linkProperties: LinkProperties?): String {
        return linkProperties?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway?.hostAddress
            ?: linkProperties?.routes?.firstOrNull { it.gateway != null }?.gateway?.hostAddress
            ?: "-"
    }

    private fun extractDnsServers(linkProperties: LinkProperties?): List<String> {
        return linkProperties?.dnsServers
            ?.mapNotNull { it.hostAddress }
            ?.distinct()
            ?: emptyList()
    }
}
