package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.AlertTradeIntent
import com.example.model.GoldSpotAlertLocalStore
import com.example.model.GoldSpotUsdAlertRule
import com.example.model.GoldSpotUsdEvaluationOutcome
import com.example.model.GoldSpotUsdEvaluator
import com.example.model.PreciousMetal
import com.example.model.PriceAlertEvaluator
import com.example.model.PriceAlertRule
import com.example.ui.navigation.Routes
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs

data class CachedPriceAlertRule(
    val enabled: Boolean = true,
    val above: Boolean = false,
    val karat: Int = 24,
    val thresholdText: String = "6000",
) {
    fun ruleKey(): String = "$enabled|$above|$karat|${thresholdText.trim()}"
}

data class ThresholdCrossingResult(
    val karat: Int,
    val currentPriceEgp: Double,
    val thresholdEgp: Double,
    val isAbove: Boolean,
)

data class MultiMetalEvaluationOutcome(
    val triggeredRules: List<Pair<PriceAlertRule, Double>>,
    val rearmedRuleIds: List<String>,
    val updatedRules: List<PriceAlertRule>,
)

object GoldPriceNotificationHelper {

    const val EXTRA_TARGET_ROUTE = "extra_target_route"
    private const val PREFS_NAME = "kinggold_fcm_alert_prefs"
    private const val KEY_ENABLED = "alert_enabled"
    private const val KEY_ABOVE = "alert_above"
    private const val KEY_KARAT = "alert_karat"
    private const val KEY_TARGET = "alert_target"
    private const val KEY_LAST_RULE_KEY = "alert_last_rule_key"
    private const val KEY_WAS_CROSSED = "alert_was_crossed"
    private const val KEY_MULTI_METAL_RULES = "multi_metal_alert_rules_json"
    private const val KEY_SPOT_USD_RULE_JSON = "spot_usd_alert_rule_json"
    private const val KEY_BG_MONITOR_ENABLED = "spot_bg_monitor_enabled"
    private const val KEY_LAST_BG_CHECK_AT_MS = "spot_bg_last_check_at_ms"
    private const val KEY_LAST_BG_CHECK_STATUS = "spot_bg_last_check_status"
    private const val KEY_LAST_BG_SPOT_USD = "spot_bg_last_usd_per_oz"
    private const val NOTIFICATION_ID_24K_DROP = 2401
    private const val NOTIFICATION_ID_FLUCTUATION = 2402
    private const val NOTIFICATION_ID_SPOT_USD_ALERT = 2405
    private const val NOTIFICATION_ID_SHOP_OFFER_BASE = 2500
    private const val NOTIFICATION_ID_MULTI_METAL_BASE = 2600

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun saveAlertRuleCache(
        context: Context,
        enabled: Boolean,
        above: Boolean,
        karat: Int,
        thresholdText: String,
    ) {
        val safeKarat = if (karat in setOf(18, 21, 24)) karat else 24
        val cleanTarget = thresholdText.trim()
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val newRuleKey = CachedPriceAlertRule(
            enabled = enabled,
            above = above,
            karat = safeKarat,
            thresholdText = cleanTarget,
        ).ruleKey()
        val previousRuleKey = prefs.getString(KEY_LAST_RULE_KEY, null)
        val editor = prefs.edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putBoolean(KEY_ABOVE, above)
            .putInt(KEY_KARAT, safeKarat)
            .putString(KEY_TARGET, cleanTarget)
        if (!enabled || newRuleKey != previousRuleKey) {
            editor.putString(KEY_LAST_RULE_KEY, newRuleKey)
            editor.putBoolean(KEY_WAS_CROSSED, false)
        }
        editor.commit()
    }

    fun clearThresholdCrossingState(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_WAS_CROSSED, false)
            .commit()
    }

    fun loadAlertRuleCache(context: Context): CachedPriceAlertRule {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val karat = prefs.getInt(KEY_KARAT, 24).let { if (it in setOf(18, 21, 24)) it else 24 }
        return CachedPriceAlertRule(
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            above = prefs.getBoolean(KEY_ABOVE, false),
            karat = karat,
            thresholdText = prefs.getString(KEY_TARGET, "6000") ?: "6000",
        )
    }

    fun savePreciousMetalAlertRulesCache(
        context: Context,
        rules: List<PriceAlertRule>,
    ) {
        val array = JSONArray()
        rules.forEach { rule ->
            val obj = JSONObject().apply {
                put("id", rule.id)
                put("userId", rule.userId)
                put("metal", rule.metal.name)
                put("intent", rule.intent.name)
                put("targetPriceEgp", rule.targetPriceEgp)
                put("enabled", rule.enabled)
                put("repeatAfterRearm", rule.repeatAfterRearm)
                put("wasTriggered", rule.wasTriggered)
                if (rule.lastTriggeredPriceEgp != null) {
                    put("lastTriggeredPriceEgp", rule.lastTriggeredPriceEgp)
                }
                if (rule.lastTriggeredAtMs != null) {
                    put("lastTriggeredAtMs", rule.lastTriggeredAtMs)
                }
                put("note", rule.note)
                put("createdAtMs", rule.createdAtMs)
                put("updatedAtMs", rule.updatedAtMs)
            }
            array.put(obj)
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MULTI_METAL_RULES, array.toString())
            .commit()
    }

    fun loadPreciousMetalAlertRulesCache(context: Context): List<PriceAlertRule> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MULTI_METAL_RULES, null)
            ?.takeIf { it.isNotBlank() }
            ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val metal = PreciousMetal.fromNameOrNull(obj.optString("metal")) ?: continue
                    val intent = AlertTradeIntent.fromNameOrNull(obj.optString("intent")) ?: continue
                    val target = obj.optDouble("targetPriceEgp", Double.NaN)
                    if (id.isBlank() || target.isNaN() || target <= 0.0) continue
                    add(
                        PriceAlertRule(
                            id = id,
                            userId = obj.optString("userId"),
                            metal = metal,
                            intent = intent,
                            targetPriceEgp = target,
                            enabled = obj.optBoolean("enabled", true),
                            repeatAfterRearm = obj.optBoolean("repeatAfterRearm", true),
                            wasTriggered = obj.optBoolean("wasTriggered", false),
                            lastTriggeredPriceEgp = obj.optDouble("lastTriggeredPriceEgp", Double.NaN)
                                .takeIf { !it.isNaN() && it > 0.0 },
                            lastTriggeredAtMs = if (obj.has("lastTriggeredAtMs")) {
                                obj.optLong("lastTriggeredAtMs")
                            } else {
                                null
                            },
                            note = obj.optString("note"),
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                            updatedAtMs = obj.optLong("updatedAtMs", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun evaluateMultiMetalRulesAndNotify(
        context: Context,
        pricesByMetal: Map<PreciousMetal, Double>,
        postNotifications: Boolean = true,
    ): MultiMetalEvaluationOutcome {
        val cached = loadPreciousMetalAlertRulesCache(context)
        if (cached.isEmpty() || pricesByMetal.isEmpty()) {
            return MultiMetalEvaluationOutcome(emptyList(), emptyList(), cached)
        }
        val nowMs = System.currentTimeMillis()
        val triggered = mutableListOf<Pair<PriceAlertRule, Double>>()
        val rearmed = mutableListOf<String>()
        val updated = cached.map { rule ->
            val currentPrice = pricesByMetal[rule.metal] ?: return@map rule
            if (PriceAlertEvaluator.shouldTrigger(rule, currentPrice)) {
                val firedRule = rule.copy(
                    wasTriggered = true,
                    lastTriggeredPriceEgp = currentPrice,
                    lastTriggeredAtMs = nowMs,
                    updatedAtMs = nowMs,
                )
                if (postNotifications) {
                    showPreciousMetalTargetAlert(
                        context = context,
                        rule = firedRule,
                        currentPriceEgp = currentPrice,
                    )
                }
                triggered.add(firedRule to currentPrice)
                firedRule
            } else if (PriceAlertEvaluator.shouldRearm(rule, currentPrice)) {
                rearmed.add(rule.id)
                rule.copy(
                    wasTriggered = false,
                    updatedAtMs = nowMs,
                )
            } else {
                rule
            }
        }
        if (triggered.isNotEmpty() || rearmed.isNotEmpty()) {
            savePreciousMetalAlertRulesCache(context, updated)
        }
        return MultiMetalEvaluationOutcome(
            triggeredRules = triggered,
            rearmedRuleIds = rearmed,
            updatedRules = updated,
        )
    }

    fun saveGoldSpotUsdAlertRule(
        context: Context,
        rule: GoldSpotUsdAlertRule,
    ) {
        val obj = JSONObject().apply {
            put("enabled", rule.enabled)
            put("isAbove", rule.isAbove)
            put("targetUsdPerOz", rule.targetUsdPerOz)
            put("repeatAfterRearm", rule.repeatAfterRearm)
            put("wasTriggered", rule.wasTriggered)
            if (rule.lastTriggeredUsdPerOz != null) {
                put("lastTriggeredUsdPerOz", rule.lastTriggeredUsdPerOz)
            }
            if (rule.lastTriggeredAtMs != null) {
                put("lastTriggeredAtMs", rule.lastTriggeredAtMs)
            }
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SPOT_USD_RULE_JSON, obj.toString())
            .commit()
    }

    fun loadGoldSpotUsdAlertRule(context: Context): GoldSpotUsdAlertRule {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SPOT_USD_RULE_JSON, null)
            ?.takeIf { it.isNotBlank() }
            ?: return GoldSpotUsdAlertRule()
        return runCatching {
            val obj = JSONObject(raw)
            val target = obj.optDouble("targetUsdPerOz", 2750.0)
                .takeIf { it.isFinite() && it > 0.0 } ?: 2750.0
            GoldSpotUsdAlertRule(
                enabled = obj.optBoolean("enabled", false),
                isAbove = obj.optBoolean("isAbove", true),
                targetUsdPerOz = target,
                repeatAfterRearm = obj.optBoolean("repeatAfterRearm", true),
                wasTriggered = obj.optBoolean("wasTriggered", false),
                lastTriggeredUsdPerOz = obj.optDouble("lastTriggeredUsdPerOz", Double.NaN)
                    .takeIf { !it.isNaN() && it > 0.0 },
                lastTriggeredAtMs = if (obj.has("lastTriggeredAtMs")) {
                    obj.optLong("lastTriggeredAtMs")
                } else {
                    null
                },
            )
        }.getOrDefault(GoldSpotUsdAlertRule())
    }

    fun evaluateGoldSpotUsdThresholdAndNotify(
        context: Context,
        currentUsdPerOz: Double,
        postNotifications: Boolean = true,
        nowMs: Long = System.currentTimeMillis(),
    ): GoldSpotUsdEvaluationOutcome {
        val cached = loadGoldSpotUsdAlertRule(context)
        if (!currentUsdPerOz.isFinite() || currentUsdPerOz <= 0.0) {
            return GoldSpotUsdEvaluationOutcome(
                updatedRule = cached,
                triggeredNow = false,
                rearmedNow = false,
                currentUsdPerOz = currentUsdPerOz,
            )
        }
        val outcome = GoldSpotUsdEvaluator.evaluate(
            rule = cached,
            currentUsdPerOz = currentUsdPerOz,
            nowMs = nowMs,
        )
        if (outcome.triggeredNow || outcome.rearmedNow) {
            saveGoldSpotUsdAlertRule(context, outcome.updatedRule)
        }
        if (outcome.triggeredNow && postNotifications) {
            showGoldSpotUsdThresholdAlert(
                context = context,
                currentUsdPerOz = currentUsdPerOz,
                thresholdUsdPerOz = outcome.updatedRule.targetUsdPerOz,
                isAbove = outcome.updatedRule.isAbove,
            )
        }
        return outcome
    }

    fun isBackgroundSpotMonitorEnabled(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_BG_MONITOR_ENABLED, true)

    fun setBackgroundSpotMonitorEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_BG_MONITOR_ENABLED, enabled)
            .commit()
    }

    fun loadLastBackgroundCheckAtMs(context: Context): Long? {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_LAST_BG_CHECK_AT_MS)) return null
        val v = prefs.getLong(KEY_LAST_BG_CHECK_AT_MS, -1L)
        return if (v > 0L) v else null
    }

    fun loadLastBackgroundCheckStatus(context: Context): String? =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_BG_CHECK_STATUS, null)
            ?.takeIf { it.isNotBlank() }

    fun loadLastBackgroundSpotUsd(context: Context): Double? {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_LAST_BG_SPOT_USD)) return null
        val bits = prefs.getLong(KEY_LAST_BG_SPOT_USD, 0L)
        val value = java.lang.Double.longBitsToDouble(bits)
        return value.takeIf { it.isFinite() && it > 0.0 }
    }

    fun recordBackgroundCheck(
        context: Context,
        timestampMs: Long,
        status: String,
        lastUsdPerOz: Double?,
    ) {
        val editor = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_BG_CHECK_AT_MS, timestampMs)
            .putString(KEY_LAST_BG_CHECK_STATUS, status)
        if (lastUsdPerOz != null && lastUsdPerOz.isFinite() && lastUsdPerOz > 0.0) {
            editor.putLong(KEY_LAST_BG_SPOT_USD, java.lang.Double.doubleToRawLongBits(lastUsdPerOz))
        }
        editor.commit()
    }

    fun hasAnyActiveAlertRules(context: Context): Boolean {
        val spotRule = loadGoldSpotUsdAlertRule(context)
        val legacyRule = loadAlertRuleCache(context)
        val multiRules = loadPreciousMetalAlertRulesCache(context)
        return spotRule.enabled || legacyRule.enabled || multiRules.any { it.enabled }
    }

    fun ensureNotificationChannel(context: Context) {
        ensureAllNotificationChannels(context)
    }

    fun ensureAllNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val priceChannel = NotificationChannel(
            context.getString(R.string.fcm_price_alert_channel_id),
            context.getString(R.string.fcm_price_alert_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.fcm_price_alert_channel_desc)
            enableVibration(true)
        }

        val offerChannel = NotificationChannel(
            context.getString(R.string.fcm_shop_offer_channel_id),
            context.getString(R.string.fcm_shop_offer_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.fcm_shop_offer_channel_desc)
            enableVibration(true)
        }

        manager.createNotificationChannels(listOf(priceChannel, offerChannel))
    }

    fun shouldTrigger24KDropAlert(
        alertEnabled: Boolean,
        alertAbove: Boolean,
        alertKarat: Int,
        thresholdText: String,
        current24KPrice: Double,
    ): Double? {
        if (!alertEnabled || alertAbove || alertKarat != 24) {
            return null
        }
        return shouldTriggerPriceThresholdAlert(
            alertEnabled = true,
            alertAbove = false,
            alertKarat = 24,
            thresholdText = thresholdText,
            currentKaratPrice = current24KPrice,
        )
    }

    fun shouldTriggerPriceThresholdAlert(
        alertEnabled: Boolean,
        alertAbove: Boolean,
        alertKarat: Int,
        thresholdText: String,
        currentKaratPrice: Double,
    ): Double? {
        if (!alertEnabled || alertKarat !in setOf(18, 21, 24) || currentKaratPrice <= 0.0) {
            return null
        }
        val threshold = thresholdText.trim().toDoubleOrNull() ?: return null
        if (threshold <= 0.0) return null
        val triggered = if (alertAbove) currentKaratPrice > threshold else currentKaratPrice < threshold
        return if (triggered) threshold else null
    }

    /**
     * Evaluates whether [currentKaratPrice] crosses the cached user-configured threshold.
     * Fires once per crossing and automatically re-arms if the price moves back across the threshold
     * or if the user updates their alert rule.
     */
    fun evaluateAndRecordThresholdCrossing(
        context: Context,
        currentKaratPrice: Double,
    ): ThresholdCrossingResult? {
        val rule = loadAlertRuleCache(context)
        val ruleKey = rule.ruleKey()
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val storedRuleKey = prefs.getString(KEY_LAST_RULE_KEY, null)
        val wasCrossed = if (storedRuleKey == ruleKey) {
            prefs.getBoolean(KEY_WAS_CROSSED, false)
        } else {
            false
        }

        val breachedThreshold = shouldTriggerPriceThresholdAlert(
            alertEnabled = rule.enabled,
            alertAbove = rule.above,
            alertKarat = rule.karat,
            thresholdText = rule.thresholdText,
            currentKaratPrice = currentKaratPrice,
        )

        if (breachedThreshold == null) {
            prefs.edit()
                .putString(KEY_LAST_RULE_KEY, ruleKey)
                .putBoolean(KEY_WAS_CROSSED, false)
                .commit()
            return null
        }

        if (wasCrossed) {
            return null
        }

        prefs.edit()
            .putString(KEY_LAST_RULE_KEY, ruleKey)
            .putBoolean(KEY_WAS_CROSSED, true)
            .commit()

        return ThresholdCrossingResult(
            karat = rule.karat,
            currentPriceEgp = currentKaratPrice,
            thresholdEgp = breachedThreshold,
            isAbove = rule.above,
        )
    }

    fun buildLaunchIntent(context: Context, targetRoute: String): Intent {
        val safeRoute = targetRoute.takeIf { Routes.isSupportedInternalRoute(it) } ?: Routes.HOME
        return Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_TARGET_ROUTE, safeRoute)
        }
    }

    fun show24KPriceDropAlert(
        context: Context,
        currentPriceEgp: Double,
        thresholdEgp: Double,
        customTitle: String? = null,
        customBody: String? = null,
    ): Boolean = showGoldPriceThresholdAlert(
        context = context,
        karat = 24,
        currentPriceEgp = currentPriceEgp,
        thresholdEgp = thresholdEgp,
        isAbove = false,
        customTitle = customTitle,
        customBody = customBody,
    )

    fun showGoldPriceThresholdAlert(
        context: Context,
        karat: Int,
        currentPriceEgp: Double,
        thresholdEgp: Double,
        isAbove: Boolean = false,
        customTitle: String? = null,
        customBody: String? = null,
    ): Boolean {
        ensureAllNotificationChannels(context)
        if (!hasNotificationPermission(context)) return false

        val safeKarat = if (karat in setOf(18, 21, 24)) karat else 24
        val channelId = context.getString(R.string.fcm_price_alert_channel_id)
        val formattedPrice = String.format(Locale.US, "%,.0f", currentPriceEgp)
        val formattedThreshold = String.format(Locale.US, "%,.0f", thresholdEgp)

        val defaultTitle = if (isAbove) {
            "ارتفع سعر الذهب عيار $safeKarat الآن"
        } else {
            "انخفض سعر الذهب عيار $safeKarat الآن"
        }
        val defaultBody = if (isAbove) {
            "تجاوز عيار $safeKarat الحد المحدد ($formattedThreshold ج.م) ليصل إلى $formattedPrice ج.م/جم."
        } else {
            "وصل عيار $safeKarat إلى $formattedPrice ج.م/جم (أقل من الحد المحدد $formattedThreshold ج.م)."
        }

        val title = customTitle?.takeIf { it.isNotBlank() } ?: defaultTitle
        val body = customBody?.takeIf { it.isNotBlank() } ?: defaultBody
        val notificationId = if (safeKarat == 24 && !isAbove) {
            NOTIFICATION_ID_24K_DROP
        } else {
            NOTIFICATION_ID_24K_DROP + safeKarat + if (isAbove) 100 else 0
        }

        return postNotification(
            context = context,
            channelId = channelId,
            notificationId = notificationId,
            title = title,
            body = body,
            targetRoute = Routes.PRICE_INSIGHT,
        )
    }

    fun showPreciousMetalTargetAlert(
        context: Context,
        rule: PriceAlertRule,
        currentPriceEgp: Double,
        customTitle: String? = null,
        customBody: String? = null,
    ): Boolean {
        ensureAllNotificationChannels(context)
        if (!hasNotificationPermission(context)) return false

        val channelId = context.getString(R.string.fcm_price_alert_channel_id)
        val formattedPrice = formatMetalAlertPrice(currentPriceEgp)
        val formattedTarget = formatMetalAlertPrice(rule.targetPriceEgp)

        val defaultTitle = when (rule.intent) {
            AlertTradeIntent.BUY_TARGET -> "فرصة شراء: ${rule.metal.arabicName}"
            AlertTradeIntent.SELL_TARGET -> "هدف البيع تحقق: ${rule.metal.arabicName}"
        }
        val baseBody = when (rule.intent) {
            AlertTradeIntent.BUY_TARGET ->
                "هبط سعر ${rule.metal.arabicName} إلى $formattedPrice ${rule.metal.unitLabel} (هدف الشراء: $formattedTarget ج.م)."
            AlertTradeIntent.SELL_TARGET ->
                "ارتفع سعر ${rule.metal.arabicName} إلى $formattedPrice ${rule.metal.unitLabel} (هدف البيع: $formattedTarget ج.م)."
        }
        val defaultBody = if (rule.note.isNotBlank()) {
            "$baseBody · ${rule.note}"
        } else {
            baseBody
        }

        val title = customTitle?.takeIf { it.isNotBlank() } ?: defaultTitle
        val body = customBody?.takeIf { it.isNotBlank() } ?: defaultBody
        val notificationId = NOTIFICATION_ID_MULTI_METAL_BASE + (rule.id.hashCode() and 0x0FFF)

        return postNotification(
            context = context,
            channelId = channelId,
            notificationId = notificationId,
            title = title,
            body = body,
            targetRoute = Routes.PRICE_INSIGHT,
        )
    }

    fun showGoldSpotUsdThresholdAlert(
        context: Context,
        currentUsdPerOz: Double,
        thresholdUsdPerOz: Double,
        isAbove: Boolean,
        customTitle: String? = null,
        customBody: String? = null,
    ): Boolean {
        ensureAllNotificationChannels(context)
        if (!hasNotificationPermission(context)) return false

        val channelId = context.getString(R.string.fcm_price_alert_channel_id)
        val formattedPrice = String.format(Locale.US, "%,.2f", currentUsdPerOz)
        val formattedThreshold = String.format(Locale.US, "%,.2f", thresholdUsdPerOz)

        val defaultTitle = if (isAbove) {
            "تنبيه أونصة الذهب الفوري: تجاوزت $$formattedThreshold"
        } else {
            "تنبيه أونصة الذهب الفوري: هبطت إلى $$formattedPrice"
        }
        val defaultBody = if (isAbove) {
            "ارتفع سعر أونصة الذهب الفوري XAU/USD إلى $$formattedPrice/أونصة (أعلى من الحد المحدد $$formattedThreshold)."
        } else {
            "انخفض سعر أونصة الذهب الفوري XAU/USD إلى $$formattedPrice/أونصة (أقل من الحد المحدد $$formattedThreshold)."
        }

        val title = customTitle?.takeIf { it.isNotBlank() } ?: defaultTitle
        val body = customBody?.takeIf { it.isNotBlank() } ?: defaultBody

        return postNotification(
            context = context,
            channelId = channelId,
            notificationId = NOTIFICATION_ID_SPOT_USD_ALERT,
            title = title,
            body = body,
            targetRoute = Routes.PRICE_INSIGHT,
        )
    }

    fun showPriceFluctuationAlert(
        context: Context,
        karat: Int,
        currentPriceEgp: Double,
        changePercent: Double,
        customTitle: String? = null,
        customBody: String? = null,
    ): Boolean {
        ensureAllNotificationChannels(context)
        if (!hasNotificationPermission(context)) return false

        val channelId = context.getString(R.string.fcm_price_alert_channel_id)
        val direction = if (changePercent >= 0) "ارتفع" else "انخفض"
        val formattedPrice = String.format(Locale.US, "%,.0f", currentPriceEgp)
        val formattedChange = String.format(Locale.US, "%.2f", abs(changePercent))

        val title = customTitle?.takeIf { it.isNotBlank() }
            ?: "تحرك ملحوظ في سعر الذهب عيار $karat"
        val body = customBody?.takeIf { it.isNotBlank() }
            ?: "$direction سعر عيار $karat بنسبة $formattedChange% ليصل إلى $formattedPrice ج.م/جم."

        return postNotification(
            context = context,
            channelId = channelId,
            notificationId = NOTIFICATION_ID_FLUCTUATION,
            title = title,
            body = body,
            targetRoute = Routes.PRICE_INSIGHT,
        )
    }

    fun showNearbyShopOfferAlert(
        context: Context,
        shopId: String,
        shopName: String,
        offerTitle: String? = null,
        offerBody: String? = null,
    ): Boolean {
        ensureAllNotificationChannels(context)
        if (!hasNotificationPermission(context)) return false

        val channelId = context.getString(R.string.fcm_shop_offer_channel_id)
        val cleanShopName = shopName.ifBlank { "محل ذهب قريب" }
        val title = offerTitle?.takeIf { it.isNotBlank() }
            ?: "عرض خاص من $cleanShopName"
        val body = offerBody?.takeIf { it.isNotBlank() }
            ?: "خصم حصري على المصنعية لفترة محدودة لدى $cleanShopName القريب منك."
        val targetRoute = if (shopId.isNotBlank()) Routes.shopDetail(shopId) else Routes.HOME
        val notificationId = NOTIFICATION_ID_SHOP_OFFER_BASE + (shopId.hashCode() and 0x0FFF)

        return postNotification(
            context = context,
            channelId = channelId,
            notificationId = notificationId,
            title = title,
            body = body,
            targetRoute = targetRoute,
        )
    }

    private fun formatMetalAlertPrice(value: Double): String {
        val decimals = if (value < 500.0) 2 else 0
        return String.format(Locale.US, "%,.${decimals}f", value)
    }

    private fun postNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        targetRoute: String,
    ): Boolean {
        val launchIntent = buildLaunchIntent(context, targetRoute)
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_gold)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}

class SharedPrefsGoldSpotAlertStore(
    context: Context,
) : GoldSpotAlertLocalStore {
    private val appContext = context.applicationContext

    override fun loadSpotUsdRule(): GoldSpotUsdAlertRule =
        GoldPriceNotificationHelper.loadGoldSpotUsdAlertRule(appContext)

    override fun saveSpotUsdRule(rule: GoldSpotUsdAlertRule) {
        GoldPriceNotificationHelper.saveGoldSpotUsdAlertRule(appContext, rule)
    }

    override fun isBackgroundMonitorEnabled(): Boolean =
        GoldPriceNotificationHelper.isBackgroundSpotMonitorEnabled(appContext)

    override fun setBackgroundMonitorEnabled(enabled: Boolean) {
        GoldPriceNotificationHelper.setBackgroundSpotMonitorEnabled(appContext, enabled)
    }

    override fun loadLastBackgroundCheckAtMs(): Long? =
        GoldPriceNotificationHelper.loadLastBackgroundCheckAtMs(appContext)

    override fun loadLastBackgroundCheckStatus(): String? =
        GoldPriceNotificationHelper.loadLastBackgroundCheckStatus(appContext)

    override fun recordBackgroundCheck(timestampMs: Long, status: String, lastUsdPerOz: Double?) {
        GoldPriceNotificationHelper.recordBackgroundCheck(appContext, timestampMs, status, lastUsdPerOz)
    }
}

