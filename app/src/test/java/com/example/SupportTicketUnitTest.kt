package com.example

import com.example.model.SupportCategory
import com.example.model.SupportPriority
import com.example.model.SupportSenderRole
import com.example.model.SupportTicketStatus
import com.example.model.SupportTicketValidator
import com.example.ui.state.KingGoldViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SupportTicketUnitTest {

    @Test
    fun validator_enforcesSubjectDescriptionAndOrderRefBounds() {
        assertNotNull(SupportTicketValidator.validateNewTicket("ab", "تفاصيل كافية للمشكلة", null))
        assertNotNull(SupportTicketValidator.validateNewTicket("عنوان صحيح", "قصير", null))
        assertNotNull(
            SupportTicketValidator.validateNewTicket(
                subject = "عنوان صحيح",
                description = "تفاصيل كافية للمشكلة",
                relatedOrderId = "X".repeat(65),
            ),
        )
        assertNull(
            SupportTicketValidator.validateNewTicket(
                subject = "تأخر تسليم الطلب",
                description = "لم أتمكن من استلام السبيكة في الموعد المحدد وأرجو المتابعة.",
                relatedOrderId = "KG-20485",
            ),
        )
        assertNotNull(SupportTicketValidator.validateReply("   "))
        assertNull(SupportTicketValidator.validateReply("شكراً لسرعة الرد"))
    }

    @Test
    fun viewModel_customerTicketLifecycle_createReplyCloseReopenAndAdminResolve() {
        val customerVm = KingGoldViewModel(
            currentUserId = "uid_customer_1",
            userDisplayName = "سارة محمد",
            userEmail = "sara@example.com",
            autoFetchPrices = false,
        )

        // Invalid input blocked
        customerVm.createSupportTicket(
            category = SupportCategory.ORDERS_ESCROW,
            priority = SupportPriority.HIGH,
            subject = "رد",
            description = "قصير",
        )
        assertTrue(customerVm.uiState.value.supportTickets.isEmpty())
        assertNotNull(customerVm.uiState.value.actionErrorMessage)

        // Create valid ticket
        customerVm.createSupportTicket(
            category = SupportCategory.ORDERS_ESCROW,
            priority = SupportPriority.HIGH,
            subject = "استفسار حول تسليم الطلب",
            description = "لم يتم تأكيد جاهزية الاستلام من المحل حتى الآن.",
            relatedOrderId = "KG-20485",
        )
        val created = customerVm.uiState.value.supportTickets.single()
        assertEquals(SupportTicketStatus.OPEN, created.status)
        assertEquals("KG-20485", created.relatedOrderId)
        assertEquals(1, customerVm.uiState.value.openSupportTicketCount)
        assertEquals(1, customerVm.uiState.value.selectedTicketMessages.size)

        // Customer sends follow-up reply
        customerVm.sendSupportReply(created, "هل يمكن تعديل الموعد إلى الخامسة مساءً؟")
        val afterReply = customerVm.uiState.value.supportTickets.single()
        assertEquals(2, afterReply.messageCount)
        assertEquals(SupportSenderRole.CUSTOMER, afterReply.lastSenderRole)
        assertEquals(2, customerVm.uiState.value.selectedTicketMessages.size)

        // Close ticket blocks further replies
        customerVm.closeOrReopenSupportTicket(afterReply, reopen = false)
        val closed = customerVm.uiState.value.supportTickets.single()
        assertEquals(SupportTicketStatus.CLOSED, closed.status)
        assertEquals(0, customerVm.uiState.value.openSupportTicketCount)

        customerVm.sendSupportReply(closed, "محاولة رد بعد الإغلاق")
        assertNotNull(customerVm.uiState.value.actionErrorMessage)
        assertEquals(2, customerVm.uiState.value.selectedTicketMessages.size)

        // Reopen restores OPEN
        customerVm.closeOrReopenSupportTicket(closed, reopen = true)
        assertEquals(SupportTicketStatus.OPEN, customerVm.uiState.value.supportTickets.single().status)

        // Non-admin blocked from admin response
        customerVm.adminRespondSupportTicket(
            ticket = customerVm.uiState.value.supportTickets.single(),
            replyBody = "رد غير مصرح",
            nextStatus = SupportTicketStatus.RESOLVED,
            resolutionNote = "اختبار",
        )
        assertEquals(SupportTicketStatus.OPEN, customerVm.uiState.value.supportTickets.single().status)

        // Admin triage flow
        val adminVm = KingGoldViewModel(
            currentUserId = "uid_admin",
            userDisplayName = "الإدارة",
            userEmail = KingGoldViewModel.ADMIN_EMAIL,
            autoFetchPrices = false,
        )
        adminVm.createSupportTicket(
            category = SupportCategory.VAULT_WALLET,
            priority = SupportPriority.URGENT,
            subject = "مراجعة طلب إيداع نقدي",
            description = "تم تحويل المبلغ عبر إنستاباي وأرجو مراجعة الطلب.",
        )
        val adminTicket = adminVm.uiState.value.allSupportTicketsAdmin.single()
        adminVm.adminRespondSupportTicket(
            ticket = adminTicket,
            replyBody = "تم اعتماد طلب الإيداع وإضافة الرصيد لمحفظتك.",
            nextStatus = SupportTicketStatus.RESOLVED,
            resolutionNote = "تم التحقق من التحويل البنكي واعتماده.",
        )
        val resolved = adminVm.uiState.value.allSupportTicketsAdmin.single()
        assertEquals(SupportTicketStatus.RESOLVED, resolved.status)
        assertEquals(SupportSenderRole.AGENT, resolved.lastSenderRole)
        assertEquals("تم التحقق من التحويل البنكي واعتماده.", resolved.resolutionNote)
        assertEquals(2, resolved.messageCount)
    }
}
