package com.example

import com.example.model.AlertTradeIntent
import com.example.model.PreciousMetal
import com.example.model.PriceAlertEvaluator
import com.example.model.PriceAlertRule
import com.example.notifications.FcmIncomingPriceEvent
import com.example.notifications.FcmRegistrationManager
import com.example.ui.state.KingGoldViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceAlertEngineUnitTest {

    @Test
    fun evaluator_validatesTargetAndEvaluatesBuySellAndRearmConditions() {
        assertNotNull(PriceAlertEvaluator.validateRuleInput(""))
        assertNotNull(PriceAlertEvaluator.validateRuleInput("0"))
        assertNotNull(PriceAlertEvaluator.validateRuleInput("-50"))
        assertNotNull(PriceAlertEvaluator.validateRuleInput("100", note = "x".repeat(141)))
        assertNull(PriceAlertEvaluator.validateRuleInput("54.75", note = "شراء فضة"))

        val silverBuyRule = PriceAlertRule(
            id = "r_buy",
            metal = PreciousMetal.SILVER,
            intent = AlertTradeIntent.BUY_TARGET,
            targetPriceEgp = 55.0,
            enabled = true,
            repeatAfterRearm = true,
            wasTriggered = false,
        )
        assertFalse(PriceAlertEvaluator.shouldTrigger(silverBuyRule, currentPriceEgp = 56.2))
        assertTrue(PriceAlertEvaluator.shouldTrigger(silverBuyRule, currentPriceEgp = 55.0))
        assertTrue(PriceAlertEvaluator.shouldTrigger(silverBuyRule, currentPriceEgp = 53.5))

        val triggeredBuy = silverBuyRule.copy(wasTriggered = true)
        assertFalse(PriceAlertEvaluator.shouldTrigger(triggeredBuy, currentPriceEgp = 52.0))
        assertFalse(PriceAlertEvaluator.shouldRearm(triggeredBuy, currentPriceEgp = 54.5))
        assertTrue(PriceAlertEvaluator.shouldRearm(triggeredBuy, currentPriceEgp = 56.0))

        val goldSellRule = PriceAlertRule(
            id = "r_sell",
            metal = PreciousMetal.GOLD_24K,
            intent = AlertTradeIntent.SELL_TARGET,
            targetPriceEgp = 6400.0,
            enabled = true,
            repeatAfterRearm = true,
            wasTriggered = false,
        )
        assertFalse(PriceAlertEvaluator.shouldTrigger(goldSellRule, currentPriceEgp = 6399.0))
        assertTrue(PriceAlertEvaluator.shouldTrigger(goldSellRule, currentPriceEgp = 6400.0))
        assertTrue(PriceAlertEvaluator.shouldTrigger(goldSellRule, currentPriceEgp = 6510.0))

        val triggeredSell = goldSellRule.copy(wasTriggered = true)
        assertFalse(PriceAlertEvaluator.shouldRearm(triggeredSell, currentPriceEgp = 6450.0))
        assertTrue(PriceAlertEvaluator.shouldRearm(triggeredSell, currentPriceEgp = 6350.0))
    }

    @Test
    fun viewModel_createsEvaluatesRearmsAndDeletesBuySellAlertsAcrossMetals() {
        val firedEvents = mutableListOf<Pair<PriceAlertRule, Double>>()
        val vm = KingGoldViewModel(
            currentUserId = "uid_alerts_test",
            autoFetchPrices = false,
            onMultiMetalAlertTriggered = { rule, price -> firedEvents.add(rule to price) },
        )

        // Create Silver Buy <= 55.0, Platinum Sell >= 1650.0, Gold 24K Buy <= 6100.0
        vm.createPriceAlertRule(
            metal = PreciousMetal.SILVER,
            intent = AlertTradeIntent.BUY_TARGET,
            targetPriceText = "55.0",
            note = "شراء فضة",
        )
        vm.createPriceAlertRule(
            metal = PreciousMetal.PLATINUM,
            intent = AlertTradeIntent.SELL_TARGET,
            targetPriceText = "1650",
            note = "بيع بلاتين",
        )
        vm.createPriceAlertRule(
            metal = PreciousMetal.GOLD_24K,
            intent = AlertTradeIntent.BUY_TARGET,
            targetPriceText = "6100",
        )

        assertEquals(3, vm.uiState.value.priceAlerts.size)
        assertTrue(firedEvents.isEmpty())

        // Tick 1: Silver at 58, Platinum at 1610, Gold 24K at 6220 -> nothing crosses
        vm.applyIncomingFcmEvent(
            FcmIncomingPriceEvent(
                price24k = 6220.0,
                price21k = 5442.5,
                price18k = 4665.0,
                silverPrice = 58.0,
                platinumPrice = 1610.0,
                palladiumPrice = 1580.0,
            ),
        )
        assertTrue(firedEvents.isEmpty())
        assertEquals(58.0, vm.uiState.value.metalPrice(PreciousMetal.SILVER), 0.01)
        assertEquals(1610.0, vm.uiState.value.metalPrice(PreciousMetal.PLATINUM), 0.01)

        // Tick 2: Silver drops to 54.25 (triggers BUY), Platinum jumps to 1685 (triggers SELL)
        vm.applyIncomingFcmEvent(
            FcmIncomingPriceEvent(
                silverPrice = 54.25,
                platinumPrice = 1685.0,
            ),
        )
        assertEquals(2, firedEvents.size)
        assertEquals(2, vm.uiState.value.triggeredAlertHistory.size)
        val silverRuleAfter = vm.uiState.value.priceAlerts.first { it.metal == PreciousMetal.SILVER }
        val platinumRuleAfter = vm.uiState.value.priceAlerts.first { it.metal == PreciousMetal.PLATINUM }
        assertTrue(silverRuleAfter.wasTriggered)
        assertTrue(platinumRuleAfter.wasTriggered)

        // Tick 3: Same prices again -> no duplicate alert
        vm.applyIncomingFcmEvent(
            FcmIncomingPriceEvent(
                silverPrice = 54.0,
                platinumPrice = 1690.0,
            ),
        )
        assertEquals(2, firedEvents.size)

        // Tick 4: Silver rebounds to 56.5 -> re-arms automatically
        vm.applyIncomingFcmEvent(
            FcmIncomingPriceEvent(
                silverPrice = 56.5,
            ),
        )
        val rearmedSilver = vm.uiState.value.priceAlerts.first { it.metal == PreciousMetal.SILVER }
        assertFalse(rearmedSilver.wasTriggered)

        // Tick 5: Silver dips back to 54.8 -> triggers again after re-arm!
        vm.applyIncomingFcmEvent(
            FcmIncomingPriceEvent(
                silverPrice = 54.8,
            ),
        )
        assertEquals(3, firedEvents.size)
        assertEquals(3, vm.uiState.value.triggeredAlertHistory.size)

        // Manual re-arm, pause, and delete
        vm.rearmPriceAlertRule(platinumRuleAfter)
        assertFalse(vm.uiState.value.priceAlerts.first { it.id == platinumRuleAfter.id }.wasTriggered)

        vm.togglePriceAlertRule(platinumRuleAfter, enabled = false)
        assertFalse(vm.uiState.value.priceAlerts.first { it.id == platinumRuleAfter.id }.enabled)
        assertEquals(2, vm.uiState.value.activePriceAlertCount)

        vm.deletePriceAlertRule(silverRuleAfter.id)
        assertEquals(2, vm.uiState.value.priceAlerts.size)
    }

    @Test
    fun fcmTopics_includePreciousMetalsTopicsForEnabledRulesOnly() {
        val rules = listOf(
            PriceAlertRule(
                id = "a1",
                metal = PreciousMetal.SILVER,
                intent = AlertTradeIntent.BUY_TARGET,
                targetPriceEgp = 54.0,
                enabled = true,
            ),
            PriceAlertRule(
                id = "a2",
                metal = PreciousMetal.PLATINUM,
                intent = AlertTradeIntent.SELL_TARGET,
                targetPriceEgp = 1700.0,
                enabled = true,
            ),
            PriceAlertRule(
                id = "a3",
                metal = PreciousMetal.PALLADIUM,
                intent = AlertTradeIntent.BUY_TARGET,
                targetPriceEgp = 1500.0,
                enabled = false,
            ),
        )
        val topics = FcmRegistrationManager.activeTopicsForRules(
            rules = rules,
            legacyEnabled = false,
            legacyKarat = 24,
            legacyAbove = false,
        )
        assertTrue(FcmRegistrationManager.TOPIC_PRECIOUS_METALS_ALL in topics)
        assertTrue(FcmRegistrationManager.TOPIC_SILVER_ALERTS in topics)
        assertTrue(FcmRegistrationManager.TOPIC_PLATINUM_ALERTS in topics)
        assertTrue(FcmRegistrationManager.TOPIC_PRICE_DIRECTION_ABOVE in topics)
        assertTrue(FcmRegistrationManager.TOPIC_PRICE_DIRECTION_BELOW in topics)
        assertFalse(FcmRegistrationManager.TOPIC_PALLADIUM_ALERTS in topics)
    }
}
