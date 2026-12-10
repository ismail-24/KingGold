package com.example

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.ui.navigation.KingGoldNavHost
import com.example.ui.navigation.Routes
import com.example.ui.state.KingGoldViewModel
import com.example.ui.theme.KingGoldTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CustomerServiceRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun scrollLazyToTag(tag: String) {
        composeRule.onAllNodes(hasScrollToNodeAction())
            .onFirst()
            .performScrollToNode(hasTestTag(tag))
        composeRule.waitForIdle()
    }

    private fun scrollAndClick(tag: String) {
        scrollLazyToTag(tag)
        composeRule.onNodeWithTag(tag).performScrollTo()
        composeRule.onNodeWithTag(tag).performClick()
        composeRule.waitForIdle()
    }

    private fun scrollAndInput(tag: String, text: String) {
        scrollLazyToTag(tag)
        composeRule.onNodeWithTag(tag).performScrollTo()
        composeRule.onNodeWithTag(tag).performTextInput(text)
        composeRule.waitForIdle()
    }

    @Test
    fun accountToCustomerService_createReplyCloseReopenAndHelpTab() {
        val vm = KingGoldViewModel(
            currentUserId = "uid_cs_test",
            userDisplayName = "عميل اختبار",
            userEmail = "customer@example.com",
            autoFetchPrices = false,
        )
        composeRule.setContent {
            KingGoldTheme {
                KingGoldNavHost(
                    viewModel = vm,
                    onSignOut = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Navigate Account -> Customer Service
        composeRule.onNodeWithTag("tab_account").performClick()
        composeRule.waitForIdle()
        scrollAndClick("account_support_tile")

        // Open new ticket composer and create ticket
        scrollAndClick("support_new_ticket_button")
        scrollAndInput("support_subject_input", "استفسار حول موعد الاستلام")
        scrollAndInput("support_order_ref_input", "KG-20485")
        scrollAndInput("support_description_input", "أرجو تأكيد موعد استلام القطعة من فرع الصاغة.")
        scrollAndClick("support_submit_ticket_button")

        assertEquals(1, vm.uiState.value.supportTickets.size)
        val createdTicket = vm.uiState.value.supportTickets.single()
        assertEquals("KG-20485", createdTicket.relatedOrderId)
        assertTrue(composeRule.onAllNodesWithText("استفسار حول موعد الاستلام").fetchSemanticsNodes().isNotEmpty())

        // Send follow-up reply inside ticket conversation
        scrollAndInput("support_reply_input", "هل يوجد توصيل بديل؟")
        scrollAndClick("support_send_reply_button")
        assertEquals(2, vm.uiState.value.supportTickets.single().messageCount)

        // Close and reopen ticket
        scrollAndClick("support_close_ticket_button")
        composeRule.onNodeWithTag("support_reopen_ticket_button").performScrollTo().assertIsDisplayed()
        scrollAndClick("support_reopen_ticket_button")
        composeRule.onNodeWithTag("support_reply_input").performScrollTo().assertIsDisplayed()

        // Back from conversation to ticket list, then open Help tab
        composeRule.onNodeWithTag("support_back_button").performClick()
        composeRule.waitForIdle()
        scrollAndClick("support_tab_help")
        scrollLazyToTag("support_open_ai_advisor_button")
        composeRule.onNodeWithTag("support_open_ai_advisor_button").assertIsDisplayed()
        scrollAndInput("support_help_search_input", "الضمان")
        composeRule.onAllNodes(hasScrollToNodeAction())
            .onFirst()
            .performScrollToNode(androidx.compose.ui.test.hasText("أدلة الخدمة الذاتية"))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("أدلة الخدمة الذاتية").assertIsDisplayed()
    }

    @Test
    fun orderDetailContactSupport_prefillsRelatedOrderDraft() {
        val vm = KingGoldViewModel(
            currentUserId = "uid_cs_order",
            userDisplayName = "كريم حسن",
            userEmail = "karim@example.com",
            autoFetchPrices = false,
        )
        val sampleOrderId = vm.uiState.value.orders.first().id
        composeRule.setContent {
            KingGoldTheme {
                KingGoldNavHost(
                    viewModel = vm,
                    startDestination = Routes.orderDetail(sampleOrderId),
                    onSignOut = {},
                )
            }
        }
        composeRule.waitForIdle()

        scrollAndClick("order_contact_support_button")

        assertEquals(sampleOrderId, vm.uiState.value.supportDraftOrderId)
        composeRule.onNodeWithTag("support_composer_card").assertIsDisplayed()
        composeRule.onNodeWithTag("support_order_ref_input").performScrollTo()
        assertTrue(composeRule.onAllNodesWithText(sampleOrderId).fetchSemanticsNodes().isNotEmpty())
    }
}
