package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FinancialMarketNewsGateway
import com.example.data.FirebaseFinancialMarketNewsGateway
import com.example.data.InMemoryInvestmentStore
import com.example.data.InvestmentAccountingEngine
import com.example.data.InvestmentStore
import com.example.data.MarketDataProvider
import com.example.data.OrderValidationResult
import com.example.data.PortfolioRebalanceEngine
import com.example.data.SimulatedMarketDataProvider
import com.example.model.FinancialNewsTopic
import com.example.model.FinancialNewsUiState
import com.example.model.GrowthSimulationInput
import com.example.model.GrowthSimulationResult
import com.example.model.InvestmentAccountData
import com.example.model.InvestmentAsset
import com.example.model.InvestmentCategory
import com.example.model.InvestmentHubTab
import com.example.model.InvestmentLanguage
import com.example.model.InvestmentOrder
import com.example.model.InvestmentOrderStatus
import com.example.model.InvestmentTransaction
import com.example.model.InvestmentTransactionType
import com.example.model.MarketFilterTab
import com.example.model.OrderBreakdown
import com.example.model.OrderExecutionMode
import com.example.model.OrderInputMode
import com.example.model.OrderSide
import com.example.model.PortfolioPerformancePoint
import com.example.model.PortfolioSummary
import com.example.model.RebalanceExecutionSummary
import com.example.model.RebalancePlan
import com.example.model.RebalancePreset
import com.example.model.TimeframeRange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class InvestmentUiState(
    val isLoading: Boolean = true,
    val isSimulatedFeed: Boolean = true,
    val activeTab: InvestmentHubTab = InvestmentHubTab.OVERVIEW,
    val selectedTimeframe: TimeframeRange = TimeframeRange.MONTH_1,
    val selectedMarketFilter: MarketFilterTab = MarketFilterTab.ALL,
    val selectedCategory: InvestmentCategory? = null,
    val marketSearchQuery: String = "",
    val assets: List<InvestmentAsset> = emptyList(),
    val accountData: InvestmentAccountData = InvestmentAccountData(),
    val portfolioSummary: PortfolioSummary = InvestmentAccountingEngine.computePortfolioSummary(
        InvestmentAccountData(),
        emptyList(),
    ),
    val portfolioChartPoints: List<PortfolioPerformancePoint> = emptyList(),
    val lastExecutedOrder: InvestmentOrder? = null,
    val bannerMessage: String? = null,
    val errorMessage: String? = null,
    val newsTopic: FinancialNewsTopic = FinancialNewsTopic.ALL,
    val newsState: FinancialNewsUiState = FinancialNewsUiState.Idle,
    val autoFetchNews: Boolean = true,
    val draftTargetAllocations: Map<String, Double> = emptyMap(),
    val rebalanceIncludeCash: Boolean = false,
    val rebalancePlan: RebalancePlan = RebalancePlan(),
    val lastRebalanceSummary: RebalanceExecutionSummary? = null,
) {
    val isArabic: Boolean
        get() = accountData.settings.language == InvestmentLanguage.AR

    val isDarkMode: Boolean
        get() = accountData.settings.darkMode

    val watchlistAssets: List<InvestmentAsset>
        get() = assets.filter { it.id in accountData.watchlistIds }

    val filteredMarketAssets: List<InvestmentAsset>
        get() {
            val q = marketSearchQuery.trim().lowercase()
            return assets.filter { asset ->
                val matchesCat = selectedCategory == null || asset.category == selectedCategory
                val matchesQuery = q.isEmpty() ||
                    asset.symbol.lowercase().contains(q) ||
                    asset.nameAr.lowercase().contains(q) ||
                    asset.nameEn.lowercase().contains(q) ||
                    asset.sectorAr.lowercase().contains(q) ||
                    asset.sectorEn.lowercase().contains(q)
                val matchesTab = when (selectedMarketFilter) {
                    MarketFilterTab.ALL -> true
                    MarketFilterTab.TRENDING -> asset.isTrending
                    MarketFilterTab.GAINERS -> asset.dayChangePct >= 0.0
                    MarketFilterTab.LOSERS -> asset.dayChangePct < 0.0
                }
                matchesCat && matchesQuery && matchesTab
            }.let { list ->
                when (selectedMarketFilter) {
                    MarketFilterTab.GAINERS -> list.sortedByDescending { it.dayChangePct }
                    MarketFilterTab.LOSERS -> list.sortedBy { it.dayChangePct }
                    else -> list
                }
            }
        }

    fun assetById(assetId: String): InvestmentAsset? = assets.firstOrNull { it.id == assetId }

    fun holdingFor(assetId: String) =
        portfolioSummary.holdingSnapshots.firstOrNull { it.asset.id == assetId }
}

class InvestmentViewModel(
    private val userId: String = "local_user",
    private val store: InvestmentStore = InMemoryInvestmentStore(),
    private val marketProvider: MarketDataProvider = SimulatedMarketDataProvider,
    private val enableMarketTicker: Boolean = true,
    private val newsGateway: FinancialMarketNewsGateway = FirebaseFinancialMarketNewsGateway(),
    private val autoFetchNews: Boolean = true,
) : ViewModel() {

    private var tickCounter = 0
    private var newsFetchJob: Job? = null

    private val initialAssets = marketProvider.initialAssets()
    private val _uiState = MutableStateFlow(
        buildUiState(
            isLoading = true,
            assets = initialAssets,
            accountData = InvestmentAccountData(),
            current = null,
        ),
    )
    val uiState: StateFlow<InvestmentUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = store.readAccount(userId)
            _uiState.update { current ->
                buildUiState(
                    isLoading = false,
                    assets = current.assets,
                    accountData = saved,
                    current = current,
                    overrideTargets = PortfolioRebalanceEngine.resolveInitialTargets(
                        account = saved,
                        summary = InvestmentAccountingEngine.computePortfolioSummary(saved, current.assets),
                        allAssets = current.assets,
                    ),
                )
            }
        }

        if (enableMarketTicker) {
            viewModelScope.launch {
                while (isActive) {
                    delay(4_500L)
                    val currentState = _uiState.value
                    if (!currentState.isLoading && currentState.accountData.settings.liveMarketSimulation) {
                        tickCounter++
                        val ticked = marketProvider.simulateNextTick(currentState.assets, tickCounter)
                        _uiState.update { s ->
                            buildUiState(
                                isLoading = false,
                                assets = ticked,
                                accountData = s.accountData,
                                current = s,
                            )
                        }
                    }
                }
            }
        }
    }

    fun syncGoldSpotPrices(price24kPerGramEgp: Double, price21kPerGramEgp: Double) {
        if (price24kPerGramEgp <= 0.0 || price21kPerGramEgp <= 0.0) return
        _uiState.update { current ->
            val updatedAssets = marketProvider.syncGoldSpotReference(
                assets = current.assets,
                price24kPerGramEgp = price24kPerGramEgp,
                price21kPerGramEgp = price21kPerGramEgp,
            )
            buildUiState(
                isLoading = current.isLoading,
                assets = updatedAssets,
                accountData = current.accountData,
                current = current,
            )
        }
    }

    fun selectTab(tab: InvestmentHubTab) {
        _uiState.update { it.copy(activeTab = tab, bannerMessage = null, errorMessage = null) }
    }

    fun selectTimeframe(range: TimeframeRange) {
        _uiState.update { current ->
            val points = InvestmentAccountingEngine.buildPortfolioPerformanceSeries(
                range = range,
                summary = current.portfolioSummary,
                isArabic = current.isArabic,
            )
            current.copy(selectedTimeframe = range, portfolioChartPoints = points)
        }
    }

    fun selectMarketFilter(tab: MarketFilterTab) {
        _uiState.update { it.copy(selectedMarketFilter = tab) }
    }

    fun selectCategory(category: InvestmentCategory?) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun updateMarketSearch(query: String) {
        _uiState.update { it.copy(marketSearchQuery = query) }
    }

    fun ensureMarketNewsLoaded() {
        val current = _uiState.value
        if (current.autoFetchNews && current.newsState is FinancialNewsUiState.Idle) {
            refreshMarketNews(current.newsTopic)
        }
    }

    fun selectNewsTopic(topic: FinancialNewsTopic) {
        val current = _uiState.value
        if (current.newsTopic == topic && current.newsState is FinancialNewsUiState.Success) {
            val existing = (current.newsState as FinancialNewsUiState.Success).feed
            if (existing.isArabic == current.isArabic) return
        }
        refreshMarketNews(topic)
    }

    fun refreshMarketNews(topic: FinancialNewsTopic = _uiState.value.newsTopic) {
        val isArabic = _uiState.value.isArabic
        newsFetchJob?.cancel()
        _uiState.update { it.copy(newsTopic = topic, newsState = FinancialNewsUiState.Loading) }
        newsFetchJob = viewModelScope.launch {
            try {
                val feed = newsGateway.fetchMarketNews(topic = topic, isArabic = isArabic)
                _uiState.update { s ->
                    if (s.newsTopic == topic) {
                        s.copy(newsState = FinancialNewsUiState.Success(feed))
                    } else {
                        s
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val fallbackMsg = if (isArabic) {
                    "تعذر جلب أخبار السوق والذهب حالياً. تحقق من الاتصال وأعد المحاولة."
                } else {
                    "Unable to fetch financial & gold news right now. Check connection and retry."
                }
                _uiState.update { s ->
                    if (s.newsTopic == topic) {
                        s.copy(
                            newsState = FinancialNewsUiState.Error(
                                e.localizedMessage?.takeIf { it.isNotBlank() } ?: fallbackMsg,
                            ),
                        )
                    } else {
                        s
                    }
                }
            }
        }
    }

    fun toggleWatchlist(assetId: String) {
        val current = _uiState.value.accountData
        val nextSet = if (assetId in current.watchlistIds) {
            current.watchlistIds - assetId
        } else {
            current.watchlistIds + assetId
        }
        val isArabic = current.settings.language == InvestmentLanguage.AR
        val msg = if (assetId in nextSet) {
            if (isArabic) "تمت الإضافة إلى قائمة المتابعة" else "Added to watchlist"
        } else {
            if (isArabic) "تمت الإزالة من قائمة المتابعة" else "Removed from watchlist"
        }
        persistAccount(current.copy(watchlistIds = nextSet), bannerMessage = msg)
    }

    fun previewOrder(
        asset: InvestmentAsset,
        side: OrderSide,
        inputMode: OrderInputMode,
        rawValue: Double,
    ): OrderValidationResult = InvestmentAccountingEngine.validateOrder(
        account = _uiState.value.accountData,
        asset = asset,
        side = side,
        inputMode = inputMode,
        rawValue = rawValue,
    )

    fun calculateBreakdown(
        asset: InvestmentAsset,
        side: OrderSide,
        inputMode: OrderInputMode,
        rawValue: Double,
    ): OrderBreakdown? = InvestmentAccountingEngine.calculateOrderBreakdown(
        asset = asset,
        side = side,
        inputMode = inputMode,
        rawValue = rawValue,
    )

    fun submitPaperOrder(
        asset: InvestmentAsset,
        side: OrderSide,
        inputMode: OrderInputMode,
        executionMode: OrderExecutionMode,
        rawValue: Double,
    ): InvestmentOrder {
        val currentAccount = _uiState.value.accountData
        val outcome = InvestmentAccountingEngine.executeOrder(
            account = currentAccount,
            asset = asset,
            side = side,
            inputMode = inputMode,
            executionMode = executionMode,
            rawValue = rawValue,
        )
        persistAccount(
            updated = outcome.updatedAccount,
            lastExecutedOrder = outcome.createdOrder,
        )
        return outcome.createdOrder
    }

    fun cancelPendingOrder(orderId: String) {
        val current = _uiState.value.accountData
        val updated = InvestmentAccountingEngine.cancelPendingOrder(current, orderId)
        val isAr = current.settings.language == InvestmentLanguage.AR
        persistAccount(
            updated = updated,
            bannerMessage = if (isAr) "تم إلغاء الأمر المعلق وإعادة الرصيد المحجوز" else "Pending order cancelled & cash released",
        )
    }

    fun fillPendingOrder(orderId: String) {
        val current = _uiState.value
        val order = current.accountData.orders.firstOrNull { it.id == orderId } ?: return
        val asset = current.assetById(order.assetId)
        val updated = InvestmentAccountingEngine.fillPendingOrder(
            account = current.accountData,
            orderId = orderId,
            latestAsset = asset,
        )
        val isAr = current.isArabic
        persistAccount(
            updated = updated,
            bannerMessage = if (isAr) "تم تنفيذ الأمر المعلق بسعر السوق التجريبي" else "Pending paper order executed",
        )
    }

    fun addVirtualCashTopUp(amountEgp: Double = 25_000.0) {
        val current = _uiState.value.accountData
        val isAr = current.settings.language == InvestmentLanguage.AR
        val now = System.currentTimeMillis()
        val tx = InvestmentTransaction(
            id = "TX-TOPUP-$now",
            type = InvestmentTransactionType.VIRTUAL_TOP_UP,
            titleAr = "شحن رصيد افتراضي إضافي للتدريب",
            titleEn = "Virtual Paper-Trading Cash Top-Up",
            grossAmountEgp = amountEgp,
            feeEgp = 0.0,
            netAmountEgp = amountEgp,
            status = InvestmentOrderStatus.COMPLETED,
            createdAtMs = now,
        )
        val updated = current.copy(
            virtualCashEgp = InvestmentAccountingEngine.round2(current.virtualCashEgp + amountEgp),
            transactions = listOf(tx) + current.transactions,
        )
        persistAccount(
            updated = updated,
            bannerMessage = if (isAr) "تم إضافة رصيد افتراضي بقيمة ${amountEgp.toInt()} ج.م" else "Added ${amountEgp.toInt()} EGP virtual paper funds",
        )
    }

    fun resetPaperPortfolio() {
        val currentSettings = _uiState.value.accountData.settings
        val fresh = SimulatedMarketDataProvider.defaultPaperAccountSeed().copy(settings = currentSettings)
        val isAr = currentSettings.language == InvestmentLanguage.AR
        val freshSummary = InvestmentAccountingEngine.computePortfolioSummary(fresh, _uiState.value.assets)
        val freshTargets = PortfolioRebalanceEngine.resolveInitialTargets(
            account = fresh,
            summary = freshSummary,
            allAssets = _uiState.value.assets,
        )
        persistAccount(
            updated = fresh,
            bannerMessage = if (isAr) "تمت إعادة ضبط المحفظة التجريبية إلى الوضع الافتراضي" else "Paper portfolio reset to default starting state",
            overrideTargets = freshTargets,
            lastRebalanceSummary = null,
        )
    }

    fun toggleDarkMode(enabled: Boolean) {
        val current = _uiState.value.accountData
        persistAccount(
            updated = current.copy(settings = current.settings.copy(darkMode = enabled)),
        )
    }

    fun setLanguage(language: InvestmentLanguage) {
        val current = _uiState.value.accountData
        if (current.settings.language != language) {
            newsFetchJob?.cancel()
            _uiState.update { it.copy(newsState = FinancialNewsUiState.Idle) }
        }
        persistAccount(
            updated = current.copy(settings = current.settings.copy(language = language)),
        )
    }

    fun toggleLiveMarketSimulation(enabled: Boolean) {
        val current = _uiState.value.accountData
        persistAccount(
            updated = current.copy(settings = current.settings.copy(liveMarketSimulation = enabled)),
        )
    }

    fun simulateGrowth(input: GrowthSimulationInput): GrowthSimulationResult =
        InvestmentAccountingEngine.simulatePortfolioGrowth(input)

    fun updateTargetAllocation(assetId: String, targetPct: Double) {
        val clamped = PortfolioRebalanceEngine.round1(targetPct.coerceIn(0.0, 100.0))
        val current = _uiState.value
        val nextTargets = current.draftTargetAllocations.toMutableMap().apply {
            put(assetId, clamped)
        }
        _uiState.update { s ->
            buildUiState(
                isLoading = s.isLoading,
                assets = s.assets,
                accountData = s.accountData,
                current = s,
                overrideTargets = nextTargets,
                lastRebalanceSummary = null,
            )
        }
    }

    fun addAssetToRebalanceTargets(assetId: String, initialPct: Double = 10.0) {
        val current = _uiState.value
        if (current.assetById(assetId) == null) return
        val nextTargets = current.draftTargetAllocations.toMutableMap()
        if (!nextTargets.containsKey(assetId)) {
            nextTargets[assetId] = PortfolioRebalanceEngine.round1(initialPct.coerceIn(0.0, 100.0))
        }
        _uiState.update { s ->
            buildUiState(
                isLoading = s.isLoading,
                assets = s.assets,
                accountData = s.accountData,
                current = s,
                overrideTargets = nextTargets,
                lastRebalanceSummary = null,
            )
        }
    }

    fun removeAssetFromRebalanceTargets(assetId: String) {
        val current = _uiState.value
        val ownsAsset = current.accountData.holdings.any { it.assetId == assetId && it.units >= 0.0005 }
        val nextTargets = current.draftTargetAllocations.toMutableMap()
        if (ownsAsset) {
            nextTargets[assetId] = 0.0
        } else {
            nextTargets.remove(assetId)
        }
        _uiState.update { s ->
            buildUiState(
                isLoading = s.isLoading,
                assets = s.assets,
                accountData = s.accountData,
                current = s,
                overrideTargets = nextTargets,
                lastRebalanceSummary = null,
            )
        }
    }

    fun applyRebalancePreset(preset: RebalancePreset) {
        val current = _uiState.value
        val presetTargets = PortfolioRebalanceEngine.buildPresetTargets(
            preset = preset,
            summary = current.portfolioSummary,
            currentTargetAssetIds = current.draftTargetAllocations.keys,
            allAssets = current.assets,
        )
        _uiState.update { s ->
            buildUiState(
                isLoading = s.isLoading,
                assets = s.assets,
                accountData = s.accountData,
                current = s,
                overrideTargets = presetTargets,
                lastRebalanceSummary = null,
            )
        }
    }

    fun normalizeRebalanceTargets() {
        val current = _uiState.value
        val normalized = PortfolioRebalanceEngine.normalizeTargetsTo100(current.draftTargetAllocations)
        _uiState.update { s ->
            buildUiState(
                isLoading = s.isLoading,
                assets = s.assets,
                accountData = s.accountData,
                current = s,
                overrideTargets = normalized,
                lastRebalanceSummary = null,
            )
        }
    }

    fun setRebalanceIncludeCash(includeCash: Boolean) {
        _uiState.update { s ->
            buildUiState(
                isLoading = s.isLoading,
                assets = s.assets,
                accountData = s.accountData,
                current = s,
                includeCashOverride = includeCash,
            )
        }
    }

    fun saveTargetAllocations() {
        val current = _uiState.value
        val isAr = current.isArabic
        val normalized = if (current.rebalancePlan.isTargetSumValid) {
            current.draftTargetAllocations
        } else {
            PortfolioRebalanceEngine.normalizeTargetsTo100(current.draftTargetAllocations)
        }
        val cleaned = normalized.filterValues { it > 0.0 }
        val updated = current.accountData.copy(targetAssetAllocations = cleaned)
        persistAccount(
            updated = updated,
            bannerMessage = if (isAr) "تم حفظ أوزان التوزيع المستهدف للمحفظة" else "Saved target portfolio allocation weights",
            overrideTargets = cleaned,
        )
    }

    fun executeRebalancePlan(): RebalanceExecutionSummary {
        val current = _uiState.value
        val isAr = current.isArabic
        val normalizedTargets = if (current.rebalancePlan.isTargetSumValid) {
            current.draftTargetAllocations
        } else {
            PortfolioRebalanceEngine.normalizeTargetsTo100(current.draftTargetAllocations)
        }
        val planToRun = PortfolioRebalanceEngine.computePlan(
            account = current.accountData,
            summary = current.portfolioSummary,
            allAssets = current.assets,
            targetWeightsPct = normalizedTargets,
            includeAvailableCash = current.rebalanceIncludeCash,
        )
        val (updatedAccount, execSummary) = PortfolioRebalanceEngine.executeRebalancePlan(
            account = current.accountData,
            plan = planToRun,
        )
        val savedTargets = normalizedTargets.filterValues { it > 0.0 }
        val finalAccount = updatedAccount.copy(targetAssetAllocations = savedTargets)
        val msg = if (isAr) {
            "تم تنفيذ ${execSummary.completedCount} أوامر لإعادة توازن المحفظة"
        } else {
            "Executed ${execSummary.completedCount} rebalance trades"
        }
        persistAccount(
            updated = finalAccount,
            lastExecutedOrder = execSummary.executedOrders.lastOrNull() ?: current.lastExecutedOrder,
            bannerMessage = msg,
            overrideTargets = savedTargets,
            lastRebalanceSummary = execSummary,
        )
        return execSummary
    }

    fun clearLastRebalanceSummary() {
        _uiState.update { it.copy(lastRebalanceSummary = null) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(bannerMessage = null, errorMessage = null) }
    }

    fun clearLastOrder() {
        _uiState.update { it.copy(lastExecutedOrder = null) }
    }

    private fun persistAccount(
        updated: InvestmentAccountData,
        lastExecutedOrder: InvestmentOrder? = _uiState.value.lastExecutedOrder,
        bannerMessage: String? = null,
        overrideTargets: Map<String, Double>? = null,
        lastRebalanceSummary: RebalanceExecutionSummary? = _uiState.value.lastRebalanceSummary,
    ) {
        _uiState.update { current ->
            buildUiState(
                isLoading = false,
                assets = current.assets,
                accountData = updated,
                current = current,
                lastExecutedOrder = lastExecutedOrder,
                bannerMessage = bannerMessage,
                overrideTargets = overrideTargets,
                lastRebalanceSummary = lastRebalanceSummary,
            )
        }
        viewModelScope.launch {
            store.saveAccount(userId, updated)
        }
    }

    private fun buildUiState(
        isLoading: Boolean,
        assets: List<InvestmentAsset>,
        accountData: InvestmentAccountData,
        current: InvestmentUiState?,
        lastExecutedOrder: InvestmentOrder? = current?.lastExecutedOrder,
        bannerMessage: String? = current?.bannerMessage,
        overrideTargets: Map<String, Double>? = null,
        includeCashOverride: Boolean? = null,
        lastRebalanceSummary: RebalanceExecutionSummary? = current?.lastRebalanceSummary,
    ): InvestmentUiState {
        val summary = InvestmentAccountingEngine.computePortfolioSummary(accountData, assets)
        val range = current?.selectedTimeframe ?: TimeframeRange.MONTH_1
        val isAr = accountData.settings.language == InvestmentLanguage.AR
        val chartPoints = InvestmentAccountingEngine.buildPortfolioPerformanceSeries(
            range = range,
            summary = summary,
            isArabic = isAr,
        )
        val targets = overrideTargets
            ?: current?.draftTargetAllocations?.takeIf { it.isNotEmpty() }
            ?: PortfolioRebalanceEngine.resolveInitialTargets(accountData, summary, assets)
        val includeCash = includeCashOverride ?: (current?.rebalanceIncludeCash ?: false)
        val rebalancePlan = PortfolioRebalanceEngine.computePlan(
            account = accountData,
            summary = summary,
            allAssets = assets,
            targetWeightsPct = targets,
            includeAvailableCash = includeCash,
        )
        return InvestmentUiState(
            isLoading = isLoading,
            isSimulatedFeed = marketProvider.isSimulatedFeed,
            activeTab = current?.activeTab ?: InvestmentHubTab.OVERVIEW,
            selectedTimeframe = range,
            selectedMarketFilter = current?.selectedMarketFilter ?: MarketFilterTab.ALL,
            selectedCategory = current?.selectedCategory,
            marketSearchQuery = current?.marketSearchQuery ?: "",
            assets = assets,
            accountData = accountData,
            portfolioSummary = summary,
            portfolioChartPoints = chartPoints,
            lastExecutedOrder = lastExecutedOrder,
            bannerMessage = bannerMessage,
            errorMessage = current?.errorMessage,
            newsTopic = current?.newsTopic ?: FinancialNewsTopic.ALL,
            newsState = current?.newsState ?: FinancialNewsUiState.Idle,
            autoFetchNews = autoFetchNews,
            draftTargetAllocations = targets,
            rebalanceIncludeCash = includeCash,
            rebalancePlan = rebalancePlan,
            lastRebalanceSummary = lastRebalanceSummary,
        )
    }
}
