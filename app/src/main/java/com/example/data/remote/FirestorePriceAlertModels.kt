package com.example.data.remote

import androidx.annotation.Keep
import com.example.model.AlertTradeIntent
import com.example.model.PreciousMetal
import com.example.model.PriceAlertRule
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class PriceAlertRuleRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val metal: String = PreciousMetal.GOLD_24K.name,
    val intent: String = AlertTradeIntent.BUY_TARGET.name,
    val targetPriceEgp: Double = 0.0,
    val enabled: Boolean = true,
    val repeatAfterRearm: Boolean = true,
    val wasTriggered: Boolean = false,
    val lastTriggeredPriceEgp: Double? = null,
    val lastTriggeredAtMs: Long? = null,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(): PriceAlertRule = PriceAlertRule(
        id = id,
        userId = userId,
        metal = PreciousMetal.fromNameOrNull(metal) ?: PreciousMetal.GOLD_24K,
        intent = AlertTradeIntent.fromNameOrNull(intent) ?: AlertTradeIntent.BUY_TARGET,
        targetPriceEgp = targetPriceEgp,
        enabled = enabled,
        repeatAfterRearm = repeatAfterRearm,
        wasTriggered = wasTriggered,
        lastTriggeredPriceEgp = lastTriggeredPriceEgp,
        lastTriggeredAtMs = lastTriggeredAtMs,
        note = note,
        createdAtMs = createdAt?.toDate()?.time ?: 0L,
        updatedAtMs = updatedAt?.toDate()?.time ?: 0L,
    )

    fun toCreateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to userId,
            "metal" to metal,
            "intent" to intent,
            "targetPriceEgp" to targetPriceEgp,
            "enabled" to enabled,
            "repeatAfterRearm" to repeatAfterRearm,
            "wasTriggered" to wasTriggered,
            "lastTriggeredPriceEgp" to lastTriggeredPriceEgp,
            "lastTriggeredAtMs" to lastTriggeredAtMs,
            "note" to note,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    companion object {
        fun fromDomain(rule: PriceAlertRule): PriceAlertRuleRecord = PriceAlertRuleRecord(
            id = rule.id,
            userId = rule.userId,
            metal = rule.metal.name,
            intent = rule.intent.name,
            targetPriceEgp = rule.targetPriceEgp,
            enabled = rule.enabled,
            repeatAfterRearm = rule.repeatAfterRearm,
            wasTriggered = rule.wasTriggered,
            lastTriggeredPriceEgp = rule.lastTriggeredPriceEgp,
            lastTriggeredAtMs = rule.lastTriggeredAtMs,
            note = rule.note,
        )
    }
}
