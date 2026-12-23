package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CameraPreset
import com.example.model.ConnectionMode
import com.example.model.TelemetryUiState
import com.example.model.TwinOverlayState
import com.example.ui.components.Bus3DCanvas
import com.example.ui.theme.BatteryEmerald
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PiezoCyan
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
fun Twin3DScreen(
    state: TelemetryUiState,
    overlay: TwinOverlayState,
    cameraPreset: CameraPreset,
    onSelectPreset: (CameraPreset) -> Unit,
    onUpdateOverlay: ((TwinOverlayState) -> TwinOverlayState) -> Unit,
    onTriggerPiezoBurst: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pkt = state.packet
    val loadColor = when (pkt.load.status) {
        "overloaded" -> StatusCritical
        "near_capacity" -> StatusWarning
        else -> BatteryEmerald
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color.White, Color(0xFFEBF4EE)),
                    radius = 950f
                )
            )
    ) {
        // Full-screen interactive 3D bus viewport
        Bus3DCanvas(
            packet = pkt,
            overlay = overlay,
            preset = cameraPreset,
            piezoPulseTimestampMs = state.piezoPulseTimestampMs,
            modifier = Modifier.fillMaxSize()
        )

        // Top Camera Preset Buttons
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CameraPreset.entries.forEach { preset ->
                    val selected = cameraPreset == preset
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("preset_${preset.name.lowercase()}")
                            .clickable { onSelectPreset(preset) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) PiezoCyan else SlateSurface.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, if (selected) PiezoCyan else SlateBorder)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontSize = 12.sp,
                                color = if (selected) Color.White else TextPrimary
                            )
                        }
                    }
                }
            }

            // Hint ribbon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Drag to orbit • Pinch to zoom",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                if (state.connectionMode == ConnectionMode.SIMULATION) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PiezoCyan.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, PiezoCyan.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("twin_pulse_button")
                            .clickable { onTriggerPiezoBurst() }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = PiezoCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pulse Floor", style = MaterialTheme.typography.labelSmall, color = PiezoCyan)
                        }
                    }
                }
            }
        }

        // Bottom Controls & Live Sync Readout
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Overlay toggles
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OverlayToggleChip(
                    label = "X-Ray",
                    icon = Icons.Rounded.Layers,
                    active = overlay.xRayMode,
                    accent = PiezoCyan,
                    tag = "toggle_xray",
                    onClick = { onUpdateOverlay { it.copy(xRayMode = !it.xRayMode) } }
                )
                OverlayToggleChip(
                    label = "Solar",
                    icon = Icons.Rounded.WbSunny,
                    active = overlay.showSolar,
                    accent = SolarAmber,
                    tag = "toggle_solar",
                    onClick = { onUpdateOverlay { it.copy(showSolar = !it.showSolar) } }
                )
                OverlayToggleChip(
                    label = "Piezo",
                    icon = Icons.Rounded.Sensors,
                    active = overlay.showPiezo,
                    accent = PiezoCyan,
                    tag = "toggle_piezo",
                    onClick = { onUpdateOverlay { it.copy(showPiezo = !it.showPiezo) } }
                )
                OverlayToggleChip(
                    label = "Battery",
                    icon = Icons.Rounded.BatteryChargingFull,
                    active = overlay.showBattery,
                    accent = BatteryEmerald,
                    tag = "toggle_battery",
                    onClick = { onUpdateOverlay { it.copy(showBattery = !it.showBattery) } }
                )
                OverlayToggleChip(
                    label = "Load",
                    icon = Icons.Rounded.Groups,
                    active = overlay.showLoad,
                    accent = loadColor,
                    tag = "toggle_load",
                    onClick = { onUpdateOverlay { it.copy(showLoad = !it.showLoad) } }
                )
                OverlayToggleChip(
                    label = "Orbit",
                    icon = Icons.Rounded.Loop,
                    active = overlay.autoOrbit,
                    accent = PiezoCyan,
                    tag = "toggle_orbit",
                    onClick = { onUpdateOverlay { it.copy(autoOrbit = !it.autoOrbit) } }
                )
            }

            // Live synchronized telemetry HUD strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = SlateSurface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, SlateBorder),
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TwinHudMetric("SOLAR", "${String.format(Locale.US, "%.1f", pkt.solar.powerW)} W", SolarAmber)
                    TwinHudMetric("PIEZO", "${String.format(Locale.US, "%.2f", pkt.piezo.powerW)} W", PiezoCyan)
                    TwinHudMetric("BATTERY", "${pkt.battery.socPct}%", BatteryEmerald)
                    TwinHudMetric("LOAD", "${pkt.load.passengers}/${pkt.load.maxCapacity}", loadColor)
                    TwinHudMetric("SPEED", "${pkt.gps.speedKmh.toInt()} km/h", TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun OverlayToggleChip(
    label: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .height(48.dp)
            .testTag(tag)
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        color = if (active) accent.copy(alpha = 0.18f) else SlateSurfaceElevated.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, if (active) accent.copy(alpha = 0.7f) else SlateBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) accent else TextMuted,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) TextPrimary else TextMuted
            )
        }
    }
}

@Composable
private fun TwinHudMetric(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = color
        )
    }
}
