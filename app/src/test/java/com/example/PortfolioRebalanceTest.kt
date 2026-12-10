package com.example

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.data.InMemoryInvestmentStore
import com.example.data.InvestmentAccountCodec
import com.example.data.InvestmentAccountingEngine
import com.example.data.PortfolioRebalanceEngine
import com.example.data.SimulatedMarketDataProvider
import com.example.model.Holding
import com.example.model.InvestmentAccountData
import com.example.model.InvestmentHubTab
import com.example.model.OrderSide
import com.example.model.RebalanceActionType
import com.example.model.RebalancePreset
import com.example.ui.screens.invest.InvestmentHubShell
import com.example.ui.state.InvestmentViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PortfolioRebalanceTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val assets = SimulatedMarketDataProvider.initialAssets()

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

    @Test
    fun rebalanceEngine_computesSellBuyHoldFullExitAndCashDeployment() {
        val comi = assets.first { it.id == "egx_comi" }
        val gold = assets.first { it.id == "kgd_gold_24k" }
        val tbill = assets.first { it.id == "fi_tbill_91" }

        // Create deliberate skewed portfolio:
        // COMI: 100 units @ 86.40 = 8,640 EGP (overweight ~50%)
        // Gold: 2 units @ 1500ish (~3,000 EGP, underweight)
        // T-Bill: 5 units (~4,900 EGP, target 0% -> full exit!)
        val account = InvestmentAccountData(
            virtualCashEgp = 10_000.0,
            holdings = listOf(
                Holding(assetId = comi.id, units = 100.0, averageCostEgp = 80.0),
                Holding(assetId = gold.id, units = 2.0, averageCostEgp = 1450.0),
                Holding(assetId = tbill.id, units = 5.0, averageCostEgp = 970.0),
            ),
            targetAssetAllocations = mapOf(
                comi.id to 20.0,
                gold.id to 80.0,
                tbill.id to 0.0,
            ),
        )
        val summary = InvestmentAccountingEngine.computePortfolioSummary(account, assets)

        // 1) Holdings-only rebalance
        val holdingsOnlyPlan = PortfolioRebalanceEngine.computePlan(
            account = account,
            summary = summary,
            allAssets = assets,
            targetWeightsPct = account.targetAssetAllocations,
            includeAvailableCash = false,
        )
        assertTrue(holdingsOnlyPlan.isTargetSumValid)
        assertEquals(summary.holdingsValueEgp, holdingsOnlyPlan.rebalanceBaseEgp, 0.05)

        val comiItem = holdingsOnlyPlan.items.first { it.asset.id == comi.id }
        val goldItem = holdingsOnlyPlan.items.first { it.asset.id == gold.id }
        val tbillItem = holdingsOnlyPlan.items.first { it.asset.id == tbill.id }

        assertEquals(RebalanceActionType.SELL, comiItem.actionType)
        assertEquals(RebalanceActionType.BUY, goldItem.actionType)
        assertEquals(RebalanceActionType.SELL, tbillItem.actionType)
        assertTrue(tbillItem.isFullExitSell)
        assertEquals(5.0, tbillItem.suggestedUnits, 0.001)

        // 2) Include available cash expands rebalance pool by 10,000 EGP
        val withCashPlan = PortfolioRebalanceEngine.computePlan(
            account = account,
            summary = summary,
            allAssets = assets,
            targetWeightsPct = account.targetAssetAllocations,
            includeAvailableCash = true,
        )
        assertEquals(summary.holdingsValueEgp + 10_000.0, withCashPlan.rebalanceBaseEgp, 0.05)
        assertTrue(withCashPlan.totalBuyEgp > holdingsOnlyPlan.totalBuyEgp)
    }

    @Test
    fun rebalanceEngine_executesSellsBeforeBuysAndRoundTripsSavedTargets() {
        val comi = assets.first { it.id == "egx_comi" }
        val gold = assets.first { it.id == "kgd_gold_24k" }
        val etf = assets.first { it.id == "etf_egx30" }

        // Start with ZERO cash so BUYs MUST depend on SELL proceeds executing first!
        val zeroCashAccount = InvestmentAccountData(
            virtualCashEgp = 0.0,
            holdings = listOf(
                Holding(assetId = comi.id, units = 200.0, averageCostEgp = 80.0),
                Holding(assetId = gold.id, units = 1.0, averageCostEgp = 1480.0),
            ),
            targetAssetAllocations = mapOf(
                comi.id to 40.0,
                gold.id to 40.0,
                etf.id to 20.0,
            ),
        )
        val summary = InvestmentAccountingEngine.computePortfolioSummary(zeroCashAccount, assets)
        val plan = PortfolioRebalanceEngine.computePlan(
            account = zeroCashAccount,
            summary = summary,
            allAssets = assets,
            targetWeightsPct = zeroCashAccount.targetAssetAllocations,
            includeAvailableCash = false,
        )

        val (updatedAccount, execSummary) = PortfolioRebalanceEngine.executeRebalancePlan(
            account = zeroCashAccount,
            plan = plan,
            nowMs = 50_000L,
        )
        assertEquals(0, execSummary.rejectedCount)
        assertTrue(execSummary.completedCount >= 3)
        // First order executed was SELL on COMI
        assertEquals(OrderSide.SELL, execSummary.executedOrders.first().side)
        assertTrue(updatedAccount.holdings.any { it.assetId == etf.id && it.units > 0.0 })

        // Verify drift dropped dramatically after rebalance
        val afterSummary = InvestmentAccountingEngine.computePortfolioSummary(updatedAccount, assets)
        val afterPlan = PortfolioRebalanceEngine.computePlan(
            account = updatedAccount,
            summary = afterSummary,
            allAssets = assets,
            targetWeightsPct = zeroCashAccount.targetAssetAllocations,
            includeAvailableCash = false,
        )
        assertTrue(afterPlan.maxAbsDriftPct < plan.maxAbsDriftPct)
        assertTrue(afterPlan.maxAbsDriftPct < 2.0)

        // Verify targetAssetAllocations round-trips cleanly in JSON codec
        val encoded = InvestmentAccountCodec.encode(zeroCashAccount)
        val decoded = InvestmentAccountCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(zeroCashAccount.targetAssetAllocations, decoded!!.targetAssetAllocations)
    }

    @Test
    fun normalizeTargets_scalesArbitraryPositiveWeightsTo100() {
        val raw = mapOf("a" to 30.0, "b" to 30.0, "c" to 60.0)
        val normalized = PortfolioRebalanceEngine.normalizeTargetsTo100(raw)
        assertEquals(100.0, normalized.values.sum(), 0.1)
        assertEquals(25.0, normalized["a"]!!, 0.1)
        assertEquals(25.0, normalized["b"]!!, 0.1)
        assertEquals(50.0, normalized["c"]!!, 0.1)
    }

    @Test
    fun portfolioRebalanceUi_editsTargetsNormalizesOpensPrefilledTicketAndExecutesAll() {
        val investVm = InvestmentViewModel(
            userId = "rebalance_ui_user",
            store = InMemoryInvestmentStore(),
            enableMarketTicker = false,
            autoFetchNews = false,
        )

        composeRule.setContent {
            InvestmentHubShell(
                investmentViewModel = investVm,
                initialTab = InvestmentHubTab.PORTFOLIO,
                onExitToKingGold = {},
            )
        }
        composeRule.waitForIdle()

        // 1) Open Rebalance from Portfolio section
        scrollAndClick("invest_open_rebalance_btn")
        composeRule.onNodeWithTag("invest_rebalance_summary_card").assertIsDisplayed()

        // 2) Increase egx_comi by +5% -> total becomes 105%, execute-all button disables, Normalize button appears
        scrollAndClick("invest_rebalance_inc_egx_comi")
        scrollLazyToTag("invest_rebalance_normalize_btn")
        composeRule.onNodeWithTag("invest_rebalance_normalize_btn").assertIsDisplayed()
        scrollLazyToTag("invest_rebalance_execute_all_btn")
        composeRule.onNodeWithTag("invest_rebalance_execute_all_btn").assertIsNotEnabled()

        // 3) Auto-normalize back to 100% -> Gold-Anchor preset -> Save targets
        scrollAndClick("invest_rebalance_normalize_btn")
        scrollAndClick("invest_rebalance_preset_${RebalancePreset.GOLD_ANCHOR.name}")
        composeRule.onNodeWithTag("invest_rebalance_save_targets_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(35.0, investVm.uiState.value.accountData.targetAssetAllocations["kgd_gold_24k"] ?: 0.0, 0.1)

        // 4) Open prefilled single trade ticket for an actionable leg and verify Back returns to Rebalance
        val actionableAsset = investVm.uiState.value.rebalancePlan.items.first {
            it.actionType != RebalanceActionType.HOLD
        }.asset
        scrollAndClick("invest_rebalance_trade_btn_${actionableAsset.id}")
        scrollLazyToTag("invest_review_order_btn")
        composeRule.onNodeWithTag("invest_review_order_btn").assertIsDisplayed()

        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("invest_rebalance_summary_card").assertIsDisplayed()

        // 5) Toggle Deploy Cash & execute all Rebalance trades
        scrollAndClick("invest_rebalance_include_cash_switch")
        assertTrue(investVm.uiState.value.rebalanceIncludeCash)
        scrollAndClick("invest_rebalance_execute_all_btn")
        composeRule.onNodeWithTag("invest_rebalance_dialog_confirm_btn").performClick()
        composeRule.waitForIdle()

        scrollLazyToTag("invest_rebalance_receipt_banner")
        composeRule.onNodeWithTag("invest_rebalance_receipt_banner").assertIsDisplayed()
        assertFalse(investVm.uiState.value.lastRebalanceSummary?.completedCount == 0)
        assertTrue(investVm.uiState.value.rebalancePlan.maxAbsDriftPct < 3.0)
    }
}
