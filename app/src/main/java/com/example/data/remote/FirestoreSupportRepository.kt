package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.model.SupportCategory
import com.example.model.SupportMessage
import com.example.model.SupportPriority
import com.example.model.SupportSenderRole
import com.example.model.SupportTicket
import com.example.model.SupportTicketStatus
import com.example.model.SupportTicketValidator
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreSupportRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول أولاً قبل التواصل مع خدمة العملاء.")

    private fun ticketsCollection() = db.collection("support_tickets")

    private fun messagesCollection(ticketId: String) =
        ticketsCollection().document(ticketId).collection("messages")

    private fun <T> wrapQueryFlow(
        path: String,
        op: OperationType = OperationType.LIST,
        source: () -> Flow<T>,
    ): Flow<T> = flow {
        emitAll(
            source().catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val toLog = fsErr ?: (error as? Exception)
                if (toLog != null && auth.currentUser != null) {
                    handleFirestoreError(toLog, op, path)
                }
                throw (fsErr ?: error)
            },
        )
    }

    fun observeUserTickets(uid: String): Flow<List<SupportTicket>> =
        wrapQueryFlow("support_tickets?userId=$uid") {
            ticketsCollection()
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        SupportTicketRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        .map { it.toDomain() }
                }
        }

    fun observeAllTicketsAdmin(): Flow<List<SupportTicket>> =
        wrapQueryFlow("support_tickets") {
            ticketsCollection()
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        SupportTicketRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareBy<SupportTicketRecord> {
                            when (it.status) {
                                SupportTicketStatus.OPEN.name -> 0
                                SupportTicketStatus.IN_PROGRESS.name -> 1
                                SupportTicketStatus.RESOLVED.name -> 2
                                else -> 3
                            }
                        }.thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) },
                    ).map { it.toDomain() }
                }
        }

    fun observeTicketMessages(
        ticketId: String,
        ticketUserId: String,
    ): Flow<List<SupportMessage>> =
        wrapQueryFlow("support_tickets/$ticketId/messages?ticketUserId=$ticketUserId") {
            messagesCollection(ticketId)
                .whereEqualTo("ticketUserId", ticketUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        SupportMessageRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                        .map { it.toDomain() }
                }
        }

    suspend fun createTicket(
        category: SupportCategory,
        priority: SupportPriority,
        subject: String,
        description: String,
        relatedOrderId: String?,
        senderName: String,
        senderEmail: String,
    ): Result<SupportTicket> {
        val cleanSubject = subject.trim()
        val cleanDescription = description.trim()
        val cleanRelatedRef = relatedOrderId?.trim()?.takeIf { it.isNotBlank() }
        SupportTicketValidator.validateNewTicket(
            subject = cleanSubject,
            description = cleanDescription,
            relatedOrderId = cleanRelatedRef,
        )?.let { return Result.failure(IllegalArgumentException(it)) }

        val uid = try {
            requireUserId()
        } catch (e: IllegalStateException) {
            return Result.failure(e)
        }
        val cleanSenderName = senderName.trim()
            .ifBlank { auth.currentUser?.displayName?.trim().orEmpty() }
            .ifBlank { "عميل King Gold" }
            .take(120)
        val cleanEmail = senderEmail.trim()
            .ifBlank { auth.currentUser?.email?.trim().orEmpty() }
            .take(160)

        val nowMs = System.currentTimeMillis()
        val ticketRefCode = SupportTicketValidator.generateTicketRef(nowMs)
        val ticketDocRef = ticketsCollection().document()
        val msgDocRef = messagesCollection(ticketDocRef.id).document()
        val preview = SupportTicketValidator.buildPreview(cleanDescription)

        val ticketRecord = SupportTicketRecord(
            id = ticketDocRef.id,
            userId = uid,
            userEmail = cleanEmail,
            userName = cleanSenderName,
            ticketRef = ticketRefCode,
            category = category.name,
            priority = priority.name,
            subject = cleanSubject,
            description = cleanDescription,
            relatedOrderId = cleanRelatedRef,
            status = SupportTicketStatus.OPEN.name,
            lastMessagePreview = preview,
            lastSenderRole = SupportSenderRole.CUSTOMER.name,
            messageCount = 1L,
        )
        val msgRecord = SupportMessageRecord(
            id = msgDocRef.id,
            ticketId = ticketDocRef.id,
            ticketUserId = uid,
            senderUid = uid,
            senderName = cleanSenderName,
            senderRole = SupportSenderRole.CUSTOMER.name,
            body = cleanDescription,
        )

        return try {
            db.runBatch { batch ->
                batch.set(ticketDocRef, ticketRecord.toCreateMap())
                batch.set(msgDocRef, msgRecord.toCreateMap())
            }.await()
            Result.success(
                ticketRecord.toDomain().copy(
                    createdAtMs = nowMs,
                    updatedAtMs = nowMs,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "support_tickets/${ticketDocRef.id}")
            Result.failure(e)
        }
    }

    suspend fun sendCustomerReply(
        ticket: SupportTicket,
        body: String,
        senderName: String,
    ): Result<Unit> {
        val cleanBody = body.trim()
        SupportTicketValidator.validateReply(cleanBody)?.let {
            return Result.failure(IllegalArgumentException(it))
        }
        val uid = try {
            requireUserId()
        } catch (e: IllegalStateException) {
            return Result.failure(e)
        }
        if (ticket.status == SupportTicketStatus.CLOSED) {
            return Result.failure(
                IllegalStateException("هذه التذكرة مغلقة. أعد فتحها أولاً لإرسال رد جديد."),
            )
        }
        val cleanSenderName = senderName.trim()
            .ifBlank { auth.currentUser?.displayName?.trim().orEmpty() }
            .ifBlank { ticket.userName.ifBlank { "عميل King Gold" } }
            .take(120)

        val ticketDocRef = ticketsCollection().document(ticket.id)
        val msgDocRef = messagesCollection(ticket.id).document()
        val msgMap = SupportMessageRecord(
            id = msgDocRef.id,
            ticketId = ticket.id,
            ticketUserId = ticket.userId,
            senderUid = uid,
            senderName = cleanSenderName,
            senderRole = SupportSenderRole.CUSTOMER.name,
            body = cleanBody,
        ).toCreateMap()
        val preview = SupportTicketValidator.buildPreview(cleanBody)

        return try {
            db.runTransaction { tx ->
                val snap = tx.get(ticketDocRef)
                if (!snap.exists()) {
                    throw IllegalStateException("التذكرة غير موجودة.")
                }
                val currentStatus = snap.getString("status") ?: SupportTicketStatus.OPEN.name
                if (currentStatus == SupportTicketStatus.CLOSED.name) {
                    throw IllegalStateException("هذه التذكرة مغلقة حالياً.")
                }
                val currentCount = (snap.getLong("messageCount") ?: ticket.messageCount.toLong())
                    .coerceAtLeast(1L)
                val nextStatus = if (currentStatus == SupportTicketStatus.OPEN.name) {
                    SupportTicketStatus.OPEN.name
                } else {
                    SupportTicketStatus.IN_PROGRESS.name
                }
                tx.update(
                    ticketDocRef,
                    mapOf(
                        "status" to nextStatus,
                        "lastMessagePreview" to preview,
                        "lastSenderRole" to SupportSenderRole.CUSTOMER.name,
                        "messageCount" to (currentCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                tx.set(msgDocRef, msgMap)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "support_tickets/${ticket.id}/messages")
            Result.failure(e)
        }
    }

    suspend fun updateTicketStatusByCustomer(
        ticketId: String,
        nextStatus: SupportTicketStatus,
    ): Result<Unit> {
        if (nextStatus != SupportTicketStatus.CLOSED && nextStatus != SupportTicketStatus.OPEN) {
            return Result.failure(IllegalArgumentException("حالة غير مسموح بتعيينها من حساب العميل."))
        }
        try {
            requireUserId()
        } catch (e: IllegalStateException) {
            return Result.failure(e)
        }
        val path = "support_tickets/$ticketId"
        return try {
            ticketsCollection().document(ticketId)
                .update(
                    mapOf(
                        "status" to nextStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminRespondAndOrUpdateTicket(
        ticket: SupportTicket,
        replyBody: String?,
        nextStatus: SupportTicketStatus,
        resolutionNote: String?,
        agentName: String = "خدمة عملاء King Gold",
    ): Result<Unit> {
        val cleanReply = replyBody?.trim()?.takeIf { it.isNotBlank() }
        if (cleanReply != null) {
            SupportTicketValidator.validateReply(cleanReply)?.let {
                return Result.failure(IllegalArgumentException(it))
            }
        }
        val cleanNote = resolutionNote?.trim()?.take(SupportTicketValidator.MAX_RESOLUTION_NOTE_LEN)
        val uid = try {
            requireUserId()
        } catch (e: IllegalStateException) {
            return Result.failure(e)
        }
        val cleanAgentName = agentName.trim().ifBlank { "خدمة عملاء King Gold" }.take(120)

        val ticketDocRef = ticketsCollection().document(ticket.id)
        val msgDocRef = if (cleanReply != null) messagesCollection(ticket.id).document() else null
        val auditDocRef = db.collection("audit_logs").document()

        return try {
            db.runTransaction { tx ->
                val snap = tx.get(ticketDocRef)
                if (!snap.exists()) {
                    throw IllegalStateException("التذكرة غير موجودة.")
                }
                val currentCount = (snap.getLong("messageCount") ?: ticket.messageCount.toLong())
                    .coerceAtLeast(1L)

                val updates = mutableMapOf<String, Any>(
                    "status" to nextStatus.name,
                    "assignedAdminUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (!cleanNote.isNullOrBlank()) {
                    updates["resolutionNote"] = cleanNote
                }
                if (cleanReply != null && msgDocRef != null) {
                    updates["lastMessagePreview"] = SupportTicketValidator.buildPreview(cleanReply)
                    updates["lastSenderRole"] = SupportSenderRole.AGENT.name
                    updates["messageCount"] = currentCount + 1L
                    val msgMap = SupportMessageRecord(
                        id = msgDocRef.id,
                        ticketId = ticket.id,
                        ticketUserId = ticket.userId,
                        senderUid = uid,
                        senderName = cleanAgentName,
                        senderRole = SupportSenderRole.AGENT.name,
                        body = cleanReply,
                    ).toCreateMap()
                    tx.set(msgDocRef, msgMap)
                }
                tx.update(ticketDocRef, updates)
                tx.set(
                    auditDocRef,
                    mapOf(
                        "actorUid" to uid,
                        "actorRole" to "ADMIN",
                        "action" to "SUPPORT_TICKET_TRIAGED",
                        "targetPath" to "support_tickets/${ticket.id}",
                        "details" to "status=${nextStatus.name}, reply=${cleanReply != null}",
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "support_tickets/${ticket.id}")
            Result.failure(e)
        }
    }
}
