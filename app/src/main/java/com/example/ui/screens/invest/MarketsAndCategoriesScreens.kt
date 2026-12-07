package com.example.ui.screens.invest

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.InvestmentAccountingEngine
import com.example.model.FinancialNewsTopic
import com.example.model.FinancialNewsUiState
import com.example.model.HoldingSnapshot
import com.example.model.InvestmentAsset
import com.example.model.InvestmentCategory
import com.example.model.MarketFilterTab
import com.example.model.OrderSide
import com.example.model.PortfolioPerformancePoint
import com.example.model.TimeframeRange
import com.example.ui.state.InvestmentUiState
import com.example.ui.theme.AppText
import kotlinx.coroutines.launch

@Composable
fun InvestmentMarketsScreen(
    uiState: InvestmentUiState,
    onSearchChange: (String) -> Unit,
    onSelectFilterTab: (MarketFilterTab) -> Unit,
    onSelectCategory: (InvestmentCategory?) -> Unit,
    onOpenCategoryDetail: (InvestmentCategory) -> Unit,
    onOpenAsset: (InvestmentAsset) -> Unit,
    onToggleWatchlist: (String) -> Unit,
    onEnsureNewsLoaded: () -> Unit = {},
    onSelectNewsTopic: (FinancialNewsTopic) -> Unit = {},
    onRefreshNews: () -> Unit = {},
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val assets = uiState.filteredMarketAssets
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var showAllNewsArticles by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.autoFetchNews, uiState.newsState, uiState.isArabic) {
        if (uiState.autoFetchNews && uiState.newsState is FinancialNewsUiState.Idle) {
            onEnsureNewsLoaded()
        }
    }

    val headerItemsCount = 3 + if (uiState.selectedCategory != null) 1 else 0
    val assetItemsCount = if (assets.isEmpty()) 1 else assets.size
    val newsItemIndex = headerItemsCount + assetItemsCount

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("invest_markets_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            OutlinedTextField(
                value = uiState.marketSearchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invest_markets_search_input"),
                placeholder = {
                    Text(
                        text = tr("ابحث بالرمز أو الاسم أو القطاع (مثل COMI, KGD24)...", "Search symbol, name, or sector..."),
                        style = AppText.body.copy(color = p.secondaryText, fontSize = 12.5.sp),
                    )
                },
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = p.secondaryText)
                },
                trailingIcon = if (uiState.marketSearchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = tr("مسح البحث", "Clear"), tint = p.secondaryText)
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = p.surface,
                    unfocusedContainerColor = p.surface,
                    focusedBorderColor = p.accentBrass,
                    unfocusedBorderColor = p.border,
                    focusedTextColor = p.primaryText,
                    unfocusedTextColor = p.primaryText,
                ),
            )
        }

        // Trending / Gainers / Losers / All filter bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MarketFilterTab.entries.forEach { tab ->
                    val selected = tab == uiState.selectedMarketFilter
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFilterTab(tab) },
                        modifier = Modifier.testTag("invest_market_filter_${tab.name}"),
                        label = {
                            Text(
                                text = if (isAr) tab.labelAr else tab.labelEn,
                                style = AppText.body.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.heroContainer,
                            selectedLabelColor = Color.White,
                            containerColor = p.surface,
                            labelColor = p.primaryText,
                        ),
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = {
                        coroutineScope.launch {
                            listState.animateScrollToItem(newsItemIndex)
                        }
                    },
                    modifier = Modifier.testTag("invest_markets_jump_news_chip"),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Newspaper,
                            contentDescription = null,
                            tint = p.accentBrass,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = {
                        Text(
                            text = tr("أخبار السوق", "Market News"),
                            style = AppText.body.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = p.surfaceElevated,
                        labelColor = p.accentBrass,
                    ),
                )
            }
        }

        // Category pills for Stocks, Gold, Mutual Funds, ETFs, Fixed Income
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = uiState.selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    modifier = Modifier.testTag("invest_cat_chip_ALL"),
                    label = {
                        Text(
                            text = tr("كل الفئات", "All Classes"),
                            style = AppText.body.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = p.accentBrass,
                        selectedLabelColor = Color.White,
                        containerColor = p.surfaceElevated,
                        labelColor = p.primaryText,
                    ),
                )
                InvestmentCategory.entries.forEach { cat ->
                    val selected = uiState.selectedCategory == cat
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(if (selected) null else cat) },
                        modifier = Modifier.testTag("invest_cat_chip_${cat.id}"),
                        label = {
                            Text(
                                text = if (isAr) cat.titleAr else cat.titleEn,
                                style = AppText.body.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.accentBrass,
                            selectedLabelColor = Color.White,
                            containerColor = p.surfaceElevated,
                            labelColor = p.primaryText,
                        ),
                    )
                }
            }
        }

        // Selected category info strip with drilldown button to dedicated Category interface
        uiState.selectedCategory?.let { cat ->
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invest_selected_category_banner"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = p.surfaceElevated),
                    border = BorderStroke(1.dp, Color(cat.colorHex).copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAr) cat.titleAr else cat.titleEn,
                                style = AppText.display.copy(fontSize = 15.sp, color = p.primaryText),
                            )
                            Text(
                                text = if (isAr) cat.subtitleAr else cat.subtitleEn,
                                style = AppText.body.copy(fontSize = 11.5.sp, color = p.secondaryText),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { onOpenCategoryDetail(cat) },
                            modifier = Modifier.testTag("invest_open_category_detail_btn"),
                        ) {
                            Text(
                                text = tr("دليل الفئة", "Class Info"),
                                style = AppText.body.copy(
                                    color = p.accentBrass,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                ),
                            )
                        }
                    }
                }
            }
        }

        if (assets.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = p.surface),
                    border = BorderStroke(1.dp, p.border),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = tr("لا توجد أصول مطابقة لبحثك", "No matching instruments found"),
                            style = AppText.display.copy(fontSize = 15.sp, color = p.primaryText),
                        )
                        OutlinedButton(onClick = {
                            onSearchChange("")
                            onSelectCategory(null)
                            onSelectFilterTab(MarketFilterTab.ALL)
                        }) {
                            Text(tr("إعادة تعيين التصفية", "Reset Filters"))
                        }
                    }
                }
            }
        } else {
            items(assets, key = { it.id }) { asset ->
                AssetMarketRowCard(
                    asset = asset,
                    isWatchlisted = asset.id in uiState.accountData.watchlistIds,
                    onOpenAsset = { onOpenAsset(asset) },
                    onToggleWatchlist = { onToggleWatchlist(asset.id) },
                )
            }
        }

        // Financial & Gold Market News Section inside Markets Tab
        marketsFinancialNewsItems(
            newsState = uiState.newsState,
            selectedTopic = uiState.newsTopic,
            showAllArticles = showAllNewsArticles,
            onToggleShowAll = { showAllNewsArticles = !showAllNewsArticles },
            onSelectTopic = { topic ->
                showAllNewsArticles = false
                onSelectNewsTopic(topic)
            },
            onRefresh = onRefreshNews,
        )
    }
}

@Composable
fun InvestmentCategoryDetailScreen(
    category: InvestmentCategory,
    assets: List<InvestmentAsset>,
    watchlistIds: Set<String>,
    onBack: () -> Unit,
    onOpenAsset: (InvestmentAsset) -> Unit,
    onToggleWatchlist: (String) -> Unit,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val catTint = Color(category.colorHex)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(p.background)
            .testTag("invest_category_detail_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("invest_cat_detail_back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = tr("رجوع", "Back"),
                        tint = p.primaryText,
                    )
                }
                Text(
                    text = if (isAr) category.titleAr else category.titleEn,
                    style = AppText.display.copy(fontSize = 20.sp, color = p.primaryText),
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = p.surface),
                border = BorderStroke(1.dp, catTint.copy(alpha = 0.5f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isAr) category.subtitleAr else category.subtitleEn,
                        style = AppText.body.copy(color = p.primaryText, fontSize = 13.5.sp),
                    )
                    InfoPairRow(
                        label = tr("ملف المخاطر", "Risk Profile"),
                        value = if (isAr) category.riskSummaryAr else category.riskSummaryEn,
                    )
                    InfoPairRow(
                        label = tr("طبيعة العائد المتوقع", "Return Characteristic"),
                        value = if (isAr) category.expectedReturnRangeAr else category.expectedReturnRangeEn,
                    )
                    InfoPairRow(
                        label = tr("عدد الأدوات المتاحة", "Available Instruments"),
                        value = "${assets.size}",
                    )
                }
            }
        }

        items(assets, key = { it.id }) { asset ->
            AssetMarketRowCard(
                asset = asset,
                isWatchlisted = asset.id in watchlistIds,
                onOpenAsset = { onOpenAsset(asset) },
                onToggleWatchlist = { onToggleWatchlist(asset.id) },
            )
        }
    }
}

@Composable
fun InvestmentAssetDetailScreen(
    asset: InvestmentAsset,
    holdingSnapshot: HoldingSnapshot?,
    isWatchlisted: Boolean,
    onBack: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onStartTrade: (OrderSide) -> Unit,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    var selectedRange by rememberSaveable { mutableStateOf(TimeframeRange.MONTH_1) }
    val historyPoints = asset.historyFor(selectedRange).map {
        PortfolioPerformancePoint(label = it.label, valueEgp = it.priceEgp)
    }
    val isGain = asset.dayChangePct >= 0.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.background)
            .testTag("invest_asset_detail_screen"),
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("invest_asset_back_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = tr("رجوع", "Back"),
                                tint = p.primaryText,
                            )
                        }
                        AssetBadgeAvatar(symbol = asset.symbol, colorHex = asset.badgeColorHex, size = 38.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = asset.symbol,
                                style = AppText.display.copy(fontSize = 18.sp, color = p.primaryText),
                            )
                            Text(
                                text = if (isAr) asset.nameAr else asset.nameEn,
                                style = AppText.body.copy(fontSize = 12.sp, color = p.secondaryText),
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleWatchlist,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("invest_detail_watchlist_btn"),
                    ) {
                        Icon(
                            imageVector = if (isWatchlisted) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = tr("متابعة", "Watchlist"),
                            tint = if (isWatchlisted) p.lossText else p.secondaryText,
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = p.surface),
                    border = BorderStroke(1.dp, p.border),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = tr("السعر الاسترشادي الحالي (محاكاة)", "Current Simulated Quote"),
                                    style = AppText.body.copy(color = p.secondaryText, fontSize = 11.5.sp),
                                )
                                Text(
                                    text = formatEgp(asset.currentPriceEgp, isAr),
                                    modifier = Modifier.testTag("invest_detail_price"),
                                    style = AppText.display.copy(fontSize = 24.sp, color = p.primaryText),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isGain) p.gainBackground else p.lossBackground)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "${formatSignedEgp(asset.dayChangeEgp, isAr)} (${formatSignedPct(asset.dayChangePct)})",
                                    style = AppText.body.copy(
                                        color = if (isGain) p.gainText else p.lossText,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                    ),
                                )
                            }
                        }
                        if (asset.isShariahCompliant) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Verified,
                                    contentDescription = null,
                                    tint = p.gainText,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tr("مصنّف متوافق مع الضوابط الشرعية (استرشادي)", "Screened Shariah-Compliant (Indicative)"),
                                    style = AppText.body.copy(color = p.gainText, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                )
                            }
                        }
                    }
                }
            }

            item {
                InvestmentLineChartCard(
                    title = tr("حركة السعر التاريخية", "Price History"),
                    subtitle = if (isAr) asset.issuerAr else asset.issuerEn,
                    points = historyPoints,
                    selectedRange = selectedRange,
                    onSelectRange = { selectedRange = it },
                    isGain = isGain,
                    chartTestTag = "invest_asset_chart",
                )
            }

            if (holdingSnapshot != null) {
                item {
                    val hGain = holdingSnapshot.unrealizedPnlEgp >= 0.0
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("invest_asset_position_card"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = p.surfaceElevated),
                        border = BorderStroke(1.dp, p.accentBrass.copy(alpha = 0.45f)),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = tr("مركزك الحالي في هذا الأصل", "Your Paper Position"),
                                style = AppText.display.copy(fontSize = 15.sp, color = p.primaryText),
                            )
                            InfoPairRow(
                                label = tr("عدد الوحدات / الأسهم", "Shares / Units"),
                                value = InvestmentAccountingEngine.formatUnits(holdingSnapshot.holding.units),
                            )
                            InfoPairRow(
                                label = tr("متوسط سعر الشراء", "Avg Purchase Price"),
                                value = formatEgp(holdingSnapshot.holding.averageCostEgp, isAr),
                            )
                            InfoPairRow(
                                label = tr("القيمة السوقية", "Market Value"),
                                value = formatEgp(holdingSnapshot.marketValueEgp, isAr),
                            )
                            InfoPairRow(
                                label = tr("الربح / الخسارة غير المحققة", "Unrealized P&L"),
                                value = "${formatSignedEgp(holdingSnapshot.unrealizedPnlEgp, isAr)} (${formatSignedPct(holdingSnapshot.returnPct)})",
                                valueColor = if (hGain) p.gainText else p.lossText,
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = p.surface),
                    border = BorderStroke(1.dp, p.border),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = tr("المؤشرات والبيانات المالية", "Financial Metrics & Profile"),
                            style = AppText.display.copy(fontSize = 15.sp, color = p.primaryText),
                        )
                        InfoPairRow(
                            label = tr("الفئة والقطاع", "Class & Sector"),
                            value = if (isAr) "${asset.category.titleAr} · ${asset.sectorAr}" else "${asset.category.titleEn} · ${asset.sectorEn}",
                        )
                        InfoPairRow(
                            label = tr("أدنى / أعلى اليوم", "Day Range"),
                            value = "${formatEgp(asset.dayLowEgp, isAr)} - ${formatEgp(asset.dayHighEgp, isAr)}",
                        )
                        InfoPairRow(
                            label = tr("نطاق 52 أسبوعاً", "52W Range"),
                            value = "${formatEgp(asset.yearLowEgp, isAr)} - ${formatEgp(asset.yearHighEgp, isAr)}",
                        )
                        InfoPairRow(
                            label = tr("الحجم / القيمة", "Size / Benchmark"),
                            value = if (isAr) asset.marketCapOrAumAr else asset.marketCapOrAumEn,
                        )
                        InfoPairRow(
                            label = if (isAr) asset.metricLabelAr else asset.metricLabelEn,
                            value = asset.metricValue,
                        )
                        InfoPairRow(
                            label = tr("درجة المخاطر", "Risk Level"),
                            value = if (isAr) asset.riskLevel.labelAr else asset.riskLevel.labelEn,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isAr) asset.descriptionAr else asset.descriptionEn,
                            style = AppText.body.copy(color = p.secondaryText, fontSize = 12.5.sp),
                        )
                    }
                }
            }
        }

        // Sticky Buy / Sell Bottom Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = { onStartTrade(OrderSide.BUY) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("invest_detail_buy_btn"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = p.gainText, contentColor = Color.White),
            ) {
                Text(
                    text = tr("شراء ${asset.symbol}", "Buy ${asset.symbol}"),
                    style = AppText.body.copy(color = Color.White, fontWeight = FontWeight.ExtraBold),
                )
            }
            OutlinedButton(
                onClick = { onStartTrade(OrderSide.SELL) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("invest_detail_sell_btn"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, p.lossText),
            ) {
                Text(
                    text = tr("بيع ${asset.symbol}", "Sell ${asset.symbol}"),
                    style = AppText.body.copy(color = p.lossText, fontWeight = FontWeight.ExtraBold),
                )
            }
        }
    }
}

@Composable
fun InfoPairRow(
    label: String,
    value: String,
    valueColor: Color? = null,
) {
    val p = LocalInvestPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = AppText.body.copy(color = p.secondaryText, fontSize = 12.sp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = AppText.body.copy(
                color = valueColor ?: p.primaryText,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
            ),
        )
    }
}
