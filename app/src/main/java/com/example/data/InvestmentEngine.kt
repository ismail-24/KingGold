package com.example.data

import com.example.model.CategoryAllocation
import com.example.model.GrowthSimulationInput
import com.example.model.GrowthSimulationResult
import com.example.model.Holding
import com.example.model.HoldingSnapshot
import com.example.model.InvestmentAccountData
import com.example.model.InvestmentAsset
import com.example.model.InvestmentCategory
import com.example.model.InvestmentOrder
import com.example.model.InvestmentOrderStatus
import com.example.model.InvestmentTransaction
import com.example.model.InvestmentTransactionType
import com.example.model.OrderBreakdown
import com.example.model.OrderExecutionMode
import com.example.model.OrderInputMode
import com.example.model.OrderSide
import com.example.model.PortfolioPerformancePoint
import com.example.model.PortfolioSummary
import com.example.model.TimeframeRange
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

sealed interface OrderValidationResult {
    data class Valid(val breakdown: OrderBreakdown) : OrderValidationResult
    data class Invalid(
        val reasonAr: String,
        val reasonEn: String,
        val breakdown: OrderBreakdown?,
    ) : OrderValidationResult
}

data class OrderExecutionOutcome(
    val updatedAccount: InvestmentAccountData,
    val createdOrder: InvestmentOrder,
    val createdTransaction: InvestmentTransaction?,
)

object InvestmentAccountingEngine {

    private const val BROKERAGE_RATE = 0.0015 // 0.15%
    private const val CLEARING_RATE = 0.0005  // 0.05%
    private const val MIN_BROKERAGE_FEE_EGP = 2.0

    fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0

    fun round4(value: Double): Double = (value * 10_000.0).roundToInt() / 10_000.0

    fun calculateOrderBreakdown(
        asset: InvestmentAsset,
        side: OrderSide,
        inputMode: OrderInputMode,
        rawValue: Double,
    ): OrderBreakdown? {
        if (!rawValue.isFinite() || rawValue <= 0.0 || asset.currentPriceEgp <= 0.0) return null

        val unitPrice = asset.currentPriceEgp
        val units: Double
        val grossAmount: Double

        when (inputMode) {
            OrderInputMode.QUANTITY -> {
                units = round4(rawValue)
                grossAmount = round2(units * unitPrice)
            }
            OrderInputMode.AMOUNT -> {
                grossAmount = round2(rawValue)
                units = round4(grossAmount / unitPrice)
            }
        }

        if (units <= 0.0 || grossAmount <= 0.0) return null

        val brokerageFee = round2(maxOf(MIN_BROKERAGE_FEE_EGP, grossAmount * BROKERAGE_RATE))
        val clearingFee = round2(grossAmount * CLEARING_RATE)
        val totalFee = round2(brokerageFee + clearingFee)
        val netTotal = when (side) {
            OrderSide.BUY -> round2(grossAmount + totalFee)
            OrderSide.SELL -> round2((grossAmount - totalFee).coerceAtLeast(0.0))
        }

        return OrderBreakdown(
            side = side,
            inputMode = inputMode,
            units = units,
            unitPriceEgp = unitPrice,
            grossAmountEgp = grossAmount,
            brokerageFeeEgp = brokerageFee,
            clearingFeeEgp = clearingFee,
            totalFeeEgp = totalFee,
            netTotalEgp = netTotal,
        )
    }

    fun validateOrder(
        account: InvestmentAccountData,
        asset: InvestmentAsset,
        side: OrderSide,
        inputMode: OrderInputMode,
        rawValue: Double,
    ): OrderValidationResult {
        val breakdown = calculateOrderBreakdown(asset, side, inputMode, rawValue)
            ?: return OrderValidationResult.Invalid(
                reasonAr = "أدخل كمية أو مبلغاً صحيحاً أكبر من صفر",
                reasonEn = "Enter a valid quantity or amount greater than zero",
                breakdown = null,
            )

        if (breakdown.grossAmountEgp < 10.0) {
            return OrderValidationResult.Invalid(
                reasonAr = "الحد الأدنى لقيمة الأمر التجريبي 10 ج.م",
                reasonEn = "Minimum simulated order value is 10 EGP",
                breakdown = breakdown,
            )
        }

        when (side) {
            OrderSide.BUY -> {
                if (breakdown.netTotalEgp > account.virtualCashEgp + 0.005) {
                    return OrderValidationResult.Invalid(
                        reasonAr = "الرصيد النقدي الافتراضي غير كافٍ لتغطية إجمالي الشراء والعمولة",
                        reasonEn = "Insufficient virtual cash balance for trade total and fees",
                        breakdown = breakdown,
                    )
                }
            }
            OrderSide.SELL -> {
                val ownedUnits = account.holdings.firstOrNull { it.assetId == asset.id }?.units ?: 0.0
                if (ownedUnits <= 0.0) {
                    return OrderValidationResult.Invalid(
                        reasonAr = "لا تملك وحدات من هذا الأصل في محفظتك التجريبية",
                        reasonEn = "You do not hold any units of this asset in your paper portfolio",
                        breakdown = breakdown,
                    )
                }
                if (breakdown.units > ownedUnits + 0.0001) {
                    return OrderValidationResult.Invalid(
                        reasonAr = "الكمية المطلوبة للبيع تتجاوز رصيدك المتاح (${formatUnits(ownedUnits)})",
                        reasonEn = "Sell quantity exceeds available units (${formatUnits(ownedUnits)})",
                        breakdown = breakdown,
                    )
                }
                if (breakdown.grossAmountEgp <= breakdown.totalFeeEgp) {
                    return OrderValidationResult.Invalid(
                        reasonAr = "صافي البيع بعد الرسوم يجب أن يكون أكبر من صفر",
                        reasonEn = "Net sell proceeds after fees must be positive",
                        breakdown = breakdown,
                    )
                }
            }
        }
        return OrderValidationResult.Valid(breakdown)
    }

    fun executeOrder(
        account: InvestmentAccountData,
        asset: InvestmentAsset,
        side: OrderSide,
        inputMode: OrderInputMode,
        executionMode: OrderExecutionMode,
        rawValue: Double,
        nowMs: Long = System.currentTimeMillis(),
        orderId: String = "ORD-${nowMs}-${(100..999).random()}",
    ): OrderExecutionOutcome {
        val validation = validateOrder(account, asset, side, inputMode, rawValue)
        if (validation is OrderValidationResult.Invalid) {
            val fallback = validation.breakdown ?: OrderBreakdown(
                side = side,
                inputMode = inputMode,
                units = 0.0,
                unitPriceEgp = asset.currentPriceEgp,
                grossAmountEgp = 0.0,
                brokerageFeeEgp = 0.0,
                clearingFeeEgp = 0.0,
                totalFeeEgp = 0.0,
                netTotalEgp = 0.0,
            )
            val rejectedOrder = InvestmentOrder(
                id = orderId,
                assetId = asset.id,
                symbol = asset.symbol,
                assetNameAr = asset.nameAr,
                assetNameEn = asset.nameEn,
                category = asset.category,
                side = side,
                inputMode = inputMode,
                executionMode = executionMode,
                units = fallback.units,
                unitPriceEgp = fallback.unitPriceEgp,
                grossAmountEgp = fallback.grossAmountEgp,
                feeEgp = fallback.totalFeeEgp,
                netTotalEgp = fallback.netTotalEgp,
                status = InvestmentOrderStatus.REJECTED,
                statusNoteAr = validation.reasonAr,
                statusNoteEn = validation.reasonEn,
                createdAtMs = nowMs,
            )
            val tx = InvestmentTransaction(
                id = "TX-$orderId",
                type = if (side == OrderSide.BUY) InvestmentTransactionType.BUY else InvestmentTransactionType.SELL,
                assetId = asset.id,
                symbol = asset.symbol,
                titleAr = "أمر مرفوض: ${asset.symbol} · ${validation.reasonAr}",
                titleEn = "Rejected: ${asset.symbol} · ${validation.reasonEn}",
                grossAmountEgp = fallback.grossAmountEgp,
                feeEgp = fallback.totalFeeEgp,
                netAmountEgp = fallback.netTotalEgp,
                status = InvestmentOrderStatus.REJECTED,
                referenceOrderId = orderId,
                createdAtMs = nowMs,
            )
            val updated = account.copy(
                orders = listOf(rejectedOrder) + account.orders,
                transactions = listOf(tx) + account.transactions,
            )
            return OrderExecutionOutcome(updated, rejectedOrder, tx)
        }

        val breakdown = (validation as OrderValidationResult.Valid).breakdown

        if (executionMode == OrderExecutionMode.QUEUED_PENDING) {
            val pendingOrder = InvestmentOrder(
                id = orderId,
                assetId = asset.id,
                symbol = asset.symbol,
                assetNameAr = asset.nameAr,
                assetNameEn = asset.nameEn,
                category = asset.category,
                side = side,
                inputMode = inputMode,
                executionMode = executionMode,
                units = breakdown.units,
                unitPriceEgp = breakdown.unitPriceEgp,
                grossAmountEgp = breakdown.grossAmountEgp,
                feeEgp = breakdown.totalFeeEgp,
                netTotalEgp = breakdown.netTotalEgp,
                status = InvestmentOrderStatus.PENDING,
                statusNoteAr = "أمر معلّق في قائمة الانتظار التجريبية",
                statusNoteEn = "Pending in paper-trading queue",
                createdAtMs = nowMs,
            )
            val newAvailableCash = if (side == OrderSide.BUY) {
                round2((account.virtualCashEgp - breakdown.netTotalEgp).coerceAtLeast(0.0))
            } else {
                account.virtualCashEgp
            }
            val newReservedCash = if (side == OrderSide.BUY) {
                round2(account.reservedCashEgp + breakdown.netTotalEgp)
            } else {
                account.reservedCashEgp
            }
            val updated = account.copy(
                virtualCashEgp = newAvailableCash,
                reservedCashEgp = newReservedCash,
                orders = listOf(pendingOrder) + account.orders,
            )
            return OrderExecutionOutcome(updated, pendingOrder, null)
        }

        return settleFill(
            account = account,
            assetId = asset.id,
            symbol = asset.symbol,
            assetNameAr = asset.nameAr,
            assetNameEn = asset.nameEn,
            category = asset.category,
            side = side,
            inputMode = inputMode,
            executionMode = executionMode,
            breakdown = breakdown,
            orderId = orderId,
            nowMs = nowMs,
            fromPendingReserve = false,
        )
    }

    fun fillPendingOrder(
        account: InvestmentAccountData,
        orderId: String,
        latestAsset: InvestmentAsset?,
        nowMs: Long = System.currentTimeMillis(),
    ): InvestmentAccountData {
        val target = account.orders.firstOrNull { it.id == orderId && it.status == InvestmentOrderStatus.PENDING }
            ?: return account

        val settlePrice = latestAsset?.currentPriceEgp ?: target.unitPriceEgp
        val breakdown = OrderBreakdown(
            side = target.side,
            inputMode = target.inputMode,
            units = target.units,
            unitPriceEgp = settlePrice,
            grossAmountEgp = target.grossAmountEgp,
            brokerageFeeEgp = round2(target.feeEgp * 0.75),
            clearingFeeEgp = round2(target.feeEgp * 0.25),
            totalFeeEgp = target.feeEgp,
            netTotalEgp = target.netTotalEgp,
        )

        // Ensure SELL still has enough units at fill time
        if (target.side == OrderSide.SELL) {
            val owned = account.holdings.firstOrNull { it.assetId == target.assetId }?.units ?: 0.0
            if (target.units > owned + 0.0001) {
                val rejected = target.copy(
                    status = InvestmentOrderStatus.REJECTED,
                    statusNoteAr = "رُفض عند التنفيذ لعدم كفاية الوحدات المتاحة",
                    statusNoteEn = "Rejected on execution due to insufficient units",
                )
                return account.copy(
                    orders = account.orders.map { if (it.id == orderId) rejected else it },
                )
            }
        }

        val outcome = settleFill(
            account = account.copy(
                orders = account.orders.filterNot { it.id == orderId },
            ),
            assetId = target.assetId,
            symbol = target.symbol,
            assetNameAr = target.assetNameAr,
            assetNameEn = target.assetNameEn,
            category = target.category,
            side = target.side,
            inputMode = target.inputMode,
            executionMode = target.executionMode,
            breakdown = breakdown,
            orderId = target.id,
            nowMs = nowMs,
            fromPendingReserve = true,
            originalReserveAmount = if (target.side == OrderSide.BUY) target.netTotalEgp else 0.0,
        )
        return outcome.updatedAccount
    }

    fun cancelPendingOrder(
        account: InvestmentAccountData,
        orderId: String,
    ): InvestmentAccountData {
        val target = account.orders.firstOrNull { it.id == orderId && it.status == InvestmentOrderStatus.PENDING }
            ?: return account

        val refundedCash = if (target.side == OrderSide.BUY) target.netTotalEgp else 0.0
        val updatedOrder = target.copy(
            status = InvestmentOrderStatus.CANCELLED,
            statusNoteAr = "تم إلغاء الأمر وإعادة الرصيد المحجوز",
            statusNoteEn = "Cancelled by user; reserved cash released",
        )
        val cancelTx = InvestmentTransaction(
            id = "TX-CXL-${target.id}",
            type = if (target.side == OrderSide.BUY) InvestmentTransactionType.BUY else InvestmentTransactionType.SELL,
            assetId = target.assetId,
            symbol = target.symbol,
            titleAr = "إلغاء أمر ${target.side.labelAr} (${target.symbol})",
            titleEn = "Cancelled ${target.side.labelEn} (${target.symbol})",
            grossAmountEgp = target.grossAmountEgp,
            feeEgp = 0.0,
            netAmountEgp = 0.0,
            status = InvestmentOrderStatus.CANCELLED,
            referenceOrderId = target.id,
            createdAtMs = System.currentTimeMillis(),
        )
        return account.copy(
            virtualCashEgp = round2(account.virtualCashEgp + refundedCash),
            reservedCashEgp = round2((account.reservedCashEgp - refundedCash).coerceAtLeast(0.0)),
            orders = account.orders.map { if (it.id == orderId) updatedOrder else it },
            transactions = listOf(cancelTx) + account.transactions,
        )
    }

    private fun settleFill(
        account: InvestmentAccountData,
        assetId: String,
        symbol: String,
        assetNameAr: String,
        assetNameEn: String,
        category: InvestmentCategory,
        side: OrderSide,
        inputMode: OrderInputMode,
        executionMode: OrderExecutionMode,
        breakdown: OrderBreakdown,
        orderId: String,
        nowMs: Long,
        fromPendingReserve: Boolean,
        originalReserveAmount: Double = 0.0,
    ): OrderExecutionOutcome {
        val existingHolding = account.holdings.firstOrNull { it.assetId == assetId }
        val updatedHoldings = account.holdings.toMutableList()
        var nextCash = account.virtualCashEgp
        var nextReserved = account.reservedCashEgp

        when (side) {
            OrderSide.BUY -> {
                if (fromPendingReserve) {
                    nextReserved = round2((nextReserved - originalReserveAmount).coerceAtLeast(0.0))
                } else {
                    nextCash = round2((nextCash - breakdown.netTotalEgp).coerceAtLeast(0.0))
                }
                val newUnits = round4((existingHolding?.units ?: 0.0) + breakdown.units)
                val prevCost = (existingHolding?.units ?: 0.0) * (existingHolding?.averageCostEgp ?: 0.0)
                val addedCost = breakdown.grossAmountEgp + breakdown.totalFeeEgp
                val newAvgCost = if (newUnits > 0.0) round2((prevCost + addedCost) / newUnits) else 0.0
                val updated = Holding(
                    assetId = assetId,
                    units = newUnits,
                    averageCostEgp = newAvgCost,
                    realizedPnlEgp = existingHolding?.realizedPnlEgp ?: 0.0,
                )
                updatedHoldings.removeAll { it.assetId == assetId }
                updatedHoldings.add(updated)
            }
            OrderSide.SELL -> {
                nextCash = round2(nextCash + breakdown.netTotalEgp)
                val ownedUnits = existingHolding?.units ?: 0.0
                val avgCost = existingHolding?.averageCostEgp ?: breakdown.unitPriceEgp
                val soldCostBasis = breakdown.units * avgCost
                val tradeRealized = round2(breakdown.netTotalEgp - soldCostBasis)
                val remainingUnits = round4((ownedUnits - breakdown.units).coerceAtLeast(0.0))
                updatedHoldings.removeAll { it.assetId == assetId }
                if (remainingUnits >= 0.0005) {
                    updatedHoldings.add(
                        Holding(
                            assetId = assetId,
                            units = remainingUnits,
                            averageCostEgp = avgCost,
                            realizedPnlEgp = round2((existingHolding?.realizedPnlEgp ?: 0.0) + tradeRealized),
                        ),
                    )
                }
            }
        }

        val completedOrder = InvestmentOrder(
            id = orderId,
            assetId = assetId,
            symbol = symbol,
            assetNameAr = assetNameAr,
            assetNameEn = assetNameEn,
            category = category,
            side = side,
            inputMode = inputMode,
            executionMode = executionMode,
            units = breakdown.units,
            unitPriceEgp = breakdown.unitPriceEgp,
            grossAmountEgp = breakdown.grossAmountEgp,
            feeEgp = breakdown.totalFeeEgp,
            netTotalEgp = breakdown.netTotalEgp,
            status = InvestmentOrderStatus.COMPLETED,
            statusNoteAr = "تم تنفيذ الأمر التجريبي بنجاح",
            statusNoteEn = "Paper trade filled successfully",
            createdAtMs = nowMs,
        )
        val tx = InvestmentTransaction(
            id = "TX-$orderId",
            type = if (side == OrderSide.BUY) InvestmentTransactionType.BUY else InvestmentTransactionType.SELL,
            assetId = assetId,
            symbol = symbol,
            titleAr = "${side.labelAr} ${formatUnits(breakdown.units)} $symbol",
            titleEn = "${side.labelEn} ${formatUnits(breakdown.units)} $symbol",
            grossAmountEgp = breakdown.grossAmountEgp,
            feeEgp = breakdown.totalFeeEgp,
            netAmountEgp = breakdown.netTotalEgp,
            status = InvestmentOrderStatus.COMPLETED,
            referenceOrderId = orderId,
            createdAtMs = nowMs,
        )
        val updatedAccount = account.copy(
            virtualCashEgp = nextCash,
            reservedCashEgp = nextReserved,
            holdings = updatedHoldings,
            orders = listOf(completedOrder) + account.orders,
            transactions = listOf(tx) + account.transactions,
        )
        return OrderExecutionOutcome(updatedAccount, completedOrder, tx)
    }

    fun computePortfolioSummary(
        account: InvestmentAccountData,
        assets: List<InvestmentAsset>,
    ): PortfolioSummary {
        val assetMap = assets.associateBy { it.id }
        val rawSnapshots = account.holdings.mapNotNull { holding ->
            val asset = assetMap[holding.assetId] ?: return@mapNotNull null
            val marketValue = round2(holding.units * asset.currentPriceEgp)
            val costBasis = round2(holding.units * holding.averageCostEgp)
            val unrealized = round2(marketValue - costBasis)
            val returnPct = if (costBasis > 0.0) (unrealized / costBasis) * 100.0 else 0.0
            HoldingSnapshot(
                asset = asset,
                holding = holding,
                marketValueEgp = marketValue,
                costBasisEgp = costBasis,
                unrealizedPnlEgp = unrealized,
                returnPct = returnPct,
                allocationPct = 0.0,
            )
        }
        val holdingsTotal = rawSnapshots.sumOf { it.marketValueEgp }
        val totalCost = rawSnapshots.sumOf { it.costBasisEgp }
        val totalUnrealized = rawSnapshots.sumOf { it.unrealizedPnlEgp }
        val totalRealized = account.holdings.sumOf { it.realizedPnlEgp }
        val dayChange = rawSnapshots.sumOf { it.holding.units * it.asset.dayChangeEgp }
        val prevDayHoldingsValue = (holdingsTotal - dayChange).coerceAtLeast(1.0)
        val dayChangePct = if (holdingsTotal > 0.0) (dayChange / prevDayHoldingsValue) * 100.0 else 0.0

        val snapshotsWithAllocation = rawSnapshots.map { snap ->
            val alloc = if (holdingsTotal > 0.0) (snap.marketValueEgp / holdingsTotal) * 100.0 else 0.0
            snap.copy(allocationPct = alloc)
        }.sortedByDescending { it.marketValueEgp }

        val allocations = InvestmentCategory.entries.mapNotNull { cat ->
            val catSnaps = snapshotsWithAllocation.filter { it.asset.category == cat }
            if (catSnaps.isEmpty()) return@mapNotNull null
            val catValue = catSnaps.sumOf { it.marketValueEgp }
            val pct = if (holdingsTotal > 0.0) (catValue / holdingsTotal) * 100.0 else 0.0
            CategoryAllocation(
                category = cat,
                valueEgp = round2(catValue),
                allocationPct = pct,
                assetCount = catSnaps.size,
            )
        }.sortedByDescending { it.valueEgp }

        return PortfolioSummary(
            holdingsValueEgp = round2(holdingsTotal),
            availableCashEgp = round2(account.virtualCashEgp),
            reservedCashEgp = round2(account.reservedCashEgp),
            totalInvestedCostEgp = round2(totalCost),
            totalUnrealizedPnlEgp = round2(totalUnrealized),
            totalRealizedPnlEgp = round2(totalRealized),
            dayChangeEgp = round2(dayChange),
            dayChangePct = dayChangePct,
            holdingSnapshots = snapshotsWithAllocation,
            categoryAllocations = allocations,
        )
    }

    fun buildPortfolioPerformanceSeries(
        range: TimeframeRange,
        summary: PortfolioSummary,
        isArabic: Boolean,
    ): List<PortfolioPerformancePoint> {
        val currentTotal = summary.totalPortfolioValueEgp.coerceAtLeast(1_000.0)
        val baselineReturn = when (range) {
            TimeframeRange.DAY_1 -> (summary.dayChangePct / 100.0).coerceIn(-0.08, 0.08)
            TimeframeRange.WEEK_1 -> ((summary.roiPct * 0.35) / 100.0).coerceIn(-0.12, 0.15)
            TimeframeRange.MONTH_1 -> ((summary.roiPct * 0.70) / 100.0).coerceIn(-0.18, 0.25)
            TimeframeRange.YEAR_1 -> (summary.roiPct / 100.0).coerceIn(-0.25, 0.45)
        }
        val startValue = currentTotal / (1.0 + baselineReturn).coerceAtLeast(0.5)
        val labels = when (range) {
            TimeframeRange.DAY_1 -> listOf("10:00", "11:00", "12:00", "13:00", "14:00", if (isArabic) "الآن" else "Now")
            TimeframeRange.WEEK_1 -> if (isArabic) listOf("أحد", "إثنين", "ثلاثاء", "أربعاء", "خميس", "اليوم") else listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Today")
            TimeframeRange.MONTH_1 -> if (isArabic) listOf("أ1", "أ2", "أ3", "أ4", "أ5", "اليوم") else listOf("W1", "W2", "W3", "W4", "W5", "Now")
            TimeframeRange.YEAR_1 -> if (isArabic) listOf("يناير", "مارس", "مايو", "يوليو", "أكتوبر", "الآن") else listOf("Jan", "Mar", "May", "Jul", "Oct", "Now")
        }
        val lastIdx = (labels.size - 1).coerceAtLeast(1)
        return labels.mapIndexed { idx, label ->
            val t = idx.toDouble() / lastIdx.toDouble()
            val value = if (idx == lastIdx) {
                currentTotal
            } else {
                val wobble = if (idx % 2 == 0) 0.996 else 1.005
                (startValue + (currentTotal - startValue) * t) * wobble
            }
            PortfolioPerformancePoint(label = label, valueEgp = round2(value))
        }
    }

    fun simulatePortfolioGrowth(input: GrowthSimulationInput): GrowthSimulationResult {
        val initial = input.initialInvestmentEgp.coerceAtLeast(0.0)
        val monthly = input.monthlyContributionEgp.coerceAtLeast(0.0)
        val years = input.horizonYears.coerceIn(1, 30)
        val annualRate = (input.annualReturnPct / 100.0).coerceIn(-0.5, 1.0)
        val monthlyRate = annualRate / 12.0

        val points = mutableListOf(PortfolioPerformancePoint(label = "0", valueEgp = round2(initial)))
        var balance = initial
        for (year in 1..years) {
            for (m in 1..12) {
                balance = (balance + monthly) * (1.0 + monthlyRate)
            }
            points.add(PortfolioPerformancePoint(label = "${year}Y", valueEgp = round2(balance)))
        }
        val contributed = round2(initial + monthly * 12.0 * years)
        val finalVal = round2(balance)
        return GrowthSimulationResult(
            projectedValueEgp = finalVal,
            totalContributedEgp = contributed,
            estimatedGainEgp = round2(finalVal - contributed),
            yearlyPoints = points,
        )
    }

    fun formatUnits(units: Double): String {
        val roundedInt = units.roundToInt()
        return if (abs(units - roundedInt) < 0.0005) {
            roundedInt.toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", units)
        }
    }
}
