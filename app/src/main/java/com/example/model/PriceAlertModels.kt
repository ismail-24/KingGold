package com.example.model

import kotlin.math.abs

enum class PreciousMetal(
    val symbol: String,
    val arabicName: String,
    val shortLabel: String,
    val unitLabel: String,
    val spotApiSymbol: String,
    val purityKarat: Int?,
) {
    GOLD_24K(
        symbol = "XAU",
        arabicName = "ذهب عيار 24",
        shortLabel = "ذهب 24K",
        unitLabel = "ج.م/جم",
        spotApiSymbol = "XAU",
        purityKarat = 24,
    ),
    GOLD_21K(
        symbol = "XAU21",
        arabicName = "ذهب عيار 21",
        shortLabel = "ذهب 21K",
        unitLabel = "ج.م/جم",
        spotApiSymbol = "XAU",
        purityKarat = 21,
    ),
    GOLD_18K(
        symbol = "XAU18",
        arabicName = "ذهب عيار 18",
        shortLabel = "ذهب 18K",
        unitLabel = "ج.م/جم",
        spotApiSymbol = "XAU",
        purityKarat = 18,
    ),
    GOLD_POUND(
        symbol = "EGP_POUND",
        arabicName = "الجنيه الذهب",
        shortLabel = "الجنيه الذهب",
        unitLabel = "ج.م",
        spotApiSymbol = "XAU",
        purityKarat = 0,
    ),
    SILVER(
        symbol = "XAG",
        arabicName = "فضة نقية 999",
        shortLabel = "الفضة XAG",
        unitLabel = "ج.م/جم",
        spotApiSymbol = "XAG",
        purityKarat = null,
    ),
    PLATINUM(
        symbol = "XPT",
        arabicName = "بلاتين عيار 950",
        shortLabel = "البلاتين XPT",
        unitLabel = "ج.م/جم",
        spotApiSymbol = "XPT",
        purityKarat = null,
    ),
    PALLADIUM(
        symbol = "XPD",
        arabicName = "بلاديوم 999",
        shortLabel = "البلاديوم XPD",
        unitLabel = "ج.م/جم",
        spotApiSymbol = "XPD",
        purityKarat = null,
    );

    val isPreciousNonGold: Boolean
        get() = this == SILVER || this == PLATINUM || this == PALLADIUM

    companion object {
        fun fromNameOrNull(raw: String?): PreciousMetal? {
            val clean = raw?.trim()?.uppercase() ?: return null
            return entries.firstOrNull {
                it.name == clean || it.symbol.equals(clean, ignoreCase = true)
            }
        }

        fun fromKarat(karat: Int): PreciousMetal = when (karat) {
            21 -> GOLD_21K
            18 -> GOLD_18K
            0 -> GOLD_POUND
            else -> GOLD_24K
        }
    }
}

enum class AlertTradeIntent(
    val arabicLabel: String,
    val conditionLabel: String,
    val shortBadge: String,
    val operatorSymbol: String,
) {
    BUY_TARGET(
        arabicLabel = "شراء مستهدف",
        conditionLabel = "عند الهبوط إلى أو أقل من",
        shortBadge = "شراء ≤",
        operatorSymbol = "≤",
    ),
    SELL_TARGET(
        arabicLabel = "بيع مستهدف",
        conditionLabel = "عند الارتفاع إلى أو أعلى من",
        shortBadge = "بيع ≥",
        operatorSymbol = "≥",
    );

    companion object {
        fun fromNameOrNull(raw: String?): AlertTradeIntent? {
            val clean = raw?.trim()?.uppercase() ?: return null
            return entries.firstOrNull { it.name == clean }
        }
    }
}

data class PreciousMetalQuote(
    val metal: PreciousMetal,
    val pricePerGramEgp: Double,
    val pricePerOunceUsd: Double,
    val changePercent24h: Double = 0.0,
    val updatedAtIso: String = "",
    val isLive: Boolean = false,
)

data class PriceAlertRule(
    val id: String,
    val userId: String = "",
    val metal: PreciousMetal,
    val intent: AlertTradeIntent,
    val targetPriceEgp: Double,
    val enabled: Boolean = true,
    val repeatAfterRearm: Boolean = true,
    val wasTriggered: Boolean = false,
    val lastTriggeredPriceEgp: Double? = null,
    val lastTriggeredAtMs: Long? = null,
    val note: String = "",
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
)

data class TriggeredPriceAlertLog(
    val id: String,
    val alertId: String,
    val metal: PreciousMetal,
    val intent: AlertTradeIntent,
    val targetPriceEgp: Double,
    val triggeredPriceEgp: Double,
    val triggeredAtMs: Long,
)

object PriceAlertEvaluator {
    const val MIN_TARGET_EGP = 1.0
    const val MAX_TARGET_EGP = 10_000_000.0
    const val MAX_NOTE_LENGTH = 140

    fun validateRuleInput(
        targetPriceText: String,
        note: String = "",
    ): String? {
        val parsed = targetPriceText.trim().toDoubleOrNull()
            ?: return "أدخل السعر المستهدف بالأرقام أولاً."
        if (!parsed.isFinite() || parsed < MIN_TARGET_EGP || parsed > MAX_TARGET_EGP) {
            return "يجب أن يكون السعر المستهدف بين 1 و 10,000,000 ج.م."
        }
        if (note.trim().length > MAX_NOTE_LENGTH) {
            return "الملاحظة يجب ألا تتجاوز $MAX_NOTE_LENGTH حرفاً."
        }
        return null
    }

    fun isConditionMet(
        intent: AlertTradeIntent,
        targetPriceEgp: Double,
        currentPriceEgp: Double,
    ): Boolean {
        if (!currentPriceEgp.isFinite() || currentPriceEgp <= 0.0) return false
        if (!targetPriceEgp.isFinite() || targetPriceEgp <= 0.0) return false
        return when (intent) {
            AlertTradeIntent.BUY_TARGET -> currentPriceEgp <= targetPriceEgp
            AlertTradeIntent.SELL_TARGET -> currentPriceEgp >= targetPriceEgp
        }
    }

    fun shouldTrigger(
        rule: PriceAlertRule,
        currentPriceEgp: Double,
    ): Boolean = rule.enabled &&
        !rule.wasTriggered &&
        isConditionMet(rule.intent, rule.targetPriceEgp, currentPriceEgp)

    fun shouldRearm(
        rule: PriceAlertRule,
        currentPriceEgp: Double,
        hysteresisRatio: Double = 0.0,
    ): Boolean {
        if (!rule.enabled || !rule.wasTriggered || !rule.repeatAfterRearm) return false
        if (!currentPriceEgp.isFinite() || currentPriceEgp <= 0.0) return false
        if (!rule.targetPriceEgp.isFinite() || rule.targetPriceEgp <= 0.0) return false
        val safeRatio = hysteresisRatio.coerceIn(0.0, 0.25)
        return when (rule.intent) {
            AlertTradeIntent.BUY_TARGET -> currentPriceEgp > rule.targetPriceEgp * (1.0 + safeRatio)
            AlertTradeIntent.SELL_TARGET -> currentPriceEgp < rule.targetPriceEgp * (1.0 - safeRatio)
        }
    }

    fun distancePercent(
        currentPriceEgp: Double,
        targetPriceEgp: Double,
    ): Double {
        if (!currentPriceEgp.isFinite() || currentPriceEgp <= 0.0 || !targetPriceEgp.isFinite()) {
            return 0.0
        }
        return ((targetPriceEgp - currentPriceEgp) / currentPriceEgp) * 100.0
    }

    fun formatArabicDistanceSummary(
        intent: AlertTradeIntent,
        currentPriceEgp: Double,
        targetPriceEgp: Double,
    ): String {
        if (currentPriceEgp <= 0.0) return "بانتظار السعر اللحظي"
        if (isConditionMet(intent, targetPriceEgp, currentPriceEgp)) {
            return when (intent) {
                AlertTradeIntent.BUY_TARGET -> "متاح للشراء الآن عند الهدف"
                AlertTradeIntent.SELL_TARGET -> "وصل إلى هدف البيع الآن"
            }
        }
        val pct = abs(distancePercent(currentPriceEgp, targetPriceEgp))
        val pctStr = String.format(java.util.Locale.US, "%.2f", pct)
        return when (intent) {
            AlertTradeIntent.BUY_TARGET -> "يلزم هبوط $pctStr% لبلوغ هدف الشراء"
            AlertTradeIntent.SELL_TARGET -> "يلزم صعود $pctStr% لبلوغ هدف البيع"
        }
    }
}
