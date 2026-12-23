package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SetupSnippets
import com.example.model.ConnectionMode
import com.example.model.TelemetryUiState
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.MetricStatChip
import com.example.ui.components.SectionHeader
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionSetupSheet(
    state: TelemetryUiState,
    onDismiss: () -> Unit,
    onSwitchMode: (ConnectionMode) -> Unit,
    onConnectWs: (String) -> Unit,
    onConnectBt: (String, String) -> Unit,
    onDisconnect: () -> Unit,
    onRequestBtPermission: () -> Unit,
    onRefreshBt: () -> Unit,
    onTriggerOverload: () -> Unit,
    onTriggerOverTemp: () -> Unit,
    onTriggerLowSoc: () -> Unit,
    onResetEnergy: () -> Unit,
    userEmail: String? = null,
    isGuestMode: Boolean = false,
    onSignInFromGuest: () -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var wsInput by remember(state.wsUrl) { mutableStateOf(state.wsUrl) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianBg,
        contentColor = TextPrimary
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Sheet Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Hardware & Local Server", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ConnectionStatusPill(state.connectionState)
                        Text(state.statusDetail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close setup sheet", tint = TextSecondary)
                }
            }
            HorizontalDivider(color = SlateBorder)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Signed-in account or Guest Mode card
                if (isGuestMode) {
                    item {
                        TelemetryCard(borderColor = SolarAmber.copy(alpha = 0.45f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("GUEST MODE", style = MaterialTheme.typography.labelSmall, color = SolarAmber)
                                    Text(
                                        "Local session only. Sign in to sync alerts & chats.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = onSignInFromGuest,
                                    colors = ButtonDefaults.buttonColors(containerColor = PiezoCyan, contentColor = Color.White),
                                    modifier = Modifier.height(48.dp).testTag("guest_sign_in_button")
                                ) {
                                    Text("Sign In", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                } else if (!userEmail.isNullOrBlank()) {
                    item {
                        TelemetryCard(borderColor = BatteryEmerald.copy(alpha = 0.35f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("CLOUD ACCOUNT", style = MaterialTheme.typography.labelSmall, color = BatteryEmerald)
                                    Text(userEmail, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                }
                                OutlinedButton(
                                    onClick = onSignOut,
                                    border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.5f)),
                                    modifier = Modifier.height(48.dp).testTag("sign_out_button")
                                ) {
                                    Text("Sign Out", color = StatusCritical, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                // Mode Selection
                item {
                    SectionHeader("Telemetry Source", PiezoCyan)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ConnectionMode.entries.forEach { mode ->
                            val selected = state.connectionMode == mode
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sheet_mode_${mode.name.lowercase()}")
                                    .clickable { onSwitchMode(mode) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) PiezoCyan.copy(alpha = 0.18f) else SlateSurface,
                                border = BorderStroke(1.dp, if (selected) PiezoCyan else SlateBorder)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontSize = 12.sp,
                                        color = if (selected) PiezoCyan else TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Local WebSocket Server Bridge Card
                item {
                    SectionHeader("Local Server Bridge (Wi-Fi / Hotspot)", RouteIndigo)
                    Spacer(Modifier.height(6.dp))
                    TelemetryCard {
                        OutlinedTextField(
                            value = wsInput,
                            onValueChange = { wsInput = it },
                            label = { Text("WebSocket URL") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ws_url_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = RouteIndigo,
                                unfocusedBorderColor = SlateBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            )
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onConnectWs(wsInput) },
                                colors = ButtonDefaults.buttonColors(containerColor = RouteIndigo, contentColor = Color.White),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ws_connect_button")
                            ) {
                                Text("Connect WS", fontWeight = FontWeight.Bold)
                            }
                            if (state.connectionMode == ConnectionMode.WEBSOCKET) {
                                OutlinedButton(
                                    onClick = onDisconnect,
                                    modifier = Modifier.height(48.dp),
                                    border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.6f))
                                ) {
                                    Text("Stop", color = StatusCritical)
                                }
                            }
                        }
                    }
                }

                // Arduino Uno Bluetooth HC-05/HC-06 Card
                item {
                    SectionHeader(
                        "Arduino Uno Bluetooth (HC-05 / HC-06)",
                        BatteryEmerald,
                        trailing = {
                            IconButton(onClick = onRefreshBt) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh paired devices", tint = BatteryEmerald)
                            }
                        }
                    )
                    Spacer(Modifier.height(6.dp))
                    TelemetryCard {
                        when {
                            !state.bluetoothAvailable -> {
                                Text(
                                    "Bluetooth radio is not available on this device/emulator. Use Simulation or Local WS mode.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            !state.hasBluetoothPermission -> {
                                Text(
                                    "Grant nearby Bluetooth permission to list paired HC-05 / HC-06 serial modules.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = onRequestBtPermission,
                                    colors = ButtonDefaults.buttonColors(containerColor = BatteryEmerald, contentColor = Color.White),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("grant_bt_permission_button")
                                ) {
                                    Icon(Icons.Rounded.Bluetooth, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Grant Bluetooth Permission", fontWeight = FontWeight.Bold)
                                }
                            }
                            state.pairedDevices.isEmpty() -> {
                                Text(
                                    "No paired Bluetooth devices found. Pair your HC-05/HC-06 in Android Bluetooth Settings first (PIN: 1234 or 0000).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            else -> {
                                state.pairedDevices.forEach { device ->
                                    val selected = device.address == state.selectedBtAddress
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) BatteryEmerald.copy(alpha = 0.14f) else SlateSurfaceElevated)
                                            .border(
                                                1.dp,
                                                if (selected) BatteryEmerald.copy(alpha = 0.7f) else SlateBorder,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable { onConnectBt(device.address, device.name) }
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Rounded.Bluetooth,
                                            contentDescription = null,
                                            tint = if (selected) BatteryEmerald else TextSecondary
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(device.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                            Text(device.address, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        }
                                        if (selected) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = BatteryEmerald)
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                        }
                    }
                }

                // Demo Simulation Controls
                item {
                    SectionHeader("Simulation & Alert Test Controls", SolarAmber)
                    Spacer(Modifier.height(6.dp))
                    TelemetryCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onTriggerOverload,
                                modifier = Modifier.weight(1f).height(48.dp),
                                border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.55f)),
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                Text("Overload", fontSize = 11.sp, color = StatusCritical)
                            }
                            OutlinedButton(
                                onClick = onTriggerOverTemp,
                                modifier = Modifier.weight(1f).height(48.dp),
                                border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.55f)),
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                Text("Over-Temp", fontSize = 11.sp, color = StatusWarning)
                            }
                            OutlinedButton(
                                onClick = onTriggerLowSoc,
                                modifier = Modifier.weight(1f).height(48.dp),
                                border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.55f)),
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                Text("Low SoC", fontSize = 11.sp, color = SolarAmber)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onResetEnergy,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            border = BorderStroke(1.dp, SlateBorder)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = TextSecondary)
                            Spacer(Modifier.width(6.dp))
                            Text("Reset Harvested Energy Totals", color = TextSecondary)
                        }
                    }
                }

                // Packet Diagnostics
                item {
                    SectionHeader("Packet Diagnostics", PiezoCyan)
                    Spacer(Modifier.height(6.dp))
                    TelemetryCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricStatChip("VALID PACKETS", "${state.diagnostics.validCount}", BatteryEmerald, Modifier.weight(1f))
                            MetricStatChip("MALFORMED", "${state.diagnostics.malformedCount}", if (state.diagnostics.malformedCount > 0) StatusCritical else TextSecondary, Modifier.weight(1f))
                        }
                        state.diagnostics.lastError?.let { err ->
                            Spacer(Modifier.height(8.dp))
                            Text("Last note: $err", style = MaterialTheme.typography.bodySmall, color = StatusWarning)
                        }
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianBg)
                                .border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = state.diagnostics.lastRawJson.ifBlank { "{}" },
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = PiezoCyan
                            )
                        }
                    }
                }

                // Copyable Setup Guide
                item {
                    SectionHeader("Setup Guide & Code Snippets", BatteryEmerald)
                    Spacer(Modifier.height(6.dp))
                    SnippetCard(
                        title = "Quick Start Steps",
                        code = SetupSnippets.QUICK_START_STEPS,
                        onCopy = { copyToClipboard(context, "Setup Guide", SetupSnippets.QUICK_START_STEPS) }
                    )
                    Spacer(Modifier.height(10.dp))
                    SnippetCard(
                        title = "Node.js Local WS Bridge (server.js)",
                        code = SetupSnippets.NODE_LOCAL_SERVER,
                        onCopy = { copyToClipboard(context, "Node.js Bridge", SetupSnippets.NODE_LOCAL_SERVER) }
                    )
                    Spacer(Modifier.height(10.dp))
                    SnippetCard(
                        title = "Arduino Uno + HC-05 Sketch",
                        code = SetupSnippets.ARDUINO_UNO_SKETCH,
                        onCopy = { copyToClipboard(context, "Arduino Sketch", SetupSnippets.ARDUINO_UNO_SKETCH) }
                    )
                }

                item { Spacer(Modifier.height(28.dp)) }
            }
        }
    }
}

@Composable
private fun SnippetCard(
    title: String,
    code: String,
    onCopy: () -> Unit
) {
    TelemetryCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
            IconButton(onClick = onCopy) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy $title", tint = PiezoCyan, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianBg)
                .border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
                .padding(10.dp)
        ) {
            Text(
                text = code.lines().take(12).joinToString("\n") +
                    if (code.lines().size > 12) "\n// ... tap copy for full snippet" else "",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                color = TextSecondary
            )
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cb?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}
