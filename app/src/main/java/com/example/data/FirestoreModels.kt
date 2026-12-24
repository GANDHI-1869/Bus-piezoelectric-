package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class SavedAlertDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val severity: String = "INFO",
    val category: String = "System",
    val timestampLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessageDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val modelName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiInsightDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val riskLevel: String = "LOW",
    val summary: String = "",
    val actions: List<String> = emptyList(),
    val energyTip: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BusTicketDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ticketId: String = "",
    val shareId: String = "",
    val fromStop: String = "",
    val fromCode: String = "",
    val toStop: String = "",
    val toCode: String = "",
    val passengers: Int = 1,
    val stopCount: Int = 1,
    val baseFareInr: Int = 0,
    val finalFareInr: Int = 0,
    val barterBottlesUsed: Int = 0,
    val paymentMethod: String = "UPI",
    val paymentRef: String = "",
    val issuedAtLabel: String = "",
    val issuedAtMs: Long = 0L,
    val active: Boolean = true,
    val shared: Boolean = false,
    val qrPayload: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicTicketStatusDoc(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ticketId: String = "",
    val shareId: String = "",
    val fromCode: String = "",
    val toCode: String = "",
    val status: String = "ACTIVE",
    val issuedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
