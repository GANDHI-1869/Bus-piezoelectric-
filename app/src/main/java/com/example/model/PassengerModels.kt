package com.example.model

import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.roundToInt

enum class AppMode {
    PASSENGER,
    ENGINEER
}

enum class PassengerTab(val label: String) {
    HOME("Home"),
    ROUTE("Route"),
    BOOK("Book"),
    TICKETS("Tickets")
}

enum class PaymentMethod(val label: String) {
    UPI("GPay / UPI"),
    BARTER("Barter System")
}

enum class TicketSyncStatus(val label: String) {
    LOCAL_ONLY("Local Only"),
    PENDING("Syncing"),
    SYNCED("Synced"),
    FAILED("Sync Failed")
}

@Immutable
data class BusTicket(
    val id: String,
    val fromStop: String,
    val fromCode: String,
    val toStop: String,
    val toCode: String,
    val passengers: Int,
    val stopCount: Int,
    val baseFareInr: Int,
    val finalFareInr: Int,
    val barterBottlesUsed: Int,
    val paymentMethod: PaymentMethod,
    val paymentRef: String,
    val issuedAtLabel: String,
    val issuedAtMs: Long,
    val isActive: Boolean,
    val qrPayload: String,
    val shareId: String = "",
    val isShared: Boolean = false,
    val syncStatus: TicketSyncStatus = TicketSyncStatus.LOCAL_ONLY,
    val syncError: String? = null
)

@Immutable
data class PassengerUiState(
    val fromStopCode: String = "CS-01",
    val toStopCode: String = "AA-04",
    val passengers: Int = 1,
    val paymentMethod: PaymentMethod = PaymentMethod.UPI,
    val barterBottlesToUse: Int = 0,
    val ecoPointsBalance: Int = 35,
    val tickets: List<BusTicket> = emptyList(),
    val confirmationTicket: BusTicket? = null
) {
    val recyclableBottleCredits: Int
        get() = ecoPointsBalance / ECO_POINTS_PER_BOTTLE

    companion object {
        const val ECO_POINTS_PER_BOTTLE = 5
        const val RUPEES_OFF_PER_BOTTLE = 5
        const val BASE_FARE_PER_PERSON = 10
        const val PER_EXTRA_STOP_FARE = 5
        const val MAX_PASSENGERS = 6
    }
}

object PassengerFareCalculator {
    fun stopCount(stops: List<RouteStop>, fromCode: String, toCode: String): Int {
        val fromIdx = stops.indexOfFirst { it.code == fromCode }
        val toIdx = stops.indexOfFirst { it.code == toCode }
        if (fromIdx == -1 || toIdx == -1 || fromIdx == toIdx) return 0
        return abs(toIdx - fromIdx)
    }

    fun baseFareInr(stopCount: Int, passengers: Int): Int {
        if (stopCount <= 0 || passengers <= 0) return 0
        val singleFare = PassengerUiState.BASE_FARE_PER_PERSON +
            (stopCount - 1).coerceAtLeast(0) * PassengerUiState.PER_EXTRA_STOP_FARE
        return singleFare * passengers
    }

    fun maxBottlesForFare(baseFare: Int, availableBottles: Int): Int {
        if (baseFare <= 0 || availableBottles <= 0) return 0
        val neededForFree = (baseFare + PassengerUiState.RUPEES_OFF_PER_BOTTLE - 1) /
            PassengerUiState.RUPEES_OFF_PER_BOTTLE
        return minOf(availableBottles, neededForFree)
    }

    fun discountInr(baseFare: Int, bottlesUsed: Int): Int {
        return (bottlesUsed * PassengerUiState.RUPEES_OFF_PER_BOTTLE).coerceIn(0, baseFare)
    }

    /**
     * Estimates next stop and ETA in minutes from the live corridor progress & bus speed.
     */
    fun nextStopAndEta(
        stops: List<RouteStop>,
        progressPct: Int,
        speedKmh: Double
    ): Pair<RouteStop?, Int> {
        if (stops.isEmpty()) return null to 0
        val next = stops.firstOrNull { it.progressPct > progressPct } ?: stops.last()
        val remainingPct = (next.progressPct - progressPct).coerceAtLeast(0)
        // Assume ~11.5 km total corridor length for realistic transit ETAs
        val remainingKm = (remainingPct / 100.0) * 11.5
        val effectiveSpeed = speedKmh.coerceAtLeast(18.0)
        val etaMinutes = if (remainingPct <= 1) {
            0
        } else {
            ((remainingKm / effectiveSpeed) * 60.0).roundToInt().coerceIn(1, 35)
        }
        return next to etaMinutes
    }
}
