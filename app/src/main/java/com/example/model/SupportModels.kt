package com.example.model

enum class SupportCategory(
    val arabicLabel: String,
    val englishLabel: String,
) {
    ORDERS_ESCROW("الطلبات والضمان", "Orders & Escrow"),
    VAULT_WALLET("الخزنة والمحفظة", "Vault & Wallet"),
    SELL_GOLD("بيع الذهب والتقييم", "Sell Gold & Evaluation"),
    KYC_ACCOUNT("التوثيق والحساب", "KYC & Account"),
    INVEST_TRADING("منصة الاستثمار", "Investment Hub"),
    MERCHANT_PARTNER("بوابة التجار", "Merchant Portal"),
    TECHNICAL_APP("مشكلة تقنية", "Technical Issue"),
}

enum class SupportPriority(
    val arabicLabel: String,
    val englishLabel: String,
) {
    LOW("منخفضة", "Low"),
    NORMAL("عادية", "Normal"),
    HIGH("عالية", "High"),
    URGENT("عاجلة", "Urgent"),
}

enum class SupportTicketStatus(
    val arabicLabel: String,
    val englishLabel: String,
) {
    OPEN("مفتوحة", "Open"),
    IN_PROGRESS("قيد المعالجة", "In Progress"),
    RESOLVED("تم الحل", "Resolved"),
    CLOSED("مغلقة", "Closed"),
}

enum class SupportSenderRole(
    val arabicLabel: String,
) {
    CUSTOMER("العميل"),
    AGENT("خدمة العملاء"),
}

data class SupportTicket(
    val id: String,
    val userId: String,
    val userEmail: String = "",
    val userName: String = "",
    val ticketRef: String,
    val category: SupportCategory = SupportCategory.ORDERS_ESCROW,
    val priority: SupportPriority = SupportPriority.NORMAL,
    val subject: String,
    val description: String,
    val relatedOrderId: String? = null,
    val status: SupportTicketStatus = SupportTicketStatus.OPEN,
    val lastMessagePreview: String = "",
    val lastSenderRole: SupportSenderRole = SupportSenderRole.CUSTOMER,
    val messageCount: Int = 1,
    val assignedAdminUid: String? = null,
    val resolutionNote: String? = null,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
)

data class SupportMessage(
    val id: String,
    val ticketId: String,
    val ticketUserId: String,
    val senderUid: String,
    val senderName: String,
    val senderRole: SupportSenderRole,
    val body: String,
    val createdAtMs: Long = 0L,
)

data class SupportFaqItem(
    val category: SupportCategory,
    val question: String,
    val answer: String,
)

object SupportTicketValidator {
    const val MIN_SUBJECT_LEN = 3
    const val MAX_SUBJECT_LEN = 120
    const val MIN_BODY_LEN = 10
    const val MAX_BODY_LEN = 1500
    const val MIN_REPLY_LEN = 1
    const val MAX_REPLY_LEN = 1500
    const val MAX_RELATED_REF_LEN = 64
    const val MAX_RESOLUTION_NOTE_LEN = 500

    fun validateNewTicket(
        subject: String,
        description: String,
        relatedOrderId: String? = null,
    ): String? {
        val cleanSubject = subject.trim()
        val cleanDesc = description.trim()
        val cleanRef = relatedOrderId?.trim().orEmpty()
        return when {
            cleanSubject.length < MIN_SUBJECT_LEN ->
                "يرجى كتابة عنوان واضح للتذكرة ($MIN_SUBJECT_LEN أحرف على الأقل)."
            cleanSubject.length > MAX_SUBJECT_LEN ->
                "عنوان التذكرة يجب ألا يتجاوز $MAX_SUBJECT_LEN حرفاً."
            cleanDesc.length < MIN_BODY_LEN ->
                "يرجى شرح المشكلة أو الاستفسار بتفصيل كافٍ ($MIN_BODY_LEN أحرف على الأقل)."
            cleanDesc.length > MAX_BODY_LEN ->
                "تفاصيل التذكرة يجب ألا تتجاوز $MAX_BODY_LEN حرفاً."
            cleanRef.length > MAX_RELATED_REF_LEN ->
                "رقم المرجع المرتبط طويل جداً (الحد الأقصى $MAX_RELATED_REF_LEN حرفاً)."
            else -> null
        }
    }

    fun validateReply(body: String): String? {
        val clean = body.trim()
        return when {
            clean.length < MIN_REPLY_LEN -> "الرجاء كتابة رسالة قبل الإرسال."
            clean.length > MAX_REPLY_LEN -> "الرسالة يجب ألا تتجاوز $MAX_REPLY_LEN حرفاً."
            else -> null
        }
    }

    fun buildPreview(text: String): String {
        val normalized = text.trim().replace("\n", " ")
        return if (normalized.length <= 280) normalized else normalized.take(277) + "..."
    }

    fun generateTicketRef(nowMs: Long = System.currentTimeMillis()): String {
        val suffix = ((nowMs % 900_000L) + 100_000L)
        return "CS-$suffix"
    }
}
