package com.example.data.network

import com.example.domain.model.DnsServerResult
import com.example.domain.model.SpeedPingResult
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class NetworkDiagnosticsRepository {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    fun defaultDnsCatalog(currentNetworkDns: String?): List<DnsServerResult> {
        val items = mutableListOf<DnsServerResult>()
        if (!currentNetworkDns.isNullOrBlank() && currentNetworkDns != "-") {
            items += DnsServerResult(
                name = "DNS الشبكة الحالي",
                primaryIp = currentNetworkDns,
                privateDnsHostname = currentNetworkDns,
                isCurrentNetworkDns = true
            )
        }
        items += listOf(
            DnsServerResult("Cloudflare DNS", "1.1.1.1", "one.one.one.one"),
            DnsServerResult("Google Public DNS", "8.8.8.8", "dns.google"),
            DnsServerResult("Quad9 Security", "9.9.9.9", "dns.quad9.net"),
            DnsServerResult("AdGuard DNS", "94.140.14.14", "dns.adguard-dns.com"),
            DnsServerResult("OpenDNS", "208.67.222.222", "doh.opendns.com")
        )
        return items
    }

    suspend fun benchmarkDnsServers(currentNetworkDns: String?): List<DnsServerResult> =
        withContext(Dispatchers.IO) {
            val catalog = defaultDnsCatalog(currentNetworkDns)
            coroutineScope {
                catalog.map { server ->
                    async {
                        val samples = mutableListOf<Int>()
                        repeat(3) {
                            val latency = measureTcpLatencyMs(server.primaryIp, 53, 1800)
                            if (latency != null) samples += latency
                        }
                        if (samples.isNotEmpty()) {
                            server.copy(
                                latencyMs = samples.average().roundToInt(),
                                isReachable = true,
                                isTesting = false
                            )
                        } else {
                            server.copy(
                                latencyMs = null,
                                isReachable = false,
                                isTesting = false
                            )
                        }
                    }
                }.awaitAll().sortedWith(
                    compareByDescending<DnsServerResult> { it.isReachable }
                        .thenBy { it.latencyMs ?: Int.MAX_VALUE }
                )
            }
        }

    fun runSpeedAndPingTest(): Flow<SpeedPingResult> = flow {
        emit(
            SpeedPingResult(
                isRunning = true,
                progress = 0.05f,
                stageLabel = "جاري قياس زمن الاستجابة (Ping & Jitter)..."
            )
        )

        val pingSamples = mutableListOf<Int>()
        var failures = 0
        val totalProbes = 6
        for (i in 0 until totalProbes) {
            val ms = measureTcpLatencyMs("1.1.1.1", 443, 2000)
                ?: measureTcpLatencyMs("8.8.8.8", 53, 2000)
            if (ms != null) {
                pingSamples += ms
            } else {
                failures++
            }
            val avgSoFar = if (pingSamples.isNotEmpty()) pingSamples.average().roundToInt() else 0
            emit(
                SpeedPingResult(
                    isRunning = true,
                    progress = 0.08f + ((i + 1) / totalProbes.toFloat()) * 0.27f,
                    stageLabel = "فحص استقرار الاتصال (${i + 1}/$totalProbes)...",
                    pingMinMs = pingSamples.minOrNull() ?: 0,
                    pingAvgMs = avgSoFar,
                    pingMaxMs = pingSamples.maxOrNull() ?: 0,
                    jitterMs = calculateJitter(pingSamples),
                    packetLossPercent = ((failures * 100f) / (i + 1)).roundToInt()
                )
            )
        }

        if (pingSamples.isEmpty()) {
            emit(
                SpeedPingResult(
                    isRunning = false,
                    progress = 0f,
                    stageLabel = "",
                    packetLossPercent = 100,
                    errorMessage = "تعذر الوصول إلى خوادم الاختبار. تأكد من اتصال الواي فاي بالإنترنت."
                )
            )
            return@flow
        }

        val minPing = pingSamples.minOrNull() ?: 0
        val avgPing = pingSamples.average().roundToInt()
        val maxPing = pingSamples.maxOrNull() ?: 0
        val jitter = calculateJitter(pingSamples)
        val packetLoss = ((failures * 100f) / totalProbes).roundToInt()

        emit(
            SpeedPingResult(
                isRunning = true,
                progress = 0.38f,
                stageLabel = "جاري قياس سرعة التحميل الفعلية...",
                pingMinMs = minPing,
                pingAvgMs = avgPing,
                pingMaxMs = maxPing,
                jitterMs = jitter,
                packetLossPercent = packetLoss
            )
        )

        val testUrls = listOf(
            "https://speed.cloudflare.com/__down?bytes=3000000",
            "https://proof.ovh.net/files/1Mb.dat"
        )

        var finalMbps = 0f
        var downloadSucceeded = false
        var lastError: String? = null

        for (url in testUrls) {
            if (downloadSucceeded) break
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("Cache-Control", "no-cache")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        lastError = "HTTP ${response.code}"
                        return@use
                    }
                    val body = response.body ?: return@use
                    val expectedTotal = body.contentLength().takeIf { it > 0 } ?: 3_000_000L
                    val input = body.byteStream()
                    val buffer = ByteArray(16 * 1024)
                    var totalBytes = 0L
                    val startNs = System.nanoTime()
                    var lastEmitNs = startNs

                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        totalBytes += read
                        val nowNs = System.nanoTime()
                        val elapsedSec = ((nowNs - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                        val currentMbps = ((totalBytes * 8.0) / (elapsedSec * 1_000_000.0)).toFloat()
                        finalMbps = currentMbps

                        if (nowNs - lastEmitNs >= 180_000_000L) {
                            lastEmitNs = nowNs
                            val fraction = (totalBytes.toFloat() / expectedTotal.toFloat()).coerceIn(0f, 1f)
                            emit(
                                SpeedPingResult(
                                    isRunning = true,
                                    progress = 0.40f + fraction * 0.58f,
                                    stageLabel = "قياس سرعة التحميل...",
                                    downloadMbps = currentMbps,
                                    pingMinMs = minPing,
                                    pingAvgMs = avgPing,
                                    pingMaxMs = maxPing,
                                    jitterMs = jitter,
                                    packetLossPercent = packetLoss
                                )
                            )
                        }
                    }

                    val totalElapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                    finalMbps = ((totalBytes * 8.0) / (totalElapsedSec * 1_000_000.0)).toFloat()
                    if (totalBytes > 0) {
                        downloadSucceeded = true
                    }
                }
            } catch (e: Exception) {
                lastError = e.localizedMessage
            }
        }

        if (!downloadSucceeded) {
            emit(
                SpeedPingResult(
                    isRunning = false,
                    progress = 1f,
                    stageLabel = "",
                    downloadMbps = 0f,
                    pingMinMs = minPing,
                    pingAvgMs = avgPing,
                    pingMaxMs = maxPing,
                    jitterMs = jitter,
                    packetLossPercent = packetLoss,
                    errorMessage = "تم قياس البنغ بنجاح، لكن تعذر إكمال اختبار التحميل${lastError?.let { ": $it" } ?: "."}",
                    completedTimestampMs = System.currentTimeMillis()
                )
            )
        } else {
            emit(
                SpeedPingResult(
                    isRunning = false,
                    progress = 1f,
                    stageLabel = "اكتمل الفحص",
                    downloadMbps = finalMbps,
                    pingMinMs = minPing,
                    pingAvgMs = avgPing,
                    pingMaxMs = maxPing,
                    jitterMs = jitter,
                    packetLossPercent = packetLoss,
                    completedTimestampMs = System.currentTimeMillis()
                )
            )
        }
    }.flowOn(Dispatchers.IO)

    private fun measureTcpLatencyMs(host: String, port: Int, timeoutMs: Int): Int? {
        return runCatching {
            Socket().use { socket ->
                val startNs = System.nanoTime()
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000.0).roundToInt()
                elapsedMs.coerceAtLeast(1)
            }
        }.getOrNull()
    }

    private fun calculateJitter(samples: List<Int>): Int {
        if (samples.size < 2) return 0
        var diffSum = 0
        for (i in 1 until samples.size) {
            diffSum += abs(samples[i] - samples[i - 1])
        }
        return (diffSum.toFloat() / (samples.size - 1)).roundToInt()
    }
}
