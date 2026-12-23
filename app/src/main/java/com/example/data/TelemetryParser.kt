package com.example.data

import com.example.model.BatteryTelemetry
import com.example.model.GpsTelemetry
import com.example.model.LoadTelemetry
import com.example.model.PiezoTelemetry
import com.example.model.SolarTelemetry
import com.example.model.TelemetryPacket
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Resilient JSON parser supporting full, partial, or slightly malformed Arduino/WebSocket packets.
 * Falls back to previous known values for missing fields instead of crashing or dropping valid data.
 */
object TelemetryParser {

    sealed class ParseResult {
        data class Success(val packet: TelemetryPacket, val raw: String, val isPartial: Boolean) : ParseResult()
        data class Failure(val error: String, val raw: String) : ParseResult()
    }

    private fun nowIso(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date())
    }

    fun parse(rawInput: String, fallback: TelemetryPacket, defaultSource: String): ParseResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || !trimmed.startsWith("{")) {
            return ParseResult.Failure("Packet does not start with JSON object", trimmed.take(180))
        }

        return try {
            val root = JSONObject(trimmed)
            var missingSections = 0

            val timestamp = root.optString("timestamp").ifBlank { nowIso() }
            val source = root.optString("source").ifBlank { defaultSource }

            val piezoObj = root.optJSONObject("piezo")
            val piezo = if (piezoObj != null) {
                PiezoTelemetry(
                    voltageV = piezoObj.optSafeDouble("voltageV", fallback.piezo.voltageV).coerceIn(0.0, 120.0),
                    currentMa = piezoObj.optSafeDouble("currentMa", fallback.piezo.currentMa).coerceIn(0.0, 5000.0),
                    powerW = piezoObj.optSafeDouble("powerW", fallback.piezo.powerW).coerceIn(0.0, 200.0),
                    energyWh = piezoObj.optSafeDouble("energyWh", fallback.piezo.energyWh).coerceAtLeast(0.0),
                    pulseCount = piezoObj.optSafeInt("pulseCount", fallback.piezo.pulseCount).coerceAtLeast(0)
                )
            } else {
                missingSections++
                fallback.piezo
            }

            val solarObj = root.optJSONObject("solar")
            val solar = if (solarObj != null) {
                SolarTelemetry(
                    voltageV = solarObj.optSafeDouble("voltageV", fallback.solar.voltageV).coerceIn(0.0, 120.0),
                    currentA = solarObj.optSafeDouble("currentA", fallback.solar.currentA).coerceIn(0.0, 100.0),
                    powerW = solarObj.optSafeDouble("powerW", fallback.solar.powerW).coerceIn(0.0, 5000.0),
                    energyWh = solarObj.optSafeDouble("energyWh", fallback.solar.energyWh).coerceAtLeast(0.0),
                    efficiencyPct = solarObj.optSafeInt("efficiencyPct", fallback.solar.efficiencyPct).coerceIn(0, 100)
                )
            } else {
                missingSections++
                fallback.solar
            }

            val batteryObj = root.optJSONObject("battery")
            val battery = if (batteryObj != null) {
                BatteryTelemetry(
                    socPct = batteryObj.optSafeInt("socPct", fallback.battery.socPct).coerceIn(0, 100),
                    voltageV = batteryObj.optSafeDouble("voltageV", fallback.battery.voltageV).coerceIn(0.0, 120.0),
                    netPowerW = batteryObj.optSafeDouble("netPowerW", fallback.battery.netPowerW).coerceIn(-5000.0, 5000.0),
                    tempC = batteryObj.optSafeDouble("tempC", fallback.battery.tempC).coerceIn(-20.0, 120.0),
                    status = batteryObj.optString("status").ifBlank { fallback.battery.status }.lowercase(Locale.US)
                )
            } else {
                missingSections++
                fallback.battery
            }

            val gpsObj = root.optJSONObject("gps")
            val gps = if (gpsObj != null) {
                GpsTelemetry(
                    lat = gpsObj.optSafeDouble("lat", fallback.gps.lat).coerceIn(-90.0, 90.0),
                    lng = gpsObj.optSafeDouble("lng", fallback.gps.lng).coerceIn(-180.0, 180.0),
                    speedKmh = gpsObj.optSafeDouble("speedKmh", fallback.gps.speedKmh).coerceIn(0.0, 180.0),
                    headingDeg = ((gpsObj.optSafeDouble("headingDeg", fallback.gps.headingDeg) % 360.0) + 360.0) % 360.0,
                    routeProgressPct = gpsObj.optSafeInt("routeProgressPct", fallback.gps.routeProgressPct).coerceIn(0, 100)
                )
            } else {
                missingSections++
                fallback.gps
            }

            val loadObj = root.optJSONObject("load")
            val load = if (loadObj != null) {
                val maxCap = loadObj.optSafeInt("maxCapacity", fallback.load.maxCapacity).coerceAtLeast(1)
                val maxWeight = loadObj.optSafeInt("maxWeightKg", fallback.load.maxWeightKg).coerceAtLeast(100)
                val passengers = loadObj.optSafeInt("passengers", fallback.load.passengers).coerceIn(0, 120)
                val weight = loadObj.optSafeInt("weightKg", fallback.load.weightKg).coerceAtLeast(0)
                val computedStatus = computeLoadStatus(passengers, maxCap, weight, maxWeight)
                val rawStatus = loadObj.optString("status").lowercase(Locale.US).ifBlank { computedStatus }
                LoadTelemetry(
                    passengers = passengers,
                    maxCapacity = maxCap,
                    weightKg = weight,
                    maxWeightKg = maxWeight,
                    status = rawStatus
                )
            } else {
                missingSections++
                fallback.load
            }

            val alerts = mutableListOf<String>()
            val alertsArr = root.optJSONArray("alerts")
            if (alertsArr != null) {
                for (i in 0 until alertsArr.length()) {
                    val item = alertsArr.optString(i)
                    if (item.isNotBlank()) alerts.add(item)
                }
            }

            // Reject packets where none of the telemetry sections exist
            if (missingSections == 5) {
                return ParseResult.Failure("No recognized telemetry sections found", trimmed.take(180))
            }

            val packet = TelemetryPacket(
                timestamp = timestamp,
                source = source,
                piezo = piezo,
                solar = solar,
                battery = battery,
                gps = gps,
                load = load,
                alerts = alerts
            )
            ParseResult.Success(packet = packet, raw = trimmed, isPartial = missingSections > 0)
        } catch (e: Exception) {
            ParseResult.Failure(e.message ?: "Invalid JSON", trimmed.take(180))
        }
    }

    fun toPrettyJson(packet: TelemetryPacket): String {
        val root = JSONObject().apply {
            put("timestamp", packet.timestamp)
            put("source", packet.source)
            put("piezo", JSONObject().apply {
                put("voltageV", round2(packet.piezo.voltageV))
                put("currentMa", round1(packet.piezo.currentMa))
                put("powerW", round2(packet.piezo.powerW))
                put("energyWh", round2(packet.piezo.energyWh))
                put("pulseCount", packet.piezo.pulseCount)
            })
            put("solar", JSONObject().apply {
                put("voltageV", round2(packet.solar.voltageV))
                put("currentA", round2(packet.solar.currentA))
                put("powerW", round2(packet.solar.powerW))
                put("energyWh", round2(packet.solar.energyWh))
                put("efficiencyPct", packet.solar.efficiencyPct)
            })
            put("battery", JSONObject().apply {
                put("socPct", packet.battery.socPct)
                put("voltageV", round2(packet.battery.voltageV))
                put("netPowerW", round2(packet.battery.netPowerW))
                put("tempC", round1(packet.battery.tempC))
                put("status", packet.battery.status)
            })
            put("gps", JSONObject().apply {
                put("lat", Math.round(packet.gps.lat * 10000.0) / 10000.0)
                put("lng", Math.round(packet.gps.lng * 10000.0) / 10000.0)
                put("speedKmh", round1(packet.gps.speedKmh))
                put("headingDeg", round1(packet.gps.headingDeg))
                put("routeProgressPct", packet.gps.routeProgressPct)
            })
            put("load", JSONObject().apply {
                put("passengers", packet.load.passengers)
                put("maxCapacity", packet.load.maxCapacity)
                put("weightKg", packet.load.weightKg)
                put("maxWeightKg", packet.load.maxWeightKg)
                put("status", packet.load.status)
            })
            put("alerts", JSONArray(packet.alerts))
        }
        return root.toString(2)
    }

    fun computeLoadStatus(passengers: Int, maxCapacity: Int, weightKg: Int, maxWeightKg: Int): String {
        val pRatio = passengers.toDouble() / maxCapacity.coerceAtLeast(1)
        val wRatio = weightKg.toDouble() / maxWeightKg.coerceAtLeast(1)
        val peak = maxOf(pRatio, wRatio)
        return when {
            peak >= 1.0 -> "overloaded"
            peak >= 0.78 -> "near_capacity"
            else -> "normal"
        }
    }

    private fun JSONObject.optSafeDouble(key: String, default: Double): Double {
        if (!has(key) || isNull(key)) return default
        val v = optDouble(key, default)
        return if (v.isNaN() || v.isInfinite()) default else v
    }

    private fun JSONObject.optSafeInt(key: String, default: Int): Int {
        if (!has(key) || isNull(key)) return default
        return optInt(key, default)
    }

    private fun round1(v: Double): Double = Math.round(v * 10.0) / 10.0
    private fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0
}
