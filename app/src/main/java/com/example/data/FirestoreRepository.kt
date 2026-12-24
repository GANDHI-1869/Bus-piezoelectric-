package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AlertLogEntry
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Authenticated Cloud Firestore repository scoped strictly to the signed-in Google user
 * and targeting the provisioned named database ID (never `(default)`).
 */
class FirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google before syncing cloud data.")
        }
        return uid
    }

    fun observeSavedAlerts(): Flow<List<SavedAlertDoc>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/saved_alerts"
        emitAll(
            db.collection("users").document(uid).collection("saved_alerts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedAlertDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveAlert(entry: AlertLogEntry): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saved_alerts"
        return try {
            val uid = requireUserId()
            val title = entry.title.trim().take(160).ifBlank { "Telemetry Alert" }
            val message = entry.message.trim().take(600).ifBlank { "Recorded bus telemetry warning." }
            val category = entry.category.trim().take(40).ifBlank { "System" }
            val tsLabel = entry.timestamp.trim().take(32).ifBlank { "00:00:00" }
            val severity = entry.severity.name.takeIf { it in setOf("INFO", "WARNING", "CRITICAL") } ?: "INFO"

            val docRef = db.collection("users").document(uid).collection("saved_alerts").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title,
                "message" to message,
                "severity" to severity,
                "category" to category,
                "timestampLabel" to tsLabel,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedAlert(alertId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saved_alerts/$alertId"
        return try {
            val uid = requireUserId()
            require(alertId.isNotBlank()) { "Alert ID required" }
            val docRef = db.collection("users").document(uid).collection("saved_alerts").document(alertId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeChatMessages(): Flow<List<ChatMessageDoc>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/chat_messages"
        emitAll(
            db.collection("users").document(uid).collection("chat_messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(80)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessageDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addChatMessage(role: String, text: String, modelName: String? = null): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chat_messages"
        return try {
            val uid = requireUserId()
            val safeRole = if (role == "model") "model" else "user"
            val safeText = text.trim().take(8000)
            require(safeText.isNotEmpty()) { "Message text cannot be empty" }

            val docRef = db.collection("users").document(uid).collection("chat_messages").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "role" to safeRole,
                "text" to safeText,
                "modelName" to modelName?.trim()?.take(80),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeAiInsights(): Flow<List<AiInsightDoc>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/ai_insights"
        emitAll(
            db.collection("users").document(uid).collection("ai_insights")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AiInsightDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveAiInsight(
        riskLevel: String,
        summary: String,
        actions: List<String>,
        energyTip: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/ai_insights"
        return try {
            val uid = requireUserId()
            val safeRisk = riskLevel.uppercase().takeIf { it in setOf("LOW", "MODERATE", "HIGH", "CRITICAL") } ?: "MODERATE"
            val docRef = db.collection("users").document(uid).collection("ai_insights").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "riskLevel" to safeRisk,
                "summary" to summary.trim().take(1200).ifBlank { "Diagnostic summary" },
                "actions" to actions.map { it.trim().take(240) }.filter { it.isNotEmpty() }.take(10),
                "energyTip" to energyTip.trim().take(800).ifBlank { "Monitor solar and piezo harvesting balance." },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeTickets(): Flow<List<BusTicketDoc>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/tickets"
        emitAll(
            db.collection("users").document(uid).collection("tickets")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(BusTicketDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Atomically writes the private ticket document under /users/{uid}/tickets/{ticketId}
     * and the minimal non-PII verification document under /public_tickets/{ticketId}_{shareId}
     * so ticket.html can display live validity status online.
     */
    suspend fun saveTicket(ticket: com.example.model.BusTicket): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tickets/${ticket.id}"
        return try {
            val uid = requireUserId()
            val safeTicketId = ticket.id.trim().take(32)
            val safeShareId = ticket.shareId.ifBlank { TicketShareHelper.computeShareId(ticket) }.trim().take(24)
            require(safeTicketId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) { "Invalid ticket ID" }
            require(safeShareId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) { "Invalid share ID" }

            val userTicketRef = db.collection("users").document(uid).collection("tickets").document(safeTicketId)
            val publicDocId = "${safeTicketId}_${safeShareId}"
            val publicTicketRef = db.collection("public_tickets").document(publicDocId)
            docPath = userTicketRef.path

            val safeFromStop = ticket.fromStop.trim().take(80).ifBlank { ticket.fromCode }
            val safeToStop = ticket.toStop.trim().take(80).ifBlank { ticket.toCode }
            val safeFromCode = ticket.fromCode.trim().take(16).ifBlank { "STOP" }
            val safeToCode = ticket.toCode.trim().take(16).ifBlank { "STOP" }
            val safePayMethod = ticket.paymentMethod.name.takeIf { it in setOf("UPI", "BARTER") } ?: "UPI"
            val safeIssuedAtMs = if (ticket.issuedAtMs > 0L) ticket.issuedAtMs else System.currentTimeMillis()
            val statusStr = if (ticket.isActive) "ACTIVE" else "USED"

            val userPayload = mapOf(
                "userId" to uid,
                "ticketId" to safeTicketId,
                "shareId" to safeShareId,
                "fromStop" to safeFromStop,
                "fromCode" to safeFromCode,
                "toStop" to safeToStop,
                "toCode" to safeToCode,
                "passengers" to ticket.passengers.coerceIn(1, 6),
                "stopCount" to ticket.stopCount.coerceIn(1, 50),
                "baseFareInr" to ticket.baseFareInr.coerceIn(0, 10000),
                "finalFareInr" to ticket.finalFareInr.coerceIn(0, 10000),
                "barterBottlesUsed" to ticket.barterBottlesUsed.coerceIn(0, 200),
                "paymentMethod" to safePayMethod,
                "paymentRef" to ticket.paymentRef.trim().take(40).ifBlank { "LOCAL" },
                "issuedAtLabel" to ticket.issuedAtLabel.trim().take(48).ifBlank { "Now" },
                "issuedAtMs" to safeIssuedAtMs,
                "active" to ticket.isActive,
                "shared" to ticket.isShared,
                "qrPayload" to ticket.qrPayload.trim().take(320),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val publicPayload = mapOf(
                "ownerUid" to uid,
                "ticketId" to safeTicketId,
                "shareId" to safeShareId,
                "fromCode" to safeFromCode,
                "toCode" to safeToCode,
                "status" to statusStr,
                "issuedAtMs" to safeIssuedAtMs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(userTicketRef, userPayload)
            batch.set(publicTicketRef, publicPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTicketStatus(
        ticketId: String,
        shareId: String,
        active: Boolean,
        shared: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tickets/$ticketId"
        return try {
            val uid = requireUserId()
            val safeTicketId = ticketId.trim().take(32)
            val safeShareId = shareId.trim().take(24)
            require(safeTicketId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) { "Invalid ticket ID" }
            require(safeShareId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) { "Invalid share ID" }

            val userTicketRef = db.collection("users").document(uid).collection("tickets").document(safeTicketId)
            val publicTicketRef = db.collection("public_tickets").document("${safeTicketId}_${safeShareId}")
            docPath = userTicketRef.path

            val batch = db.batch()
            batch.update(
                userTicketRef,
                mapOf(
                    "active" to active,
                    "shared" to shared,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                publicTicketRef,
                mapOf(
                    "status" to if (active) "ACTIVE" else "USED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
