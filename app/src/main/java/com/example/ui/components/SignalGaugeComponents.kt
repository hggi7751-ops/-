package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.analyzer.ChannelAnalyzer
import com.example.domain.model.NearbyNetwork
import com.example.domain.model.SignalQuality
import com.example.domain.model.WifiBand
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryMonoStyle
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow

@Composable
fun signalQualityColor(quality: SignalQuality): Color {
    return when (quality) {
        SignalQuality.EXCELLENT -> SignalEmerald
        SignalQuality.GOOD -> SignalCyan
        SignalQuality.FAIR -> SignalAmber
        SignalQuality.WEAK, SignalQuality.DISCONNECTED -> SignalCoral
    }
}

@Composable
fun SignalRadarGauge(
    signalPercent: Int,
    rssiDbm: Int,
    quality: SignalQuality,
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    val activeColor = signalQualityColor(quality)
    val animatedSweep by animateFloatAsState(
        targetValue = if (isConnected) (signalPercent / 100f) * 240f else 0f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "gauge_sweep"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "radar_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_alpha"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_scale"
    )

    val trackColor = MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = modifier.size(164.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 14.dp.toPx()
            val inset = strokeWidth / 2f + 12.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            if (isConnected) {
                drawCircle(
                    color = activeColor.copy(alpha = pulseAlpha),
                    radius = (size.minDimension / 2f) * pulseScale,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            // Background arc
            drawArc(
                color = trackColor,
                startAngle = 150f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Active signal arc
            if (animatedSweep > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(activeColor.copy(alpha = 0.7f), activeColor)
                    ),
                    startAngle = 150f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (isConnected) "$rssiDbm" else "--",
                style = TelemetryMonoStyle.copy(fontSize = 30.sp),
                color = if (isConnected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "dBm",
                style = TelemetryMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                color = activeColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = if (isConnected) "${quality.arabicLabel} • $signalPercent%" else "غير متصل",
                    style = MaterialTheme.typography.labelMedium,
                    color = activeColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
fun RssiSparklineChart(
    samples: List<Int>,
    modifier: Modifier = Modifier
) {
    val lineColor = SignalCyan
    val thresholdColor = SignalEmerald
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "استقرار الإشارة المباشر (dBm)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (samples.isNotEmpty()) {
                val minVal = samples.minOrNull() ?: -90
                val maxVal = samples.maxOrNull() ?: -40
                Text(
                    text = "أدنى $minVal | أعلى $maxVal dBm",
                    style = TelemetryMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            val minDbm = -95f
            val maxDbm = -30f
            val range = maxDbm - minDbm

            // Good threshold line (-67 dBm)
            val goodY = size.height * (1f - ((-67f - minDbm) / range))
            drawLine(
                color = thresholdColor.copy(alpha = 0.45f),
                start = Offset(0f, goodY),
                end = Offset(size.width, goodY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )
            drawTextLabel(textMeasurer, "-67 dBm", Offset(4f, (goodY - 14.dp.toPx()).coerceAtLeast(0f)), thresholdColor.copy(alpha = 0.75f))

            // Midline (-80 dBm)
            val weakY = size.height * (1f - ((-80f - minDbm) / range))
            drawLine(
                color = gridColor.copy(alpha = 0.5f),
                start = Offset(0f, weakY),
                end = Offset(size.width, weakY),
                strokeWidth = 1.dp.toPx()
            )
            drawTextLabel(textMeasurer, "-80", Offset(4f, (weakY - 14.dp.toPx()).coerceAtLeast(0f)), labelColor.copy(alpha = 0.6f))

            if (samples.size < 2) return@Canvas

            val stepX = size.width / max(1, samples.size - 1)
            val linePath = Path()
            val fillPath = Path()

            samples.forEachIndexed { index, dbm ->
                val clamped = dbm.toFloat().coerceIn(minDbm, maxDbm)
                val x = index * stepX
                val y = size.height * (1f - ((clamped - minDbm) / range))
                if (index == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                if (index == samples.lastIndex) {
                    fillPath.lineTo(x, size.height)
                    fillPath.close()
                }
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.32f), Color.Transparent)
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Current point dot
            val lastDbm = samples.last().toFloat().coerceIn(minDbm, maxDbm)
            val lastX = (samples.size - 1) * stepX
            val lastY = size.height * (1f - ((lastDbm - minDbm) / range))
            drawCircle(color = lineColor, radius = 4.5.dp.toPx(), center = Offset(lastX, lastY))
        }
    }
}

@Composable
fun ChannelSpectrumCanvas(
    networks: List<NearbyNetwork>,
    selectedBand: WifiBand,
    currentChannel: Int,
    recommendedChannel: Int?,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val filtered = networks.filter { it.band == selectedBand }

    val channelRange: List<Int> = when (selectedBand) {
        WifiBand.BAND_2_4_GHZ -> (1..13).toList()
        WifiBand.BAND_5_GHZ -> listOf(36, 40, 44, 48, 52, 56, 60, 64, 100, 108, 116, 124, 132, 140, 149, 153, 157, 161, 165)
        else -> (1..13).toList()
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 8.dp)
    ) {
        val bottomLabelSpace = 24.dp.toPx()
        val chartHeight = size.height - bottomLabelSpace
        val leftPad = 24.dp.toPx()
        val chartWidth = size.width - leftPad - 8.dp.toPx()

        // Horizontal dBm grid lines (-40, -65, -85)
        val dbmLevels = listOf(-40, -65, -85)
        dbmLevels.forEach { dbm ->
            val norm = ((dbm + 100f) / 70f).coerceIn(0f, 1f)
            val y = chartHeight * (1f - norm)
            drawLine(
                color = gridColor.copy(alpha = 0.45f),
                start = Offset(leftPad, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
            )
            drawTextLabel(textMeasurer, "$dbm", Offset(0f, (y - 7.dp.toPx()).coerceAtLeast(0f)), labelColor.copy(alpha = 0.7f))
        }

        // X-axis baseline
        drawLine(
            color = gridColor,
            start = Offset(leftPad, chartHeight),
            end = Offset(size.width, chartHeight),
            strokeWidth = 1.2.dp.toPx()
        )

        fun channelToX(ch: Float): Float {
            return if (selectedBand == WifiBand.BAND_2_4_GHZ) {
                val norm = (ch - 0f) / 14f
                leftPad + norm * chartWidth
            } else {
                val minCh = 32f
                val maxCh = 170f
                val norm = ((ch - minCh) / (maxCh - minCh)).coerceIn(0f, 1f)
                leftPad + norm * chartWidth
            }
        }

        // Vertical guide markers for preferred / recommended channels
        channelRange.forEachIndexed { idx, ch ->
            val x = channelToX(ch.toFloat())
            val isPreferred24 = selectedBand == WifiBand.BAND_2_4_GHZ && ch in ChannelAnalyzer.preferred24GhzChannels
            val isRecommended = ch == recommendedChannel
            val showLabel = if (selectedBand == WifiBand.BAND_2_4_GHZ) true else idx % 2 == 0 || isRecommended || ch == currentChannel

            if (isRecommended) {
                drawLine(
                    color = SignalEmerald.copy(alpha = 0.55f),
                    start = Offset(x, 0f),
                    end = Offset(x, chartHeight),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )
            } else if (isPreferred24) {
                drawLine(
                    color = labelColor.copy(alpha = 0.25f),
                    start = Offset(x, 0f),
                    end = Offset(x, chartHeight),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 6f), 0f)
                )
            }

            if (showLabel) {
                val chColor = when {
                    isRecommended -> SignalEmerald
                    ch == currentChannel -> SignalCyan
                    isPreferred24 -> labelColor
                    else -> labelColor.copy(alpha = 0.65f)
                }
                drawTextLabel(
                    textMeasurer,
                    ch.toString(),
                    Offset(x - 7.dp.toPx(), chartHeight + 5.dp.toPx()),
                    chColor
                )
            }
        }

        // Draw AP Gaussian bell curves
        val palette = listOf(SignalAmber, Color(0xFF9C7BFF), Color(0xFFFF70A6), SignalEmerald, Color(0xFF56CFE1))
        filtered.forEachIndexed { idx, ap ->
            val centerCh = ap.channel.toFloat()
            val halfSpanChannels = when {
                selectedBand == WifiBand.BAND_2_4_GHZ && ap.channelWidthMhz >= 40 -> 4.2f
                selectedBand == WifiBand.BAND_2_4_GHZ -> 2.1f
                ap.channelWidthMhz >= 160 -> 15f
                ap.channelWidthMhz >= 80 -> 7.5f
                ap.channelWidthMhz >= 40 -> 3.8f
                else -> 2.0f
            }
            val peakNorm = ((ap.rssiDbm + 100f) / 70f).coerceIn(0.08f, 1f)
            val peakHeight = chartHeight * peakNorm
            val strokeColor = if (ap.isCurrentNetwork) SignalCyan else palette[idx % palette.size]

            val steps = 36
            val startCh = centerCh - halfSpanChannels
            val endCh = centerCh + halfSpanChannels
            val curvePath = Path()
            val fillPath = Path()

            for (s in 0..steps) {
                val t = s / steps.toFloat()
                val ch = startCh + (endCh - startCh) * t
                val x = channelToX(ch).coerceIn(leftPad, size.width)
                // Smooth raised-cosine / bell profile
                val distNorm = abs((ch - centerCh) / halfSpanChannels).coerceIn(0f, 1f)
                val shapeFactor = (1f - distNorm.pow(2f)).pow(1.6f)
                val y = chartHeight - (peakHeight * shapeFactor)
                if (s == 0) {
                    curvePath.moveTo(x, y)
                    fillPath.moveTo(x, chartHeight)
                    fillPath.lineTo(x, y)
                } else {
                    curvePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                if (s == steps) {
                    fillPath.lineTo(x, chartHeight)
                    fillPath.close()
                }
            }

            drawPath(
                path = fillPath,
                color = strokeColor.copy(alpha = if (ap.isCurrentNetwork) 0.24f else 0.12f)
            )
            drawPath(
                path = curvePath,
                color = strokeColor,
                style = Stroke(width = if (ap.isCurrentNetwork) 2.8.dp.toPx() else 1.8.dp.toPx())
            )

            // Peak label for strong or current networks
            if (ap.isCurrentNetwork || idx < 3) {
                val peakX = channelToX(centerCh).coerceIn(leftPad, size.width - 44.dp.toPx())
                val peakY = (chartHeight - peakHeight - 14.dp.toPx()).coerceAtLeast(0f)
                val shortName = if (ap.isCurrentNetwork) "شبكتك" else ap.ssid.take(8)
                drawTextLabel(textMeasurer, shortName, Offset(peakX - 14.dp.toPx(), peakY), strokeColor)
            }
        }
    }
}

@Composable
fun InteractiveChannelOverlapCanvas(
    selectedChannel: Int,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val isNonOverlapping = selectedChannel in ChannelAnalyzer.preferred24GhzChannels

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        val bottomSpace = 24.dp.toPx()
        val chartHeight = size.height - bottomSpace
        val leftPad = 12.dp.toPx()
        val chartWidth = size.width - leftPad * 2f

        fun chToX(ch: Float): Float = leftPad + ((ch + 1f) / 15f) * chartWidth

        drawLine(
            color = gridColor,
            start = Offset(leftPad, chartHeight),
            end = Offset(size.width - leftPad, chartHeight),
            strokeWidth = 1.dp.toPx()
        )

        // Always draw reference channels 1, 6, 11 faintly in Emerald
        listOf(1, 6, 11).forEach { refCh ->
            val color = if (selectedChannel == refCh) SignalEmerald else SignalEmerald.copy(alpha = 0.42f)
            drawBellCurve(
                centerCh = refCh.toFloat(),
                halfSpan = 2.2f,
                peakHeight = chartHeight * 0.72f,
                chartHeight = chartHeight,
                chToX = ::chToX,
                strokeColor = color,
                fillAlpha = if (selectedChannel == refCh) 0.25f else 0.08f,
                strokeWidthPx = if (selectedChannel == refCh) 3.dp.toPx() else 1.5.dp.toPx()
            )
        }

        // If user selected an overlapping channel (e.g. 2,3,4,5,7,8,9,10), highlight collision in Coral
        if (!isNonOverlapping) {
            drawBellCurve(
                centerCh = selectedChannel.toFloat(),
                halfSpan = 2.2f,
                peakHeight = chartHeight * 0.85f,
                chartHeight = chartHeight,
                chToX = ::chToX,
                strokeColor = SignalCoral,
                fillAlpha = 0.26f,
                strokeWidthPx = 3.dp.toPx()
            )
        }

        // Draw channel ticks 1..11
        for (ch in 1..11) {
            val x = chToX(ch.toFloat())
            val color = when {
                ch == selectedChannel && isNonOverlapping -> SignalEmerald
                ch == selectedChannel -> SignalCoral
                ch in listOf(1, 6, 11) -> SignalEmerald.copy(alpha = 0.85f)
                else -> labelColor.copy(alpha = 0.65f)
            }
            drawTextLabel(
                textMeasurer,
                ch.toString(),
                Offset(x - 5.dp.toPx(), chartHeight + 5.dp.toPx()),
                color
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBellCurve(
    centerCh: Float,
    halfSpan: Float,
    peakHeight: Float,
    chartHeight: Float,
    chToX: (Float) -> Float,
    strokeColor: Color,
    fillAlpha: Float,
    strokeWidthPx: Float
) {
    val steps = 32
    val start = centerCh - halfSpan
    val end = centerCh + halfSpan
    val strokePath = Path()
    val fillPath = Path()

    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val ch = start + (end - start) * t
        val x = chToX(ch)
        val distNorm = abs((ch - centerCh) / halfSpan).coerceIn(0f, 1f)
        val factor = (1f - distNorm.pow(2f)).pow(1.5f)
        val y = chartHeight - peakHeight * factor
        if (i == 0) {
            strokePath.moveTo(x, y)
            fillPath.moveTo(x, chartHeight)
            fillPath.lineTo(x, y)
        } else {
            strokePath.lineTo(x, y)
            fillPath.lineTo(x, y)
        }
        if (i == steps) {
            fillPath.lineTo(x, chartHeight)
            fillPath.close()
        }
    }

    drawPath(path = fillPath, color = strokeColor.copy(alpha = fillAlpha))
    drawPath(path = strokePath, color = strokeColor, style = Stroke(width = strokeWidthPx))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTextLabel(
    textMeasurer: TextMeasurer,
    text: String,
    topLeft: Offset,
    color: Color
) {
    val result = textMeasurer.measure(
        text = text,
        style = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    )
    drawText(textLayoutResult = result, topLeft = topLeft)
}
