package com.example.data

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import com.example.model.AlertLogEntry
import com.example.model.AlertSeverity
import com.example.model.ConnectionMode
import com.example.model.ConnectionState
import com.example.model.EnergySample
import com.example.model.EntryExitEvent
import com.example.model.GpsPoint
import com.example.model.PacketDiagnostics
import com.example.model.TelemetryPacket
import com.example.model.TelemetryUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TelemetryRepository(
    context: Context,
    private val scope: CoroutineScope
) {
    private val simulation = SimulationEngine()
    private val _state = MutableStateFlow(
        TelemetryUiState(
            routeStops = simulation.routeStops,
            energyHistory = emptyList(),
            breadcrumbTrail = emptyList()
        )
    )
    val state: StateFlow<TelemetryUiState> = _state.asStateFlow()

    private var simJob: Job? = null
    private var toastDismissJob: Job? = null
    private var alertSeq = 1L
    private var lastToastTimeByKey = mutableMapOf<String, Long>()
    private val maxEnergySamples = 48
    private val maxTrailPoints = 90
    private val maxAlertLog = 80
    private val maxEntryExit = 24
    private val clockFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    private var toneGenerator: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70)
    } catch (_: Exception) {
        null
    }

    private val wsClient = WebSocketTelemetryClient(
        scope = scope,
        onMessage = { raw -> handleIncomingRaw(raw, "websocket") },
        onStateChange = { connected, reconnecting, detail ->
            val connState = when {
                connected -> ConnectionState.LIVE
                reconnecting -> ConnectionState.RECONNECTING
                else -> ConnectionState.DISCONNECTED
            }
            if (_state.value.connectionMode == ConnectionMode.WEBSOCKET) {
                val prev = _state.value.connectionState
                _state.update { it.copy(connectionState = connState, statusDetail = detail) }
                if (prev == ConnectionState.LIVE && reconnecting) {
                    emitAlert(
                        key = "ws_drop",
                        title = "Local Server Reconnecting",
                        message = detail,
                        severity = AlertSeverity.WARNING,
                        category = "Link",
                        showToast = true
                    )
                } else if (connected && prev != ConnectionState.LIVE) {
                    emitAlert(
                        key = "ws_live",
                        title = "Local Server Connected",
                        message = detail,
                        severity = AlertSeverity.INFO,
                        category = "Link",
                        showToast = true
                    )
                }
            }
        }
    )

    private val btClient = BluetoothSerialClient(
        context = context.applicationContext,
        scope = scope,
        onLine = { raw -> handleIncomingRaw(raw, "bluetooth") },
        onStateChange = { connected, reconnecting, detail ->
            val connState = when {
                connected -> ConnectionState.LIVE
                reconnecting -> ConnectionState.RECONNECTING
                else -> ConnectionState.DISCONNECTED
            }
            if (_state.value.connectionMode == ConnectionMode.BLUETOOTH) {
                val prev = _state.value.connectionState
                _state.update { it.copy(connectionState = connState, statusDetail = detail) }
                if (prev == ConnectionState.LIVE && reconnecting) {
                    emitAlert(
                        key = "bt_drop",
                        title = "Bluetooth Link Interrupted",
                        message = detail,
                        severity = AlertSeverity.WARNING,
                        category = "Link",
                        showToast = true
                    )
                } else if (connected && prev != ConnectionState.LIVE) {
                    emitAlert(
                        key = "bt_live",
                        title = "Arduino Bluetooth Connected",
                        message = detail,
                        severity = AlertSeverity.INFO,
                        category = "Link",
                        showToast = true
                    )
                }
            }
        }
    )

    init {
        refreshBluetoothInfo()
        // Pre-seed initial realistic history so charts look alive immediately
        seedInitialHistory()
        startSimulation()
    }

    private fun seedInitialHistory() {
        val now = System.currentTimeMillis()
        val samples = mutableListOf<EnergySample>()
        val trail = mutableListOf<GpsPoint>()
        var dist = 0.0
        repeat(16) { idx ->
            val step = simulation.nextStep()
            samples.add(
                EnergySample(
                    timestampMs = now - (16 - idx) * 1000L,
                    piezoPowerW = step.packet.piezo.powerW,
                    solarPowerW = step.packet.solar.powerW,
                    batteryNetW = step.packet.battery.netPowerW,
                    pulseDelta = step.pulseDelta
                )
            )
            trail.add(GpsPoint(step.packet.gps.lat, step.packet.gps.lng))
            dist += step.distanceDeltaKm
            if (idx == 15) {
                _state.update {
                    it.copy(
                        packet = step.packet,
                        energyHistory = samples,
                        breadcrumbTrail = trail,
                        tripDistanceKm = dist,
                        entryExitHistory = listOf(
                            EntryExitEvent(
                                id = 100L,
                                timeLabel = clockFmt.format(Date(now - 90_000L)),
                                stopName = "Central Station",
                                boarded = 22,
                                exited = 0
                            ),
                            EntryExitEvent(
                                id = 101L,
                                timeLabel = clockFmt.format(Date(now - 45_000L)),
                                stopName = "Egmore Plaza",
                                boarded = 9,
                                exited = 3
                            )
                        ),
                        alertLog = listOf(
                            AlertLogEntry(
                                id = alertSeq++,
                                timestamp = clockFmt.format(Date(now - 60_000L)),
                                title = "Simulation Mode Active",
                                message = "Streaming continuous telemetry matching Arduino Uno JSON schema.",
                                severity = AlertSeverity.INFO,
                                category = "System"
                            ),
                            AlertLogEntry(
                                id = alertSeq++,
                                timestamp = clockFmt.format(Date(now - 25_000L)),
                                title = "Solar Array Peak Efficiency",
                                message = "Roof PV panels operating above 82% efficiency.",
                                severity = AlertSeverity.INFO,
                                category = "Solar"
                            )
                        ),
                        diagnostics = PacketDiagnostics(
                            validCount = 16,
                            malformedCount = 0,
                            lastRawJson = TelemetryParser.toPrettyJson(step.packet)
                        )
                    )
                }
            }
        }
    }

    fun refreshBluetoothInfo() {
        val available = btClient.isAvailable()
        val enabled = btClient.isEnabled()
        val hasPerm = btClient.hasPermissions()
        val paired = if (hasPerm && available) btClient.getPairedDevices() else emptyList()
        _state.update { current ->
            current.copy(
                bluetoothAvailable = available,
                bluetoothEnabled = enabled,
                hasBluetoothPermission = hasPerm,
                pairedDevices = paired,
                selectedBtAddress = current.selectedBtAddress ?: paired.firstOrNull()?.address,
                selectedBtName = current.selectedBtName ?: paired.firstOrNull()?.name
            )
        }
    }

    fun switchMode(mode: ConnectionMode) {
        if (_state.value.connectionMode == mode && mode == ConnectionMode.SIMULATION && simJob?.isActive == true) {
            return
        }
        stopAllTransports()
        _state.update { it.copy(connectionMode = mode) }
        when (mode) {
            ConnectionMode.SIMULATION -> {
                _state.update {
                    it.copy(
                        connectionState = ConnectionState.SIMULATED,
                        statusDetail = "Internal simulation active (2 Hz)"
                    )
                }
                startSimulation()
            }
            ConnectionMode.WEBSOCKET -> {
                wsClient.connect(_state.value.wsUrl)
            }
            ConnectionMode.BLUETOOTH -> {
                refreshBluetoothInfo()
                val addr = _state.value.selectedBtAddress
                if (addr != null) {
                    btClient.connect(addr)
                } else {
                    _state.update {
                        it.copy(
                            connectionState = ConnectionState.DISCONNECTED,
                            statusDetail = "Select a paired HC-05/HC-06 device to connect"
                        )
                    }
                }
            }
        }
    }

    fun updateWsUrl(url: String) {
        _state.update { it.copy(wsUrl = url) }
    }

    fun connectWebSocket(url: String) {
        updateWsUrl(url)
        stopAllTransports()
        _state.update { it.copy(connectionMode = ConnectionMode.WEBSOCKET) }
        wsClient.connect(url)
    }

    fun selectBluetoothDevice(address: String, name: String) {
        _state.update { it.copy(selectedBtAddress = address, selectedBtName = name) }
        if (_state.value.connectionMode == ConnectionMode.BLUETOOTH) {
            btClient.connect(address)
        }
    }

    fun connectBluetooth(address: String, name: String) {
        stopAllTransports()
        _state.update {
            it.copy(
                connectionMode = ConnectionMode.BLUETOOTH,
                selectedBtAddress = address,
                selectedBtName = name
            )
        }
        btClient.connect(address)
    }

    fun disconnectCurrent() {
        stopAllTransports()
        _state.update {
            it.copy(
                connectionState = ConnectionState.DISCONNECTED,
                statusDetail = "Disconnected by user"
            )
        }
    }

    private fun stopAllTransports() {
        simJob?.cancel()
        simJob = null
        wsClient.disconnect(silent = true)
        btClient.disconnect(silent = true)
    }

    private fun startSimulation() {
        simJob?.cancel()
        simJob = scope.launch(Dispatchers.Default) {
            while (isActive) {
                val step = simulation.nextStep()
                applyPacket(
                    packet = step.packet,
                    rawJson = TelemetryParser.toPrettyJson(step.packet),
                    pulseDelta = step.pulseDelta,
                    distanceDeltaKm = step.distanceDeltaKm,
                    entryExitEvent = step.entryExitEvent
                )
                delay(500L)
            }
        }
    }

    private fun handleIncomingRaw(raw: String, defaultSource: String) {
        val current = _state.value.packet
        when (val result = TelemetryParser.parse(raw, current, defaultSource)) {
            is TelemetryParser.ParseResult.Success -> {
                val pulseDelta = (result.packet.piezo.pulseCount - current.piezo.pulseCount).coerceAtLeast(0)
                val distDelta = approxDistanceKm(current.gps.lat, current.gps.lng, result.packet.gps.lat, result.packet.gps.lng)
                val pDiff = result.packet.load.passengers - current.load.passengers
                val ee = if (pDiff != 0) {
                    EntryExitEvent(
                        id = System.currentTimeMillis(),
                        timeLabel = clockFmt.format(Date()),
                        stopName = "Live Sensor",
                        boarded = if (pDiff > 0) pDiff else 0,
                        exited = if (pDiff < 0) -pDiff else 0
                    )
                } else null

                applyPacket(
                    packet = result.packet,
                    rawJson = result.raw,
                    pulseDelta = pulseDelta,
                    distanceDeltaKm = if (distDelta < 5.0) distDelta else 0.0,
                    entryExitEvent = ee,
                    partialNote = if (result.isPartial) "Partial packet (previous values retained)" else null
                )
            }
            is TelemetryParser.ParseResult.Failure -> {
                _state.update { state ->
                    state.copy(
                        diagnostics = state.diagnostics.copy(
                            malformedCount = state.diagnostics.malformedCount + 1,
                            lastRawJson = result.raw,
                            lastError = result.error
                        )
                    )
                }
            }
        }
    }

    private fun applyPacket(
        packet: TelemetryPacket,
        rawJson: String,
        pulseDelta: Int,
        distanceDeltaKm: Double,
        entryExitEvent: EntryExitEvent?,
        partialNote: String? = null
    ) {
        val nowMs = System.currentTimeMillis()
        _state.update { state ->
            val newEnergy = (state.energyHistory + EnergySample(
                timestampMs = nowMs,
                piezoPowerW = packet.piezo.powerW,
                solarPowerW = packet.solar.powerW,
                batteryNetW = packet.battery.netPowerW,
                pulseDelta = pulseDelta
            )).takeLast(maxEnergySamples)

            val lastTrail = state.breadcrumbTrail.lastOrNull()
            val newTrail = if (lastTrail == null ||
                lastTrail.lat != packet.gps.lat || lastTrail.lng != packet.gps.lng
            ) {
                (state.breadcrumbTrail + GpsPoint(packet.gps.lat, packet.gps.lng)).takeLast(maxTrailPoints)
            } else {
                state.breadcrumbTrail
            }

            val newEntryExit = if (entryExitEvent != null) {
                (listOf(entryExitEvent) + state.entryExitHistory).take(maxEntryExit)
            } else {
                state.entryExitHistory
            }

            state.copy(
                packet = packet,
                energyHistory = newEnergy,
                breadcrumbTrail = newTrail,
                tripDistanceKm = state.tripDistanceKm + distanceDeltaKm,
                entryExitHistory = newEntryExit,
                piezoPulseTimestampMs = if (pulseDelta > 0) nowMs else state.piezoPulseTimestampMs,
                lastPulseDelta = if (pulseDelta > 0) pulseDelta else state.lastPulseDelta,
                diagnostics = state.diagnostics.copy(
                    validCount = state.diagnostics.validCount + 1,
                    lastRawJson = rawJson,
                    lastError = partialNote
                )
            )
        }

        evaluateThresholds(packet)
    }

    private fun evaluateThresholds(packet: TelemetryPacket) {
        val load = packet.load
        if (load.status == "overloaded" || load.passengers > load.maxCapacity || load.weightKg > load.maxWeightKg) {
            emitAlert(
                key = "overload",
                title = "Passenger Overload Detected",
                message = "${load.passengers}/${load.maxCapacity} onboard • ${load.weightKg}/${load.maxWeightKg} kg limit exceeded.",
                severity = AlertSeverity.CRITICAL,
                category = "Load",
                showToast = true
            )
        } else if (load.status == "near_capacity") {
            emitAlert(
                key = "near_cap",
                title = "Near Passenger Capacity",
                message = "${load.passengers}/${load.maxCapacity} passengers onboard (${(load.passengers * 100 / load.maxCapacity)}%).",
                severity = AlertSeverity.WARNING,
                category = "Load",
                showToast = true
            )
        }

        if (packet.battery.tempC >= 42.0) {
            emitAlert(
                key = "over_temp",
                title = "Battery Over-Temperature",
                message = "Thermal reading ${String.format(Locale.US, "%.1f", packet.battery.tempC)}°C exceeds 42.0°C safe limit.",
                severity = AlertSeverity.CRITICAL,
                category = "Battery",
                showToast = true
            )
        }

        if (packet.battery.socPct <= 20) {
            emitAlert(
                key = "low_soc",
                title = "Low Battery State of Charge",
                message = "Battery at ${packet.battery.socPct}% (${String.format(Locale.US, "%.2f", packet.battery.voltageV)}V). Reduce auxiliary draw.",
                severity = AlertSeverity.CRITICAL,
                category = "Battery",
                showToast = true
            )
        }

        if (packet.battery.netPowerW < -22.0) {
            emitAlert(
                key = "high_draw",
                title = "Abnormal Battery Draw",
                message = "Net discharge ${String.format(Locale.US, "%.1f", packet.battery.netPowerW)} W exceeds nominal threshold.",
                severity = AlertSeverity.WARNING,
                category = "Battery",
                showToast = true
            )
        }

        packet.alerts.forEach { rawAlert ->
            if (!rawAlert.startsWith("OVERLOAD") &&
                !rawAlert.startsWith("OVER-TEMP") &&
                !rawAlert.startsWith("LOW BATTERY") &&
                !rawAlert.startsWith("NEAR CAPACITY")
            ) {
                emitAlert(
                    key = "pkt_${rawAlert.take(24)}",
                    title = "Hardware Telemetry Alert",
                    message = rawAlert,
                    severity = AlertSeverity.WARNING,
                    category = "Hardware",
                    showToast = true
                )
            }
        }
    }

    fun emitAlert(
        key: String,
        title: String,
        message: String,
        severity: AlertSeverity,
        category: String,
        showToast: Boolean,
        cooldownMs: Long = 10_000L
    ) {
        val now = System.currentTimeMillis()
        val last = lastToastTimeByKey[key] ?: 0L
        if (now - last < cooldownMs) return
        lastToastTimeByKey[key] = now

        val entry = AlertLogEntry(
            id = alertSeq++,
            timestamp = clockFmt.format(Date(now)),
            title = title,
            message = message,
            severity = severity,
            category = category
        )

        _state.update { state ->
            state.copy(
                alertLog = (listOf(entry) + state.alertLog).take(maxAlertLog),
                activeBannerAlert = if (showToast) entry else state.activeBannerAlert
            )
        }

        if (severity == AlertSeverity.CRITICAL && !_state.value.isAlertMuted) {
            try {
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP2, 180)
            } catch (_: Exception) {
            }
        }

        if (showToast) {
            toastDismissJob?.cancel()
            toastDismissJob = scope.launch {
                delay(4600L)
                _state.update { current ->
                    if (current.activeBannerAlert?.id == entry.id) {
                        current.copy(activeBannerAlert = null)
                    } else {
                        current
                    }
                }
            }
        }
    }

    fun dismissToast() {
        toastDismissJob?.cancel()
        _state.update { it.copy(activeBannerAlert = null) }
    }

    fun clearAlertLog() {
        _state.update { it.copy(alertLog = emptyList(), activeBannerAlert = null) }
    }

    fun removeAlert(id: Long) {
        _state.update { state ->
            state.copy(
                alertLog = state.alertLog.filterNot { it.id == id },
                activeBannerAlert = if (state.activeBannerAlert?.id == id) null else state.activeBannerAlert
            )
        }
    }

    fun toggleMute() {
        _state.update { it.copy(isAlertMuted = !it.isAlertMuted) }
    }

    fun triggerOverloadDemo() {
        simulation.triggerOverloadTest()
        lastToastTimeByKey.remove("overload")
        emitAlert(
            key = "overload_demo_${System.currentTimeMillis() / 2000}",
            title = "Passenger Overload Detected",
            message = "43/40 onboard • 3010/2800 kg limit exceeded.",
            severity = AlertSeverity.CRITICAL,
            category = "Load",
            showToast = true,
            cooldownMs = 0L
        )
    }

    fun triggerOverTempDemo() {
        simulation.triggerOverTempTest()
        lastToastTimeByKey.remove("over_temp")
        emitAlert(
            key = "over_temp_demo_${System.currentTimeMillis() / 2000}",
            title = "Battery Over-Temperature",
            message = "Thermal reading 45.8°C exceeds 42.0°C safe limit.",
            severity = AlertSeverity.CRITICAL,
            category = "Battery",
            showToast = true,
            cooldownMs = 0L
        )
    }

    fun triggerLowSocDemo() {
        emitAlert(
            key = "low_soc_demo_${System.currentTimeMillis() / 2000}",
            title = "Low Battery State of Charge",
            message = "Simulated reserve threshold check: battery at 18% (11.72V).",
            severity = AlertSeverity.CRITICAL,
            category = "Battery",
            showToast = true,
            cooldownMs = 0L
        )
    }

    fun triggerPiezoBurstDemo() {
        simulation.triggerPiezoBurst()
    }

    fun resetEnergyTotals() {
        simulation.resetEnergyTotals()
    }

    private fun approxDistanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = (lat2 - lat1) * 111.0
        val dLng = (lng2 - lng1) * 108.0
        return kotlin.math.sqrt(dLat * dLat + dLng * dLng)
    }

    fun close() {
        stopAllTransports()
        toastDismissJob?.cancel()
        try {
            toneGenerator?.release()
        } catch (_: Exception) {
        }
        toneGenerator = null
    }
}
