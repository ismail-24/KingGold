package com.example.data

import com.example.model.InvestmentAccountData
import com.example.model.InvestmentAsset
import com.example.model.InvestmentCategory
import com.example.model.InvestmentOrder
import com.example.model.InvestmentOrderStatus
import com.example.model.OrderExecutionMode
import com.example.model.OrderInputMode
import com.example.model.OrderSide
import com.example.model.PortfolioSummary
import com.example.model.RebalanceActionType
import com.example.model.RebalanceExecutionSummary
import com.example.model.RebalancePlan
import com.example.model.RebalancePreset
import com.example.model.RebalanceSuggestionItem
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Deterministic portfolio rebalancing engine.
 * Calculates current vs. target asset allocations, identifies drift, and suggests
 * fee-aware BUY / SELL actions (sells before buys) to restore target percentages.
 */
object PortfolioRebalanceEngine {

    const val MIN_REBALANCE_TRADE_EGP = 25.0
    const val TARGET_SUM_TOLERANCE_PCT = 0.15

    fun round1(value: Double): Double = (value * 10.0).roundToInt() / 10.0

    fun resolveInitialTargets(
        account: InvestmentAccountData,
        summary: PortfolioSummary,
        allAssets: List<InvestmentAsset>,
    ): Map<String, Double> {
        val validIds = allAssets.map { it.id }.toSet()
        val saved = account.targetAssetAllocations
            .filterKeys { it in validIds }
            .filterValues { it.isFinite() && it >= 0.0 }
        if (saved.isNotEmpty() && saved.values.sum() > 0.0) {
            return saved
        }
        return buildPresetTargets(
            preset = RebalancePreset.EQUAL_WEIGHT,
            summary = summary,
            currentTargetAssetIds = summary.holdingSnapshots.map { it.asset.id }.toSet(),
            allAssets = allAssets,
        )
    }

    fun buildPresetTargets(
        preset: RebalancePreset,
        summary: PortfolioSummary,
        currentTargetAssetIds: Set<String>,
        allAssets: List<InvestmentAsset>,
    ): Map<String, Double> {
        val assetMap = allAssets.associateBy { it.id }
        val ownedIds = summary.holdingSnapshots.map { it.asset.id }

        return when (preset) {
            RebalancePreset.EQUAL_WEIGHT -> {
                val baseIds = (ownedIds + currentTargetAssetIds)
                    .distinct()
                    .filter { it in assetMap }
                    .ifEmpty { starterCoreAssetIds(allAssets) }
                equalWeightMap(baseIds)
            }

            RebalancePreset.CURRENT_MIX -> {
                if (summary.holdingSnapshots.isEmpty() || summary.holdingsValueEgp <= 0.0) {
                    equalWeightMap(
                        currentTargetAssetIds.filter { it in assetMap }.ifEmpty { starterCoreAssetIds(allAssets) },
                    )
                } else {
                    val raw = summary.holdingSnapshots.associate { it.asset.id to it.allocationPct }
                    normalizeTargetsTo100(raw)
                }
            }

            RebalancePreset.GOLD_ANCHOR -> {
                val goldId = firstMatchingId(allAssets, ownedIds, "kgd_gold_24k", InvestmentCategory.GOLD)
                val etfId = firstMatchingId(allAssets, ownedIds, "etf_egx30", InvestmentCategory.ETFS)
                val fiId = firstMatchingId(allAssets, ownedIds, "fi_tbill_91", InvestmentCategory.FIXED_INCOME)
                val stockId = firstMatchingId(allAssets, ownedIds, "egx_comi", InvestmentCategory.STOCKS)
                val pairs = buildList {
                    if (goldId != null) add(goldId to 35.0)
                    if (etfId != null) add(etfId to 25.0)
                    if (stockId != null) add(stockId to 20.0)
                    if (fiId != null) add(fiId to 20.0)
                }
                if (pairs.isEmpty()) emptyMap() else normalizeTargetsTo100(pairs.toMap())
            }
        }
    }

    fun normalizeTargetsTo100(targets: Map<String, Double>): Map<String, Double> {
        val cleaned = targets.filterValues { it.isFinite() && it >= 0.0 }
        if (cleaned.isEmpty()) return emptyMap()
        val positive = cleaned.filterValues { it > 0.0 }
        if (positive.isEmpty()) {
            return equalWeightMap(cleaned.keys.toList())
        }

        val total = positive.values.sum()
        val scaled = cleaned.mapValues { (_, v) ->
            if (v <= 0.0) 0.0 else round1((v / total) * 100.0)
        }.toMutableMap()

        val diff = round1(100.0 - scaled.values.sum())
        if (abs(diff) >= 0.05) {
            val anchorKey = scaled.entries.maxByOrNull { it.value }?.key
            if (anchorKey != null) {
                scaled[anchorKey] = round1((scaled[anchorKey]!! + diff).coerceAtLeast(0.0))
            }
        }
        return scaled
    }

    fun computePlan(
        account: InvestmentAccountData,
        summary: PortfolioSummary,
        allAssets: List<InvestmentAsset>,
        targetWeightsPct: Map<String, Double>,
        includeAvailableCash: Boolean,
        minTradeThresholdEgp: Double = MIN_REBALANCE_TRADE_EGP,
    ): RebalancePlan {
        val assetMap = allAssets.associateBy { it.id }
        val snapshotMap = summary.holdingSnapshots.associateBy { it.asset.id }

        val involvedIds = (snapshotMap.keys + targetWeightsPct.keys)
            .distinct()
            .filter { it in assetMap }

        val targetSumPct = round1(involvedIds.sumOf { (targetWeightsPct[it] ?: 0.0).coerceAtLeast(0.0) })
        val isTargetSumValid = abs(targetSumPct - 100.0) <= TARGET_SUM_TOLERANCE_PCT &&
            involvedIds.any { (targetWeightsPct[it] ?: 0.0) > 0.0 }

        val deployableCash = if (includeAvailableCash) summary.availableCashEgp.coerceAtLeast(0.0) else 0.0
        val rebalanceBaseEgp = InvestmentAccountingEngine.round2(
            (summary.holdingsValueEgp + deployableCash).coerceAtLeast(0.0),
        )

        if (rebalanceBaseEgp <= 0.0 || involvedIds.isEmpty()) {
            return RebalancePlan(
                rebalanceBaseEgp = rebalanceBaseEgp,
                includeAvailableCash = includeAvailableCash,
                targetSumPct = targetSumPct,
                isTargetSumValid = isTargetSumValid,
                projectedRemainingCashEgp = summary.availableCashEgp,
            )
        }

        val items = involvedIds.mapNotNull { assetId ->
            val asset = assetMap[assetId] ?: return@mapNotNull null
            val snap = snapshotMap[assetId]
            val ownedUnits = snap?.holding?.units ?: 0.0
            val currentValue = snap?.marketValueEgp ?: 0.0
            val currentPct = round1((currentValue / rebalanceBaseEgp) * 100.0)
            val targetPct = round1((targetWeightsPct[assetId] ?: 0.0).coerceAtLeast(0.0))
            val driftPct = round1(currentPct - targetPct)
            val targetValue = InvestmentAccountingEngine.round2(rebalanceBaseEgp * (targetPct / 100.0))
            val delta = InvestmentAccountingEngine.round2(targetValue - currentValue)

            buildSuggestionItem(
                asset = asset,
                ownedUnits = ownedUnits,
                currentValue = currentValue,
                currentPct = currentPct,
                targetPct = targetPct,
                targetValue = targetValue,
                driftPct = driftPct,
                delta = delta,
                minTradeThresholdEgp = minTradeThresholdEgp,
            )
        }.sortedWith(
            compareBy<RebalanceSuggestionItem> {
                when (it.actionType) {
                    RebalanceActionType.SELL -> 0
                    RebalanceActionType.BUY -> 1
                    RebalanceActionType.HOLD -> 2
                }
            }.thenByDescending { abs(it.deltaEgp) },
        )

        val totalSellGross = InvestmentAccountingEngine.round2(
            items.filter { it.actionType == RebalanceActionType.SELL }.sumOf { it.suggestedOrderAmountEgp },
        )
        val totalBuyGross = InvestmentAccountingEngine.round2(
            items.filter { it.actionType == RebalanceActionType.BUY }.sumOf { it.suggestedOrderAmountEgp },
        )
        val totalSellNetProceeds = InvestmentAccountingEngine.round2(
            items.filter { it.actionType == RebalanceActionType.SELL }.sumOf { it.estimatedNetImpactEgp },
        )
        val totalBuyNetCost = InvestmentAccountingEngine.round2(
            items.filter { it.actionType == RebalanceActionType.BUY }.sumOf { it.estimatedNetImpactEgp },
        )
        val totalFees = InvestmentAccountingEngine.round2(items.sumOf { it.estimatedFeeEgp })
        val projectedRemainingCash = InvestmentAccountingEngine.round2(
            account.virtualCashEgp + totalSellNetProceeds - totalBuyNetCost,
        )
        val maxAbsDrift = items.maxOfOrNull { abs(it.driftPct) } ?: 0.0

        return RebalancePlan(
            rebalanceBaseEgp = rebalanceBaseEgp,
            includeAvailableCash = includeAvailableCash,
            targetSumPct = targetSumPct,
            isTargetSumValid = isTargetSumValid,
            maxAbsDriftPct = round1(maxAbsDrift),
            totalBuyEgp = totalBuyGross,
            totalSellEgp = totalSellGross,
            estimatedTotalFeesEgp = totalFees,
            projectedRemainingCashEgp = projectedRemainingCash,
            hasCashShortfallAfterSells = projectedRemainingCash < -0.5,
            items = items,
        )
    }

    /**
     * Executes actionable rebalance trades in safe order:
     * 1. Execute SELL legs first to free virtual cash.
     * 2. Execute BUY legs second, automatically trimming the final buy leg's amount by fee
     *    overhead if available cash is only slightly short due to brokerage fees.
     */
    fun executeRebalancePlan(
        account: InvestmentAccountData,
        plan: RebalancePlan,
        nowMs: Long = System.currentTimeMillis(),
    ): Pair<InvestmentAccountData, RebalanceExecutionSummary> {
        var workingAccount = account
        val createdOrders = mutableListOf<InvestmentOrder>()

        val sells = plan.items.filter { it.actionType == RebalanceActionType.SELL }
        val buys = plan.items.filter { it.actionType == RebalanceActionType.BUY }

        sells.forEachIndexed { idx, item ->
            val mode = if (item.isFullExitSell) OrderInputMode.QUANTITY else OrderInputMode.AMOUNT
            val rawValue = if (item.isFullExitSell) item.suggestedUnits else item.suggestedOrderAmountEgp
            val outcome = InvestmentAccountingEngine.executeOrder(
                account = workingAccount,
                asset = item.asset,
                side = OrderSide.SELL,
                inputMode = mode,
                executionMode = OrderExecutionMode.INSTANT_MARKET,
                rawValue = rawValue,
                nowMs = nowMs + idx,
                orderId = "ORD-REB-S-$nowMs-$idx",
            )
            workingAccount = outcome.updatedAccount
            createdOrders.add(outcome.createdOrder)
        }

        buys.forEachIndexed { idx, item ->
            val candidateBreakdown = InvestmentAccountingEngine.calculateOrderBreakdown(
                asset = item.asset,
                side = OrderSide.BUY,
                inputMode = OrderInputMode.AMOUNT,
                rawValue = item.suggestedOrderAmountEgp,
            )
            val safeAmount = if (candidateBreakdown != null &&
                candidateBreakdown.netTotalEgp > workingAccount.virtualCashEgp &&
                workingAccount.virtualCashEgp >= 15.0
            ) {
                // Trim gross slightly so total + brokerage + clearing fits available cash cleanly
                InvestmentAccountingEngine.round2((workingAccount.virtualCashEgp - candidateBreakdown.totalFeeEgp - 0.05).coerceAtLeast(10.0))
            } else {
                item.suggestedOrderAmountEgp
            }

            val outcome = InvestmentAccountingEngine.executeOrder(
                account = workingAccount,
                asset = item.asset,
                side = OrderSide.BUY,
                inputMode = OrderInputMode.AMOUNT,
                executionMode = OrderExecutionMode.INSTANT_MARKET,
                rawValue = safeAmount,
                nowMs = nowMs + 100 + idx,
                orderId = "ORD-REB-B-$nowMs-$idx",
            )
            workingAccount = outcome.updatedAccount
            createdOrders.add(outcome.createdOrder)
        }

        val completed = createdOrders.count { it.status == InvestmentOrderStatus.COMPLETED }
        val rejected = createdOrders.count { it.status == InvestmentOrderStatus.REJECTED }
        val volume = InvestmentAccountingEngine.round2(
            createdOrders.filter { it.status == InvestmentOrderStatus.COMPLETED }.sumOf { it.grossAmountEgp },
        )
        return workingAccount to RebalanceExecutionSummary(
            executedOrders = createdOrders,
            completedCount = completed,
            rejectedCount = rejected,
            totalVolumeEgp = volume,
        )
    }

    private fun buildSuggestionItem(
        asset: InvestmentAsset,
        ownedUnits: Double,
        currentValue: Double,
        currentPct: Double,
        targetPct: Double,
        targetValue: Double,
        driftPct: Double,
        delta: Double,
        minTradeThresholdEgp: Double,
    ): RebalanceSuggestionItem {
        // Full exit when user targets 0% and holds meaningful value
        if (targetPct <= 0.05 && ownedUnits >= 0.0005 && currentValue >= 10.0) {
            val breakdown = InvestmentAccountingEngine.calculateOrderBreakdown(
                asset = asset,
                side = OrderSide.SELL,
                inputMode = OrderInputMode.QUANTITY,
                rawValue = ownedUnits,
            )
            return RebalanceSuggestionItem(
                asset = asset,
                ownedUnits = ownedUnits,
                currentValueEgp = currentValue,
                currentPct = currentPct,
                targetPct = targetPct,
                targetValueEgp = targetValue,
                driftPct = driftPct,
                deltaEgp = delta,
                actionType = RebalanceActionType.SELL,
                suggestedOrderAmountEgp = breakdown?.grossAmountEgp ?: currentValue,
                suggestedUnits = InvestmentAccountingEngine.round4(ownedUnits),
                isFullExitSell = true,
                estimatedFeeEgp = breakdown?.totalFeeEgp ?: 0.0,
                estimatedNetImpactEgp = breakdown?.netTotalEgp ?: currentValue,
                statusNoteAr = "تصفية كامل المركز للوصول إلى وزن 0%",
                statusNoteEn = "Exit full position to reach 0% target weight",
            )
        }

        // Sell overweight holding
        if (delta <= -minTradeThresholdEgp && ownedUnits >= 0.0005 && currentValue >= 10.0) {
            val desiredSell = abs(delta).coerceAtMost(currentValue)
            val isFullExit = (currentValue - desiredSell) < 10.0
            val breakdown = if (isFullExit) {
                InvestmentAccountingEngine.calculateOrderBreakdown(
                    asset = asset,
                    side = OrderSide.SELL,
                    inputMode = OrderInputMode.QUANTITY,
                    rawValue = ownedUnits,
                )
            } else {
                InvestmentAccountingEngine.calculateOrderBreakdown(
                    asset = asset,
                    side = OrderSide.SELL,
                    inputMode = OrderInputMode.AMOUNT,
                    rawValue = desiredSell,
                )
            }
            return RebalanceSuggestionItem(
                asset = asset,
                ownedUnits = ownedUnits,
                currentValueEgp = currentValue,
                currentPct = currentPct,
                targetPct = targetPct,
                targetValueEgp = targetValue,
                driftPct = driftPct,
                deltaEgp = delta,
                actionType = RebalanceActionType.SELL,
                suggestedOrderAmountEgp = breakdown?.grossAmountEgp ?: InvestmentAccountingEngine.round2(desiredSell),
                suggestedUnits = breakdown?.units ?: InvestmentAccountingEngine.round4(desiredSell / asset.currentPriceEgp),
                isFullExitSell = isFullExit,
                estimatedFeeEgp = breakdown?.totalFeeEgp ?: 0.0,
                estimatedNetImpactEgp = breakdown?.netTotalEgp ?: desiredSell,
                statusNoteAr = "أعلى من الوزن المستهدف (+${round1(abs(driftPct))}%)",
                statusNoteEn = "Overweight by +${round1(abs(driftPct))}% vs target",
            )
        }

        // Buy underweight holding
        if (delta >= minTradeThresholdEgp) {
            val buyAmount = InvestmentAccountingEngine.round2(delta)
            val breakdown = InvestmentAccountingEngine.calculateOrderBreakdown(
                asset = asset,
                side = OrderSide.BUY,
                inputMode = OrderInputMode.AMOUNT,
                rawValue = buyAmount,
            )
            return RebalanceSuggestionItem(
                asset = asset,
                ownedUnits = ownedUnits,
                currentValueEgp = currentValue,
                currentPct = currentPct,
                targetPct = targetPct,
                targetValueEgp = targetValue,
                driftPct = driftPct,
                deltaEgp = delta,
                actionType = RebalanceActionType.BUY,
                suggestedOrderAmountEgp = breakdown?.grossAmountEgp ?: buyAmount,
                suggestedUnits = breakdown?.units ?: InvestmentAccountingEngine.round4(buyAmount / asset.currentPriceEgp),
                isFullExitSell = false,
                estimatedFeeEgp = breakdown?.totalFeeEgp ?: 0.0,
                estimatedNetImpactEgp = breakdown?.netTotalEgp ?: buyAmount,
                statusNoteAr = "أقل من الوزن المستهدف (-${round1(abs(driftPct))}%)",
                statusNoteEn = "Underweight by -${round1(abs(driftPct))}% vs target",
            )
        }

        return RebalanceSuggestionItem(
            asset = asset,
            ownedUnits = ownedUnits,
            currentValueEgp = currentValue,
            currentPct = currentPct,
            targetPct = targetPct,
            targetValueEgp = targetValue,
            driftPct = driftPct,
            deltaEgp = delta,
            actionType = RebalanceActionType.HOLD,
            suggestedOrderAmountEgp = 0.0,
            suggestedUnits = 0.0,
            isFullExitSell = false,
            estimatedFeeEgp = 0.0,
            estimatedNetImpactEgp = 0.0,
            statusNoteAr = "ضمن نطاق التوازن (لا يلزم إجراء)",
            statusNoteEn = "Within target band (no trade needed)",
        )
    }

    private fun equalWeightMap(ids: List<String>): Map<String, Double> {
        if (ids.isEmpty()) return emptyMap()
        val each = round1(100.0 / ids.size)
        val map = ids.associateWith { each }.toMutableMap()
        val diff = round1(100.0 - map.values.sum())
        if (abs(diff) >= 0.05) {
            val first = ids.first()
            map[first] = round1((map[first]!! + diff).coerceAtLeast(0.0))
        }
        return map
    }

    private fun starterCoreAssetIds(allAssets: List<InvestmentAsset>): List<String> {
        val preferred = listOf("kgd_gold_24k", "etf_egx30", "egx_comi", "fi_tbill_91")
            .filter { id -> allAssets.any { it.id == id } }
        return preferred.ifEmpty { allAssets.take(4).map { it.id } }
    }

    private fun firstMatchingId(
        allAssets: List<InvestmentAsset>,
        ownedIds: List<String>,
        preferredId: String,
        category: InvestmentCategory,
    ): String? {
        if (allAssets.any { it.id == preferredId }) return preferredId
        val ownedMatch = allAssets.firstOrNull { it.id in ownedIds && it.category == category }
        return ownedMatch?.id ?: allAssets.firstOrNull { it.category == category }?.id
    }
}
