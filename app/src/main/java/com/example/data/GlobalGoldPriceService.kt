package com.example.data

import com.example.model.KaratPrice
import com.example.model.PreciousMetal
import com.example.model.PreciousMetalQuote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

data class GlobalGoldQuote(
    val usdPerTroyOunce: Double,
    val usdToEgpRate: Double,
    val price24KPerGramEgp: Double,
    val price21KPerGramEgp: Double,
    val price18KPerGramEgp: Double,
    val price24KPerGramUsd: Double,
    val price21KPerGramUsd: Double,
    val price18KPerGramUsd: Double,
    val updatedAtIso: String,
    val fxRatesPerUsd: Map<String, Double> = mapOf(
        "USD" to 1.0,
        "EGP" to usdToEgpRate,
    ),
)

sealed interface GlobalGoldFeedResult {
    data class Success(val quote: GlobalGoldQuote) : GlobalGoldFeedResult
    data class Error(val message: String) : GlobalGoldFeedResult
}

data class PreciousMetalsSnapshot(
    val goldQuote: GlobalGoldQuote,
    val metalQuotes: Map<PreciousMetal, PreciousMetalQuote>,
)

sealed interface PreciousMetalsFeedResult {
    data class Success(val snapshot: PreciousMetalsSnapshot) : PreciousMetalsFeedResult
    data class Error(val message: String) : PreciousMetalsFeedResult
}

object GlobalGoldPriceService {

    const val TROY_OUNCE_IN_GRAMS = 31.1034768
    private const val GOLD_SPOT_PRIMARY_URL = "https://api.gold-api.com/price/XAU"
    private const val SPOT_API_BASE_URL = "https://api.gold-api.com/price/"
    private const val CURRENCY_API_CDN_BASE = "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/"
    private const val CURRENCY_API_PAGES_BASE = "https://latest.currency-api.pages.dev/v1/currencies/"
    private const val USD_EGP_PRIMARY_URL = "https://open.er-api.com/v6/latest/USD"
    private const val USD_EGP_CDN_URL = "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.json"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchLiveGlobalGoldPrices(): GlobalGoldFeedResult = withContext(Dispatchers.IO) {
        try {
            val spotResult = fetchSpotMetalUsdAndOptionalEgp(symbol = "XAU", minReasonableUsd = 500.0)
                ?: return@withContext GlobalGoldFeedResult.Error("تعذر الاتصال بسوق الذهب العالمي")

            val usdPerOz = spotResult.usdPerOz
            val fxRates = fetchUsdFxRates().orEmpty().toMutableMap()
            val usdToEgp = fxRates["EGP"]?.takeIf { it > 1.0 }
                ?: spotResult.egpPerOz?.let { it / usdPerOz }
                ?: return@withContext GlobalGoldFeedResult.Error("تعذر جلب سعر صرف الدولار مقابل الجنيه")
            fxRates["USD"] = 1.0
            fxRates["EGP"] = usdToEgp

            val usd24 = usdPerOz / TROY_OUNCE_IN_GRAMS
            val usd21 = usd24 * (21.0 / 24.0)
            val usd18 = usd24 * (18.0 / 24.0)

            val egp24 = usd24 * usdToEgp
            val egp21 = usd21 * usdToEgp
            val egp18 = usd18 * usdToEgp

            GlobalGoldFeedResult.Success(
                GlobalGoldQuote(
                    usdPerTroyOunce = usdPerOz,
                    usdToEgpRate = usdToEgp,
                    price24KPerGramEgp = egp24,
                    price21KPerGramEgp = egp21,
                    price18KPerGramEgp = egp18,
                    price24KPerGramUsd = usd24,
                    price21KPerGramUsd = usd21,
                    price18KPerGramUsd = usd18,
                    updatedAtIso = spotResult.updatedAtIso,
                    fxRatesPerUsd = fxRates.toMap(),
                ),
            )
        } catch (e: Exception) {
            GlobalGoldFeedResult.Error(e.localizedMessage ?: "تعذر تحديث السعر اللحظي")
        }
    }

    suspend fun fetchLivePreciousMetalsPrices(
        existingGoldQuote: GlobalGoldQuote? = null,
    ): PreciousMetalsFeedResult = withContext(Dispatchers.IO) {
        try {
            val goldQuote = existingGoldQuote ?: when (val goldRes = fetchLiveGlobalGoldPrices()) {
                is GlobalGoldFeedResult.Success -> goldRes.quote
                is GlobalGoldFeedResult.Error -> return@withContext PreciousMetalsFeedResult.Error(goldRes.message)
            }

            val quotes = LinkedHashMap<PreciousMetal, PreciousMetalQuote>()
            quotes[PreciousMetal.GOLD_24K] = PreciousMetalQuote(
                metal = PreciousMetal.GOLD_24K,
                pricePerGramEgp = goldQuote.price24KPerGramEgp,
                pricePerOunceUsd = goldQuote.usdPerTroyOunce,
                updatedAtIso = goldQuote.updatedAtIso,
                isLive = true,
            )
            quotes[PreciousMetal.GOLD_21K] = PreciousMetalQuote(
                metal = PreciousMetal.GOLD_21K,
                pricePerGramEgp = goldQuote.price21KPerGramEgp,
                pricePerOunceUsd = goldQuote.usdPerTroyOunce * (21.0 / 24.0),
                updatedAtIso = goldQuote.updatedAtIso,
                isLive = true,
            )
            quotes[PreciousMetal.GOLD_18K] = PreciousMetalQuote(
                metal = PreciousMetal.GOLD_18K,
                pricePerGramEgp = goldQuote.price18KPerGramEgp,
                pricePerOunceUsd = goldQuote.usdPerTroyOunce * (18.0 / 24.0),
                updatedAtIso = goldQuote.updatedAtIso,
                isLive = true,
            )
            quotes[PreciousMetal.GOLD_POUND] = PreciousMetalQuote(
                metal = PreciousMetal.GOLD_POUND,
                pricePerGramEgp = goldQuote.price21KPerGramEgp * 8.0,
                pricePerOunceUsd = (goldQuote.price21KPerGramUsd * 8.0),
                updatedAtIso = goldQuote.updatedAtIso,
                isLive = true,
            )

            coroutineScope {
                val silverDeferred = async {
                    fetchSpotMetalUsdAndOptionalEgp(symbol = "XAG", minReasonableUsd = 5.0)
                }
                val platinumDeferred = async {
                    fetchSpotMetalUsdAndOptionalEgp(symbol = "XPT", minReasonableUsd = 200.0)
                }
                val palladiumDeferred = async {
                    fetchSpotMetalUsdAndOptionalEgp(symbol = "XPD", minReasonableUsd = 200.0)
                }

                buildQuoteFromSpot(PreciousMetal.SILVER, silverDeferred.await(), goldQuote.usdToEgpRate)
                    ?.let { quotes[PreciousMetal.SILVER] = it }
                buildQuoteFromSpot(PreciousMetal.PLATINUM, platinumDeferred.await(), goldQuote.usdToEgpRate)
                    ?.let { quotes[PreciousMetal.PLATINUM] = it }
                buildQuoteFromSpot(PreciousMetal.PALLADIUM, palladiumDeferred.await(), goldQuote.usdToEgpRate)
                    ?.let { quotes[PreciousMetal.PALLADIUM] = it }
            }

            PreciousMetalsFeedResult.Success(
                PreciousMetalsSnapshot(
                    goldQuote = goldQuote,
                    metalQuotes = quotes,
                ),
            )
        } catch (e: Exception) {
            PreciousMetalsFeedResult.Error(e.localizedMessage ?: "تعذر جلب أسعار المعادن الثمينة")
        }
    }

    fun buildGoldQuotesFromKaratPrices(
        prices: List<KaratPrice>,
        usdPerOunceGold: Double?,
        usdToEgpRate: Double,
        isLive: Boolean,
        updatedAtIso: String = "",
    ): Map<PreciousMetal, PreciousMetalQuote> {
        val safeRate = usdToEgpRate.takeIf { it > 1.0 } ?: 49.5
        val p24 = prices.firstOrNull { it.karat == 24 }?.pricePerGram ?: 6200.0
        val p21 = prices.firstOrNull { it.karat == 21 }?.pricePerGram ?: (p24 * 21.0 / 24.0)
        val p18 = prices.firstOrNull { it.karat == 18 }?.pricePerGram ?: (p24 * 18.0 / 24.0)
        val pound = prices.firstOrNull { it.karat == 0 }?.pricePerGram ?: (p21 * 8.0)
        val pct = prices.firstOrNull { it.karat == 24 }?.changePercent ?: 0.0
        val ozUsd24 = usdPerOunceGold ?: ((p24 / safeRate) * TROY_OUNCE_IN_GRAMS)

        return mapOf(
            PreciousMetal.GOLD_24K to PreciousMetalQuote(
                metal = PreciousMetal.GOLD_24K,
                pricePerGramEgp = p24,
                pricePerOunceUsd = ozUsd24,
                changePercent24h = pct,
                updatedAtIso = updatedAtIso,
                isLive = isLive,
            ),
            PreciousMetal.GOLD_21K to PreciousMetalQuote(
                metal = PreciousMetal.GOLD_21K,
                pricePerGramEgp = p21,
                pricePerOunceUsd = ozUsd24 * (21.0 / 24.0),
                changePercent24h = pct,
                updatedAtIso = updatedAtIso,
                isLive = isLive,
            ),
            PreciousMetal.GOLD_18K to PreciousMetalQuote(
                metal = PreciousMetal.GOLD_18K,
                pricePerGramEgp = p18,
                pricePerOunceUsd = ozUsd24 * (18.0 / 24.0),
                changePercent24h = pct,
                updatedAtIso = updatedAtIso,
                isLive = isLive,
            ),
            PreciousMetal.GOLD_POUND to PreciousMetalQuote(
                metal = PreciousMetal.GOLD_POUND,
                pricePerGramEgp = pound,
                pricePerOunceUsd = pound / safeRate,
                changePercent24h = pct,
                updatedAtIso = updatedAtIso,
                isLive = isLive,
            ),
        )
    }

    private fun buildQuoteFromSpot(
        metal: PreciousMetal,
        spot: SpotFetch?,
        usdToEgpRate: Double,
    ): PreciousMetalQuote? {
        if (spot == null) return null
        val perGramEgp = if (spot.egpPerOz != null && spot.egpPerOz > 0.0) {
            spot.egpPerOz / TROY_OUNCE_IN_GRAMS
        } else {
            (spot.usdPerOz / TROY_OUNCE_IN_GRAMS) * usdToEgpRate
        }
        return PreciousMetalQuote(
            metal = metal,
            pricePerGramEgp = perGramEgp,
            pricePerOunceUsd = spot.usdPerOz,
            updatedAtIso = spot.updatedAtIso,
            isLive = true,
        )
    }

    private data class SpotFetch(
        val usdPerOz: Double,
        val egpPerOz: Double?,
        val updatedAtIso: String,
    )

    private fun fetchSpotMetalUsdAndOptionalEgp(
        symbol: String,
        minReasonableUsd: Double,
    ): SpotFetch? {
        val upper = symbol.uppercase(Locale.US)
        val lower = symbol.lowercase(Locale.US)
        val primaryUrl = if (upper == "XAU") GOLD_SPOT_PRIMARY_URL else "$SPOT_API_BASE_URL$upper"

        executeGet(primaryUrl)?.let { body ->
            val json = JSONObject(body)
            val price = json.optDouble("price", Double.NaN)
            if (!price.isNaN() && price.isFinite() && price > minReasonableUsd) {
                return SpotFetch(
                    usdPerOz = price,
                    egpPerOz = null,
                    updatedAtIso = json.optString("updatedAt", ""),
                )
            }
        }

        for (url in listOf("$CURRENCY_API_CDN_BASE$lower.json", "$CURRENCY_API_PAGES_BASE$lower.json")) {
            executeGet(url)?.let { body ->
                val json = JSONObject(body)
                val obj = json.optJSONObject(lower)
                val usd = obj?.optDouble("usd", Double.NaN) ?: Double.NaN
                val egp = obj?.optDouble("egp", Double.NaN) ?: Double.NaN
                if (!usd.isNaN() && usd.isFinite() && usd > minReasonableUsd) {
                    return SpotFetch(
                        usdPerOz = usd,
                        egpPerOz = if (!egp.isNaN() && egp.isFinite() && egp > 0.0) egp else null,
                        updatedAtIso = json.optString("date", ""),
                    )
                }
            }
        }
        return null
    }

    private fun fetchUsdFxRates(): Map<String, Double>? {
        executeGet(USD_EGP_PRIMARY_URL)?.let { body ->
            val fxJson = JSONObject(body)
            val ratesObj = fxJson.optJSONObject("rates")
            val parsed = parseRatesObject(ratesObj)
            if (parsed.containsKey("EGP")) return parsed
        }

        executeGet(USD_EGP_CDN_URL)?.let { body ->
            val fxJson = JSONObject(body)
            val usdObj = fxJson.optJSONObject("usd")
            val parsed = parseRatesObject(usdObj)
            if (parsed.containsKey("EGP")) return parsed
        }
        return null
    }

    private fun parseRatesObject(
        jsonObject: JSONObject?,
    ): Map<String, Double> {
        if (jsonObject == null) return emptyMap()
        val result = LinkedHashMap<String, Double>()
        result["USD"] = 1.0
        val keys = jsonObject.keys()
        while (keys.hasNext()) {
            val rawKey = keys.next()
            val code = rawKey.uppercase(Locale.US)
            if (code.length == 3 && code.all { it in 'A'..'Z' }) {
                val rate = jsonObject.optDouble(rawKey, Double.NaN)
                if (!rate.isNaN() && rate.isFinite() && rate > 0.0) {
                    result[code] = rate
                }
            }
        }
        return result
    }

    private fun executeGet(url: String): String? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "KingGold-Android/1.0")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body?.string()
            }
        } catch (_: Exception) {
            null
        }
    }
}
