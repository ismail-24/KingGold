package com.example.model

import kotlin.math.round

enum class GoldWeightUnit(
    val shortLabel: String,
    val arabicName: String,
    val gramsPerUnit: Double,
) {
    GRAMS("جم", "جرام", 1.0),
    MILLIGRAMS("مجم", "ملليجرام", 0.001),
    TROY_OUNCE("أونصة", "أوقية (31.1035 جم)", 31.1034768),
    GOLD_POUND("جنيه", "جنيه ذهب (8 جم)", 8.0),
}

enum class GoldPurityOption(
    val id: String,
    val label: String,
    val karatValue: Int?,
    val fineness: Double,
    val millesimalLabel: String,
) {
    KARAT_24("24K", "عيار 24", 24, 1.0, "999.9‰"),
    KARAT_22("22K", "عيار 22", 22, 22.0 / 24.0, "916.7‰"),
    KARAT_21("21K", "عيار 21", 21, 21.0 / 24.0, "875.0‰"),
    KARAT_18("18K", "عيار 18", 18, 18.0 / 24.0, "750.0‰"),
    KARAT_14("14K", "عيار 14", 14, 14.0 / 24.0, "583.3‰"),
    KARAT_9("9K", "عيار 9", 9, 9.0 / 24.0, "375.0‰"),
    CUSTOM("CUSTOM", "نقاء مخصص ‰", null, 0.750, "‰"),
}

data class ScrapGoldEstimateResult(
    val grossInputWeight: Double,
    val weightUnit: GoldWeightUnit,
    val grossWeightGrams: Double,
    val stoneDeductionGrams: Double,
    val netGoldWeightGrams: Double,
    val fineness: Double,
    val purityLabel: String,
    val spot24kPerGramEgp: Double,
    val spotPerGramForPurityEgp: Double,
    val dealerSpreadPercent: Double,
    val refiningFeePerGramEgp: Double,
    val pure24kGrams: Double,
    val pure24kMilligrams: Long,
    val alloyMetalsGrams: Double,
    val meltSpotValueEgp: Double,
    val totalDeductionEgp: Double,
    val estimatedScrapPayoutEgp: Double,
    val estimatedScrapPayoutUsd: Double,
    val effectivePayoutPerGramEgp: Double,
)

data class ScrapLotItem(
    val id: String,
    val title: String,
    val purityLabel: String,
    val fineness: Double,
    val netWeightGrams: Double,
    val pure24kGrams: Double,
    val meltSpotValueEgp: Double,
    val estimatedPayoutEgp: Double,
)

data class ScrapLotSummary(
    val itemCount: Int,
    val totalNetWeightGrams: Double,
    val totalPure24kGrams: Double,
    val totalMeltSpotValueEgp: Double,
    val totalEstimatedPayoutEgp: Double,
    val totalEstimatedPayoutUsd: Double,
    val weightedAverageFineness: Double,
)

data class PurityWeightBreakdownResult(
    val inputWeight: Double,
    val weightUnit: GoldWeightUnit,
    val totalWeightGrams: Double,
    val fineness: Double,
    val purityPercent: Double,
    val millesimal: Double,
    val equivalentKarat: Double,
    val pureGold24kGrams: Double,
    val pureGold24kMilligrams: Long,
    val pureGoldTroyOunces: Double,
    val alloyMetalsGrams: Double,
    val equivalentWeight24kGrams: Double,
    val equivalentWeight22kGrams: Double,
    val equivalentWeight21kGrams: Double,
    val equivalentWeight18kGrams: Double,
    val equivalentWeight14kGrams: Double,
    val spotValueEgp: Double,
    val spotValueUsd: Double,
)

object GoldScrapAndPurityEngine {

    const val GRAMS_PER_TROY_OUNCE = 31.1034768
    const val DEFAULT_USD_TO_EGP = 49.5

    fun resolveSpot24kPerGramEgp(
        prices: List<KaratPrice>,
        customSpot24kEgp: Double? = null,
    ): Double {
        val custom = customSpot24kEgp?.takeIf { it.isFinite() && it > 0.0 }
        if (custom != null) return round2(custom)
        return GoldPriceCalculator.marketPriceForKarat(prices, 24)
    }

    fun spotPriceForPurity(
        prices: List<KaratPrice>,
        purityOption: GoldPurityOption,
        customFinenessMillesimal: Double = 750.0,
        customSpot24kEgp: Double? = null,
    ): Double {
        val custom = customSpot24kEgp?.takeIf { it.isFinite() && it > 0.0 }
        if (custom == null && purityOption.karatValue != null) {
            return GoldPriceCalculator.marketPriceForKarat(prices, purityOption.karatValue)
        }
        val spot24 = resolveSpot24kPerGramEgp(prices, customSpot24kEgp)
        val fineness = resolveFineness(purityOption, customFinenessMillesimal)
        return round2(spot24 * fineness)
    }

    fun resolveFineness(
        purityOption: GoldPurityOption,
        customFinenessMillesimal: Double = 750.0,
    ): Double {
        return if (purityOption == GoldPurityOption.CUSTOM) {
            val clamped = customFinenessMillesimal.takeIf { it.isFinite() }?.coerceIn(1.0, 1000.0) ?: 750.0
            clamped / 1000.0
        } else {
            purityOption.fineness
        }
    }

    fun purityDisplayLabel(
        purityOption: GoldPurityOption,
        customFinenessMillesimal: Double = 750.0,
    ): String {
        return if (purityOption == GoldPurityOption.CUSTOM) {
            val clamped = customFinenessMillesimal.takeIf { it.isFinite() }?.coerceIn(1.0, 1000.0) ?: 750.0
            "نقاء ${round1(clamped)}‰"
        } else {
            "${purityOption.label} (${purityOption.millesimalLabel})"
        }
    }

    fun estimateScrapValue(
        inputWeight: Double,
        weightUnit: GoldWeightUnit = GoldWeightUnit.GRAMS,
        purityOption: GoldPurityOption = GoldPurityOption.KARAT_21,
        customFinenessMillesimal: Double = 750.0,
        stoneDeductionGrams: Double = 0.0,
        dealerSpreadPercent: Double = 2.0,
        refiningFeePerGramEgp: Double = 0.0,
        prices: List<KaratPrice>,
        customSpot24kEgp: Double? = null,
        usdToEgpRate: Double = DEFAULT_USD_TO_EGP,
    ): ScrapGoldEstimateResult {
        val safeInputWeight = inputWeight.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val grossGrams = safeInputWeight * weightUnit.gramsPerUnit
        val safeStoneDeduction = stoneDeductionGrams
            .takeIf { it.isFinite() && it >= 0.0 }
            ?.coerceAtMost(grossGrams)
            ?: 0.0
        val netGrams = (grossGrams - safeStoneDeduction).coerceAtLeast(0.0)
        val fineness = resolveFineness(purityOption, customFinenessMillesimal)
        val spot24 = resolveSpot24kPerGramEgp(prices, customSpot24kEgp)
        val spotForPurity = spotPriceForPurity(
            prices = prices,
            purityOption = purityOption,
            customFinenessMillesimal = customFinenessMillesimal,
            customSpot24kEgp = customSpot24kEgp,
        )
        val safeSpreadPct = dealerSpreadPercent.takeIf { it.isFinite() && it >= 0.0 }?.coerceAtMost(50.0) ?: 0.0
        val safeRefiningFee = refiningFeePerGramEgp.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val safeFx = usdToEgpRate.takeIf { it.isFinite() && it > 1.0 } ?: DEFAULT_USD_TO_EGP

        val pure24kGrams = netGrams * fineness
        val alloyGrams = (netGrams - pure24kGrams).coerceAtLeast(0.0)
        val meltValue = netGrams * spotForPurity
        val spreadDeduction = meltValue * (safeSpreadPct / 100.0)
        val refiningDeduction = netGrams * safeRefiningFee
        val totalDeduction = (spreadDeduction + refiningDeduction).coerceAtMost(meltValue)
        val payoutEgp = (meltValue - totalDeduction).coerceAtLeast(0.0)
        val payoutUsd = payoutEgp / safeFx
        val effectivePerGram = if (netGrams > 0.0) payoutEgp / netGrams else 0.0

        return ScrapGoldEstimateResult(
            grossInputWeight = safeInputWeight,
            weightUnit = weightUnit,
            grossWeightGrams = round3(grossGrams),
            stoneDeductionGrams = round3(safeStoneDeduction),
            netGoldWeightGrams = round3(netGrams),
            fineness = fineness,
            purityLabel = purityDisplayLabel(purityOption, customFinenessMillesimal),
            spot24kPerGramEgp = round2(spot24),
            spotPerGramForPurityEgp = round2(spotForPurity),
            dealerSpreadPercent = round2(safeSpreadPct),
            refiningFeePerGramEgp = round2(safeRefiningFee),
            pure24kGrams = round3(pure24kGrams),
            pure24kMilligrams = round(pure24kGrams * 1000.0).toLong(),
            alloyMetalsGrams = round3(alloyGrams),
            meltSpotValueEgp = round2(meltValue),
            totalDeductionEgp = round2(totalDeduction),
            estimatedScrapPayoutEgp = round2(payoutEgp),
            estimatedScrapPayoutUsd = round2(payoutUsd),
            effectivePayoutPerGramEgp = round2(effectivePerGram),
        )
    }

    fun summarizeScrapLot(
        items: List<ScrapLotItem>,
        usdToEgpRate: Double = DEFAULT_USD_TO_EGP,
    ): ScrapLotSummary {
        if (items.isEmpty()) {
            return ScrapLotSummary(
                itemCount = 0,
                totalNetWeightGrams = 0.0,
                totalPure24kGrams = 0.0,
                totalMeltSpotValueEgp = 0.0,
                totalEstimatedPayoutEgp = 0.0,
                totalEstimatedPayoutUsd = 0.0,
                weightedAverageFineness = 0.0,
            )
        }
        val safeFx = usdToEgpRate.takeIf { it.isFinite() && it > 1.0 } ?: DEFAULT_USD_TO_EGP
        val totalNet = items.sumOf { it.netWeightGrams.coerceAtLeast(0.0) }
        val totalPure = items.sumOf { it.pure24kGrams.coerceAtLeast(0.0) }
        val totalMelt = items.sumOf { it.meltSpotValueEgp.coerceAtLeast(0.0) }
        val totalPayout = items.sumOf { it.estimatedPayoutEgp.coerceAtLeast(0.0) }
        val weightedFineness = if (totalNet > 0.0) (totalPure / totalNet).coerceIn(0.0, 1.0) else 0.0
        return ScrapLotSummary(
            itemCount = items.size,
            totalNetWeightGrams = round3(totalNet),
            totalPure24kGrams = round3(totalPure),
            totalMeltSpotValueEgp = round2(totalMelt),
            totalEstimatedPayoutEgp = round2(totalPayout),
            totalEstimatedPayoutUsd = round2(totalPayout / safeFx),
            weightedAverageFineness = weightedFineness,
        )
    }

    fun analyzePurityAndWeights(
        inputWeight: Double,
        weightUnit: GoldWeightUnit = GoldWeightUnit.GRAMS,
        purityOption: GoldPurityOption = GoldPurityOption.KARAT_21,
        customFinenessMillesimal: Double = 750.0,
        prices: List<KaratPrice>,
        customSpot24kEgp: Double? = null,
        usdToEgpRate: Double = DEFAULT_USD_TO_EGP,
    ): PurityWeightBreakdownResult {
        val safeInput = inputWeight.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val totalGrams = safeInput * weightUnit.gramsPerUnit
        val fineness = resolveFineness(purityOption, customFinenessMillesimal)
        val pureGrams = totalGrams * fineness
        val alloyGrams = (totalGrams - pureGrams).coerceAtLeast(0.0)
        val spotForPurity = spotPriceForPurity(
            prices = prices,
            purityOption = purityOption,
            customFinenessMillesimal = customFinenessMillesimal,
            customSpot24kEgp = customSpot24kEgp,
        )
        val safeFx = usdToEgpRate.takeIf { it.isFinite() && it > 1.0 } ?: DEFAULT_USD_TO_EGP
        val spotValueEgp = totalGrams * spotForPurity

        return PurityWeightBreakdownResult(
            inputWeight = safeInput,
            weightUnit = weightUnit,
            totalWeightGrams = round3(totalGrams),
            fineness = fineness,
            purityPercent = round2(fineness * 100.0),
            millesimal = round1(fineness * 1000.0),
            equivalentKarat = round2(fineness * 24.0),
            pureGold24kGrams = round3(pureGrams),
            pureGold24kMilligrams = round(pureGrams * 1000.0).toLong(),
            pureGoldTroyOunces = round4(pureGrams / GRAMS_PER_TROY_OUNCE),
            alloyMetalsGrams = round3(alloyGrams),
            equivalentWeight24kGrams = round3(pureGrams),
            equivalentWeight22kGrams = round3(pureGrams / (22.0 / 24.0)),
            equivalentWeight21kGrams = round3(pureGrams / (21.0 / 24.0)),
            equivalentWeight18kGrams = round3(pureGrams / (18.0 / 24.0)),
            equivalentWeight14kGrams = round3(pureGrams / (14.0 / 24.0)),
            spotValueEgp = round2(spotValueEgp),
            spotValueUsd = round2(spotValueEgp / safeFx),
        )
    }

    fun requiredWeightForTargetPureGold(
        targetPureGoldGrams: Double,
        targetPurityOption: GoldPurityOption,
        customFinenessMillesimal: Double = 750.0,
    ): Double {
        val safeTarget = targetPureGoldGrams.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val fineness = resolveFineness(targetPurityOption, customFinenessMillesimal)
        if (fineness <= 0.0) return 0.0
        return round3(safeTarget / fineness)
    }

    private fun round1(value: Double): Double = round(value * 10.0) / 10.0
    private fun round2(value: Double): Double = round(value * 100.0) / 100.0
    private fun round3(value: Double): Double = round(value * 1000.0) / 1000.0
    private fun round4(value: Double): Double = round(value * 10000.0) / 10000.0
}
