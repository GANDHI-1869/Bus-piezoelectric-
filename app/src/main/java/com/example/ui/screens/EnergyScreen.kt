package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AlertSeverity
import com.example.model.EnergySample
import com.example.model.TelemetryUiState
import com.example.ui.components.ActiveThresholdBanner
import com.example.ui.components.MetricStatChip
import com.example.ui.components.QuickLegendDot
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.BatteryEmerald
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PiezoCyan
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun EnergyScreen(
    state: TelemetryUiState,
    onOpenAlertsDrawer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pkt = state.packet
    val totalW = (pkt.solar.powerW + pkt.piezo.powerW).coerceAtLeast(0.01)
    val solarPct = ((pkt.solar.powerW / totalW) * 100).toInt()
    val piezoPct = (100 - solarPct).coerceAtLeast(0)
    val battAccent = when {
        pkt.battery.tempC >= 42.0 || pkt.battery.socPct <= 20 -> StatusCritical
        pkt.battery.socPct <= 40 -> StatusWarning
        else -> BatteryEmerald
    }
    val estRuntimeHrs = if (pkt.battery.netPowerW < -0.5) {
        (pkt.battery.socPct / 100.0 * 480.0) / (-pkt.battery.netPowerW)
    } else {
        (pkt.battery.socPct / 100.0 * 480.0) / 14.0
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Threshold alert banner if battery issue active
            item {
                if (pkt.battery.tempC >= 42.0) {
                    ActiveThresholdBanner(
                        title = "BATTERY OVER-TEMPERATURE",
                        message = "Temperature ${fmt1(pkt.battery.tempC)}°C exceeds 42.0°C threshold.",
                        severity = AlertSeverity.CRITICAL,
                        onClick = onOpenAlertsDrawer
                    )
                } else if (pkt.battery.socPct <= 20) {
                    ActiveThresholdBanner(
                        title = "LOW STATE OF CHARGE",
                        message = "Battery reserve at ${pkt.battery.socPct}%. Charging priority advised.",
                        severity = AlertSeverity.CRITICAL,
                        onClick = onOpenAlertsDrawer
                    )
                }
            }

            // Stacked Contribution Chart (Solar vs Piezo)
            item {
                SectionHeader(title = "Solar vs. Piezo Contribution", accent = SolarAmber)
                Spacer(modifier = Modifier.height(6.dp))
                TelemetryCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("TOTAL CHARGING INPUT", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Text(
                                text = "${fmt2(pkt.solar.powerW + pkt.piezo.powerW)} W",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                color = TextPrimary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            QuickLegendDot(SolarAmber, "Solar $solarPct%")
                            QuickLegendDot(PiezoCyan, "Piezo $piezoPct%")
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    StackedEnergyChart(
                        samples = state.energyHistory,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    )
                }
            }

            // Piezoelectric Energy Harvesting Module
            item {
                SectionHeader(title = "Piezoelectric Floor Harvesting", accent = PiezoCyan)
                Spacer(modifier = Modifier.height(6.dp))
                TelemetryCard(borderColor = PiezoCyan.copy(alpha = 0.28f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PiezoCyan.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Sensors, contentDescription = "Piezo sensors", tint = PiezoCyan)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${fmt2(pkt.piezo.powerW)} W  (${(pkt.piezo.powerW * 1000).toInt()} mW)",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = PiezoCyan
                            )
                            Text(
                                text = "Footstep & Vibration Energy • ${pkt.piezo.pulseCount} pulses",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricStatChip("VOLTAGE", "${fmt2(pkt.piezo.voltageV)} V", PiezoCyan, Modifier.weight(1f))
                        MetricStatChip("CURRENT", "${fmt1(pkt.piezo.currentMa)} mA", TextPrimary, Modifier.weight(1f))
                        MetricStatChip(
                            "ENERGY",
                            "${fmt2(pkt.piezo.energyWh)} Wh",
                            BatteryEmerald,
                            Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Cumulative harvested: ${fmt1(pkt.piezo.energyWh * 3600.0)} J (${fmt2(pkt.piezo.energyWh)} Wh)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    PiezoRollingChart(
                        samples = state.energyHistory,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                    )
                }
            }

            // Solar Panel Monitoring Module
            item {
                SectionHeader(title = "Roof Solar Array", accent = SolarAmber)
                Spacer(modifier = Modifier.height(6.dp))
                TelemetryCard(borderColor = SolarAmber.copy(alpha = 0.28f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SolarAmber.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.WbSunny, contentDescription = "Solar panels", tint = SolarAmber)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${fmt2(pkt.solar.powerW)} W",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = SolarAmber
                            )
                            Text(
                                text = "Estimated efficiency ${pkt.solar.efficiencyPct}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricStatChip("VOLTAGE", "${fmt2(pkt.solar.voltageV)} V", SolarAmber, Modifier.weight(1f))
                        MetricStatChip("CURRENT", "${fmt2(pkt.solar.currentA)} A", TextPrimary, Modifier.weight(1f))
                        MetricStatChip("DAILY YIELD", "${fmt1(pkt.solar.energyWh)} Wh", BatteryEmerald, Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Panel Efficiency", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text("${pkt.solar.efficiencyPct}%", style = MaterialTheme.typography.labelMedium, color = SolarAmber)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (pkt.solar.efficiencyPct / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = SolarAmber,
                        trackColor = SlateSurfaceElevated
                    )
                }
            }

            // Battery Management & Power Status Module
            item {
                SectionHeader(title = "Battery Management (BMS)", accent = battAccent)
                Spacer(modifier = Modifier.height(6.dp))
                TelemetryCard(borderColor = battAccent.copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BatterySocGauge(
                            socPct = pkt.battery.socPct,
                            accent = battAccent,
                            modifier = Modifier.size(104.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MetricStatChip("VOLTAGE", "${fmt2(pkt.battery.voltageV)} V", TextPrimary, Modifier.weight(1f))
                                MetricStatChip(
                                    "NET FLOW",
                                    "${if (pkt.battery.netPowerW >= 0) "+" else ""}${fmt1(pkt.battery.netPowerW)} W",
                                    if (pkt.battery.netPowerW >= 0) BatteryEmerald else StatusWarning,
                                    Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MetricStatChip(
                                    "TEMP",
                                    "${fmt1(pkt.battery.tempC)}°C",
                                    if (pkt.battery.tempC >= 42.0) StatusCritical else TextPrimary,
                                    Modifier.weight(1f)
                                )
                                MetricStatChip(
                                    "RUNTIME",
                                    "${fmt1(estRuntimeHrs)} h",
                                    PiezoCyan,
                                    Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeviceThermostat,
                                contentDescription = "Temperature status",
                                tint = if (pkt.battery.tempC >= 42.0) StatusCritical else BatteryEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Thermal threshold: 42.0°C",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BatteryChargingFull,
                                contentDescription = "Battery state",
                                tint = battAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = pkt.battery.status.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = battAccent
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun StackedEnergyChart(
    samples: List<EnergySample>,
    modifier: Modifier = Modifier
) {
    val cd = stringResource(R.string.cd_solar_chart)
    Canvas(modifier = modifier.semantics { contentDescription = cd }) {
        val gridColor = SlateBorder.copy(alpha = 0.7f)
        for (i in 0..3) {
            val y = size.height * (i / 3f)
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        }
        val slice = samples.takeLast(24)
        if (slice.isEmpty()) return@Canvas

        val maxVal = slice.maxOf { it.solarPowerW + it.piezoPowerW }.coerceAtLeast(10.0)
        val slotW = size.width / slice.size.coerceAtLeast(1)
        val barW = (slotW * 0.62f).coerceAtLeast(3f)

        slice.forEachIndexed { idx, s ->
            val x = idx * slotW + (slotW - barW) * 0.5f
            val solarH = ((s.solarPowerW / maxVal) * size.height * 0.92f).toFloat()
            val piezoH = ((s.piezoPowerW / maxVal) * size.height * 0.92f).toFloat().coerceAtLeast(3f)

            // Solar base bar
            drawRect(
                color = SolarAmber,
                topLeft = Offset(x, size.height - solarH),
                size = Size(barW, solarH)
            )
            // Piezo stacked top bar
            drawRect(
                color = PiezoCyan,
                topLeft = Offset(x, (size.height - solarH - piezoH).coerceAtLeast(0f)),
                size = Size(barW, piezoH)
            )
        }
    }
}

@Composable
private fun PiezoRollingChart(
    samples: List<EnergySample>,
    modifier: Modifier = Modifier
) {
    val cd = stringResource(R.string.cd_piezo_chart)
    Canvas(modifier = modifier.semantics { contentDescription = cd }) {
        val slice = samples.takeLast(32)
        if (slice.size < 2) return@Canvas

        val maxP = slice.maxOf { it.piezoPowerW }.coerceAtLeast(1.0) * 1.15
        val linePath = Path()
        val fillPath = Path()

        slice.forEachIndexed { idx, s ->
            val x = (idx.toFloat() / (slice.size - 1)) * size.width
            val y = size.height - ((s.piezoPowerW / maxP) * size.height).toFloat().coerceIn(2f, size.height - 2f)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(PiezoCyan.copy(alpha = 0.35f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = PiezoCyan,
            style = Stroke(width = 3f, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun BatterySocGauge(
    socPct: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val cd = stringResource(R.string.cd_battery_gauge)
    Box(
        modifier = modifier.semantics { contentDescription = cd },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = SlateSurfaceElevated,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = accent,
                startAngle = 135f,
                sweepAngle = 270f * (socPct / 100f).coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$socPct%",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = TextPrimary
            )
            Text(
                text = "SoC",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}

private fun fmt1(v: Double) = String.format(Locale.US, "%.1f", v)
private fun fmt2(v: Double) = String.format(Locale.US, "%.2f", v)
