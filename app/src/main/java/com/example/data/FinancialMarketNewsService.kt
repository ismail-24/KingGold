package com.example.data

import android.util.Log
import com.example.model.FinancialNewsFeed
import com.example.model.FinancialNewsItem
import com.example.model.FinancialNewsTopic
import com.example.model.MarketNewsSource
import com.example.model.NewsImpactDirection
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun interface FinancialMarketNewsGateway {
    suspend fun fetchMarketNews(topic: FinancialNewsTopic, isArabic: Boolean): FinancialNewsFeed
}

/**
 * Fetches live financial & gold market news via Firebase AI Logic with Google Search grounding,
 * using primary `gemini-4-hydrogen` (`ThinkingLevel.LOW`) and automatic failover to
 * `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) on transient overload/timeouts.
 */
class FirebaseFinancialMarketNewsGateway : FinancialMarketNewsGateway {

    private fun createGroundedModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            tools = listOf(Tool.googleSearch()),
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryModel by lazy {
        createGroundedModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createGroundedModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    override suspend fun fetchMarketNews(
        topic: FinancialNewsTopic,
        isArabic: Boolean,
    ): FinancialNewsFeed {
        val prompt = FinancialMarketNewsParser.buildPrompt(topic = topic, isArabic = isArabic)
        return try {
            val response = runWithFallback { model ->
                model.generateContent(prompt)
            }
            val locale = if (isArabic) Locale.forLanguageTag("ar") else Locale.US
            val nowLabel = SimpleDateFormat("h:mm a", locale).format(Date())
            val feed = FinancialMarketNewsParser.parseResponse(
                topic = topic,
                isArabic = isArabic,
                response = response,
                fetchedAtLabel = nowLabel,
            )
            if (feed.articles.isEmpty() && feed.macroSummary.isBlank()) {
                throw IllegalStateException(
                    if (isArabic) {
                        "لم يتم العثور على تحديثات أخبار صالحة للعرض حالياً."
                    } else {
                        "No valid market news articles were returned."
                    },
                )
            }
            feed
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Market news fetch timed out after failover", e)
            throw IllegalStateException(
                if (isArabic) {
                    "انتهت مهلة جلب أخبار السوق. يرجى إعادة المحاولة."
                } else {
                    "Market news request timed out. Please try again."
                },
                e,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch financial & gold market news", e)
            throw e
        }
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary news model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary news model hit transient failure; failing over to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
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

    private companion object {
        const val TAG = "FinMarketNewsGateway"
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

/**
 * Lightweight parser converting grounded JSON, RSS/Atom XML items, or structured text bullets
 * into clean headlines and snippets for the Markets tab news feed.
 */
object FinancialMarketNewsParser {

    private const val MAX_SNIPPET_CHARS = 180
    private val HTML_TAG_REGEX = Regex("<[^>]+>")
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val BULLET_PREFIX_REGEX = Regex("^(?:[-*•]+|\\d+[.)])\\s*")
    private val RSS_ITEM_REGEX = Regex("<(?:item|entry)\\b[^>]*>(.*?)</(?:item|entry)>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val RSS_TITLE_REGEX = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val RSS_DESC_REGEX = Regex("<(?:description|summary)[^>]*>(.*?)</(?:description|summary)>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val RSS_LINK_REGEX = Regex("<link[^>]*>(.*?)</link>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val RSS_LINK_HREF_REGEX = Regex("<link[^>]*href=[\"']([^\"']+)[\"'][^>]*/?>", RegexOption.IGNORE_CASE)
    private val RSS_DATE_REGEX = Regex("<(?:pubDate|updated|published)[^>]*>(.*?)</(?:pubDate|updated|published)>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

    fun buildPrompt(topic: FinancialNewsTopic, isArabic: Boolean): String {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val langInstruction = if (isArabic) {
            "أعد الرد باللغة العربية فقط."
        } else {
            "Respond in clear English only."
        }
        return """
            Use Google Search to retrieve the latest verified financial and gold market news for today ($today).
            Focus topic: ${topic.queryFocus}.
            $langInstruction

            Return ONLY valid raw JSON (no markdown fences) using this schema:
            {
              "macroSummary": "Concise 1-2 sentence overview of today's key drivers across equities, rates, and gold.",
              "articles": [
                {
                  "headline": "Short crisp article headline",
                  "snippet": "Clear 1-2 sentence factual snippet highlighting key figures or market impact.",
                  "impact": "BULLISH | BEARISH | NEUTRAL",
                  "categoryTag": "Gold | Stocks | Macro | Funds",
                  "publishedHint": "Today or publication date",
                  "sourceTitle": "Publisher name (e.g. Reuters, Bloomberg, Kitco, Enterprise)",
                  "sourceUrl": "Direct verified URL from search results, or empty string"
                }
              ]
            }

            Requirements:
            - Provide 4 to 5 recent articles grounded directly in Google Search results.
            - Never fabricate URLs that were not returned in search results.
        """.trimIndent()
    }

    fun parseResponse(
        topic: FinancialNewsTopic,
        isArabic: Boolean,
        response: GenerateContentResponse,
        fetchedAtLabel: String,
    ): FinancialNewsFeed {
        val candidate = response.candidates.firstOrNull()
        val grounding = candidate?.groundingMetadata
        val groundingSources = grounding?.groundingChunks
            .orEmpty()
            .mapNotNull { chunk ->
                val web = chunk.web ?: return@mapNotNull null
                val uri = web.uri?.trim().orEmpty()
                if (!isSafeHttpUrl(uri)) return@mapNotNull null
                val title = web.title?.trim().takeIf { !it.isNullOrBlank() }
                    ?: web.domain?.trim().takeIf { !it.isNullOrBlank() }
                    ?: if (isArabic) "مصدر بحث Google" else "Google Search Source"
                val domain = web.domain?.trim().takeIf { !it.isNullOrBlank() }
                    ?: extractDomain(uri)
                MarketNewsSource(title = title, url = uri, domain = domain)
            }
            .distinctBy { it.url }

        return parseRawText(
            topic = topic,
            isArabic = isArabic,
            rawText = response.text.orEmpty(),
            groundingSources = groundingSources,
            fetchedAtLabel = fetchedAtLabel,
        )
    }

    fun parseRawText(
        topic: FinancialNewsTopic,
        isArabic: Boolean,
        rawText: String,
        groundingSources: List<MarketNewsSource> = emptyList(),
        fetchedAtLabel: String = "",
    ): FinancialNewsFeed {
        // 1. Try structured JSON first
        extractJsonPayload(rawText)?.let { jsonPayload ->
            parseJsonFeed(
                topic = topic,
                isArabic = isArabic,
                jsonPayload = jsonPayload,
                groundingSources = groundingSources,
                fetchedAtLabel = fetchedAtLabel,
            )?.let { return it }
        }

        // 2. Try simple RSS / Atom XML parser
        if (rawText.contains("<item", ignoreCase = true) || rawText.contains("<entry", ignoreCase = true)) {
            val rssItems = parseRssXml(rawText, topic, isArabic)
            if (rssItems.isNotEmpty()) {
                return FinancialNewsFeed(
                    topic = topic,
                    isArabic = isArabic,
                    macroSummary = rssItems.first().snippet,
                    articles = rssItems,
                    groundingSources = groundingSources,
                    fetchedAtLabel = fetchedAtLabel,
                )
            }
        }

        // 3. Fallback simple headline & snippet text parser
        val lineArticles = parseTextLines(
            topic = topic,
            isArabic = isArabic,
            rawText = rawText,
            groundingSources = groundingSources,
        )
        return FinancialNewsFeed(
            topic = topic,
            isArabic = isArabic,
            macroSummary = lineArticles.firstOrNull()?.snippet.orEmpty(),
            articles = lineArticles,
            groundingSources = groundingSources,
            fetchedAtLabel = fetchedAtLabel,
        )
    }

    fun parseRssXml(
        xml: String,
        topic: FinancialNewsTopic,
        isArabic: Boolean,
        maxItems: Int = 6,
    ): List<FinancialNewsItem> {
        return RSS_ITEM_REGEX.findAll(xml)
            .take(maxItems)
            .mapIndexedNotNull { idx, match ->
                val block = match.groupValues[1]
                val rawTitle = RSS_TITLE_REGEX.find(block)?.groupValues?.get(1).orEmpty()
                val rawDesc = RSS_DESC_REGEX.find(block)?.groupValues?.get(1).orEmpty()
                val rawLink = RSS_LINK_REGEX.find(block)?.groupValues?.get(1)?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: RSS_LINK_HREF_REGEX.find(block)?.groupValues?.get(1)?.trim().orEmpty()
                val rawDate = RSS_DATE_REGEX.find(block)?.groupValues?.get(1).orEmpty()

                val headline = cleanText(rawTitle)
                if (headline.isBlank()) return@mapIndexedNotNull null
                val snippet = buildSnippet(cleanText(rawDesc).ifBlank { headline })
                val safeUrl = if (isSafeHttpUrl(rawLink)) cleanText(rawLink) else ""
                val sourceDomain = if (safeUrl.isNotBlank()) extractDomain(safeUrl) else {
                    if (isArabic) "موجز السوق" else "Market Feed"
                }

                FinancialNewsItem(
                    id = "${topic.name}_rss_$idx",
                    headline = headline,
                    snippet = snippet,
                    impact = NewsImpactDirection.NEUTRAL,
                    categoryTag = if (isArabic) topic.labelAr else topic.labelEn,
                    publishedHint = cleanText(rawDate).take(24).ifBlank {
                        if (isArabic) "تحديث اليوم" else "Today"
                    },
                    sourceTitle = sourceDomain,
                    sourceUrl = safeUrl,
                )
            }
            .toList()
    }

    fun parseTextLines(
        topic: FinancialNewsTopic,
        isArabic: Boolean,
        rawText: String,
        groundingSources: List<MarketNewsSource> = emptyList(),
        maxItems: Int = 5,
    ): List<FinancialNewsItem> {
        val cleanedLines = rawText.lines()
            .map { BULLET_PREFIX_REGEX.replace(cleanText(it), "") }
            .filter { it.length >= 16 }
            .take(maxItems)

        return cleanedLines.mapIndexed { idx, line ->
            val separatorMatch = listOf(" — ", " - ", " | ", ": ", "：").firstOrNull { sep ->
                val idxSep = line.indexOf(sep)
                idxSep in 8..(line.length - 10)
            }
            val (headline, snippet) = if (separatorMatch != null) {
                val part1 = line.substringBefore(separatorMatch).trim()
                val part2 = line.substringAfter(separatorMatch).trim()
                part1 to buildSnippet(part2)
            } else {
                val firstSentenceEnd = line.indexOfAny(charArrayOf('.', '!', '؟'))
                if (firstSentenceEnd in 12 until (line.length - 8)) {
                    line.substring(0, firstSentenceEnd).trim() to buildSnippet(line.substring(firstSentenceEnd + 1).trim())
                } else {
                    buildSnippet(line, maxChars = 74) to buildSnippet(line)
                }
            }
            val source = groundingSources.getOrNull(idx) ?: groundingSources.firstOrNull()
            FinancialNewsItem(
                id = "${topic.name}_txt_$idx",
                headline = headline,
                snippet = snippet,
                impact = NewsImpactDirection.NEUTRAL,
                categoryTag = if (isArabic) topic.labelAr else topic.labelEn,
                publishedHint = if (isArabic) "تحديث مباشر" else "Live",
                sourceTitle = source?.title ?: if (isArabic) "أخبار الأسواق" else "Market Wire",
                sourceUrl = source?.url.orEmpty(),
            )
        }
    }

    private fun parseJsonFeed(
        topic: FinancialNewsTopic,
        isArabic: Boolean,
        jsonPayload: String,
        groundingSources: List<MarketNewsSource>,
        fetchedAtLabel: String,
    ): FinancialNewsFeed? {
        return try {
            val root = JSONObject(jsonPayload)
            val macroSummary = cleanText(
                root.optString("macroSummary", "").ifBlank { root.optString("overview", "") },
            )
            val arr = root.optJSONArray("articles") ?: JSONArray()
            val items = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val headline = cleanText(
                        obj.optString("headline", "").ifBlank { obj.optString("title", "") },
                    )
                    val rawSnippet = cleanText(
                        obj.optString("snippet", "").ifBlank { obj.optString("summary", "") },
                    )
                    if (headline.isBlank() || rawSnippet.isBlank()) continue
                    val rawUrl = obj.optString("sourceUrl", "").trim()
                    val fallbackSource = groundingSources.getOrNull(i) ?: groundingSources.firstOrNull()
                    val resolvedUrl = when {
                        isSafeHttpUrl(rawUrl) -> rawUrl
                        fallbackSource != null -> fallbackSource.url
                        else -> ""
                    }
                    val sourceTitle = cleanText(obj.optString("sourceTitle", ""))
                        .ifBlank { fallbackSource?.title ?: if (isArabic) "نتائج بحث Google" else "Google Search" }
                    val categoryTag = cleanText(
                        obj.optString("categoryTag", "").ifBlank { obj.optString("regionTag", "") },
                    ).ifBlank { if (isArabic) topic.labelAr else topic.labelEn }
                    val publishedHint = cleanText(obj.optString("publishedHint", ""))
                        .ifBlank { if (isArabic) "تحديث اليوم" else "Today" }

                    add(
                        FinancialNewsItem(
                            id = "${topic.name}_$i",
                            headline = headline,
                            snippet = buildSnippet(rawSnippet),
                            impact = parseImpact(obj.optString("impact", "")),
                            categoryTag = categoryTag,
                            publishedHint = publishedHint,
                            sourceTitle = sourceTitle,
                            sourceUrl = resolvedUrl,
                        ),
                    )
                }
            }
            if (items.isEmpty() && macroSummary.isBlank()) {
                null
            } else {
                FinancialNewsFeed(
                    topic = topic,
                    isArabic = isArabic,
                    macroSummary = macroSummary.ifBlank { items.firstOrNull()?.snippet.orEmpty() },
                    articles = items,
                    groundingSources = groundingSources,
                    fetchedAtLabel = fetchedAtLabel,
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    fun cleanText(raw: String): String {
        val noCdata = raw.replace("<![CDATA[", "").replace("]]>", "")
        val noHtml = HTML_TAG_REGEX.replace(noCdata, " ")
        val unescaped = noHtml
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
        val noMarkdown = unescaped.replace("**", "").replace("__", "")
        return WHITESPACE_REGEX.replace(noMarkdown, " ").trim()
    }

    fun buildSnippet(text: String, maxChars: Int = MAX_SNIPPET_CHARS): String {
        val normalized = cleanText(text)
        if (normalized.length <= maxChars) return normalized
        val clipped = normalized.take(maxChars)
        val lastSpace = clipped.lastIndexOf(' ')
        val cut = if (lastSpace > maxChars / 2) clipped.substring(0, lastSpace) else clipped
        return "$cut…"
    }

    fun isSafeHttpUrl(url: String): Boolean {
        val normalized = url.trim().lowercase(Locale.US)
        return normalized.startsWith("https://") || normalized.startsWith("http://")
    }

    private fun extractJsonPayload(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) return trimmed
        val firstBrace = trimmed.indexOf('{')
        val lastBrace = trimmed.lastIndexOf('}')
        return if (firstBrace in 0 until lastBrace) {
            trimmed.substring(firstBrace, lastBrace + 1)
        } else {
            null
        }
    }

    private fun parseImpact(raw: String): NewsImpactDirection {
        val upper = raw.trim().uppercase(Locale.US)
        return when {
            upper.contains("BULL") || upper.contains("صعود") -> NewsImpactDirection.BULLISH
            upper.contains("BEAR") || upper.contains("هبوط") -> NewsImpactDirection.BEARISH
            else -> NewsImpactDirection.NEUTRAL
        }
    }

    private fun extractDomain(url: String): String {
        val withoutScheme = url.substringAfter("://", url)
        return withoutScheme.substringBefore('/').removePrefix("www.")
    }
}
