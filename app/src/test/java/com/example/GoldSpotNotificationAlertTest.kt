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
import com.example.data.GlobalGoldFeedResult
import com.example.data.GlobalGoldQuote
import com.example.data.PreciousMetalsFeedResult
import com.example.data.PreciousMetalsSnapshot
import com.example.model.AlertTradeIntent
import com.example.model.GoldSpotUsdAlertRule
import com.example.model.GoldSpotUsdEvaluator
import com.example.model.InMemoryGoldSpotAlertStore
import com.example.model.PreciousMetal
import com.example.model.PreciousMetalQuote
import com.example.model.PriceAlertRule
import com.example.notifications.FcmIncomingPriceEvent
import com.example.notifications.GoldPriceNotificationHelper
import com.example.notifications.GoldSpotAlertJobService
import com.example.notifications.GoldSpotAlertScheduler
import com.example.notifications.KingGoldMessagingService
import com.example.ui.screens.price.PriceInsightScreen
import com.example.ui.state.KingGoldViewModel
import com.example.ui.theme.KingGoldTheme
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoldSpotNotificationAlertTest {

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

    private fun scrollAndReplaceText(tag: String, text: String) {
        scrollLazyToTag(tag)
        composeRule.onNodeWithTag(tag).performScrollTo()
        composeRule.onNodeWithTag(tag).performTextClearance()
        composeRule.onNodeWithTag(tag).performTextInput(text)
        composeRule.waitForIdle()
    }

    @Test
    fun spotUsdEvaluator_validatesAndEvaluatesAboveBelowWithHysteresis() {
        assertNotNull(GoldSpotUsdEvaluator.validateTargetInput(""))
        assertNotNull(GoldSpotUsdEvaluator.validateTargetInput("100"))
        assertNotNull(GoldSpotUsdEvaluator.validateTargetInput("50000"))
        assertNull(GoldSpotUsdEvaluator.validateTargetInput("2750.50"))

        val aboveRule = GoldSpotUsdAlertRule(
            enabled = true,
            isAbove = true,
            targetUsdPerOz = 2800.0,
            repeatAfterRearm = true,
            wasTriggered = false,
        )
        assertFalse(GoldSpotUsdEvaluator.shouldTrigger(aboveRule, 2795.0))
        val triggered = GoldSpotUsdEvaluator.evaluate(aboveRule, 2810.0, nowMs = 1000L)
        assertTrue(triggered.triggeredNow)
        assertTrue(triggered.updatedRule.wasTriggered)

        // Small dip within 0.2% hysteresis does not re-arm
        val smallDip = GoldSpotUsdEvaluator.evaluate(triggered.updatedRule, 2798.0, nowMs = 2000L)
        assertFalse(smallDip.rearmedNow)
        assertTrue(smallDip.updatedRule.wasTriggered)

        // Larger pullback below 2800 * 0.998 = 2794.4 re-arms cleanly
        val deepPullback = GoldSpotUsdEvaluator.evaluate(triggered.updatedRule, 2785.0, nowMs = 3000L)
        assertTrue(deepPullback.rearmedNow)
        assertFalse(deepPullback.updatedRule.wasTriggered)

        // Re-crossing triggers again
        val secondCross = GoldSpotUsdEvaluator.evaluate(deepPullback.updatedRule, 2805.0, nowMs = 4000L)
        assertTrue(secondCross.triggeredNow)
    }

    @Test
    fun backgroundSpotJob_fetchesSpotAndPostsNotificationsAndUpdatesStatus() = runTest {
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
                    id = "silver_bg_1",
                    metal = PreciousMetal.SILVER,
                    intent = AlertTradeIntent.BUY_TARGET,
                    targetPriceEgp = 56.0,
                    enabled = true,
                ),
            ),
        )
        GoldPriceNotificationHelper.saveGoldSpotUsdAlertRule(
            context = app,
            rule = GoldSpotUsdAlertRule(
                enabled = true,
                isAbove = true,
                targetUsdPerOz = 2820.0,
                repeatAfterRearm = true,
            ),
        )
        GoldPriceNotificationHelper.setBackgroundSpotMonitorEnabled(app, true)
        assertTrue(GoldSpotAlertScheduler.syncScheduleWithPrefs(app))
        assertTrue(GoldSpotAlertScheduler.isScheduled(app))

        val fakeQuote = GlobalGoldQuote(
            usdPerTroyOunce = 2835.40,
            usdToEgpRate = 50.0,
            price24KPerGramEgp = 4558.0,
            price21KPerGramEgp = 3988.25,
            price18KPerGramEgp = 3418.5,
            price24KPerGramUsd = 91.16,
            price21KPerGramUsd = 79.77,
            price18KPerGramUsd = 68.37,
            updatedAtIso = "2026-12-15T01:00:00Z",
        )

        val outcome = GoldSpotAlertJobService.runSpotAlertCheck(
            context = app,
            goldFetcher = { GlobalGoldFeedResult.Success(fakeQuote) },
            metalsFetcher = { quote ->
                PreciousMetalsFeedResult.Success(
                    PreciousMetalsSnapshot(
                        goldQuote = quote!!,
                        metalQuotes = mapOf(
                            PreciousMetal.SILVER to PreciousMetalQuote(
                                metal = PreciousMetal.SILVER,
                                pricePerGramEgp = 54.80,
                                pricePerOunceUsd = 34.10,
                                isLive = true,
                            ),
                        ),
                    ),
                )
            },
            nowMsProvider = { 1_765_000_000_000L },
        )

        assertTrue(outcome.success)
        assertEquals(2835.40, outcome.usdPerTroyOunce ?: 0.0, 0.01)
        assertEquals(2, outcome.notificationsPosted)
        assertEquals(2, shadowNm.allNotifications.size)
        val titles = shadowNm.allNotifications.map {
            it.extras.getString(Notification.EXTRA_TITLE).orEmpty()
        }
        assertTrue(titles.any { it.contains("أونصة الذهب") && it.contains("2,820.00") })
        assertTrue(titles.any { it.contains("فضة") })
        assertEquals(1_765_000_000_000L, GoldPriceNotificationHelper.loadLastBackgroundCheckAtMs(app))
        assertEquals(2835.40, GoldPriceNotificationHelper.loadLastBackgroundSpotUsd(app) ?: 0.0, 0.01)

        // Second check at same price does not duplicate notifications
        nm.cancelAll()
        val secondOutcome = GoldSpotAlertJobService.runSpotAlertCheck(
            context = app,
            goldFetcher = { GlobalGoldFeedResult.Success(fakeQuote) },
            metalsFetcher = { PreciousMetalsFeedResult.Error("skip") },
            nowMsProvider = { 1_765_000_900_000L },
        )
        assertTrue(secondOutcome.success)
        assertEquals(0, secondOutcome.notificationsPosted)
        assertEquals(0, shadowNm.allNotifications.size)
    }

    @Test
    fun fcmSpotUsdPayload_triggersSpotUsdNotificationAndViewModelBanner() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(nm)
        nm.cancelAll()

        GoldPriceNotificationHelper.saveAlertRuleCache(app, enabled = false, above = false, karat = 24, thresholdText = "6000")
        GoldPriceNotificationHelper.savePreciousMetalAlertRulesCache(app, emptyList())
        GoldPriceNotificationHelper.saveGoldSpotUsdAlertRule(
            context = app,
            rule = GoldSpotUsdAlertRule(
                enabled = true,
                isAbove = false,
                targetUsdPerOz = 2680.0,
                repeatAfterRearm = true,
            ),
        )

        val handled = KingGoldMessagingService.handleIncomingFcmData(
            context = app,
            data = mapOf(
                "type" to "spot_usd_alert",
                "usdPerOunce" to "2665.25",
                "price24k" to "4300",
            ),
        )
        assertTrue(handled)
        assertEquals(1, shadowNm.allNotifications.size)
        val body = shadowNm.allNotifications.first().extras.getString(Notification.EXTRA_TEXT).orEmpty()
        assertTrue(body.contains("2,665.25"))
        assertTrue(body.contains("2,680.00"))
    }

    @Test
    fun priceInsightScreen_configuresTriggersAndRearmsSpotUsdThreshold() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val triggeredCallbacks = mutableListOf<Triple<Double, Double, Boolean>>()
        val bgToggleHistory = mutableListOf<Boolean>()

        val vm = KingGoldViewModel(
            currentUserId = "uid_spot_ui",
            autoFetchPrices = false,
            spotAlertStore = InMemoryGoldSpotAlertStore(),
            onGoldSpotUsdThresholdTriggered = { current, target, above ->
                triggeredCallbacks.add(Triple(current, target, above))
            },
            onBackgroundSpotMonitorToggle = { enabled ->
                bgToggleHistory.add(enabled)
            },
        )
        vm.applyIncomingFcmEvent(
            FcmIncomingPriceEvent(
                price24k = 6200.0,
                price21k = 5425.0,
                price18k = 4650.0,
                usdPerOunce = 2740.0,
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
                    onSaveSpotUsdAlert = { enabled, isAbove, targetText, repeat ->
                        vm.saveGoldSpotUsdAlert(enabled, isAbove, targetText, repeat)
                    },
                    onRearmSpotUsdAlert = vm::rearmGoldSpotUsdAlert,
                    onToggleBackgroundSpotMonitor = vm::setBackgroundSpotMonitorEnabled,
                )
            }
        }
        composeRule.waitForIdle()

        // Enable USD/oz spot alert card
        scrollAndClick("spot_usd_alert_enable_switch")
        assertTrue(vm.uiState.value.goldSpotUsdAlertRule.enabled)
        composeRule.mainClock.advanceTimeBy(5_000L)
        composeRule.waitForIdle()

        // Blank/invalid value triggers inline validation error
        scrollAndReplaceText("spot_usd_target_input", "120")
        scrollAndClick("spot_usd_save_button")
        scrollLazyToTag("spot_usd_target_input")
        composeRule.onNodeWithTag("spot_usd_target_error", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()

        // Configure valid above threshold 2800 $/oz
        scrollAndClick("spot_usd_direction_above")
        scrollAndReplaceText("spot_usd_target_input", "2800")
        scrollAndClick("spot_usd_save_button")
        composeRule.mainClock.advanceTimeBy(5_000L)
        composeRule.waitForIdle()

        assertEquals(2800.0, vm.uiState.value.goldSpotUsdAlertRule.targetUsdPerOz, 0.01)
        assertTrue(vm.uiState.value.goldSpotUsdAlertRule.isAbove)
        assertTrue(triggeredCallbacks.isEmpty())

        // Incoming spot spike above 2800 triggers callback & UI banner + re-arm button
        vm.applyIncomingFcmEvent(FcmIncomingPriceEvent(usdPerOunce = 2812.50))
        composeRule.waitForIdle()

        assertEquals(1, triggeredCallbacks.size)
        assertEquals(2812.50, triggeredCallbacks.first().first, 0.01)
        assertTrue(vm.uiState.value.goldSpotUsdAlertRule.wasTriggered)

        scrollLazyToTag("spot_usd_triggered_banner")
        composeRule.onNodeWithTag("spot_usd_triggered_banner").performScrollTo().assertIsDisplayed()

        // Click re-arm button in UI
        scrollAndClick("spot_usd_rearm_button")
        assertFalse(vm.uiState.value.goldSpotUsdAlertRule.wasTriggered)

        // Toggle background monitor off and back on
        scrollAndClick("spot_background_monitor_switch")
        assertFalse(vm.uiState.value.backgroundSpotMonitorEnabled)
        assertFalse(bgToggleHistory.last())
    }
}
