package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.Holding
import com.example.model.InvestmentAccountData
import com.example.model.InvestmentCategory
import com.example.model.InvestmentLanguage
import com.example.model.InvestmentOrder
import com.example.model.InvestmentOrderStatus
import com.example.model.InvestmentSettings
import com.example.model.InvestmentTransaction
import com.example.model.InvestmentTransactionType
import com.example.model.OrderExecutionMode
import com.example.model.OrderInputMode
import com.example.model.OrderSide
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.investmentDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "kinggold_investment_paper_store",
)

interface InvestmentStore {
    fun accountFlow(userId: String): Flow<InvestmentAccountData>
    suspend fun readAccount(userId: String): InvestmentAccountData
    suspend fun saveAccount(userId: String, data: InvestmentAccountData)
}

class InMemoryInvestmentStore(
    initialData: InvestmentAccountData = SimulatedMarketDataProvider.defaultPaperAccountSeed(),
) : InvestmentStore {
    private val buckets = mutableMapOf<String, MutableStateFlow<InvestmentAccountData>>()
    private val defaultSeed = initialData

    private fun bucket(userId: String): MutableStateFlow<InvestmentAccountData> {
        val key = userId.ifBlank { "default_user" }
        return buckets.getOrPut(key) { MutableStateFlow(defaultSeed) }
    }

    override fun accountFlow(userId: String): Flow<InvestmentAccountData> = bucket(userId)

    override suspend fun readAccount(userId: String): InvestmentAccountData = bucket(userId).value

    override suspend fun saveAccount(userId: String, data: InvestmentAccountData) {
        bucket(userId).value = data
    }
}

class DataStoreInvestmentStore(
    context: Context,
) : InvestmentStore {
    private val dataStore = context.applicationContext.investmentDataStore

    private fun keyFor(userId: String): Preferences.Key<String> {
        val safeId = userId.ifBlank { "guest" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return stringPreferencesKey("paper_account_v1_$safeId")
    }

    override fun accountFlow(userId: String): Flow<InvestmentAccountData> {
        val key = keyFor(userId)
        return dataStore.data.map { prefs ->
            val raw = prefs[key]
            if (raw.isNullOrBlank()) {
                SimulatedMarketDataProvider.defaultPaperAccountSeed()
            } else {
                InvestmentAccountCodec.decode(raw) ?: SimulatedMarketDataProvider.defaultPaperAccountSeed()
            }
        }
    }

    override suspend fun readAccount(userId: String): InvestmentAccountData = accountFlow(userId).first()

    override suspend fun saveAccount(userId: String, data: InvestmentAccountData) {
        val key = keyFor(userId)
        val encoded = InvestmentAccountCodec.encode(data)
        dataStore.edit { prefs ->
            prefs[key] = encoded
        }
    }
}

object InvestmentAccountCodec {

    fun encode(data: InvestmentAccountData): String {
        val root = JSONObject()
        root.put("virtualCashEgp", data.virtualCashEgp)
        root.put("reservedCashEgp", data.reservedCashEgp)

        val settingsObj = JSONObject().apply {
            put("language", data.settings.language.name)
            put("darkMode", data.settings.darkMode)
            put("liveMarketSimulation", data.settings.liveMarketSimulation)
        }
        root.put("settings", settingsObj)

        val watchlistArr = JSONArray()
        data.watchlistIds.forEach { watchlistArr.put(it) }
        root.put("watchlistIds", watchlistArr)

        val holdingsArr = JSONArray()
        data.holdings.forEach { h ->
            holdingsArr.put(
                JSONObject().apply {
                    put("assetId", h.assetId)
                    put("units", h.units)
                    put("averageCostEgp", h.averageCostEgp)
                    put("realizedPnlEgp", h.realizedPnlEgp)
                },
            )
        }
        root.put("holdings", holdingsArr)

        val ordersArr = JSONArray()
        data.orders.take(120).forEach { o ->
            ordersArr.put(
                JSONObject().apply {
                    put("id", o.id)
                    put("assetId", o.assetId)
                    put("symbol", o.symbol)
                    put("assetNameAr", o.assetNameAr)
                    put("assetNameEn", o.assetNameEn)
                    put("category", o.category.name)
                    put("side", o.side.name)
                    put("inputMode", o.inputMode.name)
                    put("executionMode", o.executionMode.name)
                    put("units", o.units)
                    put("unitPriceEgp", o.unitPriceEgp)
                    put("grossAmountEgp", o.grossAmountEgp)
                    put("feeEgp", o.feeEgp)
                    put("netTotalEgp", o.netTotalEgp)
                    put("status", o.status.name)
                    put("statusNoteAr", o.statusNoteAr)
                    put("statusNoteEn", o.statusNoteEn)
                    put("createdAtMs", o.createdAtMs)
                },
            )
        }
        root.put("orders", ordersArr)

        val txArr = JSONArray()
        data.transactions.take(160).forEach { tx ->
            txArr.put(
                JSONObject().apply {
                    put("id", tx.id)
                    put("type", tx.type.name)
                    put("assetId", tx.assetId ?: "")
                    put("symbol", tx.symbol ?: "")
                    put("titleAr", tx.titleAr)
                    put("titleEn", tx.titleEn)
                    put("grossAmountEgp", tx.grossAmountEgp)
                    put("feeEgp", tx.feeEgp)
                    put("netAmountEgp", tx.netAmountEgp)
                    put("status", tx.status.name)
                    put("referenceOrderId", tx.referenceOrderId ?: "")
                    put("createdAtMs", tx.createdAtMs)
                },
            )
        }
        root.put("transactions", txArr)

        val targetsObj = JSONObject()
        data.targetAssetAllocations.forEach { (assetId, pct) ->
            if (assetId.isNotBlank() && pct.isFinite() && pct >= 0.0) {
                targetsObj.put(assetId, pct)
            }
        }
        root.put("targetAssetAllocations", targetsObj)

        return root.toString()
    }

    fun decode(raw: String): InvestmentAccountData? {
        return try {
            val root = JSONObject(raw)
            val cash = root.optDouble("virtualCashEgp", InvestmentAccountData.DEFAULT_VIRTUAL_CASH_EGP)
            val reserved = root.optDouble("reservedCashEgp", 0.0)

            val settingsObj = root.optJSONObject("settings")
            val settings = if (settingsObj != null) {
                InvestmentSettings(
                    language = runCatching {
                        InvestmentLanguage.valueOf(settingsObj.optString("language", "AR"))
                    }.getOrDefault(InvestmentLanguage.AR),
                    darkMode = settingsObj.optBoolean("darkMode", false),
                    liveMarketSimulation = settingsObj.optBoolean("liveMarketSimulation", true),
                )
            } else {
                InvestmentSettings()
            }

            val watchlist = mutableSetOf<String>()
            val wArr = root.optJSONArray("watchlistIds")
            if (wArr != null) {
                for (i in 0 until wArr.length()) {
                    val v = wArr.optString(i, "")
                    if (v.isNotBlank()) watchlist.add(v)
                }
            }

            val holdings = buildList {
                val arr = root.optJSONArray("holdings") ?: return@buildList
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        Holding(
                            assetId = o.optString("assetId"),
                            units = o.optDouble("units"),
                            averageCostEgp = o.optDouble("averageCostEgp"),
                            realizedPnlEgp = o.optDouble("realizedPnlEgp", 0.0),
                        ),
                    )
                }
            }

            val orders = buildList {
                val arr = root.optJSONArray("orders") ?: return@buildList
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        InvestmentOrder(
                            id = o.optString("id"),
                            assetId = o.optString("assetId"),
                            symbol = o.optString("symbol"),
                            assetNameAr = o.optString("assetNameAr"),
                            assetNameEn = o.optString("assetNameEn"),
                            category = enumOrDefault(o.optString("category"), InvestmentCategory.STOCKS),
                            side = enumOrDefault(o.optString("side"), OrderSide.BUY),
                            inputMode = enumOrDefault(o.optString("inputMode"), OrderInputMode.QUANTITY),
                            executionMode = enumOrDefault(o.optString("executionMode"), OrderExecutionMode.INSTANT_MARKET),
                            units = o.optDouble("units"),
                            unitPriceEgp = o.optDouble("unitPriceEgp"),
                            grossAmountEgp = o.optDouble("grossAmountEgp"),
                            feeEgp = o.optDouble("feeEgp"),
                            netTotalEgp = o.optDouble("netTotalEgp"),
                            status = enumOrDefault(o.optString("status"), InvestmentOrderStatus.COMPLETED),
                            statusNoteAr = o.optString("statusNoteAr"),
                            statusNoteEn = o.optString("statusNoteEn"),
                            createdAtMs = o.optLong("createdAtMs"),
                        ),
                    )
                }
            }

            val transactions = buildList {
                val arr = root.optJSONArray("transactions") ?: return@buildList
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        InvestmentTransaction(
                            id = o.optString("id"),
                            type = enumOrDefault(o.optString("type"), InvestmentTransactionType.BUY),
                            assetId = o.optString("assetId").takeIf { it.isNotBlank() },
                            symbol = o.optString("symbol").takeIf { it.isNotBlank() },
                            titleAr = o.optString("titleAr"),
                            titleEn = o.optString("titleEn"),
                            grossAmountEgp = o.optDouble("grossAmountEgp"),
                            feeEgp = o.optDouble("feeEgp"),
                            netAmountEgp = o.optDouble("netAmountEgp"),
                            status = enumOrDefault(o.optString("status"), InvestmentOrderStatus.COMPLETED),
                            referenceOrderId = o.optString("referenceOrderId").takeIf { it.isNotBlank() },
                            createdAtMs = o.optLong("createdAtMs"),
                        ),
                    )
                }
            }

            val targets = buildMap {
                val obj = root.optJSONObject("targetAssetAllocations") ?: return@buildMap
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = obj.optDouble(key, Double.NaN)
                    if (key.isNotBlank() && value.isFinite() && value >= 0.0) {
                        put(key, value)
                    }
                }
            }

            InvestmentAccountData(
                virtualCashEgp = cash,
                reservedCashEgp = reserved,
                holdings = holdings,
                orders = orders,
                transactions = transactions,
                watchlistIds = watchlist,
                settings = settings,
                targetAssetAllocations = targets,
            )
        } catch (_: Exception) {
            null
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String, fallback: T): T =
        runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
}
