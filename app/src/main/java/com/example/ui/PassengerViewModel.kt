package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FirestoreRepository
import com.example.data.TicketShareHelper
import com.example.data.TicketStore
import com.example.model.BusTicket
import com.example.model.PassengerFareCalculator
import com.example.model.PassengerTab
import com.example.model.PassengerUiState
import com.example.model.PaymentMethod
import com.example.model.RouteStop
import com.example.model.TicketSyncStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class PassengerViewModel(application: Application) : AndroidViewModel(application) {

    private val store = TicketStore(application.applicationContext)
    private val dateFormatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)

    private val _selectedTab = MutableStateFlow(PassengerTab.HOME)
    val selectedTab: StateFlow<PassengerTab> = _selectedTab.asStateFlow()

    private val _uiState = MutableStateFlow(
        PassengerUiState(
            ecoPointsBalance = store.loadEcoPoints(),
            tickets = store.loadTickets()
        )
    )
    val uiState: StateFlow<PassengerUiState> = _uiState.asStateFlow()

    private val _webTicketBaseUrl = MutableStateFlow(store.loadWebTicketBaseUrl())
    val webTicketBaseUrl: StateFlow<String> = _webTicketBaseUrl.asStateFlow()

    fun updateWebTicketBaseUrl(url: String): Boolean {
        val cleaned = url.trim().substringBefore("?")
        if (!cleaned.startsWith("https://", ignoreCase = true) || cleaned.length < 12) {
            return false
        }
        store.saveWebTicketBaseUrl(cleaned)
        _webTicketBaseUrl.value = cleaned
        return true
    }

    fun selectTab(tab: PassengerTab) {
        _selectedTab.value = tab
    }

    fun selectFromStop(code: String) {
        _uiState.update { state ->
            state.copy(fromStopCode = code)
        }
    }

    fun selectToStop(code: String) {
        _uiState.update { state ->
            state.copy(toStopCode = code)
        }
    }

    fun swapStops() {
        _uiState.update { state ->
            state.copy(
                fromStopCode = state.toStopCode,
                toStopCode = state.fromStopCode
            )
        }
    }

    fun openBookingWithRoute(fromCode: String, toCode: String) {
        _uiState.update { state ->
            state.copy(
                fromStopCode = fromCode,
                toStopCode = toCode,
                barterBottlesToUse = 0
            )
        }
        _selectedTab.value = PassengerTab.BOOK
    }

    fun setPassengers(count: Int) {
        _uiState.update { state ->
            state.copy(passengers = count.coerceIn(1, PassengerUiState.MAX_PASSENGERS))
        }
    }

    fun selectPaymentMethod(method: PaymentMethod, stops: List<RouteStop>) {
        _uiState.update { state ->
            val count = PassengerFareCalculator.stopCount(stops, state.fromStopCode, state.toStopCode)
            val baseFare = PassengerFareCalculator.baseFareInr(count, state.passengers)
            val maxBottles = PassengerFareCalculator.maxBottlesForFare(baseFare, state.recyclableBottleCredits)
            val defaultBottles = if (method == PaymentMethod.BARTER) {
                state.barterBottlesToUse.coerceIn(0, maxBottles).let {
                    if (it == 0 && maxBottles > 0) maxBottles else it
                }
            } else 0
            state.copy(paymentMethod = method, barterBottlesToUse = defaultBottles)
        }
    }

    fun setBarterBottles(bottles: Int, stops: List<RouteStop>) {
        _uiState.update { state ->
            val count = PassengerFareCalculator.stopCount(stops, state.fromStopCode, state.toStopCode)
            val baseFare = PassengerFareCalculator.baseFareInr(count, state.passengers)
            val maxBottles = PassengerFareCalculator.maxBottlesForFare(baseFare, state.recyclableBottleCredits)
            state.copy(barterBottlesToUse = bottles.coerceIn(0, maxBottles))
        }
    }

    fun bookTicket(
        stops: List<RouteStop>,
        firestoreRepository: FirestoreRepository? = null
    ): BusTicket? {
        val state = _uiState.value
        val fromStop = stops.firstOrNull { it.code == state.fromStopCode } ?: return null
        val toStop = stops.firstOrNull { it.code == state.toStopCode } ?: return null
        val stopCount = PassengerFareCalculator.stopCount(stops, fromStop.code, toStop.code)
        if (stopCount <= 0) return null

        val baseFare = PassengerFareCalculator.baseFareInr(stopCount, state.passengers)
        val bottlesUsed = if (state.paymentMethod == PaymentMethod.BARTER) {
            state.barterBottlesToUse.coerceIn(
                0,
                PassengerFareCalculator.maxBottlesForFare(baseFare, state.recyclableBottleCredits)
            )
        } else 0
        val discount = PassengerFareCalculator.discountInr(baseFare, bottlesUsed)
        val finalFare = (baseFare - discount).coerceAtLeast(0)

        val nowMs = System.currentTimeMillis()
        val ticketId = "PSB-${Random.nextInt(1000, 9999)}"
        val payRef = if (state.paymentMethod == PaymentMethod.BARTER) {
            "ECO-${Random.nextInt(10000, 99999)}"
        } else {
            "UPI-${Random.nextInt(100000, 999999)}"
        }
        val issuedLabel = dateFormatter.format(Date(nowMs))
        val qrPayload = buildString {
            append("PIEZOSOLAR|")
            append("ID=").append(ticketId).append('|')
            append("FROM=").append(fromStop.code).append('|')
            append("TO=").append(toStop.code).append('|')
            append("SEATS=").append(state.passengers).append('|')
            append("FARE=INR").append(finalFare).append('|')
            append("PAY=").append(state.paymentMethod.name).append('|')
            append("REF=").append(payRef).append('|')
            append("TS=").append(nowMs)
        }

        val initialSyncStatus = if (firestoreRepository != null) {
            TicketSyncStatus.PENDING
        } else {
            TicketSyncStatus.LOCAL_ONLY
        }
        val ticket = BusTicket(
            id = ticketId,
            fromStop = fromStop.name,
            fromCode = fromStop.code,
            toStop = toStop.name,
            toCode = toStop.code,
            passengers = state.passengers,
            stopCount = stopCount,
            baseFareInr = baseFare,
            finalFareInr = finalFare,
            barterBottlesUsed = bottlesUsed,
            paymentMethod = state.paymentMethod,
            paymentRef = payRef,
            issuedAtLabel = issuedLabel,
            issuedAtMs = nowMs,
            isActive = true,
            qrPayload = qrPayload,
            syncStatus = initialSyncStatus
        )
        val ticketWithShareId = ticket.copy(
            shareId = TicketShareHelper.computeShareId(ticket)
        )

        val pointsSpent = bottlesUsed * PassengerUiState.ECO_POINTS_PER_BOTTLE
        // Reward green riders with +2 eco-points per passenger on paid rides!
        val pointsEarned = if (state.paymentMethod == PaymentMethod.UPI) state.passengers * 2 else 0
        val newBalance = (state.ecoPointsBalance - pointsSpent + pointsEarned).coerceAtLeast(0)
        val updatedTickets = listOf(ticketWithShareId) + state.tickets

        store.saveTickets(updatedTickets)
        store.saveEcoPoints(newBalance)

        _uiState.value = state.copy(
            ecoPointsBalance = newBalance,
            tickets = updatedTickets,
            barterBottlesToUse = 0,
            confirmationTicket = ticketWithShareId
        )

        if (firestoreRepository != null) {
            Log.i(SYNC_TAG, "ticket=${ticketWithShareId.id} status=pending (uploading to Firestore)")
            syncTicketToCloud(ticketWithShareId, firestoreRepository)
        } else {
            Log.i(SYNC_TAG, "ticket=${ticketWithShareId.id} status=local_only (guest mode)")
        }

        return ticketWithShareId
    }

    fun retrySyncTicket(ticketId: String, firestoreRepository: FirestoreRepository?) {
        val repo = firestoreRepository ?: return
        val ticket = _uiState.value.tickets.firstOrNull { it.id == ticketId } ?: return
        updateLocalSyncState(ticketId, TicketSyncStatus.PENDING, null)
        Log.i(SYNC_TAG, "ticket=$ticketId status=pending (manual retry)")
        syncTicketToCloud(ticket, repo)
    }

    fun syncPendingTickets(firestoreRepository: FirestoreRepository?) {
        val repo = firestoreRepository ?: return
        _uiState.value.tickets
            .filter { it.syncStatus == TicketSyncStatus.PENDING || it.syncStatus == TicketSyncStatus.FAILED }
            .forEach { ticket ->
                syncTicketToCloud(ticket, repo)
            }
    }

    private fun syncTicketToCloud(ticket: BusTicket, firestoreRepository: FirestoreRepository) {
        viewModelScope.launch {
            val result = firestoreRepository.saveTicket(ticket)
            result.onSuccess {
                Log.i(SYNC_TAG, "ticket=${ticket.id} status=synced")
                updateLocalSyncState(ticket.id, TicketSyncStatus.SYNCED, null)
            }.onFailure { err ->
                val reason = err.localizedMessage?.take(120) ?: "Cloud write failed"
                Log.e(SYNC_TAG, "ticket=${ticket.id} status=failed reason=$reason")
                updateLocalSyncState(ticket.id, TicketSyncStatus.FAILED, reason)
            }
        }
    }

    private fun updateLocalSyncState(
        ticketId: String,
        status: TicketSyncStatus,
        error: String?
    ) {
        val updated = _uiState.value.tickets.map { t ->
            if (t.id == ticketId) t.copy(syncStatus = status, syncError = error) else t
        }
        store.saveTickets(updated)
        _uiState.update { state ->
            state.copy(
                tickets = updated,
                confirmationTicket = state.confirmationTicket?.let { c ->
                    if (c.id == ticketId) c.copy(syncStatus = status, syncError = error) else c
                }
            )
        }
    }

    fun dismissConfirmation() {
        _uiState.update { it.copy(confirmationTicket = null) }
    }

    fun markTicketUsed(ticketId: String, firestoreRepository: FirestoreRepository? = null) {
        val target = _uiState.value.tickets.firstOrNull { it.id == ticketId } ?: return
        val updated = _uiState.value.tickets.map { t ->
            if (t.id == ticketId) t.copy(isActive = false) else t
        }
        store.saveTickets(updated)
        _uiState.update { it.copy(tickets = updated) }

        if (firestoreRepository != null && target.syncStatus == TicketSyncStatus.SYNCED) {
            viewModelScope.launch {
                val sid = target.shareId.ifBlank { TicketShareHelper.computeShareId(target) }
                firestoreRepository.updateTicketStatus(
                    ticketId = ticketId,
                    shareId = sid,
                    active = false,
                    shared = target.isShared
                ).onSuccess {
                    Log.i(SYNC_TAG, "ticket=$ticketId cloud_status=USED synced")
                }.onFailure { err ->
                    Log.w(SYNC_TAG, "ticket=$ticketId cloud_status=USED update failed: ${err.localizedMessage}")
                }
            }
        }
    }

    fun markTicketShared(ticketId: String, firestoreRepository: FirestoreRepository? = null) {
        val target = _uiState.value.tickets.firstOrNull { it.id == ticketId } ?: return
        val updated = _uiState.value.tickets.map { t ->
            if (t.id == ticketId) t.copy(isShared = true) else t
        }
        store.saveTickets(updated)
        _uiState.update { state ->
            state.copy(
                tickets = updated,
                confirmationTicket = state.confirmationTicket?.let { c ->
                    if (c.id == ticketId) c.copy(isShared = true) else c
                }
            )
        }

        if (firestoreRepository != null && target.syncStatus == TicketSyncStatus.SYNCED) {
            viewModelScope.launch {
                val sid = target.shareId.ifBlank { TicketShareHelper.computeShareId(target) }
                firestoreRepository.updateTicketStatus(
                    ticketId = ticketId,
                    shareId = sid,
                    active = target.isActive,
                    shared = true
                ).onSuccess {
                    Log.i(SYNC_TAG, "ticket=$ticketId cloud_shared=true synced")
                }.onFailure { err ->
                    Log.w(SYNC_TAG, "ticket=$ticketId cloud_shared=true update failed: ${err.localizedMessage}")
                }
            }
        }
    }

    fun addDemoRecycledBottles(count: Int = 2) {
        val newBalance = (_uiState.value.ecoPointsBalance + count * PassengerUiState.ECO_POINTS_PER_BOTTLE).coerceAtMost(200)
        store.saveEcoPoints(newBalance)
        _uiState.update { it.copy(ecoPointsBalance = newBalance) }
    }

    companion object {
        private const val SYNC_TAG = "TicketSync"
    }
}
