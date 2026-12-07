package com.example

import com.example.data.FinancialMarketNewsParser
import com.example.data.InvestmentAccountingEngine
import com.example.data.OrderValidationResult
import com.example.data.SimulatedMarketDataProvider
import com.example.model.FinancialNewsTopic
import com.example.model.GrowthSimulationInput
import com.example.model.Holding
import com.example.model.InvestmentAccountData
import com.example.model.InvestmentCategory
import com.example.model.InvestmentOrderStatus
import com.example.model.OrderExecutionMode
import com.example.model.OrderInputMode
import com.example.model.OrderSide
import com.example.model.TimeframeRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InvestmentEngineUnitTest {

    private val assets = SimulatedMarketDataProvider.initialAssets()
    private val comiAsset = assets.first { it.id == "egx_comi" }

    @Test
    fun catalog_coversAllFiveCategoriesWithEighteenInstruments() {
        assertEquals(18, assets.size)
        InvestmentCategory.entries.forEach { cat ->
            val count = assets.count { it.category == cat }
            assertTrue("Category $cat should have >= 3 assets", count >= 3)
        }
    }

    @Test
    fun calculateOrderBreakdown_handlesQuantityAndAmountWithMinimumFee() {
        // Quantity mode: 10 units @ 86.40 = 864.00 -> brokerage max(2.0, 1.30) = 2.0, clearing 0.43
        val qtyBreakdown = InvestmentAccountingEngine.calculateOrderBreakdown(
            asset = comiAsset,
            side = OrderSide.BUY,
            inputMode = OrderInputMode.QUANTITY,
            rawValue = 10.0,
        )
        assertNotNull(qtyBreakdown)
        qtyBreakdown!!
        assertEquals(10.0, qtyBreakdown.units, 0.001)
        assertEquals(864.0, qtyBreakdown.grossAmountEgp, 0.01)
        assertEquals(2.0, qtyBreakdown.brokerageFeeEgp, 0.01)
        assertEquals(0.43, qtyBreakdown.clearingFeeEgp, 0.01)
        assertEquals(866.43, qtyBreakdown.netTotalEgp, 0.01)

        // Amount mode: 10,000 EGP @ 86.40 -> ~115.7407 units, net sell < gross
        val amtBreakdown = InvestmentAccountingEngine.calculateOrderBreakdown(
            asset = comiAsset,
            side = OrderSide.SELL,
            inputMode = OrderInputMode.AMOUNT,
            rawValue = 10_000.0,
        )
        assertNotNull(amtBreakdown)
        amtBreakdown!!
        assertEquals(10_000.0, amtBreakdown.grossAmountEgp, 0.01)
        assertEquals(15.0, amtBreakdown.brokerageFeeEgp, 0.01)
        assertEquals(5.0, amtBreakdown.clearingFeeEgp, 0.01)
        assertEquals(9_980.0, amtBreakdown.netTotalEgp, 0.01)
    }

    @Test
    fun executeOrder_coversCompletedPendingCancelledAndRejectedStates() {
        val baseAccount = InvestmentAccountData(
            virtualCashEgp = 5_000.0,
            reservedCashEgp = 0.0,
            holdings = listOf(Holding(assetId = comiAsset.id, units = 10.0, averageCostEgp = 70.0)),
        )

        // 1) COMPLETED instant BUY (10 shares @ 86.40 = 866.43 net)
        val buyOutcome = InvestmentAccountingEngine.executeOrder(
            account = baseAccount,
            asset = comiAsset,
            side = OrderSide.BUY,
            inputMode = OrderInputMode.QUANTITY,
            executionMode = OrderExecutionMode.INSTANT_MARKET,
            rawValue = 10.0,
            nowMs = 1_000L,
            orderId = "ORD-1",
        )
        assertEquals(InvestmentOrderStatus.COMPLETED, buyOutcome.createdOrder.status)
        assertEquals(4_133.57, buyOutcome.updatedAccount.virtualCashEgp, 0.02)
        val afterBuyHolding = buyOutcome.updatedAccount.holdings.first { it.assetId == comiAsset.id }
        assertEquals(20.0, afterBuyHolding.units, 0.001)
        // Weighted average cost: (10*70 + 866.43) / 20 = 78.32
        assertEquals(78.32, afterBuyHolding.averageCostEgp, 0.02)

        // 2) COMPLETED partial SELL (5 shares) realizes gain
        val sellOutcome = InvestmentAccountingEngine.executeOrder(
            account = buyOutcome.updatedAccount,
            asset = comiAsset,
            side = OrderSide.SELL,
            inputMode = OrderInputMode.QUANTITY,
            executionMode = OrderExecutionMode.INSTANT_MARKET,
            rawValue = 5.0,
            nowMs = 2_000L,
            orderId = "ORD-2",
        )
        assertEquals(InvestmentOrderStatus.COMPLETED, sellOutcome.createdOrder.status)
        val afterSellHolding = sellOutcome.updatedAccount.holdings.first { it.assetId == comiAsset.id }
        assertEquals(15.0, afterSellHolding.units, 0.001)
        assertTrue(afterSellHolding.realizedPnlEgp > 0.0)

        // 3) PENDING BUY reserves cash & CANCELLED refunds cash
        val pendingOutcome = InvestmentAccountingEngine.executeOrder(
            account = sellOutcome.updatedAccount,
            asset = comiAsset,
            side = OrderSide.BUY,
            inputMode = OrderInputMode.QUANTITY,
            executionMode = OrderExecutionMode.QUEUED_PENDING,
            rawValue = 5.0,
            nowMs = 3_000L,
            orderId = "ORD-3",
        )
        assertEquals(InvestmentOrderStatus.PENDING, pendingOutcome.createdOrder.status)
        assertNull(pendingOutcome.createdTransaction)
        assertTrue(pendingOutcome.updatedAccount.reservedCashEgp > 400.0)

        val cancelledAccount = InvestmentAccountingEngine.cancelPendingOrder(
            account = pendingOutcome.updatedAccount,
            orderId = "ORD-3",
        )
        assertEquals(0.0, cancelledAccount.reservedCashEgp, 0.01)
        assertEquals(
            InvestmentOrderStatus.CANCELLED,
            cancelledAccount.orders.first { it.id == "ORD-3" }.status,
        )
        assertEquals(
            sellOutcome.updatedAccount.virtualCashEgp,
            cancelledAccount.virtualCashEgp,
            0.02,
        )

        // 4) PENDING -> fillPendingOrder settles to COMPLETED
        val pendingToFill = InvestmentAccountingEngine.executeOrder(
            account = cancelledAccount,
            asset = comiAsset,
            side = OrderSide.BUY,
            inputMode = OrderInputMode.QUANTITY,
            executionMode = OrderExecutionMode.QUEUED_PENDING,
            rawValue = 2.0,
            nowMs = 4_000L,
            orderId = "ORD-4",
        )
        val filledAccount = InvestmentAccountingEngine.fillPendingOrder(
            account = pendingToFill.updatedAccount,
            orderId = "ORD-4",
            latestAsset = comiAsset,
            nowMs = 4_500L,
        )
        assertEquals(
            InvestmentOrderStatus.COMPLETED,
            filledAccount.orders.first { it.id == "ORD-4" }.status,
        )
        assertEquals(0.0, filledAccount.reservedCashEgp, 0.01)
        assertEquals(17.0, filledAccount.holdings.first { it.assetId == comiAsset.id }.units, 0.001)

        // 5) REJECTED BUY on insufficient cash & REJECTED SELL on excess shares
        val rejectedBuy = InvestmentAccountingEngine.executeOrder(
            account = filledAccount,
            asset = comiAsset,
            side = OrderSide.BUY,
            inputMode = OrderInputMode.AMOUNT,
            executionMode = OrderExecutionMode.INSTANT_MARKET,
            rawValue = 500_000.0,
            nowMs = 5_000L,
            orderId = "ORD-5",
        )
        assertEquals(InvestmentOrderStatus.REJECTED, rejectedBuy.createdOrder.status)
        assertEquals(filledAccount.virtualCashEgp, rejectedBuy.updatedAccount.virtualCashEgp, 0.01)

        val validationExcessSell = InvestmentAccountingEngine.validateOrder(
            account = filledAccount,
            asset = comiAsset,
            side = OrderSide.SELL,
            inputMode = OrderInputMode.QUANTITY,
            rawValue = 999.0,
        )
        assertTrue(validationExcessSell is OrderValidationResult.Invalid)
    }

    @Test
    fun portfolioSummaryAndGrowthSimulator_computeAccurateTotals() {
        val seed = SimulatedMarketDataProvider.defaultPaperAccountSeed()
        val summary = InvestmentAccountingEngine.computePortfolioSummary(seed, assets)

        assertTrue(summary.holdingsValueEgp > 0.0)
        assertTrue(summary.totalPortfolioValueEgp > summary.availableCashEgp)
        assertEquals(100.0, summary.holdingSnapshots.sumOf { it.allocationPct }, 0.5)
        assertEquals(4, summary.categoryAllocations.size)

        val curve1Y = InvestmentAccountingEngine.buildPortfolioPerformanceSeries(
            range = TimeframeRange.YEAR_1,
            summary = summary,
            isArabic = false,
        )
        assertEquals(6, curve1Y.size)
        assertEquals(summary.totalPortfolioValueEgp, curve1Y.last().valueEgp, 0.01)

        val sim = InvestmentAccountingEngine.simulatePortfolioGrowth(
            GrowthSimulationInput(
                initialInvestmentEgp = 10_000.0,
                monthlyContributionEgp = 1_000.0,
                annualReturnPct = 12.0,
                horizonYears = 5,
            ),
        )
        assertEquals(70_000.0, sim.totalContributedEgp, 0.01)
        assertTrue(sim.projectedValueEgp > sim.totalContributedEgp)
        assertEquals(6, sim.yearlyPoints.size)
    }

    @Test
    fun goldSpotSync_updatesPaperGoldUnitPricesProportionally() {
        val synced = SimulatedMarketDataProvider.syncGoldSpotReference(
            assets = assets,
            price24kPerGramEgp = 6_400.0,
            price21kPerGramEgp = 5_600.0,
        )
        val unit24 = synced.first { it.id == "kgd_gold_24k" }
        val unit21 = synced.first { it.id == "kgd_gold_21k" }
        assertEquals(1_600.0, unit24.currentPriceEgp, 0.01)
        assertEquals(1_400.0, unit21.currentPriceEgp, 0.01)
    }

    @Test
    fun financialNewsParser_parsesRssAndAtomXmlWithSanitizationAndSafeUrls() {
        val rssXml = """
            <rss version="2.0">
              <channel>
                <item>
                  <title><![CDATA[<b>Spot Gold</b> climbs on rate-cut bets &amp; central bank buying]]></title>
                  <description><![CDATA[<p>Bullion rose 1.4% today as Treasury yields cooled &amp; demand stayed strong.</p>]]></description>
                  <link>https://www.reuters.com/markets/gold-climbs-today</link>
                  <pubDate>Mon, 07 Dec 2026 08:00:00 GMT</pubDate>
                </item>
                <entry>
                  <title>EGX 30 edges higher led by banking shares</title>
                  <summary>Financial stocks gained 0.9% amid upbeat earnings guidance.</summary>
                  <link href="javascript:alert('xss')" />
                  <updated>2026-12-07T09:15:00Z</updated>
                </entry>
              </channel>
            </rss>
        """.trimIndent()

        val items = FinancialMarketNewsParser.parseRssXml(
            xml = rssXml,
            topic = FinancialNewsTopic.GOLD,
            isArabic = false,
        )
        assertEquals(2, items.size)
        assertEquals("Spot Gold climbs on rate-cut bets & central bank buying", items[0].headline)
        assertEquals(
            "Bullion rose 1.4% today as Treasury yields cooled & demand stayed strong.",
            items[0].snippet,
        )
        assertEquals("https://www.reuters.com/markets/gold-climbs-today", items[0].sourceUrl)
        assertEquals("reuters.com", items[0].sourceTitle)

        // Unsafe javascript: URL must be rejected
        assertEquals("", items[1].sourceUrl)
        assertEquals("EGX 30 edges higher led by banking shares", items[1].headline)
    }

    @Test
    fun financialNewsParser_parsesTextBulletsAndTruncatesLongSnippetsCleanly() {
        val rawText = """
            1. **Gold holds near record peak** — Spot bullion steadied near $2,740 per ounce as investors digested global inflation reports, central bank reserve allocations, and shifting Treasury yield expectations across major markets today.
            - **Egyptian T-bills yield steady**: Local treasury auctions drew strong bank appetite with yields stabilizing around recent levels.
        """.trimIndent()

        val items = FinancialMarketNewsParser.parseTextLines(
            topic = FinancialNewsTopic.ALL,
            isArabic = false,
            rawText = rawText,
        )
        assertEquals(2, items.size)
        assertEquals("Gold holds near record peak", items[0].headline)
        assertTrue(items[0].snippet.endsWith("…"))
        assertTrue(items[0].snippet.length <= 182)
        assertEquals("Egyptian T-bills yield steady", items[1].headline)
        assertEquals(
            "Local treasury auctions drew strong bank appetite with yields stabilizing around recent levels.",
            items[1].snippet,
        )
    }
}
