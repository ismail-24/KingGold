package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.model.AlertTradeIntent
import com.example.model.PreciousMetal
import com.example.model.PriceAlertRule
import com.example.notifications.FcmIncomingPriceEvent
import com.example.notifications.GoldPriceNotificationHelper
import com.example.notifications.KingGoldMessagingService
import com.example.ui.screens.price.PriceInsightScreen
import com.example.ui.state.KingGoldViewModel
import com.example.ui.theme.KingGoldTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PreciousMetalsPriceAlertsRobolectricTest {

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
    fun fcmMessagingService_evaluatesMultiMetalBuyAndSellRulesAndPostsNotifications() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(nm)
        nm.cancelAll()

        GoldPriceNotificationHelper.saveAlertRuleCache(
            context = app,
            enabled = false,
            above = false,
            karat = 24,
            thresholdText = "6000",
        )
        GoldPriceNotificationHelper.savePreciousMetalAlertRulesCache(
            context = app,
            rules = listOf(
                PriceAlertRule(
                    id = "silver_buy_1",
                    metal = PreciousMetal.SILVER,
                    intent = AlertTradeIntent.BUY_TARGET,
                    targetPriceEgp = 55.0,
                    enabled = true,
                    repeatAfterRearm = true,
                    note = "سبيكة فضة 100 جم",
                ),
                PriceAlertRule(
                    id = "palladium_sell_1",
                    metal = PreciousMetal.PALLADIUM,
                    intent = AlertTradeIntent.SELL_TARGET,
                    targetPriceEgp = 1700.0,
                    enabled = true,
                    repeatAfterRearm = true,
                ),
            ),
        )

        // Tick 1: Not yet crossed -> no notifications
        val tick1 = KingGoldMessagingService.handleIncomingFcmData(
            context = app,
            data = mapOf(
                "type" to "precious_metals_tick",
                "silverPrice" to "58.20",
                "palladiumPrice" to "1640",
            ),
        )
        assertFalse(tick1)
        assertEquals(0, shadowNm.allNotifications.size)

        // Tick 2: Both Silver (54.5 <= 55.0) and Palladium (1735 >= 1700) cross -> 2 notifications posted
        val tick2 = KingGoldMessagingService.handleIncomingFcmData(
            context = app,
            data = mapOf(
                "type" to "precious_metals_tick",
                "silverPrice" to "54.50",
                "palladiumPrice" to "1735",
            ),
        )
        assertTrue(tick2)
        assertEquals(2, shadowNm.allNotifications.size)

        val titles = shadowNm.allNotifications.map {
            it.extras.getString(Notification.EXTRA_TITLE).orEmpty()
        }
        val bodies = shadowNm.allNotifications.map {
            it.extras.getString(Notification.EXTRA_TEXT).orEmpty()
        }
        assertTrue(titles.any { it.contains("فرصة شراء") && it.contains("فضة") })
        assertTrue(titles.any { it.contains("هدف البيع") && it.contains("بلاديوم") })
        assertTrue(bodies.any { it.contains("54.50") && it.contains("سبيكة فضة 100 جم") })
        assertTrue(bodies.any { it.contains("1,735") })

        // Tick 3: Same prices -> deduplicated, no new triggers
        val tick3 = KingGoldMessagingService.handleIncomingFcmData(
            context = app,
            data = mapOf(
                "type" to "precious_metals_tick",
                "silverPrice" to "54.10",
                "palladiumPrice" to "1740",
            ),
        )
        assertFalse(tick3)

        // Tick 4: Silver rebounds above 55.0 -> re-arms without notifying
        val tick4 = KingGoldMessagingService.handleIncomingFcmData(
            context = app,
            data = mapOf(
                "type" to "precious_metals_tick",
                "silverPrice" to "57.00",
            ),
        )
        assertFalse(tick4)
        val cachedAfterRebound = GoldPriceNotificationHelper.loadPreciousMetalAlertRulesCache(app)
        assertFalse(cachedAfterRebound.first { it.id == "silver_buy_1" }.wasTriggered)

        // Tick 5: Silver dips again -> fires notification cleanly
        val tick5 = KingGoldMessagingService.handleIncomingFcmData(
            context = app,
            data = mapOf(
                "type" to "precious_metals_tick",
                "silverPrice" to "54.80",
            ),
        )
        assertTrue(tick5)
    }

    @Test
    fun priceInsightScreen_createsBuySellPreciousMetalAlertsAndManagesRules() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val vm = KingGoldViewModel(
            currentUserId = "uid_ui_alerts",
            autoFetchPrices = false,
        )
        vm.applyIncomingFcmEvent(
            FcmIncomingPriceEvent(
                price24k = 6200.0,
                price21k = 5425.0,
                price18k = 4650.0,
                silverPrice = 58.0,
                platinumPrice = 1600.0,
                palladiumPrice = 1680.0,
            ),
        )

        composeRule.setContent {
            val state = vm.uiState.collectAsStateWithLifecycle().value
            KingGoldTheme {
                PriceInsightScreen(
                    uiState = state,
                    onSaveAlert = vm::updatePriceAlert,
                    onRefreshPrices = vm::refreshGlobalGoldPrices,
                    onBack = {},
                    onCreateMultiAlert = vm::createPriceAlertRule,
                    onToggleMultiAlert = vm::togglePriceAlertRule,
                    onRearmMultiAlert = vm::rearmPriceAlertRule,
                    onDeleteMultiAlert = vm::deletePriceAlertRule,
                    onCheckAlertsNow = vm::checkPreciousMetalAlertsNow,
                )
            }
        }
        composeRule.waitForIdle()

        // Precious metals board displays live Silver/Platinum/Palladium tiles
        scrollLazyToTag("precious_metals_board_card")
        composeRule.onNodeWithTag("precious_metals_board_card").assertIsDisplayed()
        composeRule.onNodeWithTag("metal_quote_tile_SILVER").assertIsDisplayed()
        composeRule.onNodeWithTag("metal_quote_tile_PLATINUM").assertIsDisplayed()
        composeRule.onNodeWithTag("metal_quote_tile_PALLADIUM").assertIsDisplayed()

        // Invalid blank target blocks submission and displays inline error
        scrollAndClick("alert_metal_chip_SILVER")
        scrollAndClick("alert_intent_BUY_TARGET")
        scrollAndClick("confirm_add_price_alert_button")
        composeRule.onNodeWithTag("multi_alert_target_error", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        assertTrue(vm.uiState.value.priceAlerts.isEmpty())

        // Create Silver BUY_TARGET <= 54.50 EGP/g
        scrollAndInput("multi_alert_target_input", "54.50")
        scrollAndInput("multi_alert_note_input", "شراء فضة 999")
        scrollAndClick("confirm_add_price_alert_button")

        assertEquals(1, vm.uiState.value.priceAlerts.size)
        val silverRule = vm.uiState.value.priceAlerts.first()
        assertEquals(PreciousMetal.SILVER, silverRule.metal)
        assertEquals(AlertTradeIntent.BUY_TARGET, silverRule.intent)
        assertEquals(54.50, silverRule.targetPriceEgp, 0.001)
        scrollLazyToTag("price_alert_item_${silverRule.id}")
        composeRule.onNodeWithTag("price_alert_item_${silverRule.id}")
            .performScrollTo()
            .assertIsDisplayed()

        // Dismiss save confirmation snackbar before interacting with the composer again
        composeRule.mainClock.advanceTimeBy(5_000L)
        composeRule.waitForIdle()

        // Create Gold 24K SELL_TARGET >= 6350 EGP/g
        scrollAndClick("alert_metal_chip_GOLD_24K")
        scrollAndClick("alert_intent_SELL_TARGET")
        scrollAndInput("multi_alert_target_input", "6350")
        scrollAndClick("confirm_add_price_alert_button")

        assertEquals(2, vm.uiState.value.priceAlerts.size)
        val goldRule = vm.uiState.value.priceAlerts.first { it.metal == PreciousMetal.GOLD_24K }
        assertEquals(AlertTradeIntent.SELL_TARGET, goldRule.intent)

        // Trigger Gold sell rule via incoming event and verify triggered history + re-arm button in UI
        vm.applyIncomingFcmEvent(FcmIncomingPriceEvent(price24k = 6400.0))
        composeRule.waitForIdle()

        scrollLazyToTag("triggered_alerts_history_list")
        composeRule.onNodeWithTag("triggered_alerts_history_list")
            .performScrollTo()
            .assertIsDisplayed()
        scrollAndClick("rearm_price_alert_${goldRule.id}")
        assertFalse(vm.uiState.value.priceAlerts.first { it.id == goldRule.id }.wasTriggered)

        // Delete Silver rule from UI
        scrollAndClick("delete_price_alert_${silverRule.id}")
        assertEquals(1, vm.uiState.value.priceAlerts.size)
    }
}
