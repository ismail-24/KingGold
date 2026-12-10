package com.example.data.remote

import androidx.annotation.Keep
import com.example.model.SupportCategory
import com.example.model.SupportMessage
import com.example.model.SupportPriority
import com.example.model.SupportSenderRole
import com.example.model.SupportTicket
import com.example.model.SupportTicketStatus
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class SupportTicketRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val ticketRef: String = "",
    val category: String = SupportCategory.ORDERS_ESCROW.name,
    val priority: String = SupportPriority.NORMAL.name,
    val subject: String = "",
    val description: String = "",
    val relatedOrderId: String? = null,
    val status: String = SupportTicketStatus.OPEN.name,
    val lastMessagePreview: String = "",
    val lastSenderRole: String = SupportSenderRole.CUSTOMER.name,
    val messageCount: Long = 1L,
    val assignedAdminUid: String? = null,
    val resolutionNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(): SupportTicket = SupportTicket(
        id = id,
        userId = userId,
        userEmail = userEmail,
        userName = userName,
        ticketRef = ticketRef,
        category = enumValues<SupportCategory>().firstOrNull { it.name == category }
            ?: SupportCategory.ORDERS_ESCROW,
        priority = enumValues<SupportPriority>().firstOrNull { it.name == priority }
            ?: SupportPriority.NORMAL,
        subject = subject,
        description = description,
        relatedOrderId = relatedOrderId?.takeIf { it.isNotBlank() },
        status = enumValues<SupportTicketStatus>().firstOrNull { it.name == status }
            ?: SupportTicketStatus.OPEN,
        lastMessagePreview = lastMessagePreview,
        lastSenderRole = enumValues<SupportSenderRole>().firstOrNull { it.name == lastSenderRole }
            ?: SupportSenderRole.CUSTOMER,
        messageCount = messageCount.toInt().coerceAtLeast(1),
        assignedAdminUid = assignedAdminUid?.takeIf { it.isNotBlank() },
        resolutionNote = resolutionNote?.takeIf { it.isNotBlank() },
        createdAtMs = createdAt?.toDate()?.time ?: 0L,
        updatedAtMs = updatedAt?.toDate()?.time ?: 0L,
    )

    fun toCreateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to userId,
            "userEmail" to userEmail,
            "userName" to userName,
            "ticketRef" to ticketRef,
            "category" to category,
            "priority" to priority,
            "subject" to subject,
            "description" to description,
            "relatedOrderId" to relatedOrderId?.trim()?.takeIf { it.isNotBlank() },
            "status" to SupportTicketStatus.OPEN.name,
            "lastMessagePreview" to lastMessagePreview,
            "lastSenderRole" to SupportSenderRole.CUSTOMER.name,
            "messageCount" to 1L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class SupportMessageRecord(
    @DocumentId val id: String = "",
    val ticketId: String = "",
    val ticketUserId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderRole: String = SupportSenderRole.CUSTOMER.name,
    val body: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toDomain(): SupportMessage = SupportMessage(
        id = id,
        ticketId = ticketId,
        ticketUserId = ticketUserId,
        senderUid = senderUid,
        senderName = senderName,
        senderRole = enumValues<SupportSenderRole>().firstOrNull { it.name == senderRole }
            ?: SupportSenderRole.CUSTOMER,
        body = body,
        createdAtMs = createdAt?.toDate()?.time ?: 0L,
    )

    fun toCreateMap(): Map<String, Any> = mapOf(
        "ticketId" to ticketId,
        "ticketUserId" to ticketUserId,
        "senderUid" to senderUid,
        "senderName" to senderName,
        "senderRole" to senderRole,
        "body" to body,
        "createdAt" to FieldValue.serverTimestamp(),
    )
}
