package com.example.ui.screens.invest

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.InvestmentAccountingEngine
import com.example.model.HoldingSnapshot
import com.example.model.InvestmentAsset
import com.example.model.OrderSide
import com.example.ui.state.InvestmentUiState
import com.example.ui.theme.AppText
import java.util.Locale

@Composable
fun InvestmentPortfolioScreen(
    uiState: InvestmentUiState,
    onOpenAsset: (InvestmentAsset) -> Unit,
    onTradeAsset: (InvestmentAsset, OrderSide) -> Unit,
    onExploreMarkets: () -> Unit,
    onOpenRebalance: () -> Unit = {},
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val summary = uiState.portfolioSummary
    val isGain = summary.totalPnlEgp >= 0.0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("invest_portfolio_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PaperTradingStatusBanner()
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = p.surface),
                border = BorderStroke(1.dp, p.border),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = tr("ملخص المحفظة الاستثمارية", "Portfolio Summary"),
                        style = AppText.display.copy(fontSize = 17.sp, color = p.primaryText),
                    )
                    InfoPairRow(
                        label = tr("إجمالي قيمة الأصول", "Holdings Market Value"),
                        value = formatEgp(summary.holdingsValueEgp, isAr),
                    )
                    InfoPairRow(
                        label = tr("التكلفة الإجمالية للشراء", "Total Cost Basis"),
                        value = formatEgp(summary.totalInvestedCostEgp, isAr),
                    )
                    InfoPairRow(
                        label = tr("صافي الربح / الخسارة (P&L)", "Total Profit & Loss"),
                        value = "${formatSignedEgp(summary.totalPnlEgp, isAr)} (${formatSignedPct(summary.roiPct)})",
                        valueColor = if (isGain) p.gainText else p.lossText,
                    )
                    InfoPairRow(
                        label = tr("النقد المتاح / المحجوز", "Available / Reserved Cash"),
                        value = "${formatEgp(summary.availableCashEgp, isAr, 0)} / ${formatEgp(summary.reservedCashEgp, isAr, 0)}",
                    )
                }
            }
        }

        item {
            PortfolioAllocationDonutChart(
                allocations = summary.categoryAllocations,
                totalHoldingsValueEgp = summary.holdingsValueEgp,
            )
        }

        item {
            val plan = uiState.rebalancePlan
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invest_portfolio_rebalance_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = p.surface),
                border = BorderStroke(1.dp, p.accentBrass.copy(alpha = 0.5f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(p.accentBrassSoft)
                                .padding(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Balance,
                                contentDescription = null,
                                tint = p.accentBrass,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("إعادة توازن المحفظة (Rebalance)", "Portfolio Rebalance Tool"),
                                style = AppText.display.copy(fontSize = 15.sp, color = p.primaryText),
                            )
                            Text(
                                text = if (plan.actionableCount > 0) {
                                    tr(
                                        "أقصى انحراف ${String.format(Locale.US, "%.1f%%", plan.maxAbsDriftPct)} · ${plan.actionableCount} أوامر مقترحة",
                                        "Max drift ${String.format(Locale.US, "%.1f%%", plan.maxAbsDriftPct)} · ${plan.actionableCount} suggested trades",
                                    )
                                } else {
                                    tr(
                                        "حدّد الأوزان المستهدفة وحافظ على توازن محفظتك",
                                        "Set target allocation % and keep holdings balanced",
                                    )
                                },
                                style = AppText.body.copy(fontSize = 11.5.sp, color = p.secondaryText),
                            )
                        }
                    }
                    Button(
                        onClick = onOpenRebalance,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("invest_open_rebalance_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = p.accentBrass,
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(Icons.Outlined.Balance, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tr("ضبط الأوزان وإعادة التوازن", "Rebalance Portfolio"),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = tr(
                    "الأصول المملوكة (${summary.holdingSnapshots.size})",
                    "Owned Holdings (${summary.holdingSnapshots.size})",
                ),
                style = AppText.display.copy(fontSize = 16.sp, color = p.primaryText),
            )
        }

        if (summary.holdingSnapshots.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = p.surface),
                    border = BorderStroke(1.dp, p.border),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = tr("محفظتك لا تحتوي على أصول حالياً", "No holdings in your portfolio yet"),
                            style = AppText.display.copy(fontSize = 15.sp, color = p.primaryText),
                        )
                        Button(
                            onClick = onExploreMarkets,
                            colors = ButtonDefaults.buttonColors(containerColor = p.accentBrass, contentColor = Color.White),
                        ) {
                            Text(tr("ابدأ من الأسواق", "Explore Markets"))
                        }
                    }
                }
            }
        } else {
            items(summary.holdingSnapshots, key = { it.asset.id }) { snap ->
                HoldingDetailCard(
                    snapshot = snap,
                    onOpenDetail = { onOpenAsset(snap.asset) },
                    onBuyMore = { onTradeAsset(snap.asset, OrderSide.BUY) },
                    onSell = { onTradeAsset(snap.asset, OrderSide.SELL) },
                )
            }
        }
    }
}

@Composable
private fun HoldingDetailCard(
    snapshot: HoldingSnapshot,
    onOpenDetail: () -> Unit,
    onBuyMore: () -> Unit,
    onSell: () -> Unit,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val asset = snapshot.asset
    val isGain = snapshot.unrealizedPnlEgp >= 0.0

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("invest_holding_card_${asset.id}")
            .clickable(onClick = onOpenDetail),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = p.surface),
        border = BorderStroke(1.dp, p.border),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    AssetBadgeAvatar(symbol = asset.symbol, colorHex = asset.badgeColorHex, size = 38.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = asset.symbol,
                            style = AppText.display.copy(fontSize = 15.5.sp, color = p.primaryText),
                        )
                        Text(
                            text = if (isAr) asset.nameAr else asset.nameEn,
                            style = AppText.body.copy(fontSize = 12.sp, color = p.secondaryText),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatEgp(snapshot.marketValueEgp, isAr),
                        style = AppText.body.copy(fontWeight = FontWeight.ExtraBold, color = p.primaryText, fontSize = 14.sp),
                    )
                    Text(
                        text = "${formatSignedEgp(snapshot.unrealizedPnlEgp, isAr)} (${formatSignedPct(snapshot.returnPct)})",
                        style = AppText.body.copy(
                            color = if (isGain) p.gainText else p.lossText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                        ),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MiniStatChip(
                    label = tr("الوحدات", "Units"),
                    value = InvestmentAccountingEngine.formatUnits(snapshot.holding.units),
                    modifier = Modifier.weight(1f),
                )
                MiniStatChip(
                    label = tr("متوسط الشراء", "Avg Cost"),
                    value = formatEgp(snapshot.holding.averageCostEgp, isAr),
                    modifier = Modifier.weight(1f),
                )
                MiniStatChip(
                    label = tr("السعر الحالي", "Market"),
                    value = formatEgp(asset.currentPriceEgp, isAr),
                    modifier = Modifier.weight(1f),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = tr("الوزن في المحفظة", "Portfolio Weight"),
                        style = AppText.body.copy(color = p.secondaryText, fontSize = 11.sp),
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f%%", snapshot.allocationPct),
                        style = AppText.body.copy(color = p.primaryText, fontWeight = FontWeight.Bold, fontSize = 11.sp),
                    )
                }
                LinearProgressIndicator(
                    progress = { (snapshot.allocationPct / 100.0).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                    color = Color(asset.category.colorHex),
                    trackColor = p.surfaceElevated,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onBuyMore,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(tr("شراء إضافي", "Buy More"), color = p.gainText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onSell,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(tr("بيع", "Sell"), color = p.lossText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun MiniStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val p = LocalInvestPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(p.surfaceElevated)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Text(text = label, style = AppText.body.copy(color = p.secondaryText, fontSize = 10.sp))
        Text(
            text = value,
            style = AppText.body.copy(color = p.primaryText, fontWeight = FontWeight.Bold, fontSize = 11.5.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun InvestmentWatchlistScreen(
    uiState: InvestmentUiState,
    onOpenAsset: (InvestmentAsset) -> Unit,
    onToggleWatchlist: (String) -> Unit,
    onExploreMarkets: () -> Unit,
) {
    val p = LocalInvestPalette.current
    val watchlist = uiState.watchlistAssets

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("invest_watchlist_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = tr("قائمة المتابعة الشخصية (${watchlist.size})", "Personalized Watchlist (${watchlist.size})"),
                style = AppText.display.copy(fontSize = 18.sp, color = p.primaryText),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = tr(
                    "راقب الأسهم والذهب والصناديق المفضلة لديك في مكان واحد",
                    "Track your favorite stocks, gold units, ETFs & fixed income instruments",
                ),
                style = AppText.body.copy(color = p.secondaryText, fontSize = 12.sp),
            )
        }

        if (watchlist.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("invest_watchlist_empty"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = p.surface),
                    border = BorderStroke(1.dp, p.border),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = tr("قائمة المتابعة فارغة حالياً", "Your watchlist is empty"),
                            style = AppText.display.copy(fontSize = 15.5.sp, color = p.primaryText),
                        )
                        Button(
                            onClick = onExploreMarkets,
                            colors = ButtonDefaults.buttonColors(containerColor = p.accentBrass, contentColor = Color.White),
                        ) {
                            Text(tr("تصفح الأسواق لإضافة أصول", "Browse Markets"))
                        }
                    }
                }
            }
        } else {
            items(watchlist, key = { it.id }) { asset ->
                AssetMarketRowCard(
                    asset = asset,
                    isWatchlisted = true,
                    onOpenAsset = { onOpenAsset(asset) },
                    onToggleWatchlist = { onToggleWatchlist(asset.id) },
                )
            }
        }
    }
}
