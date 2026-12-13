package com.example

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.model.GoldPurityOption
import com.example.model.GoldScrapAndPurityEngine
import com.example.model.GoldWeightUnit
import com.example.model.KaratPrice
import com.example.ui.components.GoldCalculatorScreen
import com.example.ui.components.GoldFeedStatus
import com.example.ui.screens.home.AccountScreen
import com.example.ui.screens.sell.SellGoldScreen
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
class GoldScrapAndPurityCalculatorTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val samplePrices = listOf(
        KaratPrice(24, "عيار 24", 6000.0, 0.4),
        KaratPrice(21, "عيار 21", 5250.0, 0.3),
        KaratPrice(18, "عيار 18", 4500.0, 0.2),
        KaratPrice(0, "الجنيه", 42000.0, 0.3),
    )

    @Test
    fun estimateScrapValue_computesNetWeightMeltAndSpreadDeductions() {
        // 12g gross 21K - 2g stone deduction = 10g net -> 8.75g pure 24K
        // Spot 21K = 5250 -> melt = 52,500; 2% spread = 1,050; 25 EGP/g refining = 250 -> total deduction 1,300 -> payout 51,200
        val result = GoldScrapAndPurityEngine.estimateScrapValue(
            inputWeight = 12.0,
            weightUnit = GoldWeightUnit.GRAMS,
            purityOption = GoldPurityOption.KARAT_21,
            stoneDeductionGrams = 2.0,
            dealerSpreadPercent = 2.0,
            refiningFeePerGramEgp = 25.0,
            prices = samplePrices,
            usdToEgpRate = 50.0,
        )

        assertEquals(12.0, result.grossWeightGrams, 0.001)
        assertEquals(10.0, result.netGoldWeightGrams, 0.001)
        assertEquals(8.75, result.pure24kGrams, 0.001)
        assertEquals(8750L, result.pure24kMilligrams)
        assertEquals(1.25, result.alloyMetalsGrams, 0.001)
        assertEquals(52500.0, result.meltSpotValueEgp, 0.01)
        assertEquals(1300.0, result.totalDeductionEgp, 0.01)
        assertEquals(51200.0, result.estimatedScrapPayoutEgp, 0.01)
        assertEquals(1024.0, result.estimatedScrapPayoutUsd, 0.01)
        assertEquals(5120.0, result.effectivePayoutPerGramEgp, 0.01)
    }

    @Test
    fun estimateScrapValue_supportsCustomFinenessWeightUnitsAndSpotOverride() {
        // 1 Gold Pound (8g) of 900‰ fineness, custom 24K spot = 7,000 EGP/g -> spot = 6,300 EGP/g -> 50,400 melt
        val result = GoldScrapAndPurityEngine.estimateScrapValue(
            inputWeight = 1.0,
            weightUnit = GoldWeightUnit.GOLD_POUND,
            purityOption = GoldPurityOption.CUSTOM,
            customFinenessMillesimal = 900.0,
            dealerSpreadPercent = 0.0,
            prices = samplePrices,
            customSpot24kEgp = 7000.0,
            usdToEgpRate = 50.0,
        )

        assertEquals(8.0, result.netGoldWeightGrams, 0.001)
        assertEquals(0.9, result.fineness, 0.0001)
        assertEquals(7.2, result.pure24kGrams, 0.001)
        assertEquals(6300.0, result.spotPerGramForPurityEgp, 0.01)
        assertEquals(50400.0, result.estimatedScrapPayoutEgp, 0.01)
    }

    @Test
    fun analyzePurityAndWeights_computesPureAlloyEquivalenceAndReverseTarget() {
        val breakdown = GoldScrapAndPurityEngine.analyzePurityAndWeights(
            inputWeight = 24.0,
            weightUnit = GoldWeightUnit.GRAMS,
            purityOption = GoldPurityOption.KARAT_18,
            prices = samplePrices,
            usdToEgpRate = 50.0,
        )

        assertEquals(75.0, breakdown.purityPercent, 0.01)
        assertEquals(750.0, breakdown.millesimal, 0.1)
        assertEquals(18.0, breakdown.equivalentKarat, 0.01)
        assertEquals(18.0, breakdown.pureGold24kGrams, 0.001)
        assertEquals(6.0, breakdown.alloyMetalsGrams, 0.001)
        assertEquals(18.0, breakdown.equivalentWeight24kGrams, 0.001)
        assertEquals(20.571, breakdown.equivalentWeight21kGrams, 0.002)
        assertEquals(24.0, breakdown.equivalentWeight18kGrams, 0.001)
        assertEquals(108000.0, breakdown.spotValueEgp, 0.01)

        val required21kFor17_5gPure = GoldScrapAndPurityEngine.requiredWeightForTargetPureGold(
            targetPureGoldGrams = 17.5,
            targetPurityOption = GoldPurityOption.KARAT_21,
        )
        assertEquals(20.0, required21kFor17_5gPure, 0.001)
    }

    @Test
    fun scrapGoldCalculatorCard_updatesPayoutAndBuildsMultiPieceLot() {
        val vm = KingGoldViewModel(autoFetchPrices = false)
        val state = vm.uiState.value.copy(
            prices = samplePrices,
            goldFeedStatus = GoldFeedStatus.Live(
                usdPerOunce = 3732.0,
                usdToEgpRate = 50.0,
                fetchedAtLabel = "02:15 م",
            ),
        )
        var sellTriggered = false

        composeRule.setContent {
            KingGoldTheme {
                GoldCalculatorScreen(
                    uiState = state,
                    onBack = {},
                    onOpenPriceInsight = {},
                    onOpenSellGold = { sellTriggered = true },
                )
            }
        }
        composeRule.waitForIdle()

        // Default scrap card: 10g 21K @ 5250 = 52,500 melt - 2% (1,050) = 51,450.00 ج.م
        composeRule.onNodeWithTag("scrap_result_payout_egp")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals("51,450.00 ج.م")

        // Switch to 18K, 0% spread, 20g -> 20 * 4500 = 90,000.00 ج.م
        composeRule.onNodeWithTag("scrap_purity_18K").performScrollTo().performClick()
        composeRule.onNodeWithTag("scrap_spread_chip_0").performScrollTo().performClick()
        composeRule.onNodeWithTag("scrap_weight_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("scrap_weight_input").performTextInput("20")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("scrap_result_payout_egp")
            .performScrollTo()
            .assertTextEquals("90,000.00 ج.م")

        // Add piece to scrap lot
        composeRule.onNodeWithTag("scrap_lot_piece_title_input").performScrollTo().performTextInput("سوار ذهب قديم")
        composeRule.onNodeWithTag("scrap_add_to_lot_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("scrap_lot_total_payout")
            .performScrollTo()
            .assertTextContains("90,000.00 ج.م", substring = true)

        composeRule.onNodeWithTag("scrap_sell_gold_button").performScrollTo().performClick()
        assertTrue(sellTriggered)
    }

    @Test
    fun purityWeightCalculatorCard_computesPureAndAlloyWeightsAndModeFilterWorks() {
        val vm = KingGoldViewModel(autoFetchPrices = false)
        val state = vm.uiState.value.copy(prices = samplePrices)

        composeRule.setContent {
            KingGoldTheme {
                GoldCalculatorScreen(
                    uiState = state,
                    onBack = {},
                    onOpenPriceInsight = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Switch mode tab specifically to PURITY
        composeRule.onNodeWithTag("calculator_mode_chip_purity").performClick()
        composeRule.waitForIdle()

        // 18K with 20g -> 15.00g pure Au & 5.00g alloy
        composeRule.onNodeWithTag("purity_option_18K").performScrollTo().performClick()
        composeRule.onNodeWithTag("purity_weight_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("purity_weight_input").performTextInput("20")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("purity_pure_grams_text")
            .performScrollTo()
            .assertTextContains("15.00", substring = true)
        composeRule.onNodeWithTag("purity_alloy_grams_text")
            .performScrollTo()
            .assertTextContains("5.00", substring = true)
        composeRule.onNodeWithTag("purity_spot_value_text")
            .performScrollTo()
            .assertTextContains("90,000.00", substring = true)
    }

    @Test
    fun sellGoldScreen_exposesGoldCalculatorEntryPoint() {
        val vm = KingGoldViewModel(autoFetchPrices = false)
        var openedFromSell = false

        composeRule.setContent {
            KingGoldTheme {
                SellGoldScreen(
                    uiState = vm.uiState.value,
                    onSubmitRequest = { _, _, _, _, _, _ -> },
                    onCancelRequest = {},
                    onAcceptOffer = {},
                    onClearMessages = {},
                    onOpenGoldCalculator = { openedFromSell = true },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sell_open_calculator_button").performScrollTo().performClick()
        assertTrue(openedFromSell)
    }

    @Test
    fun accountScreen_exposesGoldCalculatorEntryPoint() {
        val vm = KingGoldViewModel(autoFetchPrices = false)
        var openedFromAccount = false

        composeRule.setContent {
            KingGoldTheme {
                AccountScreen(
                    uiState = vm.uiState.value,
                    onOpenKyc = {},
                    onOpenPriceAlerts = {},
                    onOpenGoldCalculator = { openedFromAccount = true },
                    onSelectPaymentMethod = {},
                    onLogout = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("account_gold_calculator_tile"))
        composeRule.onNodeWithTag("account_gold_calculator_tile").performClick()
        assertTrue(openedFromAccount)
    }
}
