package com.example.data

import com.example.model.BatteryTelemetry
import com.example.model.EntryExitEvent
import com.example.model.GpsPoint
import com.example.model.GpsTelemetry
import com.example.model.LoadTelemetry
import com.example.model.PiezoTelemetry
import com.example.model.RouteStop
import com.example.model.SolarTelemetry
import com.example.model.TelemetryPacket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Generates realistic continuous smart bus telemetry matching the exact hardware JSON schema.
 * Follows a Chennai transit corridor starting near (13.0827, 80.2707).
 */
class SimulationEngine {

    val routeStops: List<RouteStop> = listOf(
        RouteStop("Central Station", "CS-01", 0, 13.0827, 80.2707),
        RouteStop("Egmore Plaza", "EG-02", 20, 13.0732, 80.2609),
        RouteStop("Kilpauk Gate", "KP-03", 42, 13.0785, 80.2414),
        RouteStop("Anna Arch", "AA-04", 65, 13.0749, 80.2196),
        RouteStop("Koyambedu Hub", "KY-05", 84, 13.0694, 80.2053),
        RouteStop("Tech Park", "TP-06", 100, 13.0618, 80.1932)
    )

    private var tickCount = 0L
    private var progress = 18.0
    private var speedKmh = 28.5
    private var headingDeg = 225.0
    private var piezoEnergyWh = 1.84
    private var solarEnergyWh = 68.5
    private var pulseCount = 342
    private var socPct = 78.0
    private var batteryTempC = 31.4
    private var passengers = 28
    private var lastStopIndex = 0
    private var stopDwellTicks = 0
    private var eventSeq = 1L

    private var forceOverloadTicks = 0
    private var forcePiezoBurstTicks = 0
    private var forceOverTempTicks = 0

    private val isoFormatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    private val clockFormatter = SimpleDateFormat("HH:mm:ss", Locale.US)

    data class SimulationStep(
        val packet: TelemetryPacket,
        val pulseDelta: Int,
        val distanceDeltaKm: Double,
        val entryExitEvent: EntryExitEvent?
    )

    fun triggerOverloadTest() {
        forceOverloadTicks = 18
    }

    fun triggerPiezoBurst() {
        forcePiezoBurstTicks = 10
    }

    fun triggerOverTempTest() {
        forceOverTempTicks = 16
    }

    fun resetEnergyTotals() {
        piezoEnergyWh = 0.0
        solarEnergyWh = 0.0
        pulseCount = 0
    }

    fun nextStep(): SimulationStep {
        tickCount++
        val t = tickCount * 0.5 // seconds elapsed (2 Hz)
        val dtHours = 0.5 / 3600.0

        // Route progress & stop dwelling
        var entryExitEvent: EntryExitEvent? = null
        val prevPoint = interpolateRoute(progress)

        val currentStopIdx = routeStops.indexOfLast { progress >= it.progressPct }.coerceAtLeast(0)
        if (currentStopIdx != lastStopIndex && stopDwellTicks == 0) {
            lastStopIndex = currentStopIdx
            stopDwellTicks = 5
            val stop = routeStops[currentStopIdx]
            val exited = Random.nextInt(1, minOf(8, passengers.coerceAtLeast(2)))
            val boarded = Random.nextInt(2, 10)
            passengers = (passengers - exited + boarded).coerceIn(8, 43)
            entryExitEvent = EntryExitEvent(
                id = eventSeq++,
                timeLabel = clockFormatter.format(Date()),
                stopName = stop.name,
                boarded = boarded,
                exited = exited
            )
        }

        if (stopDwellTicks > 0) {
            stopDwellTicks--
            speedKmh = (speedKmh * 0.45).coerceAtLeast(0.0)
            if (speedKmh < 1.2) speedKmh = 0.0
        } else {
            val targetSpeed = 29.0 + 11.0 * sin(t * 0.17) + Random.nextDouble(-1.8, 1.8)
            speedKmh = (speedKmh + (targetSpeed - speedKmh) * 0.25).coerceIn(8.0, 52.0)
            val progressDelta = (speedKmh / 3600.0) * 0.5 / 11.5 * 100.0 * 18.0 // sped up slightly for visible live demos
            progress += progressDelta
            if (progress >= 100.0) {
                progress = 0.0
                lastStopIndex = -1
            }
        }

        val currPoint = interpolateRoute(progress)
        val aheadPoint = interpolateRoute((progress + 1.2).coerceAtMost(100.0))
        if (currPoint != aheadPoint) {
            headingDeg = computeBearing(currPoint.lat, currPoint.lng, aheadPoint.lat, aheadPoint.lng)
        }
        val distDeltaKm = haversineKm(prevPoint.lat, prevPoint.lng, currPoint.lat, currPoint.lng)

        // Passenger load & overload simulation
        val activePassengers = if (forceOverloadTicks > 0) {
            forceOverloadTicks--
            43
        } else {
            passengers
        }
        val avgPersonKg = 69.5 + sin(t * 0.09) * 1.4
        val weightKg = (activePassengers * avgPersonKg).toInt().coerceAtLeast(0)
        val loadStatus = TelemetryParser.computeLoadStatus(activePassengers, 40, weightKg, 2800)

        // Piezoelectric floor harvesting
        val burstActive = forcePiezoBurstTicks > 0
        if (forcePiezoBurstTicks > 0) forcePiezoBurstTicks--

        val stepProb = when {
            burstActive -> 1.0
            stopDwellTicks > 0 -> 0.85
            speedKmh > 10.0 -> 0.58
            else -> 0.25
        }
        val pulseDelta = if (Random.nextDouble() < stepProb) {
            if (burstActive) Random.nextInt(5, 11)
            else if (stopDwellTicks > 0) Random.nextInt(2, 6)
            else Random.nextInt(1, 3)
        } else 0

        pulseCount += pulseDelta
        val vibrationFactor = if (burstActive) 2.2 else (speedKmh / 45.0).coerceIn(0.15, 1.1)
        val piezoVoltage = (3.4 + vibrationFactor * 2.1 + pulseDelta * 0.42 + Random.nextDouble(-0.25, 0.25)).coerceIn(0.8, 12.4)
        val piezoCurrentMa = (45.0 + pulseDelta * 36.0 + vibrationFactor * 42.0 + Random.nextDouble(-8.0, 8.0)).coerceIn(10.0, 680.0)
        val piezoPowerW = (piezoVoltage * (piezoCurrentMa / 1000.0)).coerceIn(0.05, 6.5)
        piezoEnergyWh += piezoPowerW * dtHours * 20.0 // gently scaled so Wh visibly increments during demos

        // Solar array harvesting
        val cloudWave = 0.78 + 0.22 * sin(t * 0.08 + 0.7)
        val solarVoltage = (17.2 + 2.3 * cloudWave + Random.nextDouble(-0.2, 0.2)).coerceIn(14.5, 21.8)
        val solarCurrentA = (1.15 + 0.65 * cloudWave + Random.nextDouble(-0.08, 0.08)).coerceIn(0.4, 2.6)
        val solarPowerW = (solarVoltage * solarCurrentA).coerceIn(5.0, 56.0)
        val solarEffPct = (74 + (cloudWave * 14).toInt() + Random.nextInt(-1, 2)).coerceIn(60, 94)
        solarEnergyWh += solarPowerW * dtHours * 20.0

        // Battery dynamics
        val auxDrawW = 6.2 + (speedKmh * 0.22) + (if (loadStatus == "overloaded") 4.5 else 0.0)
        val netPowerW = (solarPowerW + piezoPowerW) - auxDrawW
        val battStatus = when {
            netPowerW > 0.8 -> "charging"
            netPowerW < -0.8 -> "discharging"
            else -> "idle"
        }
        socPct = (socPct + netPowerW * 0.0045).coerceIn(12.0, 99.0)
        val battVoltage = 11.4 + (socPct / 100.0) * 1.65 + (if (battStatus == "charging") 0.18 else -0.06)

        val targetTemp = if (forceOverTempTicks > 0) {
            forceOverTempTicks--
            45.8 + Random.nextDouble(-0.4, 0.6)
        } else {
            29.8 + (speedKmh * 0.07) + (if (netPowerW > 18.0) 1.6 else 0.4) + sin(t * 0.05) * 0.8
        }
        batteryTempC += (targetTemp - batteryTempC) * 0.3

        // Alerts matching schema
        val alerts = mutableListOf<String>()
        if (loadStatus == "overloaded") {
            alerts.add("OVERLOAD: Passenger capacity exceeded ($activePassengers/40, ${weightKg}kg)")
        } else if (loadStatus == "near_capacity") {
            alerts.add("NEAR CAPACITY: $activePassengers/40 passengers onboard")
        }
        if (batteryTempC >= 42.0) {
            alerts.add("OVER-TEMP: Battery temperature ${String.format(Locale.US, "%.1f", batteryTempC)}°C")
        }
        if (socPct <= 20.0) {
            alerts.add("LOW BATTERY: State of charge at ${socPct.toInt()}%")
        }

        val packet = TelemetryPacket(
            timestamp = isoFormatter.format(Date()),
            source = "simulation",
            piezo = PiezoTelemetry(
                voltageV = piezoVoltage,
                currentMa = piezoCurrentMa,
                powerW = piezoPowerW,
                energyWh = piezoEnergyWh,
                pulseCount = pulseCount
            ),
            solar = SolarTelemetry(
                voltageV = solarVoltage,
                currentA = solarCurrentA,
                powerW = solarPowerW,
                energyWh = solarEnergyWh,
                efficiencyPct = solarEffPct
            ),
            battery = BatteryTelemetry(
                socPct = socPct.toInt(),
                voltageV = battVoltage,
                netPowerW = netPowerW,
                tempC = batteryTempC,
                status = battStatus
            ),
            gps = GpsTelemetry(
                lat = currPoint.lat,
                lng = currPoint.lng,
                speedKmh = speedKmh,
                headingDeg = headingDeg,
                routeProgressPct = progress.toInt().coerceIn(0, 100)
            ),
            load = LoadTelemetry(
                passengers = activePassengers,
                maxCapacity = 40,
                weightKg = weightKg,
                maxWeightKg = 2800,
                status = loadStatus
            ),
            alerts = alerts
        )

        return SimulationStep(
            packet = packet,
            pulseDelta = pulseDelta,
            distanceDeltaKm = distDeltaKm,
            entryExitEvent = entryExitEvent
        )
    }

    private fun interpolateRoute(progressPct: Double): GpsPoint {
        val clamped = progressPct.coerceIn(0.0, 100.0)
        for (i in 0 until routeStops.lastIndex) {
            val a = routeStops[i]
            val b = routeStops[i + 1]
            if (clamped >= a.progressPct && clamped <= b.progressPct) {
                val span = (b.progressPct - a.progressPct).coerceAtLeast(1)
                val f = (clamped - a.progressPct) / span
                return GpsPoint(
                    lat = a.lat + (b.lat - a.lat) * f,
                    lng = a.lng + (b.lng - a.lng) * f
                )
            }
        }
        val last = routeStops.last()
        return GpsPoint(last.lat, last.lng)
    }

    private fun computeBearing(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val phi1 = lat1 * PI / 180.0
        val phi2 = lat2 * PI / 180.0
        val dLng = (lng2 - lng1) * PI / 180.0
        val y = sin(dLng) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLng)
        val brng = atan2(y, x) * 180.0 / PI
        return (brng + 360.0) % 360.0
    }

    private fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371.0
        val dLat = (lat2 - lat1) * PI / 180.0
        val dLng = (lng2 - lng1) * PI / 180.0
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1 * PI / 180.0) * cos(lat2 * PI / 180.0) *
            sin(dLng / 2) * sin(dLng / 2)
        return r * 2 * atan2(sqrt(a), sqrt(1 - a))
    }
}
