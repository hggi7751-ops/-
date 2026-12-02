package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.DiagnosticEntity
import com.example.data.local.DiagnosticHistoryRepository
import com.example.data.local.PreferencesRepository
import com.example.data.network.NetworkDiagnosticsRepository
import com.example.data.wifi.WifiTelemetryRepository
import com.example.domain.analyzer.OptimizationAdvisor
import com.example.domain.model.ChannelAnalysisResult
import com.example.domain.model.DnsServerResult
import com.example.domain.model.NetworkHealthReport
import com.example.domain.model.SpeedPingResult
import com.example.domain.model.WifiConnectionSnapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WifiOptimizerUiState(
    val connectionSnapshot: WifiConnectionSnapshot = WifiConnectionSnapshot(),
    val channelAnalysis: ChannelAnalysisResult = ChannelAnalysisResult(),
    val rssiHistory: List<Int> = emptyList(),
    val isScanning: Boolean = false,
    val isLowLatencyLockActive: Boolean = false,
    val hasScanPermission: Boolean = false,
    val isLocationEnabled: Boolean = true,
    val dnsResults: List<DnsServerResult> = emptyList(),
    val isDnsBenchmarking: Boolean = false,
    val speedPingResult: SpeedPingResult = SpeedPingResult(),
    val diagnosticHistory: List<DiagnosticEntity> = emptyList(),
    val healthReport: NetworkHealthReport = NetworkHealthReport(0, emptyList()),
    val isDarkTheme: Boolean = true,
    val selectedGuideChannel: Int = 3
)

class WifiOptimizerViewModel(application: Application) : AndroidViewModel(application) {

    private val wifiRepo = WifiTelemetryRepository(application)
    private val diagnosticsRepo = NetworkDiagnosticsRepository()
    private val preferencesRepo = PreferencesRepository(application)
    private val historyRepo = DiagnosticHistoryRepository(
        AppDatabase.getInstance(application).diagnosticDao()
    )

    private val hasPermissionState = MutableStateFlow(wifiRepo.hasScanPermissions())
    private val isLocationEnabledState = MutableStateFlow(wifiRepo.isLocationServiceEnabled())
    private val dnsResultsState = MutableStateFlow(diagnosticsRepo.defaultDnsCatalog(null))
    private val isDnsBenchmarkingState = MutableStateFlow(false)
    private val speedPingState = MutableStateFlow(SpeedPingResult())
    private val selectedGuideChannelState = MutableStateFlow(3)

    private var speedTestJob: Job? = null

    init {
        wifiRepo.startMonitoring(viewModelScope)
    }

    private val telemetryGroupFlow = combine(
        wifiRepo.connectionSnapshot,
        wifiRepo.channelAnalysis,
        wifiRepo.rssiHistory,
        wifiRepo.isScanning,
        wifiRepo.isLowLatencyLockActive
    ) { snapshot, analysis, history, scanning, lowLatency ->
        TelemetryBundle(snapshot, analysis, history, scanning, lowLatency)
    }

    private val diagnosticsGroupFlow = combine(
        dnsResultsState,
        isDnsBenchmarkingState,
        speedPingState,
        historyRepo.history,
        selectedGuideChannelState
    ) { dns, dnsBusy, speed, history, guideCh ->
        DiagnosticsBundle(dns, dnsBusy, speed, history, guideCh)
    }

    val uiState: StateFlow<WifiOptimizerUiState> = combine(
        telemetryGroupFlow,
        diagnosticsGroupFlow,
        hasPermissionState,
        isLocationEnabledState,
        preferencesRepo.isDarkTheme
    ) { telemetry, diag, hasPerm, locEnabled, darkTheme ->
        val effectiveDns = if (diag.dnsResults.all { !it.isReachable && it.latencyMs == null }) {
            diagnosticsRepo.defaultDnsCatalog(telemetry.snapshot.activeDnsServers.firstOrNull())
        } else {
            diag.dnsResults
        }
        val report = OptimizationAdvisor.buildHealthReport(
            snapshot = telemetry.snapshot,
            analysis = telemetry.analysis,
            dnsResults = effectiveDns,
            speedResult = diag.speedPing
        )
        WifiOptimizerUiState(
            connectionSnapshot = telemetry.snapshot,
            channelAnalysis = telemetry.analysis,
            rssiHistory = telemetry.rssiHistory,
            isScanning = telemetry.isScanning,
            isLowLatencyLockActive = telemetry.isLowLatency,
            hasScanPermission = hasPerm,
            isLocationEnabled = locEnabled,
            dnsResults = effectiveDns,
            isDnsBenchmarking = diag.isDnsBusy,
            speedPingResult = diag.speedPing,
            diagnosticHistory = diag.history,
            healthReport = report,
            isDarkTheme = darkTheme,
            selectedGuideChannel = diag.guideChannel
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = WifiOptimizerUiState(
            hasScanPermission = wifiRepo.hasScanPermissions(),
            isLocationEnabled = wifiRepo.isLocationServiceEnabled(),
            dnsResults = diagnosticsRepo.defaultDnsCatalog(null)
        )
    )

    fun refreshPermissionAndServices() {
        val granted = wifiRepo.hasScanPermissions()
        hasPermissionState.value = granted
        isLocationEnabledState.value = wifiRepo.isLocationServiceEnabled()
        wifiRepo.refreshConnectionTelemetry()
        if (granted) {
            wifiRepo.triggerWifiScan()
        }
    }

    fun triggerChannelScan() {
        hasPermissionState.value = wifiRepo.hasScanPermissions()
        isLocationEnabledState.value = wifiRepo.isLocationServiceEnabled()
        wifiRepo.refreshConnectionTelemetry()
        wifiRepo.triggerWifiScan()
    }

    fun toggleLowLatencyLock(enable: Boolean) {
        wifiRepo.setLowLatencyLock(enable)
    }

    fun runDnsBenchmark() {
        if (isDnsBenchmarkingState.value) return
        viewModelScope.launch {
            isDnsBenchmarkingState.value = true
            val currentDns = uiState.value.connectionSnapshot.activeDnsServers.firstOrNull()
            val results = diagnosticsRepo.benchmarkDnsServers(currentDns)
            dnsResultsState.value = results
            isDnsBenchmarkingState.value = false
        }
    }

    fun startSpeedTest() {
        if (speedPingState.value.isRunning) return
        speedTestJob?.cancel()
        speedTestJob = viewModelScope.launch {
            diagnosticsRepo.runSpeedAndPingTest().collect { result ->
                speedPingState.value = result
                if (!result.isRunning && result.completedTimestampMs > 0 && result.downloadMbps > 0f) {
                    val snap = uiState.value.connectionSnapshot
                    val report = uiState.value.healthReport
                    historyRepo.saveDiagnostic(
                        DiagnosticEntity(
                            timestampMs = result.completedTimestampMs,
                            ssid = snap.ssid.ifBlank { "Wi-Fi" },
                            bandLabel = snap.band.shortLabel,
                            channel = snap.channel,
                            rssiDbm = snap.rssiDbm,
                            downloadMbps = result.downloadMbps,
                            pingAvgMs = result.pingAvgMs,
                            jitterMs = result.jitterMs,
                            packetLossPercent = result.packetLossPercent,
                            healthScore = report.overallScore
                        )
                    )
                }
            }
        }
    }

    fun cancelSpeedTest() {
        speedTestJob?.cancel()
        speedTestJob = null
        speedPingState.value = speedPingState.value.copy(isRunning = false, stageLabel = "تم إلغاء الاختبار")
    }

    fun deleteHistoryEntry(id: Int) {
        viewModelScope.launch {
            historyRepo.deleteEntry(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyRepo.clearHistory()
        }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            preferencesRepo.setDarkTheme(!uiState.value.isDarkTheme)
        }
    }

    fun selectGuideChannel(channel: Int) {
        selectedGuideChannelState.value = channel.coerceIn(1, 11)
    }

    override fun onCleared() {
        wifiRepo.stopMonitoring()
        speedTestJob?.cancel()
        super.onCleared()
    }

    private data class TelemetryBundle(
        val snapshot: WifiConnectionSnapshot,
        val analysis: ChannelAnalysisResult,
        val rssiHistory: List<Int>,
        val isScanning: Boolean,
        val isLowLatency: Boolean
    )

    private data class DiagnosticsBundle(
        val dnsResults: List<DnsServerResult>,
        val isDnsBusy: Boolean,
        val speedPing: SpeedPingResult,
        val history: List<DiagnosticEntity>,
        val guideChannel: Int
    )
}
