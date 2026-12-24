package com.example.data

import android.content.Context
import com.example.model.BusTicket
import com.example.model.PaymentMethod
import com.example.model.TicketSyncStatus
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight local ticket and eco-points persistence backed by app-private SharedPreferences.
 * Works identically in both Guest Mode and signed-in sessions with zero cloud setup required.
 */
class TicketStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadEcoPoints(): Int {
        return if (prefs.contains(KEY_ECO_POINTS)) {
            prefs.getInt(KEY_ECO_POINTS, DEFAULT_ECO_POINTS)
        } else {
            DEFAULT_ECO_POINTS
        }
    }

    fun saveEcoPoints(points: Int) {
        prefs.edit().putInt(KEY_ECO_POINTS, points.coerceAtLeast(0)).apply()
    }

    fun loadTickets(): List<BusTicket> {
        val raw = prefs.getString(KEY_TICKETS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val method = runCatching {
                        PaymentMethod.valueOf(obj.optString("paymentMethod", PaymentMethod.UPI.name))
                    }.getOrDefault(PaymentMethod.UPI)
                    val syncStatus = runCatching {
                        TicketSyncStatus.valueOf(obj.optString("syncStatus", TicketSyncStatus.LOCAL_ONLY.name))
                    }.getOrDefault(TicketSyncStatus.LOCAL_ONLY)
                    val rawSyncError = obj.optString("syncError", "").takeIf { it.isNotBlank() }
                    add(
                        BusTicket(
                            id = obj.optString("id"),
                            fromStop = obj.optString("fromStop"),
                            fromCode = obj.optString("fromCode"),
                            toStop = obj.optString("toStop"),
                            toCode = obj.optString("toCode"),
                            passengers = obj.optInt("passengers", 1),
                            stopCount = obj.optInt("stopCount", 1),
                            baseFareInr = obj.optInt("baseFareInr", 0),
                            finalFareInr = obj.optInt("finalFareInr", 0),
                            barterBottlesUsed = obj.optInt("barterBottlesUsed", 0),
                            paymentMethod = method,
                            paymentRef = obj.optString("paymentRef"),
                            issuedAtLabel = obj.optString("issuedAtLabel"),
                            issuedAtMs = obj.optLong("issuedAtMs", 0L),
                            isActive = obj.optBoolean("isActive", true),
                            qrPayload = obj.optString("qrPayload"),
                            shareId = obj.optString("shareId", ""),
                            isShared = obj.optBoolean("isShared", false),
                            syncStatus = syncStatus,
                            syncError = rawSyncError
                        )
                    )
                }
            }.map { ticket ->
                if (ticket.shareId.isBlank()) {
                    ticket.copy(shareId = TicketShareHelper.computeShareId(ticket))
                } else {
                    ticket
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveTickets(tickets: List<BusTicket>) {
        val arr = JSONArray()
        tickets.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("fromStop", t.fromStop)
                    put("fromCode", t.fromCode)
                    put("toStop", t.toStop)
                    put("toCode", t.toCode)
                    put("passengers", t.passengers)
                    put("stopCount", t.stopCount)
                    put("baseFareInr", t.baseFareInr)
                    put("finalFareInr", t.finalFareInr)
                    put("barterBottlesUsed", t.barterBottlesUsed)
                    put("paymentMethod", t.paymentMethod.name)
                    put("paymentRef", t.paymentRef)
                    put("issuedAtLabel", t.issuedAtLabel)
                    put("issuedAtMs", t.issuedAtMs)
                    put("isActive", t.isActive)
                    put("qrPayload", t.qrPayload)
                    put("shareId", t.shareId.ifBlank { TicketShareHelper.computeShareId(t) })
                    put("isShared", t.isShared)
                    put("syncStatus", t.syncStatus.name)
                    if (!t.syncError.isNullOrBlank()) {
                        put("syncError", t.syncError)
                    }
                }
            )
        }
        prefs.edit().putString(KEY_TICKETS, arr.toString()).apply()
    }

    fun loadWebTicketBaseUrl(): String {
        return prefs.getString(KEY_WEB_TICKET_BASE_URL, null)
            ?.trim()
            ?.takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: TicketShareHelper.WEB_TICKET_BASE_URL
    }

    fun saveWebTicketBaseUrl(url: String) {
        val cleaned = url.trim()
        if (cleaned.startsWith("https://", ignoreCase = true)) {
            prefs.edit().putString(KEY_WEB_TICKET_BASE_URL, cleaned).apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "piezosolar_passenger_tickets"
        private const val KEY_TICKETS = "tickets_json"
        private const val KEY_ECO_POINTS = "eco_points_balance"
        private const val KEY_WEB_TICKET_BASE_URL = "web_ticket_base_url"
        private const val DEFAULT_ECO_POINTS = 35
    }
}
