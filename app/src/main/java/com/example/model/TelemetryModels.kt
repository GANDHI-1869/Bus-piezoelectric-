package com.example.model

import androidx.compose.runtime.Immutable

@Immutable
data class PiezoTelemetry(
    val voltageV: Double = 0.0,
    val currentMa: Double = 0.0,
    val powerW: Double = 0.0,
    val energyWh: Double = 0.0,
    val pulseCount: Int = 0
)

@Immutable
data class SolarTelemetry(
    val voltageV: Double = 0.0,
    val currentA: Double = 0.0,
    val powerW: Double = 0.0,
    val energyWh: Double = 0.0,
    val efficiencyPct: Int = 0
)

@Immutable
data class BatteryTelemetry(
    val socPct: Int = 78,
    val voltageV: Double = 12.6,
    val netPowerW: Double = 0.0,
    val tempC: Double = 30.0,
    val status: String = "charging" // charging | discharging | idle
)

@Immutable
data class GpsTelemetry(
    val lat: Double = 13.0827,
    val lng: Double = 80.2707,
    val speedKmh: Double = 0.0,
    val headingDeg: Double = 145.0,
    val routeProgressPct: Int = 0
)

@Immutable
data class LoadTelemetry(
    val passengers: Int = 0,
    val maxCapacity: Int = 40,
    val weightKg: Int = 0,
    val maxWeightKg: Int = 2800,
    val status: String = "normal" // normal | near_capacity | overloaded
)

@Immutable
data class TelemetryPacket(
    val timestamp: String = "",
    val source: String = "simulation", // bluetooth | websocket | simulation
    val piezo: PiezoTelemetry = PiezoTelemetry(),
    val solar: SolarTelemetry = SolarTelemetry(),
    val battery: BatteryTelemetry = BatteryTelemetry(),
    val gps: GpsTelemetry = GpsTelemetry(),
    val load: LoadTelemetry = LoadTelemetry(),
    val alerts: List<String> = emptyList()
)

enum class ConnectionMode(val label: String) {
    SIMULATION("Simulated"),
    WEBSOCKET("Local WS"),
    BLUETOOTH("Bluetooth")
}

enum class ConnectionState(val label: String) {
    SIMULATED("SIMULATED"),
    LIVE("LIVE"),
    RECONNECTING("RECONNECTING"),
    DISCONNECTED("OFFLINE")
}

enum class AlertSeverity {
    INFO, WARNING, CRITICAL
}

@Immutable
data class AlertLogEntry(
    val id: Long,
    val timestamp: String,
    val title: String,
    val message: String,
    val severity: AlertSeverity,
    val category: String
)

@Immutable
data class EnergySample(
    val timestampMs: Long,
    val piezoPowerW: Double,
    val solarPowerW: Double,
    val batteryNetW: Double,
    val pulseDelta: Int
)

@Immutable
data class GpsPoint(
    val lat: Double,
    val lng: Double
)

@Immutable
data class RouteStop(
    val name: String,
    val code: String,
    val progressPct: Int,
    val lat: Double,
    val lng: Double
)

@Immutable
data class EntryExitEvent(
    val id: Long,
    val timeLabel: String,
    val stopName: String,
    val boarded: Int,
    val exited: Int
)

@Immutable
data class PairedBluetoothDevice(
    val name: String,
    val address: String
)

@Immutable
data class PacketDiagnostics(
    val validCount: Int = 0,
    val malformedCount: Int = 0,
    val lastRawJson: String = "",
    val lastError: String? = null
)

@Immutable
data class TwinOverlayState(
    val showSolar: Boolean = true,
    val showPiezo: Boolean = true,
    val showBattery: Boolean = true,
    val showLoad: Boolean = true,
    val xRayMode: Boolean = false,
    val autoOrbit: Boolean = false
)

enum class CameraPreset(
    val label: String,
    val yawDeg: Float,
    val pitchDeg: Float,
    val zoom: Float
) {
    EXTERIOR("Exterior", -38f, 20f, 1.0f),
    ROOF("Roof", -25f, 58f, 1.15f),
    INTERIOR("Interior", -14f, 34f, 1.28f),
    TOP_DOWN("Top-Down", 0f, 84f, 1.05f)
}

@Immutable
data class TelemetryUiState(
    val packet: TelemetryPacket = TelemetryPacket(),
    val connectionMode: ConnectionMode = ConnectionMode.SIMULATION,
    val connectionState: ConnectionState = ConnectionState.SIMULATED,
    val statusDetail: String = "Internal simulation active (2 Hz)",
    val wsUrl: String = "ws://192.168.43.1:8080/telemetry",
    val selectedBtAddress: String? = null,
    val selectedBtName: String? = null,
    val pairedDevices: List<PairedBluetoothDevice> = emptyList(),
    val hasBluetoothPermission: Boolean = false,
    val bluetoothAvailable: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val energyHistory: List<EnergySample> = emptyList(),
    val breadcrumbTrail: List<GpsPoint> = emptyList(),
    val tripDistanceKm: Double = 0.0,
    val entryExitHistory: List<EntryExitEvent> = emptyList(),
    val alertLog: List<AlertLogEntry> = emptyList(),
    val activeBannerAlert: AlertLogEntry? = null,
    val diagnostics: PacketDiagnostics = PacketDiagnostics(),
    val isAlertMuted: Boolean = false,
    val piezoPulseTimestampMs: Long = 0L,
    val lastPulseDelta: Int = 0,
    val routeStops: List<RouteStop> = emptyList(),
    val isSetupSheetOpen: Boolean = false
)

enum class AppTab(val label: String) {
    OVERVIEW("Overview"),
    TWIN_3D("3D Twin"),
    ENERGY("Energy"),
    ROUTE("Route"),
    LOAD("Load")
}
