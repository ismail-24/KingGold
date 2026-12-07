package com.example

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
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
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.example.data.FinancialMarketNewsGateway
import com.example.data.FinancialMarketNewsParser
import com.example.data.InMemoryInvestmentStore
import com.example.data.InvestmentAccountCodec
import com.example.data.SimulatedMarketDataProvider
import com.example.model.FinancialNewsFeed
import com.example.model.FinancialNewsTopic
import com.example.model.InvestmentOrderStatus
import com.example.model.MarketNewsSource
import com.example.ui.navigation.KingGoldNavHost
import com.example.ui.navigation.Routes
import com.example.ui.screens.invest.InvestmentHubShell
import com.example.ui.state.InvestmentViewModel
import com.example.ui.state.KingGoldViewModel
import com.example.ui.theme.KingGoldTheme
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
class InvestmentHubRobolectricTest {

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

    @Test
    fun accountCodec_roundTripsAccountOrdersTransactionsAndSettings() {
        val original = SimulatedMarketDataProvider.defaultPaperAccountSeed()
        val encoded = InvestmentAccountCodec.encode(original)
        val decoded = InvestmentAccountCodec.decode(encoded)
        assertNotNull(decoded)
        decoded!!
        assertEquals(original.virtualCashEgp, decoded.virtualCashEgp, 0.01)
        assertEquals(original.reservedCashEgp, decoded.reservedCashEgp, 0.01)
        assertEquals(original.holdings.size, decoded.holdings.size)
        assertEquals(original.orders.size, decoded.orders.size)
        assertEquals(original.transactions.size, decoded.transactions.size)
        assertEquals(original.watchlistIds, decoded.watchlistIds)
    }

    @Test
    fun kingGoldDiscover_opensInvestmentHubAndBackExitsCleanly() {
        val vm = KingGoldViewModel(autoFetchPrices = false)
        val investVm = InvestmentViewModel(
            userId = "test_user",
            store = InMemoryInvestmentStore(),
            enableMarketTicker = false,
        )
        lateinit var controller: NavHostController

        composeRule.setContent {
            KingGoldTheme {
                controller = rememberNavController()
                KingGoldNavHost(
                    viewModel = vm,
                    onSignOut = {},
                    investmentViewModel = investVm,
                    navController = controller,
                )
            }
        }
        composeRule.waitForIdle()

        scrollAndClick("discover_open_investment_hub_card")
        assertTrue(controller.currentDestination?.route?.startsWith("invest_hub") == true)
        composeRule.onNodeWithTag("invest_portfolio_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("paper_trading_notice_banner").assertIsDisplayed()

        // Navigate into Markets tab via bottom bar -> Back returns to Overview -> Header Exit returns to KingGold
        composeRule.onNodeWithTag("invest_tab_markets").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("invest_markets_search_input").assertIsDisplayed()

        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("invest_portfolio_hero_card").assertIsDisplayed()

        composeRule.onNodeWithTag("invest_exit_to_kinggold_btn").performClick()
        composeRule.waitForIdle()
        assertFalse(composeRule.activity.isFinishing)
        assertEquals(Routes.HOME, controller.currentDestination?.route)
        scrollLazyToTag("discover_cart_button")
        composeRule.onNodeWithTag("discover_cart_button").assertIsDisplayed()
    }

    @Test
    fun marketsSearchFiltersCategoriesAndAssetDetail_workEndToEnd() {
        val investVm = InvestmentViewModel(
            userId = "test_user",
            store = InMemoryInvestmentStore(),
            enableMarketTicker = false,
        )

        composeRule.setContent {
            InvestmentHubShell(
                investmentViewModel = investVm,
                onExitToKingGold = {},
            )
        }
        composeRule.waitForIdle()

        // Open Markets
        composeRule.onNodeWithTag("invest_tab_markets").performClick()
        composeRule.waitForIdle()

        // Search for Gold asset KGD24
        composeRule.onNodeWithTag("invest_markets_search_input").performTextInput("KGD24")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("invest_asset_card_kgd_gold_24k").assertIsDisplayed()
        composeRule.onNodeWithTag("invest_asset_card_egx_comi").assertDoesNotExist()

        // Clear search and test category pill -> Category Detail screen
        composeRule.onNodeWithTag("invest_markets_search_input").performTextClearance()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("invest_cat_chip_FIXED_INCOME").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("invest_selected_category_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("invest_open_category_detail_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("invest_category_detail_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("invest_asset_card_fi_tbill_91").performClick()
        composeRule.waitForIdle()

        // Asset Detail Screen
        composeRule.onNodeWithTag("invest_asset_detail_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("invest_detail_buy_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("invest_detail_sell_btn").assertIsDisplayed()
    }

    @Test
    fun buySellPendingAndRejectedOrders_updatePortfolioAndTransactions() {
        val investVm = InvestmentViewModel(
            userId = "test_user",
            store = InMemoryInvestmentStore(),
            enableMarketTicker = false,
        )

        composeRule.setContent {
            InvestmentHubShell(
                investmentViewModel = investVm,
                onExitToKingGold = {},
            )
        }
        composeRule.waitForIdle()

        val initialCash = investVm.uiState.value.portfolioSummary.availableCashEgp
        val initialOrderCount = investVm.uiState.value.accountData.orders.size

        // Open COMI detail from Overview Trending list
        scrollAndClick("invest_asset_card_egx_comi")
        composeRule.onNodeWithTag("invest_detail_buy_btn").performClick()
        composeRule.waitForIdle()

        // Switch to AMOUNT mode and buy 1000 EGP
        composeRule.onNodeWithTag("invest_trade_mode_AMOUNT").performClick()
        composeRule.waitForIdle()
        scrollAndClick("invest_review_order_btn")
        composeRule.onNodeWithTag("invest_confirm_execute_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("invest_order_confirmation_screen").assertIsDisplayed()
        assertEquals(initialOrderCount + 1, investVm.uiState.value.accountData.orders.size)
        assertTrue(investVm.uiState.value.portfolioSummary.availableCashEgp < initialCash)

        // Start another order with invalid huge amount -> inspect Rejection flow
        composeRule.onNodeWithTag("invest_receipt_trade_again_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        scrollLazyToTag("invest_trade_amount_input")
        composeRule.onNodeWithTag("invest_trade_amount_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("invest_trade_amount_input").performTextInput("9999999")
        composeRule.waitForIdle()

        scrollLazyToTag("invest_trade_validation_error")
        composeRule.onNodeWithTag("invest_trade_validation_error").assertIsDisplayed()
        composeRule.onNodeWithTag("invest_review_order_btn").assertIsNotEnabled()
        scrollAndClick("invest_submit_rejected_test_btn")

        composeRule.onNodeWithTag("invest_order_confirmation_screen").assertIsDisplayed()
        assertEquals(InvestmentOrderStatus.REJECTED, investVm.uiState.value.accountData.orders.first().status)

        // Go to Orders & Transactions and cancel the seeded pending order ORD-PAPER-103
        composeRule.onNodeWithTag("invest_receipt_view_orders_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("invest_order_status_filter_PENDING").performClick()
        composeRule.waitForIdle()
        scrollAndClick("invest_cancel_pending_ORD-PAPER-103")
        assertEquals(
            InvestmentOrderStatus.CANCELLED,
            investVm.uiState.value.accountData.orders.first { it.id == "ORD-PAPER-103" }.status,
        )
    }

    @Test
    fun walletSafetyGuardsAiDisclaimerLanguageAndDarkMode_workCorrectly() {
        val investVm = InvestmentViewModel(
            userId = "test_user",
            store = InMemoryInvestmentStore(),
            enableMarketTicker = false,
        )

        composeRule.setContent {
            InvestmentHubShell(
                investmentViewModel = investVm,
                onExitToKingGold = {},
            )
        }
        composeRule.waitForIdle()

        // 1) Wallet: Real Deposit & Withdraw MUST be disabled; Virtual Top-Up enabled
        composeRule.onNodeWithTag("invest_tab_wallet").performClick()
        composeRule.waitForIdle()
        scrollLazyToTag("invest_real_money_disabled_card")
        composeRule.onNodeWithTag("invest_real_deposit_disabled_btn").assertIsNotEnabled()
        composeRule.onNodeWithTag("invest_real_withdraw_disabled_btn").assertIsNotEnabled()
        composeRule.onNodeWithTag("invest_virtual_topup_btn").assertIsEnabled()

        val beforeTopUp = investVm.uiState.value.portfolioSummary.availableCashEgp
        scrollAndClick("invest_virtual_topup_btn")
        assertEquals(beforeTopUp + 25_000.0, investVm.uiState.value.portfolioSummary.availableCashEgp, 0.01)

        // 2) AI Assistant: disclaimer & simulator visible
        composeRule.onNodeWithTag("invest_tab_ai").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("invest_ai_disclaimer_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("invest_growth_simulator_card").assertIsDisplayed()

        // 3) Settings: Toggle English LTR and Dark Mode
        composeRule.onNodeWithTag("invest_header_settings_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("invest_lang_EN").performClick()
        composeRule.waitForIdle()
        assertFalse(investVm.uiState.value.isArabic)
        composeRule.onNodeWithText("Investment Platform Settings").assertIsDisplayed()

        composeRule.onNodeWithTag("invest_dark_mode_switch").performClick()
        composeRule.waitForIdle()
        assertTrue(investVm.uiState.value.isDarkMode)
    }

    @Test
    @Config(qualifiers = "w800dp-h1000dp")
    fun tabletWidth_rendersNavigationRail() {
        val investVm = InvestmentViewModel(
            userId = "test_user",
            store = InMemoryInvestmentStore(),
            enableMarketTicker = false,
        )

        composeRule.setContent {
            InvestmentHubShell(
                investmentViewModel = investVm,
                onExitToKingGold = {},
            )
        }
        composeRule.waitForIdle()

        // All 8 tabs are rendered simultaneously in NavigationRail on tablet width
        composeRule.onNodeWithTag("invest_tab_overview").assertIsDisplayed()
        composeRule.onNodeWithTag("invest_tab_markets").assertIsDisplayed()
        composeRule.onNodeWithTag("invest_tab_portfolio").assertIsDisplayed()
        composeRule.onNodeWithTag("invest_tab_watchlist").assertIsDisplayed()
        composeRule.onNodeWithTag("invest_tab_transactions").assertIsDisplayed()
        composeRule.onNodeWithTag("invest_tab_wallet").assertIsDisplayed()
        composeRule.onNodeWithTag("invest_tab_ai").assertIsDisplayed()
        composeRule.onNodeWithTag("invest_tab_settings").assertIsDisplayed()

        composeRule.onNodeWithTag("invest_tab_portfolio").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("portfolio_allocation_chart_card").assertIsDisplayed()
    }

    @Test
    fun financialNewsParser_parsesJsonPayloadAndFiltersUnsafeUrls() {
        val rawJson = """
            Here is today's summary:
            {
              "macroSummary": "Gold and EGX equities edged higher ahead of rate decisions.",
              "articles": [
                {
                  "headline": "Gold rallies on weaker dollar",
                  "snippet": "Spot gold rose 1.2% today as safe-haven flows accelerated.",
                  "impact": "BULLISH",
                  "categoryTag": "Gold",
                  "publishedHint": "Today",
                  "sourceTitle": "Reuters",
                  "sourceUrl": "https://www.reuters.com/markets/commodities/gold-up"
                },
                {
                  "headline": "EGX banks lead blue-chip gains",
                  "snippet": "Commercial banks boosted the benchmark index on strong volume.",
                  "impact": "BULLISH",
                  "categoryTag": "Stocks",
                  "publishedHint": "Today",
                  "sourceTitle": "Enterprise",
                  "sourceUrl": "file:///etc/passwd"
                }
              ]
            }
        """.trimIndent()

        val feed = FinancialMarketNewsParser.parseRawText(
            topic = FinancialNewsTopic.ALL,
            isArabic = false,
            rawText = rawJson,
            groundingSources = listOf(
                MarketNewsSource("Reuters", "https://www.reuters.com/markets/commodities/gold-up", "reuters.com"),
                MarketNewsSource("Enterprise", "https://enterprise.press/stories/egx-banks", "enterprise.press"),
            ),
            fetchedAtLabel = "10:30 AM",
        )

        assertEquals(2, feed.articles.size)
        assertEquals("Gold rallies on weaker dollar", feed.articles[0].headline)
        assertEquals("Spot gold rose 1.2% today as safe-haven flows accelerated.", feed.articles[0].snippet)
        assertEquals("https://www.reuters.com/markets/commodities/gold-up", feed.articles[0].sourceUrl)
        // Unsafe file:// URL falls back to verified grounding source URL
        assertEquals("https://enterprise.press/stories/egx-banks", feed.articles[1].sourceUrl)
    }

    @Test
    fun marketsTab_fetchesParsesAndDisplaysFinancialAndGoldNews_withTopicFilterAndRetry() {
        var attempts = 0
        val gateway = FinancialMarketNewsGateway { topic, isArabic ->
            attempts += 1
            if (attempts == 1) {
                throw IllegalStateException("Temporary network glitch")
            }
            val json = if (topic == FinancialNewsTopic.GOLD) {
                """
                {
                  "macroSummary": "الذهب يتماسك قرب القمم العالمية بدعم من مشتريات البنوك المركزية.",
                  "articles": [
                    {
                      "headline": "الذهب عيار 21 يستقر محلياً بالتزامن مع هدوء الأوقية",
                      "snippet": "سجلت أسعار الذهب تداولات متوازنة اليوم مع ترقب بيانات التضخم.",
                      "impact": "BULLISH",
                      "categoryTag": "الذهب",
                      "publishedHint": "اليوم",
                      "sourceTitle": "Kitco",
                      "sourceUrl": "https://www.kitco.com/news/gold-21k"
                    }
                  ]
                }
                """.trimIndent()
            } else {
                """
                {
                  "macroSummary": "${if (isArabic) "صعود جماعي لمؤشرات البورصة والذهب اليوم." else "Equities and gold advance in today's session."}",
                  "articles": [
                    {
                      "headline": "مؤشر البورصة المصرية يرتفع بقيادة أسهم البنوك",
                      "snippet": "أغلق المؤشر الرئيسي على مكاسب ملحوظة بدعم من مشتريات المؤسسات المحلية.",
                      "impact": "BULLISH",
                      "categoryTag": "الأسهم",
                      "publishedHint": "اليوم",
                      "sourceTitle": "Mubasher",
                      "sourceUrl": "https://www.mubasher.info/egx-news"
                    },
                    {
                      "headline": "الأوقية العالمية تحافظ على مكاسبها الأسبوعية",
                      "snippet": "استقر الذهب الفوري مدعوماً بتوقعات خفض الفائدة وضعف الدولار.",
                      "impact": "NEUTRAL",
                      "categoryTag": "الذهب",
                      "publishedHint": "اليوم",
                      "sourceTitle": "Reuters",
                      "sourceUrl": "https://www.reuters.com/gold"
                    },
                    {
                      "headline": "ارتفاع طلب المستثمرين على أذون الخزانة وصناديق السيولة",
                      "snippet": "شهدت صناديق الدخل الثابت تدفقات إيجابية مع بحث الأفراد عن عائد منتظم.",
                      "impact": "BULLISH",
                      "categoryTag": "صناديق",
                      "publishedHint": "اليوم",
                      "sourceTitle": "AlBorsa",
                      "sourceUrl": "https://www.alborsaanews.com/tbills"
                    },
                    {
                      "headline": "مراجعة أوزان صناديق المؤشرات المتداولة بنهاية الربع",
                      "snippet": "استحوذت قطاعات الاتصالات والطاقة على النسبة الأكبر من إعادة التوازن.",
                      "impact": "NEUTRAL",
                      "categoryTag": "صناديق",
                      "publishedHint": "اليوم",
                      "sourceTitle": "EconomyPlus",
                      "sourceUrl": "https://economyplusme.com/etf-rebalance"
                    }
                  ]
                }
                """.trimIndent()
            }
            FinancialMarketNewsParser.parseRawText(
                topic = topic,
                isArabic = isArabic,
                rawText = json,
                groundingSources = listOf(
                    MarketNewsSource("Reuters", "https://www.reuters.com/gold", "reuters.com"),
                ),
                fetchedAtLabel = "11:00 AM",
            )
        }

        val investVm = InvestmentViewModel(
            userId = "test_user",
            store = InMemoryInvestmentStore(),
            enableMarketTicker = false,
            newsGateway = gateway,
            autoFetchNews = true,
        )

        composeRule.setContent {
            InvestmentHubShell(
                investmentViewModel = investVm,
                onExitToKingGold = {},
            )
        }
        composeRule.waitForIdle()

        // Open Markets tab -> auto-fetch runs -> first call fails -> error card shown
        composeRule.onNodeWithTag("invest_tab_markets").performClick()
        composeRule.waitForIdle()

        // Use quick-jump News chip in Markets filter bar
        composeRule.onNodeWithTag("invest_markets_jump_news_chip").performClick()
        composeRule.waitForIdle()

        scrollLazyToTag("invest_markets_news_error")
        composeRule.onNodeWithTag("invest_markets_news_error").assertIsDisplayed()

        // Retry -> succeeds and renders parsed headlines, snippets, toggle-more button, and grounded source
        scrollAndClick("invest_markets_news_retry_btn")
        scrollLazyToTag("invest_markets_news_headline_0")
        composeRule.onNodeWithTag("invest_markets_news_headline_0").assertIsDisplayed()
        composeRule.onNodeWithTag("invest_markets_news_snippet_0").assertIsDisplayed()
        composeRule.onNodeWithTag("invest_markets_news_link_0").assertIsDisplayed()
        scrollLazyToTag("invest_markets_news_toggle_more_btn")
        composeRule.onNodeWithTag("invest_markets_news_toggle_more_btn").performClick()
        composeRule.waitForIdle()
        scrollLazyToTag("invest_markets_news_headline_3")
        composeRule.onNodeWithTag("invest_markets_news_headline_3").assertIsDisplayed()
        scrollLazyToTag("invest_markets_news_source_0")
        composeRule.onNodeWithTag("invest_markets_news_source_0").assertIsDisplayed()

        // Switch topic to GOLD -> reloads Gold-focused headlines
        scrollAndClick("invest_markets_news_topic_GOLD")
        scrollLazyToTag("invest_markets_news_headline_0")
        composeRule.onNodeWithText("الذهب عيار 21 يستقر محلياً بالتزامن مع هدوء الأوقية").assertIsDisplayed()
    }
}
