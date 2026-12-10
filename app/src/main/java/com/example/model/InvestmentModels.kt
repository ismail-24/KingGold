package com.example.model

import androidx.annotation.Keep

@Keep
enum class InvestmentLanguage(val isRtl: Boolean, val code: String, val labelAr: String, val labelEn: String) {
    AR(isRtl = true, code = "ar", labelAr = "العربية (RTL)", labelEn = "Arabic (RTL)"),
    EN(isRtl = false, code = "en", labelAr = "English (LTR)", labelEn = "English (LTR)"),
}

@Keep
enum class InvestmentHubTab(
    val routeSegment: String,
    val labelAr: String,
    val labelEn: String,
    val testTag: String,
) {
    OVERVIEW("overview", "الرئيسية", "Overview", "invest_tab_overview"),
    MARKETS("markets", "الأسواق", "Markets", "invest_tab_markets"),
    PORTFOLIO("portfolio", "المحفظة", "Portfolio", "invest_tab_portfolio"),
    WATCHLIST("watchlist", "المتابعة", "Watchlist", "invest_tab_watchlist"),
    TRANSACTIONS("transactions", "المعاملات", "Activity", "invest_tab_transactions"),
    WALLET("wallet", "المحفظة المالية", "Wallet", "invest_tab_wallet"),
    AI_ASSISTANT("ai_assistant", "المساعد الذكي", "AI Guide", "invest_tab_ai"),
    SETTINGS("settings", "الإعدادات", "Settings", "invest_tab_settings"),
}

@Keep
enum class InvestmentCategory(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val riskSummaryAr: String,
    val riskSummaryEn: String,
    val expectedReturnRangeAr: String,
    val expectedReturnRangeEn: String,
    val colorHex: Long,
) {
    STOCKS(
        id = "STOCKS",
        titleAr = "الأسهم",
        titleEn = "Stocks",
        subtitleAr = "حصص ملكية في شركات مدرجة بالبورصة المصرية",
        subtitleEn = "Equity shares in listed companies on EGX",
        riskSummaryAr = "مخاطرة متوسطة إلى مرتفعة · تذبذب يومي",
        riskSummaryEn = "Moderate to High risk · Daily volatility",
        expectedReturnRangeAr = "نمو وتوزيعات أرباح طويلة الأجل",
        expectedReturnRangeEn = "Long-term capital growth & dividends",
        colorHex = 0xFF9C6B2E,
    ),
    GOLD(
        id = "GOLD",
        titleAr = "الذهب الاستثماري",
        titleEn = "Gold",
        subtitleAr = "وحدات ورقية/افتراضية مرتبطة بأسعار الذهب اللحظية (منفصلة عن خزنتك الفعلية)",
        subtitleEn = "Simulated gold investment units tracked against spot rates (separate from physical vault)",
        riskSummaryAr = "أصل تحوط منخفض إلى متوسط التذبذب",
        riskSummaryEn = "Inflation hedge · Low-to-moderate volatility",
        expectedReturnRangeAr = "حفظ القيمة ومواكبة التحوط العالمي",
        expectedReturnRangeEn = "Value preservation & currency hedge",
        colorHex = 0xFFD4A24C,
    ),
    MUTUAL_FUNDS(
        id = "MUTUAL_FUNDS",
        titleAr = "صناديق الاستثمار",
        titleEn = "Mutual Funds",
        subtitleAr = "محافظ مدارة باحترافية عبر مديري أصول مرخصين",
        subtitleEn = "Professionally managed portfolios across equities & cash",
        riskSummaryAr = "تنويع تلقائي يقلل مخاطر السهم الواحد",
        riskSummaryEn = "Diversified across holdings to reduce single-stock risk",
        expectedReturnRangeAr = "عائد متوازن وفق استراتيجية الصندوق",
        expectedReturnRangeEn = "Balanced target return by fund mandate",
        colorHex = 0xFF2F4A3D,
    ),
    ETFS(
        id = "ETFS",
        titleAr = "صناديق المؤشرات",
        titleEn = "ETFs",
        subtitleAr = "صناديق متداولة تتبع أداء مؤشرات السوق والقطاعات",
        subtitleEn = "Exchange-traded funds tracking broad market & sector indices",
        riskSummaryAr = "مخاطرة سوقية متنوعة بتكلفة إدارة منخفضة",
        riskSummaryEn = "Broad market exposure with low expense ratios",
        expectedReturnRangeAr = "أداء مماثل للمؤشر المرجعي",
        expectedReturnRangeEn = "Tracks benchmark index performance",
        colorHex = 0xFF4F6D7A,
    ),
    FIXED_INCOME(
        id = "FIXED_INCOME",
        titleAr = "الدخل الثابت",
        titleEn = "Fixed Income",
        subtitleAr = "أذون خزانة وسندات وصناديق نقدية بعوائد دورية",
        subtitleEn = "Treasury bills, sovereign notes & money-market yields",
        riskSummaryAr = "مخاطرة منخفضة وسيولة عالية",
        riskSummaryEn = "Low volatility & predictable yield horizon",
        expectedReturnRangeAr = "عائد سنوي استرشادي 18% – 24%",
        expectedReturnRangeEn = "Indicative annualized yield 18% – 24%",
        colorHex = 0xFF6E4A1F,
    ),
}

@Keep
enum class TimeframeRange(val code: String, val labelAr: String, val labelEn: String) {
    DAY_1("1D", "يومي", "1D"),
    WEEK_1("1W", "أسبوعي", "1W"),
    MONTH_1("1M", "شهري", "1M"),
    YEAR_1("1Y", "سنوي", "1Y"),
}

@Keep
enum class MarketFilterTab(val labelAr: String, val labelEn: String) {
    ALL("الكل", "All"),
    TRENDING("الأكثر تداولاً", "Trending"),
    GAINERS("الأعلى ارتفاعاً", "Top Gainers"),
    LOSERS("الأكثر تراجعاً", "Top Losers"),
}

@Keep
enum class RiskLevel(val labelAr: String, val labelEn: String) {
    LOW("منخفض", "Low"),
    MEDIUM("متوسط", "Moderate"),
    HIGH("مرتفع", "High"),
}

@Keep
enum class OrderSide(val labelAr: String, val labelEn: String) {
    BUY("شراء", "Buy"),
    SELL("بيع", "Sell"),
}

@Keep
enum class OrderInputMode(val labelAr: String, val labelEn: String) {
    QUANTITY("بالكمية (وحدة/سهم)", "By Units / Shares"),
    AMOUNT("بالمبلغ (ج.م)", "By Amount (EGP)"),
}

@Keep
enum class OrderExecutionMode(val labelAr: String, val labelEn: String) {
    INSTANT_MARKET("تنفيذ فوري بسعر السوق التجريبي", "Instant Market Simulation"),
    QUEUED_PENDING("إرسال كأمر معلّق (Pending)", "Submit as Pending Order"),
}

@Keep
enum class InvestmentOrderStatus(val labelAr: String, val labelEn: String) {
    PENDING("قيد الانتظار", "Pending"),
    COMPLETED("مكتمل", "Completed"),
    REJECTED("مرفوض", "Rejected"),
    CANCELLED("ملغي", "Cancelled"),
}

@Keep
enum class InvestmentTransactionType(val labelAr: String, val labelEn: String) {
    BUY("أمر شراء", "Buy Trade"),
    SELL("أمر بيع", "Sell Trade"),
    VIRTUAL_TOP_UP("شحن رصيد افتراضي", "Virtual Top-Up"),
    VIRTUAL_RESET("إعادة ضبط المحفظة", "Portfolio Reset"),
}

@Keep
data class AssetPricePoint(
    val label: String,
    val priceEgp: Double,
)

@Keep
data class InvestmentAsset(
    val id: String,
    val symbol: String,
    val nameAr: String,
    val nameEn: String,
    val category: InvestmentCategory,
    val sectorAr: String,
    val sectorEn: String,
    val issuerAr: String,
    val issuerEn: String,
    val badgeColorHex: Long,
    val currentPriceEgp: Double,
    val previousCloseEgp: Double,
    val dayHighEgp: Double,
    val dayLowEgp: Double,
    val yearHighEgp: Double,
    val yearLowEgp: Double,
    val marketCapOrAumAr: String,
    val marketCapOrAumEn: String,
    val metricLabelAr: String,
    val metricLabelEn: String,
    val metricValue: String,
    val dividendOrYieldPct: Double,
    val expenseRatioPct: Double,
    val riskLevel: RiskLevel,
    val isShariahCompliant: Boolean,
    val isTrending: Boolean,
    val descriptionAr: String,
    val descriptionEn: String,
    val history1D: List<AssetPricePoint>,
    val history1W: List<AssetPricePoint>,
    val history1M: List<AssetPricePoint>,
    val history1Y: List<AssetPricePoint>,
) {
    val dayChangeEgp: Double
        get() = currentPriceEgp - previousCloseEgp

    val dayChangePct: Double
        get() = if (previousCloseEgp > 0.0) ((currentPriceEgp - previousCloseEgp) / previousCloseEgp) * 100.0 else 0.0

    fun historyFor(range: TimeframeRange): List<AssetPricePoint> = when (range) {
        TimeframeRange.DAY_1 -> history1D
        TimeframeRange.WEEK_1 -> history1W
        TimeframeRange.MONTH_1 -> history1M
        TimeframeRange.YEAR_1 -> history1Y
    }
}

@Keep
data class Holding(
    val assetId: String,
    val units: Double,
    val averageCostEgp: Double,
    val realizedPnlEgp: Double = 0.0,
)

@Keep
data class HoldingSnapshot(
    val asset: InvestmentAsset,
    val holding: Holding,
    val marketValueEgp: Double,
    val costBasisEgp: Double,
    val unrealizedPnlEgp: Double,
    val returnPct: Double,
    val allocationPct: Double,
)

@Keep
data class CategoryAllocation(
    val category: InvestmentCategory,
    val valueEgp: Double,
    val allocationPct: Double,
    val assetCount: Int,
)

@Keep
data class PortfolioPerformancePoint(
    val label: String,
    val valueEgp: Double,
)

@Keep
data class PortfolioSummary(
    val holdingsValueEgp: Double,
    val availableCashEgp: Double,
    val reservedCashEgp: Double,
    val totalInvestedCostEgp: Double,
    val totalUnrealizedPnlEgp: Double,
    val totalRealizedPnlEgp: Double,
    val dayChangeEgp: Double,
    val dayChangePct: Double,
    val holdingSnapshots: List<HoldingSnapshot>,
    val categoryAllocations: List<CategoryAllocation>,
) {
    val totalPortfolioValueEgp: Double
        get() = holdingsValueEgp + availableCashEgp + reservedCashEgp

    val totalPnlEgp: Double
        get() = totalUnrealizedPnlEgp + totalRealizedPnlEgp

    val roiPct: Double
        get() = if (totalInvestedCostEgp > 0.0) (totalUnrealizedPnlEgp / totalInvestedCostEgp) * 100.0 else 0.0
}

@Keep
data class OrderBreakdown(
    val side: OrderSide,
    val inputMode: OrderInputMode,
    val units: Double,
    val unitPriceEgp: Double,
    val grossAmountEgp: Double,
    val brokerageFeeEgp: Double,
    val clearingFeeEgp: Double,
    val totalFeeEgp: Double,
    val netTotalEgp: Double,
)

@Keep
data class InvestmentOrder(
    val id: String,
    val assetId: String,
    val symbol: String,
    val assetNameAr: String,
    val assetNameEn: String,
    val category: InvestmentCategory,
    val side: OrderSide,
    val inputMode: OrderInputMode,
    val executionMode: OrderExecutionMode,
    val units: Double,
    val unitPriceEgp: Double,
    val grossAmountEgp: Double,
    val feeEgp: Double,
    val netTotalEgp: Double,
    val status: InvestmentOrderStatus,
    val statusNoteAr: String,
    val statusNoteEn: String,
    val createdAtMs: Long,
)

@Keep
data class InvestmentTransaction(
    val id: String,
    val type: InvestmentTransactionType,
    val assetId: String? = null,
    val symbol: String? = null,
    val titleAr: String,
    val titleEn: String,
    val grossAmountEgp: Double,
    val feeEgp: Double,
    val netAmountEgp: Double,
    val status: InvestmentOrderStatus,
    val referenceOrderId: String? = null,
    val createdAtMs: Long,
)

@Keep
data class InvestmentSettings(
    val language: InvestmentLanguage = InvestmentLanguage.AR,
    val darkMode: Boolean = false,
    val liveMarketSimulation: Boolean = true,
)

@Keep
data class InvestmentAccountData(
    val virtualCashEgp: Double = DEFAULT_VIRTUAL_CASH_EGP,
    val reservedCashEgp: Double = 0.0,
    val holdings: List<Holding> = emptyList(),
    val orders: List<InvestmentOrder> = emptyList(),
    val transactions: List<InvestmentTransaction> = emptyList(),
    val watchlistIds: Set<String> = emptySet(),
    val settings: InvestmentSettings = InvestmentSettings(),
    val targetAssetAllocations: Map<String, Double> = emptyMap(),
) {
    companion object {
        const val DEFAULT_VIRTUAL_CASH_EGP = 100_000.0
    }
}

@Keep
enum class RebalanceActionType(val labelAr: String, val labelEn: String) {
    BUY("شراء لتعزيز الوزن", "Buy to Increase"),
    SELL("بيع لتخفيف الوزن", "Sell to Trim"),
    HOLD("متوازن (ضمن النطاق)", "On Target (Hold)"),
}

@Keep
enum class RebalancePreset(val labelAr: String, val labelEn: String) {
    EQUAL_WEIGHT("توزيع متساوٍ", "Equal Weight"),
    CURRENT_MIX("التوزيع الحالي", "Current Mix"),
    GOLD_ANCHOR("محفظة متوازنة بالذهب", "Gold-Anchored Mix"),
}

@Keep
data class RebalanceSuggestionItem(
    val asset: InvestmentAsset,
    val ownedUnits: Double,
    val currentValueEgp: Double,
    val currentPct: Double,
    val targetPct: Double,
    val targetValueEgp: Double,
    val driftPct: Double,
    val deltaEgp: Double,
    val actionType: RebalanceActionType,
    val suggestedOrderAmountEgp: Double,
    val suggestedUnits: Double,
    val isFullExitSell: Boolean,
    val estimatedFeeEgp: Double,
    val estimatedNetImpactEgp: Double,
    val statusNoteAr: String,
    val statusNoteEn: String,
)

@Keep
data class RebalancePlan(
    val rebalanceBaseEgp: Double = 0.0,
    val includeAvailableCash: Boolean = false,
    val targetSumPct: Double = 0.0,
    val isTargetSumValid: Boolean = false,
    val maxAbsDriftPct: Double = 0.0,
    val totalBuyEgp: Double = 0.0,
    val totalSellEgp: Double = 0.0,
    val estimatedTotalFeesEgp: Double = 0.0,
    val projectedRemainingCashEgp: Double = 0.0,
    val hasCashShortfallAfterSells: Boolean = false,
    val items: List<RebalanceSuggestionItem> = emptyList(),
) {
    val actionableCount: Int
        get() = items.count { it.actionType != RebalanceActionType.HOLD }
}

@Keep
data class RebalanceExecutionSummary(
    val executedOrders: List<InvestmentOrder>,
    val completedCount: Int,
    val rejectedCount: Int,
    val totalVolumeEgp: Double,
)

@Keep
data class GrowthSimulationInput(
    val initialInvestmentEgp: Double,
    val monthlyContributionEgp: Double,
    val annualReturnPct: Double,
    val horizonYears: Int,
)

@Keep
data class GrowthSimulationResult(
    val projectedValueEgp: Double,
    val totalContributedEgp: Double,
    val estimatedGainEgp: Double,
    val yearlyPoints: List<PortfolioPerformancePoint>,
)

@Keep
enum class FinancialNewsTopic(
    val labelAr: String,
    val labelEn: String,
    val queryFocus: String,
) {
    ALL(
        labelAr = "الكل",
        labelEn = "All",
        queryFocus = "global gold spot XAU/USD prices, Egypt gold 24K/21K market, EGX30 financial stocks, ETFs, and central bank interest rate news",
    ),
    GOLD(
        labelAr = "الذهب والسلع",
        labelEn = "Gold & Bullion",
        queryFocus = "latest XAU/USD global spot gold price, bullion demand, and Egypt 24K/21K gold market movements today",
    ),
    EQUITIES_FUNDS(
        labelAr = "الأسهم والصناديق",
        labelEn = "Stocks & Funds",
        queryFocus = "latest Egyptian Exchange EGX30 stocks, ETFs, mutual funds, and banking/energy equity headlines today",
    ),
    MACRO_RATES(
        labelAr = "الفائدة والدخل الثابت",
        labelEn = "Rates & Fixed Income",
        queryFocus = "latest Federal Reserve and Central Bank of Egypt interest rate signals, inflation, treasury bills yields, and EGP/USD currency trends",
    ),
}

@Keep
data class FinancialNewsItem(
    val id: String,
    val headline: String,
    val snippet: String,
    val impact: NewsImpactDirection,
    val categoryTag: String,
    val publishedHint: String,
    val sourceTitle: String,
    val sourceUrl: String,
)

@Keep
data class FinancialNewsFeed(
    val topic: FinancialNewsTopic,
    val isArabic: Boolean,
    val macroSummary: String,
    val articles: List<FinancialNewsItem>,
    val groundingSources: List<MarketNewsSource>,
    val fetchedAtLabel: String,
)

sealed interface FinancialNewsUiState {
    data object Idle : FinancialNewsUiState
    data object Loading : FinancialNewsUiState
    data class Success(val feed: FinancialNewsFeed) : FinancialNewsUiState
    data class Error(val message: String) : FinancialNewsUiState
}

