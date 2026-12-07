package com.example.ui.screens.invest

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.InvestmentAsset
import com.example.model.InvestmentCategory
import com.example.model.InvestmentHubTab
import com.example.model.TimeframeRange
import com.example.ui.state.InvestmentUiState
import com.example.ui.theme.AppColors
import com.example.ui.theme.AppText

@Composable
fun InvestmentOverviewScreen(
    uiState: InvestmentUiState,
    onSelectTimeframe: (TimeframeRange) -> Unit,
    onNavigateTab: (InvestmentHubTab) -> Unit,
    onOpenCategory: (InvestmentCategory) -> Unit,
    onOpenAsset: (InvestmentAsset) -> Unit,
    onToggleWatchlist: (String) -> Unit,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val summary = uiState.portfolioSummary
    val isGain = summary.totalPnlEgp >= 0.0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("invest_overview_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PaperTradingStatusBanner()
        }

        // Hero Portfolio Dashboard Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invest_portfolio_hero_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = p.heroContainer),
                border = BorderStroke(1.dp, p.accentBrass.copy(alpha = 0.45f)),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = tr("إجمالي قيمة المحفظة الاستثمارية", "Total Investment Portfolio Value"),
                                style = AppText.body.copy(
                                    color = p.heroContent.copy(alpha = 0.78f),
                                    fontSize = 12.sp,
                                ),
                            )
                            Text(
                                text = formatEgp(summary.totalPortfolioValueEgp, isAr),
                                modifier = Modifier.testTag("invest_hero_total_value"),
                                style = AppText.display.copy(
                                    color = p.heroContent,
                                    fontSize = 26.sp,
                                ),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isGain) AppColors.LiveGainDark.copy(alpha = 0.16f) else p.lossBackground,
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "${formatSignedEgp(summary.totalPnlEgp, isAr, decimals = 0)} (${formatSignedPct(summary.roiPct)})",
                                modifier = Modifier.testTag("invest_hero_roi_badge"),
                                style = AppText.body.copy(
                                    color = if (isGain) AppColors.LiveGainDark else p.lossText,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.5.sp,
                                ),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HeroMetricTile(
                            label = tr("الرصيد النقدي المتاح", "Available Cash"),
                            value = formatEgp(summary.availableCashEgp, isAr, decimals = 0),
                            modifier = Modifier.weight(1f).testTag("invest_hero_available_cash"),
                        )
                        HeroMetricTile(
                            label = tr("رأس المال المستثمر", "Invested Cost"),
                            value = formatEgp(summary.totalInvestedCostEgp, isAr, decimals = 0),
                            modifier = Modifier.weight(1f),
                        )
                        HeroMetricTile(
                            label = tr("القيمة السوقية للأصول", "Market Value"),
                            value = formatEgp(summary.holdingsValueEgp, isAr, decimals = 0),
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { onNavigateTab(InvestmentHubTab.MARKETS) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("invest_overview_explore_markets_btn"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppColors.BrassLight,
                                contentColor = AppColors.Ink,
                            ),
                        ) {
                            Text(
                                text = tr("استكشف الأسواق", "Explore Markets"),
                                style = AppText.body.copy(
                                    color = AppColors.Ink,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                ),
                            )
                        }
                        OutlinedButton(
                            onClick = { onNavigateTab(InvestmentHubTab.AI_ASSISTANT) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("invest_overview_open_ai_btn"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, AppColors.BrassLight.copy(alpha = 0.65f)),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = AppColors.BrassLight,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tr("المساعد الذكي", "AI Assistant"),
                                style = AppText.body.copy(
                                    color = p.heroContent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                ),
                            )
                        }
                    }
                }
            }
        }

        // Interactive Portfolio Performance Chart (1D, 1W, 1M, 1Y)
        item {
            InvestmentLineChartCard(
                title = tr("أداء المحفظة الاستثمارية", "Portfolio Performance"),
                subtitle = tr(
                    "محاكاة التغير عبر الفترات (يومي / أسبوعي / شهري / سنوي)",
                    "Interactive return curve across Daily, Weekly, Monthly & Yearly views",
                ),
                points = uiState.portfolioChartPoints,
                selectedRange = uiState.selectedTimeframe,
                onSelectRange = onSelectTimeframe,
                isGain = isGain,
                chartTestTag = "invest_portfolio_chart",
            )
        }

        // 5 Dedicated Investment Categories
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tr("فئات الاستثمار الخمس", "Investment Categories"),
                        style = AppText.display.copy(fontSize = 16.sp, color = p.primaryText),
                    )
                    Text(
                        text = tr("كل الأسواق ◀", "All Markets"),
                        modifier = Modifier
                            .clickable { onNavigateTab(InvestmentHubTab.MARKETS) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        style = AppText.body.copy(
                            color = p.accentBrass,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                        ),
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("invest_categories_row"),
                ) {
                    items(InvestmentCategory.entries, key = { it.id }) { cat ->
                        val catAssets = uiState.assets.filter { it.category == cat }
                        CategoryShowcaseCard(
                            category = cat,
                            assetCount = catAssets.size,
                            onClick = { onOpenCategory(cat) },
                        )
                    }
                }
            }
        }

        // Trending Highlights
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tr("أصول رائجة للمتابعة", "Trending Instruments"),
                        style = AppText.display.copy(fontSize = 16.sp, color = p.primaryText),
                    )
                    Text(
                        text = tr("قائمة المتابعة", "Watchlist"),
                        modifier = Modifier
                            .clickable { onNavigateTab(InvestmentHubTab.WATCHLIST) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        style = AppText.body.copy(color = p.accentBrass, fontWeight = FontWeight.Bold, fontSize = 12.sp),
                    )
                }
            }
        }

        items(uiState.assets.filter { it.isTrending }.take(4), key = { it.id }) { asset ->
            AssetMarketRowCard(
                asset = asset,
                isWatchlisted = asset.id in uiState.accountData.watchlistIds,
                onOpenAsset = { onOpenAsset(asset) },
                onToggleWatchlist = { onToggleWatchlist(asset.id) },
            )
        }

        // Recent Investment Transactions
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invest_recent_transactions_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = p.surface),
                border = BorderStroke(1.dp, p.border),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = tr("أحدث المعاملات الاستثمارية", "Recent Investment Activity"),
                            style = AppText.display.copy(fontSize = 15.5.sp, color = p.primaryText),
                        )
                        Text(
                            text = tr("السجل الكامل", "View All"),
                            modifier = Modifier
                                .clickable { onNavigateTab(InvestmentHubTab.TRANSACTIONS) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("invest_view_all_tx_link"),
                            style = AppText.body.copy(color = p.accentBrass, fontWeight = FontWeight.Bold, fontSize = 12.sp),
                        )
                    }

                    val recentTx = uiState.accountData.transactions.take(4)
                    if (recentTx.isEmpty()) {
                        Text(
                            text = tr("لم تُنفّذ عمليات استثمارية تجريبية بعد.", "No paper transactions executed yet."),
                            style = AppText.body.copy(color = p.secondaryText, fontSize = 12.sp),
                        )
                    } else {
                        recentTx.forEach { tx ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(p.surfaceElevated)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isAr) tx.titleAr else tx.titleEn,
                                        style = AppText.body.copy(
                                            color = p.primaryText,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (tx.feeEgp > 0.0) {
                                            tr("رسوم تقديرية: ${formatEgp(tx.feeEgp, true)}", "Est. fee: ${formatEgp(tx.feeEgp, false)}")
                                        } else {
                                            tr("بدون رسوم", "No fee")
                                        },
                                        style = AppText.body.copy(color = p.secondaryText, fontSize = 10.5.sp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatEgp(tx.netAmountEgp, isAr, decimals = 0),
                                        style = AppText.body.copy(
                                            color = p.primaryText,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.5.sp,
                                        ),
                                    )
                                    OrderStatusBadge(status = tx.status)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = AppText.body.copy(
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 10.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = AppText.body.copy(
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CategoryShowcaseCard(
    category: InvestmentCategory,
    assetCount: Int,
    onClick: () -> Unit,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val icon: ImageVector = when (category) {
        InvestmentCategory.STOCKS -> Icons.Outlined.ShowChart
        InvestmentCategory.GOLD -> Icons.Outlined.WorkspacePremium
        InvestmentCategory.MUTUAL_FUNDS -> Icons.Outlined.PieChart
        InvestmentCategory.ETFS -> Icons.Outlined.BarChart
        InvestmentCategory.FIXED_INCOME -> Icons.Outlined.AccountBalance
    }
    val tint = Color(category.colorHex)

    Card(
        modifier = Modifier
            .width(152.dp)
            .testTag("invest_category_card_${category.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = p.surface),
        border = BorderStroke(1.dp, p.border),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = if (isAr) category.titleAr else category.titleEn,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = "$assetCount",
                    style = AppText.body.copy(
                        color = p.secondaryText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                    ),
                )
            }
            Text(
                text = if (isAr) category.titleAr else category.titleEn,
                style = AppText.display.copy(fontSize = 14.5.sp, color = p.primaryText),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (isAr) category.expectedReturnRangeAr else category.expectedReturnRangeEn,
                style = AppText.body.copy(color = p.secondaryText, fontSize = 10.5.sp, lineHeight = 14.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
