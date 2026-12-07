package com.example.ui.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.InvestmentAsset
import com.example.model.PortfolioSummary
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.Locale
import java.util.UUID

sealed interface AiInvestmentUiState {
    data object Idle : AiInvestmentUiState
    data object Loading : AiInvestmentUiState
    data class Streaming(val text: String) : AiInvestmentUiState
    data class Success(val text: String) : AiInvestmentUiState
    data class Error(val message: String) : AiInvestmentUiState
}

data class InvestmentAiMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
)

class AiInvestmentAdvisorViewModel : ViewModel() {

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val _uiState = MutableStateFlow<AiInvestmentUiState>(AiInvestmentUiState.Idle)
    val uiState: StateFlow<AiInvestmentUiState> = _uiState.asStateFlow()

    private val _messages = MutableStateFlow<List<InvestmentAiMessage>>(emptyList())
    val messages: StateFlow<List<InvestmentAiMessage>> = _messages.asStateFlow()

    private var lastQuestion: String? = null
    private var lastSummary: PortfolioSummary? = null
    private var lastAssets: List<InvestmentAsset> = emptyList()
    private var lastIsArabic: Boolean = true

    fun askQuestion(
        question: String,
        portfolioSummary: PortfolioSummary,
        assets: List<InvestmentAsset>,
        isArabic: Boolean,
    ) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return

        lastQuestion = trimmed
        lastSummary = portfolioSummary
        lastAssets = assets
        lastIsArabic = isArabic

        _messages.update { it + InvestmentAiMessage(isUser = true, text = trimmed) }
        runInference(
            question = trimmed,
            summary = portfolioSummary,
            assets = assets,
            isArabic = isArabic,
        )
    }

    fun retryLastQuestion() {
        val q = lastQuestion ?: return
        val s = lastSummary ?: return
        runInference(
            question = q,
            summary = s,
            assets = lastAssets,
            isArabic = lastIsArabic,
        )
    }

    private fun runInference(
        question: String,
        summary: PortfolioSummary,
        assets: List<InvestmentAsset>,
        isArabic: Boolean,
    ) {
        val prompt = buildGroundedPrompt(question, summary, assets, isArabic)
        viewModelScope.launch {
            _uiState.value = AiInvestmentUiState.Loading
            try {
                val answer = generateWithFailover(prompt)
                if (answer.isNotEmpty()) {
                    _messages.update { it + InvestmentAiMessage(isUser = false, text = answer) }
                    _uiState.value = AiInvestmentUiState.Success(answer)
                } else {
                    _uiState.value = AiInvestmentUiState.Error(
                        if (isArabic) {
                            "لم يُرجع المساعد الذكي إجابة صالحة. يرجى إعادة المحاولة."
                        } else {
                            "No response was returned by the model. Please try again."
                        },
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Investment AI generation timed out", e)
                _uiState.value = AiInvestmentUiState.Error(
                    if (isArabic) {
                        "انتهت مهلة الاتصال بعد 60 ثانية. يرجى المحاولة مجدداً."
                    } else {
                        "AI request timed out after 60s. Please retry."
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Investment AI generation failed", e)
                _uiState.value = AiInvestmentUiState.Error(
                    e.localizedMessage ?: if (isArabic) {
                        "تعذر الاتصال بمساعد الاستثمار الذكي حالياً."
                    } else {
                        "Unable to reach Smart Investment Assistant right now."
                    },
                )
            }
        }
    }

    private suspend fun generateWithFailover(prompt: String): String {
        return try {
            streamFromModel(primaryModel, PRIMARY_TIMEOUT_MS, prompt)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
            streamFromModel(fallbackModel, FALLBACK_TIMEOUT_MS, prompt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model hit transient error; failing over to gemini-3.5-flash-lite", e)
            streamFromModel(fallbackModel, FALLBACK_TIMEOUT_MS, prompt)
        }
    }

    private suspend fun streamFromModel(
        model: GenerativeModel,
        timeoutMs: Long,
        prompt: String,
    ): String {
        val sb = StringBuilder()
        withTimeout(timeoutMs) {
            model.generateContentStream(prompt).collect { chunk ->
                val text = chunk.text.orEmpty()
                if (text.isNotEmpty()) {
                    sb.append(text)
                    _uiState.value = AiInvestmentUiState.Streaming(sb.toString())
                }
            }
        }
        return sb.toString().trim()
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private fun buildGroundedPrompt(
        question: String,
        summary: PortfolioSummary,
        assets: List<InvestmentAsset>,
        isArabic: Boolean,
    ): String {
        val holdingsLines = if (summary.holdingSnapshots.isEmpty()) {
            "- لا توجد مراكز مفتوحة حالياً"
        } else {
            summary.holdingSnapshots.joinToString("\n") { snap ->
                val title = if (isArabic) snap.asset.nameAr else snap.asset.nameEn
                "- ${snap.asset.symbol} ($title | ${snap.asset.category.name}): " +
                    "units=${String.format(Locale.US, "%.2f", snap.holding.units)}, " +
                    "avgCost=${String.format(Locale.US, "%.2f", snap.holding.averageCostEgp)} EGP, " +
                    "marketValue=${String.format(Locale.US, "%.2f", snap.marketValueEgp)} EGP, " +
                    "ROI=${String.format(Locale.US, "%.2f", snap.returnPct)}%, " +
                    "alloc=${String.format(Locale.US, "%.1f", snap.allocationPct)}%"
            }
        }

        val marketLines = assets.take(12).joinToString("\n") { a ->
            val title = if (isArabic) a.nameAr else a.nameEn
            "- ${a.symbol} ($title, ${a.category.name}): price=${String.format(Locale.US, "%.2f", a.currentPriceEgp)} EGP, " +
                "dayChange=${String.format(Locale.US, "%.2f", a.dayChangePct)}%, risk=${a.riskLevel.name}"
        }

        val languageInstruction = if (isArabic) {
            "أجب باللغة العربية الواضحة والمنظمة."
        } else {
            "Respond in clear, structured English."
        }

        return """
            You are the Smart Investment Assistant inside KingGold's Paper-Trading & Financial Education Hub.
            $languageInstruction
            Important constraints:
            - All figures are from the user's SIMULATED paper-trading portfolio (virtual EGP only).
            - Clearly explain investment concepts, asset risks, diversification trade-offs, and hypothetical scenarios objectively.
            - NEVER promise returns, NEVER guarantee profits, and NEVER give personalized financial advice or direct buy/sell commands.
            - End every answer with a concise 1-sentence reminder that this analysis is educational and informational only.

            User Paper Portfolio Snapshot:
            - Total Portfolio Value: ${String.format(Locale.US, "%.2f", summary.totalPortfolioValueEgp)} EGP
            - Available Virtual Cash: ${String.format(Locale.US, "%.2f", summary.availableCashEgp)} EGP
            - Holdings Value: ${String.format(Locale.US, "%.2f", summary.holdingsValueEgp)} EGP
            - Total P&L: ${String.format(Locale.US, "%.2f", summary.totalPnlEgp)} EGP (ROI: ${String.format(Locale.US, "%.2f", summary.roiPct)}%)

            Holdings:
            $holdingsLines

            Sample Market Catalog (Simulated):
            $marketLines

            User Question:
            $question
        """.trimIndent()
    }

    private companion object {
        const val TAG = "AiInvestmentAdvisorVM"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded",
        )
    }
}
