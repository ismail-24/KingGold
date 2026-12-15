package com.example.notifications

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.example.data.GlobalGoldFeedResult
import com.example.data.GlobalGoldPriceService
import com.example.data.GlobalGoldQuote
import com.example.data.PreciousMetalsFeedResult
import com.example.model.KaratPrice
import com.example.model.PreciousMetal
import com.example.ui.components.GoldFeedStatus
import com.example.widget.GoldPriceAppWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackgroundSpotCheckOutcome(
    val success: Boolean,
    val usdPerTroyOunce: Double? = null,
    val notificationsPosted: Int = 0,
    val statusSummary: String,
)

object GoldSpotAlertScheduler {

    const val JOB_ID = 7901
    const val CHECK_INTERVAL_MS = 15L * 60L * 1000L
    private const val TAG = "GoldSpotAlertScheduler"

    fun schedule(context: Context): Boolean {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
            ?: return false
        val component = ComponentName(context, GoldSpotAlertJobService::class.java)
        val jobInfo = JobInfo.Builder(JOB_ID, component)
            .setPeriodic(CHECK_INTERVAL_MS)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(false)
            .build()
        val result = scheduler.schedule(jobInfo)
        val ok = result == JobScheduler.RESULT_SUCCESS
        Log.d(TAG, "Scheduled periodic gold spot check job ok=$ok")
        return ok
    }

    fun cancel(context: Context) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
            ?: return
        scheduler.cancel(JOB_ID)
    }

    fun isScheduled(context: Context): Boolean {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
            ?: return false
        return scheduler.getPendingJob(JOB_ID) != null
    }

    fun syncScheduleWithPrefs(context: Context): Boolean {
        val monitorEnabled = GoldPriceNotificationHelper.isBackgroundSpotMonitorEnabled(context)
        val hasActiveAlerts = GoldPriceNotificationHelper.hasAnyActiveAlertRules(context)
        return if (monitorEnabled && hasActiveAlerts) {
            if (!isScheduled(context)) schedule(context) else true
        } else {
            cancel(context)
            false
        }
    }
}

class GoldSpotAlertJobService : JobService() {

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(serviceJob + Dispatchers.IO)
    private var activeCheckJob: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        activeCheckJob?.cancel()
        val appContext = applicationContext
        activeCheckJob = serviceScope.launch {
            var needsReschedule = false
            try {
                val outcome = runSpotAlertCheck(context = appContext)
                needsReschedule = !outcome.success
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Background spot check failed", e)
                needsReschedule = true
            } finally {
                jobFinished(params, needsReschedule)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        activeCheckJob?.cancel()
        return true
    }

    override fun onDestroy() {
        serviceJob.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "GoldSpotAlertJobService"

        suspend fun runSpotAlertCheck(
            context: Context,
            goldFetcher: suspend () -> GlobalGoldFeedResult = { GlobalGoldPriceService.fetchLiveGlobalGoldPrices() },
            metalsFetcher: suspend (GlobalGoldQuote?) -> PreciousMetalsFeedResult = { quote ->
                GlobalGoldPriceService.fetchLivePreciousMetalsPrices(existingGoldQuote = quote)
            },
            nowMsProvider: () -> Long = System::currentTimeMillis,
        ): BackgroundSpotCheckOutcome {
            val nowMs = nowMsProvider()
            return when (val goldResult = goldFetcher()) {
                is GlobalGoldFeedResult.Error -> {
                    val status = "تعذر فحص السعر العالمي: ${goldResult.message}"
                    GoldPriceNotificationHelper.recordBackgroundCheck(
                        context = context,
                        timestampMs = nowMs,
                        status = status,
                        lastUsdPerOz = null,
                    )
                    BackgroundSpotCheckOutcome(
                        success = false,
                        statusSummary = status,
                    )
                }

                is GlobalGoldFeedResult.Success -> {
                    val q = goldResult.quote
                    val timeStr = SimpleDateFormat("h:mm a", Locale.forLanguageTag("ar")).format(Date(nowMs))
                    val syncedPrices = listOf(
                        KaratPrice(24, "عيار 24", q.price24KPerGramEgp, 0.0),
                        KaratPrice(21, "عيار 21", q.price21KPerGramEgp, 0.0),
                        KaratPrice(18, "عيار 18", q.price18KPerGramEgp, 0.0),
                        KaratPrice(0, "الجنيه", q.price21KPerGramEgp * 8.0, 0.0),
                    )
                    val feedStatus = GoldFeedStatus.Live(
                        usdPerOunce = q.usdPerTroyOunce,
                        usdToEgpRate = q.usdToEgpRate,
                        fetchedAtLabel = timeStr,
                        fxRatesPerUsd = q.fxRatesPerUsd,
                    )
                    GoldPriceAppWidgetProvider.syncFromPrices(
                        context = context,
                        prices = syncedPrices,
                        feedStatus = feedStatus,
                    )

                    var postedCount = 0

                    // 1. Global Gold Spot USD/oz threshold evaluation
                    val spotUsdOutcome = GoldPriceNotificationHelper.evaluateGoldSpotUsdThresholdAndNotify(
                        context = context,
                        currentUsdPerOz = q.usdPerTroyOunce,
                        postNotifications = true,
                        nowMs = nowMs,
                    )
                    if (spotUsdOutcome.triggeredNow) {
                        postedCount += 1
                    }

                    // 2. Local EGP/gram karat threshold evaluation
                    val legacyRule = GoldPriceNotificationHelper.loadAlertRuleCache(context)
                    val legacyPrice = when (legacyRule.karat) {
                        21 -> q.price21KPerGramEgp
                        18 -> q.price18KPerGramEgp
                        else -> q.price24KPerGramEgp
                    }
                    val legacyCrossing = GoldPriceNotificationHelper.evaluateAndRecordThresholdCrossing(
                        context = context,
                        currentKaratPrice = legacyPrice,
                    )
                    if (legacyCrossing != null) {
                        val legacyPosted = GoldPriceNotificationHelper.showGoldPriceThresholdAlert(
                            context = context,
                            karat = legacyCrossing.karat,
                            currentPriceEgp = legacyCrossing.currentPriceEgp,
                            thresholdEgp = legacyCrossing.thresholdEgp,
                            isAbove = legacyCrossing.isAbove,
                        )
                        if (legacyPosted) postedCount += 1
                    }

                    // 3. Precious metals multi-rule evaluation
                    val pricesByMetal = mutableMapOf(
                        PreciousMetal.GOLD_24K to q.price24KPerGramEgp,
                        PreciousMetal.GOLD_21K to q.price21KPerGramEgp,
                        PreciousMetal.GOLD_18K to q.price18KPerGramEgp,
                        PreciousMetal.GOLD_POUND to (q.price21KPerGramEgp * 8.0),
                    )
                    when (val metalsRes = metalsFetcher(q)) {
                        is PreciousMetalsFeedResult.Success -> {
                            metalsRes.snapshot.metalQuotes.forEach { (metal, quote) ->
                                if (quote.pricePerGramEgp > 0.0) {
                                    pricesByMetal[metal] = quote.pricePerGramEgp
                                }
                            }
                        }
                        is PreciousMetalsFeedResult.Error -> Unit
                    }

                    val multiOutcome = GoldPriceNotificationHelper.evaluateMultiMetalRulesAndNotify(
                        context = context,
                        pricesByMetal = pricesByMetal,
                        postNotifications = true,
                    )
                    postedCount += multiOutcome.triggeredRules.size

                    val formattedUsd = String.format(Locale.US, "%,.2f", q.usdPerTroyOunce)
                    val summary = if (postedCount > 0) {
                        "تم الفحص ($formattedUsd $/أونصة) وإرسال $postedCount تنبيه"
                    } else {
                        "آخر فحص $timeStr · الأونصة $$formattedUsd (لا يوجد اختراق للحد)"
                    }
                    GoldPriceNotificationHelper.recordBackgroundCheck(
                        context = context,
                        timestampMs = nowMs,
                        status = summary,
                        lastUsdPerOz = q.usdPerTroyOunce,
                    )

                    BackgroundSpotCheckOutcome(
                        success = true,
                        usdPerTroyOunce = q.usdPerTroyOunce,
                        notificationsPosted = postedCount,
                        statusSummary = summary,
                    )
                }
            }
        }
    }
}
