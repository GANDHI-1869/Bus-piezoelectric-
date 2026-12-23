package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AlertSeverity
import com.example.model.AppTab
import com.example.model.ConnectionMode
import com.example.model.TelemetryUiState
import com.example.ui.components.ActiveThresholdBanner
import com.example.ui.components.KpiTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.SeverityBadge
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.BatteryEmerald
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PiezoCyan
import com.example.ui.theme.RouteIndigo
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun OverviewScreen(
    state: TelemetryUiState,
    onNavigate: (AppTab) -> Unit,
    onSwitchMode: (ConnectionMode) -> Unit,
    onOpenAlertsDrawer: () -> Unit,
    onTriggerPiezoBurst: () -> Unit,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pkt = state.packet
    val totalHarvestW = pkt.solar.powerW + pkt.piezo.powerW
    val loadColor = when (pkt.load.status) {
        "overloaded" -> StatusCritical
        "near_capacity" -> StatusWarning
        else -> BatteryEmerald
    }
    val battColor = when {
        pkt.battery.tempC >= 42.0 || pkt.battery.socPct <= 20 -> StatusCritical
        pkt.battery.socPct <= 40 -> StatusWarning
        else -> BatteryEmerald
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
            // Active Critical Threshold Banner
            item {
                val activeCritical = when {
                    pkt.load.status == "overloaded" -> Triple(
                        "PASSENGER OVERLOAD",
                        "${pkt.load.passengers}/${pkt.load.maxCapacity} onboard (${pkt.load.weightKg} kg). Exceeds safe payload limit.",
                        AlertSeverity.CRITICAL
                    )
                    pkt.battery.tempC >= 42.0 -> Triple(
                        "BATTERY OVER-TEMPERATURE",
                        "Pack thermal reading at ${fmt1(pkt.battery.tempC)}°C. Inspect cooling loop.",
                        AlertSeverity.CRITICAL
                    )
                    pkt.battery.socPct <= 20 -> Triple(
                        "LOW BATTERY RESERVE",
                        "State of charge dropped to ${pkt.battery.socPct}%. Reduce auxiliary load.",
                        AlertSeverity.CRITICAL
                    )
                    pkt.load.status == "near_capacity" -> Triple(
                        "NEAR CAPACITY",
                        "${pkt.load.passengers}/${pkt.load.maxCapacity} passengers onboard.",
                        AlertSeverity.WARNING
                    )
                    else -> null
                }

                if (activeCritical != null) {
                    ActiveThresholdBanner(
                        title = activeCritical.first,
                        message = activeCritical.second,
                        severity = activeCritical.third,
                        onClick = onOpenAlertsDrawer
                    )
                }
            }

            // Quick Mode Toggle Strip
            item {
                TelemetryCard(
                    backgroundColor = SlateSurface,
                    borderColor = SlateBorder
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DATA SOURCE",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Text(
                                text = state.statusDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SlateSurfaceElevated,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .testTag("quick_mode_setup_chip")
                                .clickable { onOpenSetup() }
                        ) {
                            Text(
                                text = "CONFIGURE",
                                style = MaterialTheme.typography.labelSmall,
                                color = PiezoCyan,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ConnectionMode.entries.forEach { mode ->
                            val selected = state.connectionMode == mode
                            val accent = when (mode) {
                                ConnectionMode.SIMULATION -> PiezoCyan
                                ConnectionMode.WEBSOCKET -> RouteIndigo
                                ConnectionMode.BLUETOOTH -> BatteryEmerald
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("mode_btn_${mode.name.lowercase()}")
                                    .clickable { onSwitchMode(mode) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) accent.copy(alpha = 0.18f) else SlateSurfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) accent.copy(alpha = 0.7f) else SlateBorder
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontSize = 12.sp,
                                        color = if (selected) accent else TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Hero Hybrid Power & Speed Strip
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = SlateSurface,
                    border = BorderStroke(1.dp, PiezoCyan.copy(alpha = 0.25f)),
                    shadowElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFFECF7F0),
                                        Color.White,
                                        Color(0xFFFCF8F0)
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "HYBRID HARVESTING INPUT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PiezoCyan
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = fmt2(totalHarvestW),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 36.sp,
                                        color = TextPrimary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "W",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 16.sp,
                                        color = SolarAmber,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                }
                                Text(
                                    text = "Solar ${fmt1(pkt.solar.powerW)} W  +  Piezo ${fmt2(pkt.piezo.powerW)} W",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = "Vehicle speed",
                                    tint = RouteIndigo,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${fmt1(pkt.gps.speedKmh)}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "km/h • ${pkt.gps.routeProgressPct}% route",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        // Split stacked contribution bar
                        val solarShare = if (totalHarvestW > 0.01) (pkt.solar.powerW / totalHarvestW).toFloat().coerceIn(0.05f, 0.95f) else 0.85f
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(SlateSurfaceElevated)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(solarShare)
                                    .height(10.dp)
                                    .background(SolarAmber)
                            )
                            Box(
                                modifier = Modifier
                                    .weight((1f - solarShare).coerceAtLeast(0.05f))
                                    .height(10.dp)
                                    .background(PiezoCyan)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onNavigate(AppTab.TWIN_3D) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PiezoCyan,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("overview_open_3d_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.ViewInAr, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open 3D Twin", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            if (state.connectionMode == ConnectionMode.SIMULATION) {
                                OutlinedButton(
                                    onClick = onTriggerPiezoBurst,
                                    border = BorderStroke(1.dp, PiezoCyan.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("overview_pulse_burst_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = PiezoCyan, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pulse", color = PiezoCyan, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }

            // 2x2 KPI Telemetry Grid
            item {
                SectionHeader(title = "Live Subsystems", accent = PiezoCyan)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiTile(
                        label = "Solar Array",
                        value = fmt1(pkt.solar.powerW),
                        unit = "W",
                        subtext = "${fmt1(pkt.solar.voltageV)}V • ${pkt.solar.efficiencyPct}% eff",
                        accent = SolarAmber,
                        icon = Icons.Rounded.WbSunny,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppTab.ENERGY) }
                    )
                    KpiTile(
                        label = "Piezo Floor",
                        value = fmt2(pkt.piezo.powerW),
                        unit = "W",
                        subtext = "${pkt.piezo.pulseCount} pulses • ${fmt1(pkt.piezo.voltageV)}V",
                        accent = PiezoCyan,
                        icon = Icons.Rounded.Sensors,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppTab.ENERGY) }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiTile(
                        label = "Battery SoC",
                        value = "${pkt.battery.socPct}",
                        unit = "%",
                        subtext = "${fmt1(pkt.battery.tempC)}°C • ${pkt.battery.status}",
                        accent = battColor,
                        icon = Icons.Rounded.BatteryChargingFull,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppTab.ENERGY) }
                    )
                    KpiTile(
                        label = "Passengers",
                        value = "${pkt.load.passengers}",
                        unit = "/${pkt.load.maxCapacity}",
                        subtext = "${pkt.load.weightKg} kg • ${pkt.load.status.replace("_", " ")}",
                        accent = loadColor,
                        icon = Icons.Rounded.Groups,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppTab.LOAD) }
                    )
                }
            }

            // Route progress card
            item {
                val nextStop = state.routeStops.firstOrNull { it.progressPct > pkt.gps.routeProgressPct }
                    ?: state.routeStops.lastOrNull()
                TelemetryCard(
                    modifier = Modifier.clickable { onNavigate(AppTab.ROUTE) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(RouteIndigo.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Route, contentDescription = "Route", tint = RouteIndigo)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Next Stop: ${nextStop?.name ?: "Terminal"}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "${fmt4(pkt.gps.lat)}, ${fmt4(pkt.gps.lng)} • Hdg ${pkt.gps.headingDeg.toInt()}°",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Icon(Icons.Rounded.ArrowForward, contentDescription = "View route", tint = TextMuted)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { (pkt.gps.routeProgressPct / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                        color = RouteIndigo,
                        trackColor = SlateSurfaceElevated
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Trip Distance: ${fmt2(state.tripDistanceKm)} km",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                        Text(
                            text = "${pkt.gps.routeProgressPct}% Complete",
                            style = MaterialTheme.typography.labelSmall,
                            color = RouteIndigo
                        )
                    }
                }
            }

            // Recent Alerts Preview Card -> opens dedicated Alerts History Drawer
            item {
                SectionHeader(
                    title = "Recent Alerts",
                    accent = StatusWarning,
                    trailing = {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SlateSurfaceElevated,
                            modifier = Modifier
                                .testTag("overview_view_all_alerts")
                                .clickable { onOpenAlertsDrawer() }
                        ) {
                            Text(
                                text = "VIEW LOG (${state.alertLog.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = PiezoCyan,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                val preview = state.alertLog.take(3)
                TelemetryCard {
                    if (preview.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = BatteryEmerald)
                            Text("All systems nominal. No alerts recorded.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    } else {
                        preview.forEachIndexed { idx, entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenAlertsDrawer() }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when (entry.severity) {
                                                AlertSeverity.CRITICAL -> StatusCritical
                                                AlertSeverity.WARNING -> StatusWarning
                                                AlertSeverity.INFO -> PiezoCyan
                                            }
                                        )
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = entry.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    SeverityBadge(entry.severity)
                                    Spacer(Modifier.height(2.dp))
                                    Text(entry.timestamp, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                            }
                            if (idx < preview.lastIndex) {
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
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

private fun fmt1(v: Double) = String.format(Locale.US, "%.1f", v)
private fun fmt2(v: Double) = String.format(Locale.US, "%.2f", v)
private fun fmt4(v: Double) = String.format(Locale.US, "%.4f", v)
