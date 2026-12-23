package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AlertSeverity
import com.example.model.EntryExitEvent
import com.example.model.TelemetryUiState
import com.example.ui.components.ActiveThresholdBanner
import com.example.ui.components.MetricStatChip
import com.example.ui.components.QuickLegendDot
import com.example.ui.components.SectionHeader
import com.example.ui.components.SeverityBadge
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

@Composable
fun LoadScreen(
    state: TelemetryUiState,
    onToggleMute: () -> Unit,
    onOpenAlertsDrawer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val load = state.packet.load
    val occRatio = (load.passengers.toFloat() / load.maxCapacity.coerceAtLeast(1)).coerceIn(0f, 1.35f)
    val weightRatio = (load.weightKg.toFloat() / load.maxWeightKg.coerceAtLeast(1)).coerceIn(0f, 1.35f)
    val seated = minOf(load.passengers, 28)
    val standing = (load.passengers - seated).coerceAtLeast(0)

    val (statusLabel, statusColor) = when (load.status) {
        "overloaded" -> "OVERLOADED" to StatusCritical
        "near_capacity" -> "NEAR CAPACITY" to StatusWarning
        else -> "NORMAL" to BatteryEmerald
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
            // Overload / Near Capacity Alert Banner
            item {
                if (load.status == "overloaded") {
                    ActiveThresholdBanner(
                        title = "OVERLOAD WARNING",
                        message = "${load.passengers}/${load.maxCapacity} passengers • ${load.weightKg}/${load.maxWeightKg} kg payload exceeded.",
                        severity = AlertSeverity.CRITICAL,
                        onClick = onOpenAlertsDrawer
                    )
                } else if (load.status == "near_capacity") {
                    ActiveThresholdBanner(
                        title = "NEAR CAPACITY",
                        message = "${load.passengers}/${load.maxCapacity} onboard. Boarding limit approaching.",
                        severity = AlertSeverity.WARNING,
                        onClick = onOpenAlertsDrawer
                    )
                }
            }

            // Capacity Radial Gauge Card
            item {
                TelemetryCard(borderColor = statusColor.copy(alpha = 0.4f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(statusColor.copy(alpha = 0.16f))
                                .border(1.dp, statusColor.copy(alpha = 0.6f), RoundedCornerShape(50))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor
                            )
                        }
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier.testTag("load_mute_alert_button")
                        ) {
                            Icon(
                                imageVector = if (state.isAlertMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = stringResource(R.string.cd_toggle_mute),
                                tint = if (state.isAlertMuted) TextMuted else PiezoCyan
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    LoadSemicircleGauge(
                        ratio = occRatio,
                        passengers = load.passengers,
                        maxCapacity = load.maxCapacity,
                        statusColor = statusColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricStatChip("SEATED", "$seated / 28", TextPrimary, Modifier.weight(1f))
                        MetricStatChip("STANDING", "$standing / 12", PiezoCyan, Modifier.weight(1f))
                        MetricStatChip("PAYLOAD", "${load.weightKg} kg", statusColor, Modifier.weight(1f))
                    }
                }
            }

            // Weight Limit Breakdown Card
            item {
                TelemetryCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Scale, contentDescription = "Payload weight", tint = SolarAmber)
                        Spacer(Modifier.width(8.dp))
                        Text("Live Payload Weight", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "${load.weightKg} / ${load.maxWeightKg} kg",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = statusColor
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { weightRatio.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(9.dp)
                            .clip(RoundedCornerShape(50)),
                        color = statusColor,
                        trackColor = SlateSurfaceElevated
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Safe Zone: < 78% • Near: 78–99% • Overload: ≥ 100%",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                        Text(
                            text = "${(weightRatio * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor
                        )
                    }
                }
            }

            // Entry / Exit Count History Bar Chart
            item {
                SectionHeader(
                    title = "Entry / Exit Count History",
                    accent = PiezoCyan,
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            QuickLegendDot(BatteryEmerald, "In")
                            QuickLegendDot(SolarAmber, "Out")
                        }
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                TelemetryCard {
                    EntryExitChart(
                        events = state.entryExitHistory.take(8).reversed(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val latest = state.entryExitHistory.take(4)
                    latest.forEachIndexed { idx, ev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Group, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = ev.stopName,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "+${ev.boarded}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                color = BatteryEmerald
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "-${ev.exited}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                color = SolarAmber
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(ev.timeLabel, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        if (idx < latest.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(SlateBorder)
                            )
                        }
                    }
                }
            }

            // Alerts Log Preview Card -> opens full Alerts History Drawer
            item {
                SectionHeader(
                    title = "Safety Alerts Log",
                    accent = StatusCritical,
                    trailing = {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SlateSurfaceElevated,
                            modifier = Modifier
                                .testTag("load_open_alerts_drawer")
                                .clickable { onOpenAlertsDrawer() }
                        ) {
                            Text(
                                text = "OPEN FULL LOG",
                                style = MaterialTheme.typography.labelSmall,
                                color = PiezoCyan,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                TelemetryCard {
                    val loadAlerts = state.alertLog.filter { it.category == "Load" }.ifEmpty { state.alertLog }.take(4)
                    if (loadAlerts.isEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = BatteryEmerald)
                            Text("No safety alerts recorded yet.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    } else {
                        loadAlerts.forEachIndexed { idx, entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenAlertsDrawer() }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SeverityBadge(entry.severity)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(entry.timestamp, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            if (idx < loadAlerts.lastIndex) {
                                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(SlateBorder))
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun LoadSemicircleGauge(
    ratio: Float,
    passengers: Int,
    maxCapacity: Int,
    statusColor: Color,
    modifier: Modifier = Modifier
) {
    val cd = stringResource(R.string.cd_load_gauge)
    Box(
        modifier = modifier.semantics { contentDescription = cd },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            val stroke = 18.dp.toPx()
            val arcDiameter = minOf(size.width, size.height * 1.9f) - stroke
            val topLeft = Offset((size.width - arcDiameter) / 2f, size.height - arcDiameter / 2f - 10.dp.toPx())
            val arcSize = Size(arcDiameter, arcDiameter)

            // Background color bands
            drawArc(
                color = BatteryEmerald.copy(alpha = 0.25f),
                startAngle = 180f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Butt)
            )
            drawArc(
                color = StatusWarning.copy(alpha = 0.25f),
                startAngle = 320f,
                sweepAngle = 25f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Butt)
            )
            drawArc(
                color = StatusCritical.copy(alpha = 0.28f),
                startAngle = 345f,
                sweepAngle = 15f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Butt)
            )

            // Active fill arc
            drawArc(
                color = statusColor,
                startAngle = 180f,
                sweepAngle = 180f * ratio.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "$passengers",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 40.sp,
                    color = TextPrimary
                )
                Text(
                    text = " / $maxCapacity",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp,
                    color = TextMuted,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
            Text(
                text = "${(ratio * 100).toInt()}% capacity utilized",
                style = MaterialTheme.typography.bodySmall,
                color = statusColor
            )
        }
    }
}

@Composable
private fun EntryExitChart(
    events: List<EntryExitEvent>,
    modifier: Modifier = Modifier
) {
    val cd = stringResource(R.string.cd_entry_exit_chart)
    Canvas(modifier = modifier.semantics { contentDescription = cd }) {
        if (events.isEmpty()) return@Canvas
        val maxVal = events.maxOf { maxOf(it.boarded, it.exited) }.coerceAtLeast(4)
        val groupW = size.width / events.size
        val barW = (groupW * 0.28f).coerceAtLeast(6f)

        events.forEachIndexed { idx, ev ->
            val baseX = idx * groupW + groupW * 0.2f
            val inH = (ev.boarded.toFloat() / maxVal) * (size.height - 8.dp.toPx())
            val outH = (ev.exited.toFloat() / maxVal) * (size.height - 8.dp.toPx())

            drawRect(
                color = BatteryEmerald,
                topLeft = Offset(baseX, size.height - inH),
                size = Size(barW, inH)
            )
            drawRect(
                color = SolarAmber,
                topLeft = Offset(baseX + barW + 4.dp.toPx(), size.height - outH),
                size = Size(barW, outH)
            )
        }
    }
}
