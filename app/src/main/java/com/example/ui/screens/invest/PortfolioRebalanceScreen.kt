package com.example.ui.screens.invest

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.example.model.InvestmentAsset
import com.example.model.OrderInputMode
import com.example.model.OrderSide
import com.example.model.RebalanceActionType
import com.example.model.RebalanceExecutionSummary
import com.example.model.RebalancePreset
import com.example.model.RebalanceSuggestionItem
import com.example.security.BiometricSecuritySettings
import com.example.security.BiometricVerificationResult
import com.example.ui.state.InvestmentUiState
import com.example.ui.theme.AppText
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

@Composable
fun PortfolioRebalanceScreen(
    uiState: InvestmentUiState,
    biometricSettings: BiometricSecuritySettings? = null,
    onVerifyHighValueRebalance: (suspend (Double, Boolean) -> BiometricVerificationResult)? = null,
    onBack: () -> Unit,
    onUpdateTargetPct: (String, Double) -> Unit,
    onAddAssetToTarget: (String) -> Unit,
    onRemoveAssetFromTarget: (String) -> Unit,
    onApplyPreset: (RebalancePreset) -> Unit,
    onNormalizeTargets: () -> Unit,
    onToggleIncludeCash: (Boolean) -> Unit,
    onSaveTargets: () -> Unit,
    onOpenSingleTrade: (asset: InvestmentAsset, side: OrderSide, inputMode: OrderInputMode, rawValue: String) -> Unit,
    onExecuteAllRebalance: () -> RebalanceExecutionSummary,
    onOpenOrderHistory: () -> Unit,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val scope = rememberCoroutineScope()
    val plan = uiState.rebalancePlan

    var showAddAssetDialog by remember { mutableStateOf(false) }
    var showConfirmExecuteDialog by remember { mutableStateOf(false) }
    var isVerifyingBatch by remember { mutableStateOf(false) }
    var batchBiometricError by remember { mutableStateOf<String?>(null) }

    val availableToAdd = remember(uiState.assets, uiState.draftTargetAllocations) {
        uiState.assets.filter { it.id !in uiState.draftTargetAllocations.keys }
    }

    val totalVolumeEgp = InvestmentAccountingEngine.round2(plan.totalSellEgp + plan.totalBuyEgp)
    val requiresBiometric = biometricSettings?.requiresTradeBiometric(totalVolumeEgp) == true &&
        onVerifyHighValueRebalance != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.background),
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.surface)
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("invest_rebalance_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = tr("عودة", "Back"),
                        tint = p.primaryText,
                    )
                }
                Column {
                    Text(
                        text = tr("أداة إعادة توازن المحفظة", "Portfolio Rebalance Tool"),
                        style = AppText.display.copy(fontSize = 17.sp, color = p.primaryText),
                    )
                    Text(
                        text = tr("اضبط الأوزان المستهدفة ونفّذ فروق الشراء والبيع", "Set target % weights & restore desired allocation"),
                        style = AppText.body.copy(fontSize = 11.sp, color = p.secondaryText),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            TextButton(
                onClick = onSaveTargets,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("invest_rebalance_save_targets_btn"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.BookmarkAdded,
                    contentDescription = null,
                    tint = p.accentBrass,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = tr("حفظ", "Save"),
                    color = p.accentBrass,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxSize()
                    .testTag("invest_rebalance_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    PaperTradingStatusBanner()
                }

                uiState.lastRebalanceSummary?.let { execSummary ->
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("invest_rebalance_receipt_banner"),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = p.gainBackground),
                            border = BorderStroke(1.dp, p.gainText.copy(alpha = 0.4f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = tr(
                                        "تم تنفيذ خطة إعادة التوازن (${execSummary.completedCount} أوامر مكتملة)",
                                        "Rebalance Executed (${execSummary.completedCount} orders completed)",
                                    ),
                                    style = AppText.display.copy(fontSize = 14.5.sp, color = p.gainText),
                                )
                                Text(
                                    text = tr(
                                        "إجمالي حجم التداول المنفذ: ${formatEgp(execSummary.totalVolumeEgp, true)}",
                                        "Total executed trade volume: ${formatEgp(execSummary.totalVolumeEgp, false)}",
                                    ),
                                    style = AppText.body.copy(fontSize = 12.sp, color = p.primaryText),
                                )
                                TextButton(
                                    onClick = onOpenOrderHistory,
                                    modifier = Modifier.testTag("invest_rebalance_view_orders_btn"),
                                ) {
                                    Text(
                                        text = tr("عرض الأوامر في سجل المعاملات", "View Orders in Activity Ledger"),
                                        color = p.gainText,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }

                // Target Mix Overview & Controls
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("invest_rebalance_summary_card"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = p.heroContainer),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.Balance,
                                        contentDescription = null,
                                        tint = p.accentBrass,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = tr("ملخص خطة إعادة التوازن", "Rebalance Plan Overview"),
                                        style = AppText.display.copy(fontSize = 15.5.sp, color = p.heroContent),
                                    )
                                }
                                val sumBadgeBg = if (plan.isTargetSumValid) p.gainBackground else p.lossBackground
                                val sumBadgeText = if (plan.isTargetSumValid) p.gainText else p.lossText
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(sumBadgeBg)
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                        .testTag("invest_rebalance_total_pct_chip"),
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%.1f%% / 100%%", plan.targetSumPct),
                                        style = AppText.body.copy(
                                            color = sumBadgeText,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp,
                                        ),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                RebalanceHeroMetric(
                                    label = tr("وعاء التوازن", "Rebalance Pool"),
                                    value = formatEgp(plan.rebalanceBaseEgp, isAr, 0),
                                    valueColor = p.heroContent,
                                    modifier = Modifier.weight(1f),
                                )
                                RebalanceHeroMetric(
                                    label = tr("أقصى انحراف", "Max Drift"),
                                    value = String.format(Locale.US, "%.1f%%", plan.maxAbsDriftPct),
                                    valueColor = if (plan.maxAbsDriftPct > 3.0) p.accentBrass else p.gainText,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                RebalanceHeroMetric(
                                    label = tr("إجمالي البيع المقترح", "Suggested Sells"),
                                    value = formatEgp(plan.totalSellEgp, isAr, 0),
                                    valueColor = Color(0xFFFFB4AB),
                                    modifier = Modifier.weight(1f),
                                )
                                RebalanceHeroMetric(
                                    label = tr("إجمالي الشراء المقترح", "Suggested Buys"),
                                    value = formatEgp(plan.totalBuyEgp, isAr, 0),
                                    valueColor = Color(0xFF9DE6B8),
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tr("تضمين النقد المتاح في الخطة", "Deploy Available Cash"),
                                        style = AppText.body.copy(color = p.heroContent, fontWeight = FontWeight.Bold, fontSize = 12.5.sp),
                                    )
                                    Text(
                                        text = tr(
                                            "المتاح: ${formatEgp(uiState.portfolioSummary.availableCashEgp, true, 0)}",
                                            "Cash: ${formatEgp(uiState.portfolioSummary.availableCashEgp, false, 0)}",
                                        ),
                                        style = AppText.body.copy(color = p.heroContent.copy(alpha = 0.72f), fontSize = 11.sp),
                                    )
                                }
                                Switch(
                                    checked = uiState.rebalanceIncludeCash,
                                    onCheckedChange = onToggleIncludeCash,
                                    modifier = Modifier.testTag("invest_rebalance_include_cash_switch"),
                                    colors = SwitchDefaults.colors(checkedTrackColor = p.accentBrass),
                                )
                            }

                            AnimatedVisibility(visible = !plan.isTargetSumValid) {
                                Button(
                                    onClick = onNormalizeTargets,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("invest_rebalance_normalize_btn"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = p.accentBrass,
                                        contentColor = Color.White,
                                    ),
                                ) {
                                    Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = tr("تعديل الأوزان تلقائياً لتساوي 100%", "Auto-Normalize Targets to 100%"),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                    )
                                }
                            }
                        }
                    }
                }

                // Quick Presets Row
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = tr("قوالب التوزيع السريعة", "Target Allocation Presets"),
                            style = AppText.display.copy(fontSize = 14.5.sp, color = p.primaryText),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RebalancePreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onApplyPreset(preset) },
                                    modifier = Modifier.testTag("invest_rebalance_preset_${preset.name}"),
                                    label = {
                                        Text(
                                            text = if (isAr) preset.labelAr else preset.labelEn,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = p.surface,
                                        labelColor = p.primaryText,
                                    ),
                                )
                            }
                        }
                    }
                }

                // Target Weights Header + Add Asset button
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = tr(
                                "الأوزان المستهدفة (${plan.items.size})",
                                "Desired Asset Allocations (${plan.items.size})",
                            ),
                            style = AppText.display.copy(fontSize = 15.5.sp, color = p.primaryText),
                        )
                        OutlinedButton(
                            onClick = { showAddAssetDialog = true },
                            enabled = availableToAdd.isNotEmpty(),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("invest_rebalance_add_asset_btn"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = p.accentBrass)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = tr("إضافة أصل", "Add Asset"),
                                color = p.accentBrass,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }

                // Target Sliders per Asset
                items(plan.items, key = { "target_${it.asset.id}" }) { item ->
                    TargetAllocationEditorCard(
                        item = item,
                        onUpdatePct = { nextPct -> onUpdateTargetPct(item.asset.id, nextPct) },
                        onRemoveOrZero = { onRemoveAssetFromTarget(item.asset.id) },
                    )
                }

                // Suggested Buy / Sell Actions Section
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("invest_rebalance_actions_section"),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = tr(
                                "إجراءات الشراء والبيع المقترحة (${plan.actionableCount})",
                                "Suggested Buy & Sell Actions (${plan.actionableCount})",
                            ),
                            style = AppText.display.copy(fontSize = 16.sp, color = p.primaryText),
                        )
                        Text(
                            text = tr(
                                "الرسوم التقديرية: ${formatEgp(plan.estimatedTotalFeesEgp, true)} · النقد المتبقي المتوقع: ${formatEgp(plan.projectedRemainingCashEgp, true)}",
                                "Estimated fees: ${formatEgp(plan.estimatedTotalFeesEgp, false)} · Projected cash left: ${formatEgp(plan.projectedRemainingCashEgp, false)}",
                            ),
                            style = AppText.body.copy(fontSize = 11.5.sp, color = p.secondaryText),
                        )
                    }
                }

                if (plan.items.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = p.surface),
                            border = BorderStroke(1.dp, p.border),
                        ) {
                            Text(
                                text = tr(
                                    "لا توجد أصول أو أرصدة لإعادة التوازن حالياً.",
                                    "No holdings or deployable cash available to rebalance yet.",
                                ),
                                modifier = Modifier.padding(16.dp),
                                style = AppText.body.copy(color = p.secondaryText),
                            )
                        }
                    }
                } else {
                    items(plan.items, key = { "action_${it.asset.id}" }) { item ->
                        SuggestedActionCard(
                            item = item,
                            onOpenTrade = {
                                val side = if (item.actionType == RebalanceActionType.SELL) OrderSide.SELL else OrderSide.BUY
                                val mode = if (item.isFullExitSell) OrderInputMode.QUANTITY else OrderInputMode.AMOUNT
                                val raw = if (item.isFullExitSell) {
                                    String.format(Locale.US, "%.4f", item.suggestedUnits).trimEnd('0').trimEnd('.')
                                } else {
                                    String.format(Locale.US, "%.2f", item.suggestedOrderAmountEgp)
                                }
                                onOpenSingleTrade(item.asset, side, mode, raw)
                            },
                        )
                    }
                }

                // Batch Execution CTA at bottom of scroll
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                batchBiometricError = null
                                showConfirmExecuteDialog = true
                            },
                            enabled = plan.isTargetSumValid && plan.actionableCount > 0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("invest_rebalance_execute_all_btn"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = p.accentBrass,
                                contentColor = Color.White,
                            ),
                        ) {
                            Text(
                                text = if (plan.actionableCount == 0) {
                                    tr("المحفظة متوازنة بالفعل", "Portfolio Already Balanced")
                                } else if (!plan.isTargetSumValid) {
                                    tr("اضبط مجموع الأوزان إلى 100% أولاً", "Normalize Targets to 100% First")
                                } else {
                                    tr(
                                        "تنفيذ جميع أوامر التوازن (${plan.actionableCount})",
                                        "Execute All Rebalance Trades (${plan.actionableCount})",
                                    )
                                },
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddAssetDialog) {
        AlertDialog(
            onDismissRequest = { showAddAssetDialog = false },
            containerColor = p.surface,
            title = {
                Text(
                    text = tr("إضافة أصل إلى الخطة", "Add Asset to Target Mix"),
                    style = AppText.display.copy(fontSize = 17.sp, color = p.primaryText),
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    availableToAdd.forEach { asset ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("invest_rebalance_pick_asset_${asset.id}")
                                .clickable {
                                    onAddAssetToTarget(asset.id)
                                    showAddAssetDialog = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = p.surfaceElevated,
                            border = BorderStroke(1.dp, p.border),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    AssetBadgeAvatar(symbol = asset.symbol, colorHex = asset.badgeColorHex, size = 34.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(asset.symbol, style = AppText.display.copy(fontSize = 14.sp, color = p.primaryText))
                                        Text(
                                            text = if (isAr) asset.nameAr else asset.nameEn,
                                            style = AppText.body.copy(fontSize = 11.5.sp, color = p.secondaryText),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Text(
                                    text = formatEgp(asset.currentPriceEgp, isAr),
                                    style = AppText.body.copy(fontSize = 12.sp, color = p.primaryText, fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddAssetDialog = false }) {
                    Text(tr("إغلاق", "Close"), color = p.secondaryText)
                }
            },
        )
    }

    if (showConfirmExecuteDialog) {
        val actionable = plan.items.filter { it.actionType != RebalanceActionType.HOLD }
        AlertDialog(
            onDismissRequest = { if (!isVerifyingBatch) showConfirmExecuteDialog = false },
            containerColor = p.surface,
            title = {
                Text(
                    text = tr("تأكيد خطة إعادة التوازن", "Confirm Rebalance Plan"),
                    style = AppText.display.copy(fontSize = 17.sp, color = p.primaryText),
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = tr(
                            "سيتم تنفيذ أوامر البيع أولاً لتوفير السيولة ثم أوامر الشراء:",
                            "Sell legs will execute first to free virtual cash, followed by buy legs:",
                        ),
                        style = AppText.body.copy(color = p.secondaryText, fontSize = 12.sp),
                    )
                    actionable.forEach { leg ->
                        val isSell = leg.actionType == RebalanceActionType.SELL
                        InfoPairRow(
                            label = "${if (isSell) tr("بيع", "SELL") else tr("شراء", "BUY")} ${leg.asset.symbol}",
                            value = formatEgp(leg.suggestedOrderAmountEgp, isAr),
                            valueColor = if (isSell) p.lossText else p.gainText,
                        )
                    }
                    HorizontalDivider(color = p.border)
                    InfoPairRow(
                        label = tr("إجمالي الرسوم التقديرية", "Estimated Total Fees"),
                        value = formatEgp(plan.estimatedTotalFeesEgp, isAr),
                    )

                    if (requiresBiometric) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("invest_rebalance_biometric_notice"),
                            shape = RoundedCornerShape(10.dp),
                            color = p.accentBrassSoft,
                            border = BorderStroke(1.dp, p.accentBrass.copy(alpha = 0.5f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Fingerprint,
                                    contentDescription = null,
                                    tint = p.accentBrass,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = tr(
                                        "تتجاوز قيمة التوازن الحد المحدد — يتطلب تأكيد البصمة أو Credential Manager.",
                                        "Rebalance volume exceeds your security threshold — biometric or Credential Manager confirmation required.",
                                    ),
                                    style = AppText.body.copy(fontSize = 11.5.sp, color = p.primaryText, fontWeight = FontWeight.SemiBold),
                                )
                            }
                        }
                    }

                    batchBiometricError?.let { err ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("invest_rebalance_biometric_error"),
                            shape = RoundedCornerShape(10.dp),
                            color = p.lossBackground,
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = p.lossText, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(err, style = AppText.body.copy(fontSize = 11.5.sp, color = p.lossText, fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }

                    if (requiresBiometric) {
                        OutlinedButton(
                            onClick = {
                                val verifier = onVerifyHighValueRebalance ?: return@OutlinedButton
                                scope.launch {
                                    isVerifyingBatch = true
                                    batchBiometricError = null
                                    when (val res = verifier(totalVolumeEgp, true)) {
                                        is BiometricVerificationResult.Verified -> {
                                            showConfirmExecuteDialog = false
                                            onExecuteAllRebalance()
                                        }
                                        BiometricVerificationResult.Cancelled -> {
                                            batchBiometricError = if (isAr) {
                                                "تم إلغاء التحقق عبر Credential Manager."
                                            } else {
                                                "Credential Manager verification cancelled."
                                            }
                                        }
                                        is BiometricVerificationResult.Error -> {
                                            batchBiometricError = if (isAr) res.messageAr else res.messageEn
                                        }
                                    }
                                    isVerifyingBatch = false
                                }
                            },
                            enabled = !isVerifyingBatch,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("invest_rebalance_cred_mgr_verify_btn"),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Outlined.Key, contentDescription = null, tint = p.accentBrass, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tr("تأكيد عبر Credential Manager", "Verify via Credential Manager"),
                                color = p.accentBrass,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isVerifyingBatch,
                    onClick = {
                        if (requiresBiometric) {
                            val verifier = onVerifyHighValueRebalance ?: return@Button
                            scope.launch {
                                isVerifyingBatch = true
                                batchBiometricError = null
                                when (val res = verifier(totalVolumeEgp, false)) {
                                    is BiometricVerificationResult.Verified -> {
                                        showConfirmExecuteDialog = false
                                        onExecuteAllRebalance()
                                    }
                                    BiometricVerificationResult.Cancelled -> {
                                        batchBiometricError = if (isAr) {
                                            "تم إلغاء التحقق الحيوي ولم تُنفذ الأوامر."
                                        } else {
                                            "Biometric verification cancelled; trades not executed."
                                        }
                                    }
                                    is BiometricVerificationResult.Error -> {
                                        batchBiometricError = if (isAr) res.messageAr else res.messageEn
                                    }
                                }
                                isVerifyingBatch = false
                            }
                        } else {
                            showConfirmExecuteDialog = false
                            onExecuteAllRebalance()
                        }
                    },
                    modifier = Modifier.testTag("invest_rebalance_dialog_confirm_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = p.accentBrass, contentColor = Color.White),
                ) {
                    if (isVerifyingBatch) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = if (requiresBiometric) {
                            tr("تأكيد بالبصمة والتنفيذ", "Verify & Execute All")
                        } else {
                            tr("تأكيد وتنفيذ الكل", "Confirm & Execute All")
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isVerifyingBatch,
                    onClick = { showConfirmExecuteDialog = false },
                ) {
                    Text(tr("تراجع", "Cancel"), color = p.secondaryText)
                }
            },
        )
    }
}

@Composable
private fun RebalanceHeroMetric(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val p = LocalInvestPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(text = label, style = AppText.body.copy(color = p.heroContent.copy(alpha = 0.72f), fontSize = 10.5.sp))
        Text(
            text = value,
            style = AppText.body.copy(color = valueColor, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TargetAllocationEditorCard(
    item: RebalanceSuggestionItem,
    onUpdatePct: (Double) -> Unit,
    onRemoveOrZero: () -> Unit,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val asset = item.asset
    val driftColor = when {
        abs(item.driftPct) < 1.0 -> p.secondaryText
        item.driftPct > 0.0 -> p.lossText
        else -> p.gainText
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("invest_rebalance_target_card_${asset.id}"),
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
                    AssetBadgeAvatar(symbol = asset.symbol, colorHex = asset.badgeColorHex, size = 36.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(asset.symbol, style = AppText.display.copy(fontSize = 15.sp, color = p.primaryText))
                        Text(
                            text = if (isAr) asset.nameAr else asset.nameEn,
                            style = AppText.body.copy(fontSize = 11.5.sp, color = p.secondaryText),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(
                    onClick = onRemoveOrZero,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("invest_rebalance_remove_${asset.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = tr("ضبط لصفر أو إزالة", "Zero out or remove asset"),
                        tint = p.secondaryText,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Current % vs Target % metrics + bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${tr("الحالي", "Current")}: ${String.format(Locale.US, "%.1f%%", item.currentPct)} (${formatEgp(item.currentValueEgp, isAr, 0)})",
                    style = AppText.body.copy(fontSize = 11.5.sp, color = p.secondaryText),
                )
                Text(
                    text = "${tr("المستهدف", "Target")}: ${String.format(Locale.US, "%.1f%%", item.targetPct)}",
                    modifier = Modifier.testTag("invest_rebalance_target_pct_${asset.id}"),
                    style = AppText.body.copy(fontSize = 12.5.sp, color = p.accentBrass, fontWeight = FontWeight.ExtraBold),
                )
            }

            LinearProgressIndicator(
                progress = { (item.currentPct / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                color = Color(asset.category.colorHex),
                trackColor = p.surfaceElevated,
            )
            LinearProgressIndicator(
                progress = { (item.targetPct / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                color = p.accentBrass,
                trackColor = p.surfaceElevated,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { onUpdatePct((item.targetPct - 5.0).coerceAtLeast(0.0)) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("invest_rebalance_dec_${asset.id}"),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                ) {
                    Text("-5%", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = p.primaryText)
                }
                Slider(
                    value = item.targetPct.toFloat().coerceIn(0f, 100f),
                    onValueChange = { onUpdatePct(it.toDouble()) },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = p.accentBrass,
                        activeTrackColor = p.accentBrass,
                    ),
                )
                OutlinedButton(
                    onClick = { onUpdatePct((item.targetPct + 5.0).coerceAtMost(100.0)) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("invest_rebalance_inc_${asset.id}"),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                ) {
                    Text("+5%", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = p.primaryText)
                }
            }

            Text(
                text = if (isAr) item.statusNoteAr else item.statusNoteEn,
                style = AppText.body.copy(fontSize = 11.5.sp, color = driftColor, fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

@Composable
private fun SuggestedActionCard(
    item: RebalanceSuggestionItem,
    onOpenTrade: () -> Unit,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val asset = item.asset

    val (badgeBg, badgeText, actionTitle) = when (item.actionType) {
        RebalanceActionType.BUY -> Triple(p.gainBackground, p.gainText, if (isAr) "شراء مقترح" else "Suggested BUY")
        RebalanceActionType.SELL -> Triple(p.lossBackground, p.lossText, if (isAr) "بيع مقترح" else "Suggested SELL")
        RebalanceActionType.HOLD -> Triple(p.surfaceElevated, p.secondaryText, if (isAr) "متوازن" else "HOLD")
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("invest_rebalance_action_${asset.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = p.surface),
        border = BorderStroke(
            1.dp,
            if (item.actionType == RebalanceActionType.HOLD) p.border else badgeText.copy(alpha = 0.45f),
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    AssetBadgeAvatar(symbol = asset.symbol, colorHex = asset.badgeColorHex, size = 34.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(asset.symbol, style = AppText.display.copy(fontSize = 14.5.sp, color = p.primaryText))
                        Text(
                            text = if (isAr) item.statusNoteAr else item.statusNoteEn,
                            style = AppText.body.copy(fontSize = 11.sp, color = p.secondaryText),
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(badgeBg)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.actionType != RebalanceActionType.HOLD) {
                        Icon(
                            imageVector = if (item.actionType == RebalanceActionType.BUY) {
                                Icons.Outlined.TrendingUp
                            } else {
                                Icons.Outlined.TrendingDown
                            },
                            contentDescription = null,
                            tint = badgeText,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = actionTitle,
                        style = AppText.body.copy(color = badgeText, fontWeight = FontWeight.ExtraBold, fontSize = 11.5.sp),
                    )
                }
            }

            if (item.actionType != RebalanceActionType.HOLD) {
                InfoPairRow(
                    label = tr("المبلغ المقترح / الوحدات", "Suggested Amount / Units"),
                    value = "${formatEgp(item.suggestedOrderAmountEgp, isAr)} (${InvestmentAccountingEngine.formatUnits(item.suggestedUnits)} ${tr("وحدة", "u")})",
                    valueColor = badgeText,
                )
                InfoPairRow(
                    label = tr("الرسوم التقديرية", "Estimated Fee"),
                    value = formatEgp(item.estimatedFeeEgp, isAr),
                )
                OutlinedButton(
                    onClick = onOpenTrade,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("invest_rebalance_trade_btn_${asset.id}"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, badgeText.copy(alpha = 0.55f)),
                ) {
                    Text(
                        text = if (item.actionType == RebalanceActionType.BUY) {
                            tr("فتح تذكرة شراء ${asset.symbol}", "Open BUY Ticket for ${asset.symbol}")
                        } else {
                            tr("فتح تذكرة بيع ${asset.symbol}", "Open SELL Ticket for ${asset.symbol}")
                        },
                        color = badgeText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                    )
                }
            }
        }
    }
}
