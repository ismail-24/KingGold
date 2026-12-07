package com.example.ui.screens.invest

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingFlat
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FinancialMarketNewsParser
import com.example.model.FinancialNewsItem
import com.example.model.FinancialNewsTopic
import com.example.model.FinancialNewsUiState
import com.example.model.MarketNewsSource
import com.example.model.NewsImpactDirection
import com.example.ui.theme.AppColors
import com.example.ui.theme.AppText

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.marketsFinancialNewsItems(
    newsState: FinancialNewsUiState,
    selectedTopic: FinancialNewsTopic,
    showAllArticles: Boolean,
    onToggleShowAll: () -> Unit,
    onSelectTopic: (FinancialNewsTopic) -> Unit,
    onRefresh: () -> Unit,
) {
    item(key = "markets_financial_news_header") {
        MarketsFinancialNewsHeaderCard(
            newsState = newsState,
            selectedTopic = selectedTopic,
            onSelectTopic = onSelectTopic,
            onRefresh = onRefresh,
        )
    }

    if (newsState is FinancialNewsUiState.Success) {
        val feed = newsState.feed
        val displayed = if (showAllArticles || feed.articles.size <= 3) {
            feed.articles
        } else {
            feed.articles.take(3)
        }

        itemsIndexed(
            items = displayed,
            key = { idx, item -> "markets_news_${item.id}_$idx" },
        ) { idx, item ->
            val context = LocalContext.current
            FinancialNewsArticleItemCard(
                item = item,
                index = idx,
                onOpenUrl = { url ->
                    if (FinancialMarketNewsParser.isSafeHttpUrl(url)) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    }
                },
            )
        }

        if (feed.articles.size > 3 || feed.groundingSources.isNotEmpty()) {
            item(key = "markets_financial_news_footer") {
                MarketsFinancialNewsFooterCard(
                    totalArticles = feed.articles.size,
                    showAllArticles = showAllArticles,
                    onToggleShowAll = onToggleShowAll,
                    groundingSources = feed.groundingSources,
                )
            }
        }
    }
}

@Composable
private fun MarketsFinancialNewsHeaderCard(
    newsState: FinancialNewsUiState,
    selectedTopic: FinancialNewsTopic,
    onSelectTopic: (FinancialNewsTopic) -> Unit,
    onRefresh: () -> Unit,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("invest_markets_news_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = p.surface),
        border = BorderStroke(1.dp, p.accentBrass.copy(alpha = 0.42f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MarketsNewsTitleAndTopics(
                newsState = newsState,
                selectedTopic = selectedTopic,
                isAr = isAr,
                onSelectTopic = onSelectTopic,
                onRefresh = onRefresh,
            )
            MarketsNewsHeaderStateBody(
                newsState = newsState,
                onRefresh = onRefresh,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarketsFinancialNewsFooterCard(
    totalArticles: Int,
    showAllArticles: Boolean,
    onToggleShowAll: () -> Unit,
    groundingSources: List<MarketNewsSource>,
) {
    val p = LocalInvestPalette.current
    val context = LocalContext.current

    fun openSafeUrl(url: String) {
        if (!FinancialMarketNewsParser.isSafeHttpUrl(url)) return
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = p.surface),
        border = BorderStroke(1.dp, p.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (totalArticles > 3) {
                OutlinedButton(
                    onClick = onToggleShowAll,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("invest_markets_news_toggle_more_btn"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = if (showAllArticles) {
                            tr("عرض أخبار أقل", "Show Fewer Articles")
                        } else {
                            tr("عرض كل الأخبار ($totalArticles)", "Show All Articles ($totalArticles)")
                        },
                        style = AppText.body.copy(color = p.accentBrass, fontWeight = FontWeight.Bold, fontSize = 12.sp),
                    )
                }
            }

            if (groundingSources.isNotEmpty()) {
                if (totalArticles > 3) {
                    HorizontalDivider(color = p.border)
                }
                Text(
                    text = tr("المصادر الموثقة من بحث Google", "Grounded Search Sources"),
                    style = AppText.body.copy(color = p.secondaryText, fontWeight = FontWeight.Bold, fontSize = 11.5.sp),
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    groundingSources.take(4).forEachIndexed { idx, source ->
                        FinancialNewsSourceChip(
                            source = source,
                            index = idx,
                            onClick = { openSafeUrl(source.url) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MarketsNewsTitleAndTopics(
    newsState: FinancialNewsUiState,
    selectedTopic: FinancialNewsTopic,
    isAr: Boolean,
    onSelectTopic: (FinancialNewsTopic) -> Unit,
    onRefresh: () -> Unit,
) {
    val p = LocalInvestPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(p.heroContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Newspaper,
                    contentDescription = tr("أخبار المال والذهب", "Financial & Gold News"),
                    tint = AppColors.BrassLight,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = tr("أخبار المال والذهب", "Financial & Gold News"),
                    style = AppText.display.copy(fontSize = 16.5.sp, color = p.primaryText),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(p.gainText),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = tr(
                            "تحديثات السوق والذهب عبر Google Search",
                            "Live headlines & snippets via Google Search",
                        ),
                        style = AppText.body.copy(color = p.secondaryText, fontSize = 11.sp),
                    )
                }
            }
        }

        IconButton(
            onClick = onRefresh,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("invest_markets_news_refresh_btn"),
        ) {
            if (newsState is FinancialNewsUiState.Loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = p.accentBrass,
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = tr("تحديث أخبار الأسواق", "Refresh Market News"),
                    tint = p.accentBrass,
                )
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FinancialNewsTopic.entries.forEach { topic ->
            val selected = topic == selectedTopic
            FilterChip(
                selected = selected,
                onClick = { onSelectTopic(topic) },
                modifier = Modifier.testTag("invest_markets_news_topic_${topic.name}"),
                label = {
                    Text(
                        text = if (isAr) topic.labelAr else topic.labelEn,
                        style = AppText.body.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = p.heroContainer,
                    selectedLabelColor = AppColors.BrassLight,
                    containerColor = p.surfaceElevated,
                    labelColor = p.primaryText,
                ),
            )
        }
    }
}

@Composable
private fun MarketsNewsHeaderStateBody(
    newsState: FinancialNewsUiState,
    onRefresh: () -> Unit,
) {
    val p = LocalInvestPalette.current
    when (newsState) {
        is FinancialNewsUiState.Idle -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invest_markets_news_idle"),
                shape = RoundedCornerShape(12.dp),
                color = p.surfaceElevated,
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = tr(
                            "اجلب أحدث عناوين ومقتطفات الأخبار المالية وأسعار الذهب العالمية والمحلية.",
                            "Fetch the latest financial market, equities, interest rate, and gold headlines & snippets.",
                        ),
                        style = AppText.body.copy(color = p.primaryText, fontSize = 12.sp),
                    )
                    Button(
                        onClick = onRefresh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("invest_markets_news_fetch_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = p.accentBrass,
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Public,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = tr("جلب أخبار الأسواق والذهب", "Fetch Market & Gold News"),
                            style = AppText.body.copy(fontWeight = FontWeight.Bold, color = Color.White),
                        )
                    }
                }
            }
        }

        is FinancialNewsUiState.Loading -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invest_markets_news_loading"),
                shape = RoundedCornerShape(12.dp),
                color = p.surfaceElevated,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.5.dp,
                        color = p.accentBrass,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr("جاري جلب وتحليل أخبار الأسواق...", "Fetching & parsing market news..."),
                            style = AppText.body.copy(fontWeight = FontWeight.Bold, color = p.primaryText, fontSize = 12.5.sp),
                        )
                        Text(
                            text = tr("يتم استخراج العناوين والمقتطفات من نتائج Google Search", "Extracting headlines and snippets from grounded results"),
                            style = AppText.body.copy(color = p.secondaryText, fontSize = 11.sp),
                        )
                    }
                }
            }
        }

        is FinancialNewsUiState.Error -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invest_markets_news_error"),
                shape = RoundedCornerShape(12.dp),
                color = p.lossBackground,
                border = BorderStroke(1.dp, p.lossText.copy(alpha = 0.35f)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = p.lossText,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = newsState.message,
                            style = AppText.body.copy(
                                color = p.lossText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                    OutlinedButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("invest_markets_news_retry_btn"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, p.lossText),
                    ) {
                        Text(
                            text = tr("إعادة المحاولة", "Retry"),
                            style = AppText.body.copy(color = p.lossText, fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }

        is FinancialNewsUiState.Success -> {
            val feed = newsState.feed
            if (feed.macroSummary.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invest_markets_news_macro"),
                    shape = RoundedCornerShape(12.dp),
                    color = p.heroContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = tr("ملخص الأسواق · Google Search", "Market Brief · Google Search"),
                                style = AppText.body.copy(
                                    color = AppColors.BrassLight,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            Text(
                                text = feed.fetchedAtLabel,
                                style = AppText.body.copy(color = p.heroContent.copy(alpha = 0.7f), fontSize = 10.5.sp),
                            )
                        }
                        Text(
                            text = feed.macroSummary,
                            style = AppText.body.copy(color = p.heroContent, fontSize = 12.sp, lineHeight = 18.sp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarketsFinancialNewsCard(
    newsState: FinancialNewsUiState,
    selectedTopic: FinancialNewsTopic,
    onSelectTopic: (FinancialNewsTopic) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val context = LocalContext.current
    var showAllArticles by rememberSaveable { mutableStateOf(false) }

    fun openSafeUrl(url: String) {
        if (!FinancialMarketNewsParser.isSafeHttpUrl(url)) return
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("invest_markets_news_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = p.surface),
        border = BorderStroke(1.dp, p.accentBrass.copy(alpha = 0.42f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.heroContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Newspaper,
                            contentDescription = tr("أخبار المال والذهب", "Financial & Gold News"),
                            tint = AppColors.BrassLight,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = tr("أخبار المال والذهب", "Financial & Gold News"),
                            style = AppText.display.copy(fontSize = 16.5.sp, color = p.primaryText),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(p.gainText),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = tr(
                                    "تحديثات السوق والذهب عبر Google Search",
                                    "Live headlines & snippets via Google Search",
                                ),
                                style = AppText.body.copy(color = p.secondaryText, fontSize = 11.sp),
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("invest_markets_news_refresh_btn"),
                ) {
                    if (newsState is FinancialNewsUiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = p.accentBrass,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = tr("تحديث أخبار الأسواق", "Refresh Market News"),
                            tint = p.accentBrass,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FinancialNewsTopic.entries.forEach { topic ->
                    val selected = topic == selectedTopic
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTopic(topic) },
                        modifier = Modifier.testTag("invest_markets_news_topic_${topic.name}"),
                        label = {
                            Text(
                                text = if (isAr) topic.labelAr else topic.labelEn,
                                style = AppText.body.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.heroContainer,
                            selectedLabelColor = AppColors.BrassLight,
                            containerColor = p.surfaceElevated,
                            labelColor = p.primaryText,
                        ),
                    )
                }
            }

            when (newsState) {
                is FinancialNewsUiState.Idle -> {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("invest_markets_news_idle"),
                        shape = RoundedCornerShape(12.dp),
                        color = p.surfaceElevated,
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = tr(
                                    "اجلب أحدث عناوين ومقتطفات الأخبار المالية وأسعار الذهب العالمية والمحلية.",
                                    "Fetch the latest financial market, equities, interest rate, and gold headlines & snippets.",
                                ),
                                style = AppText.body.copy(color = p.primaryText, fontSize = 12.sp),
                            )
                            Button(
                                onClick = onRefresh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("invest_markets_news_fetch_btn"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = p.accentBrass,
                                    contentColor = Color.White,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Public,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = tr("جلب أخبار الأسواق والذهب", "Fetch Market & Gold News"),
                                    style = AppText.body.copy(fontWeight = FontWeight.Bold, color = Color.White),
                                )
                            }
                        }
                    }
                }

                is FinancialNewsUiState.Loading -> {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("invest_markets_news_loading"),
                        shape = RoundedCornerShape(12.dp),
                        color = p.surfaceElevated,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                                color = p.accentBrass,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr("جاري جلب وتحليل أخبار الأسواق...", "Fetching & parsing market news..."),
                                    style = AppText.body.copy(fontWeight = FontWeight.Bold, color = p.primaryText, fontSize = 12.5.sp),
                                )
                                Text(
                                    text = tr("يتم استخراج العناوين والمقتطفات من نتائج Google Search", "Extracting headlines and snippets from grounded results"),
                                    style = AppText.body.copy(color = p.secondaryText, fontSize = 11.sp),
                                )
                            }
                        }
                    }
                }

                is FinancialNewsUiState.Error -> {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("invest_markets_news_error"),
                        shape = RoundedCornerShape(12.dp),
                        color = p.lossBackground,
                        border = BorderStroke(1.dp, p.lossText.copy(alpha = 0.35f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = p.lossText,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = newsState.message,
                                    style = AppText.body.copy(
                                        color = p.lossText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                            }
                            OutlinedButton(
                                onClick = onRefresh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("invest_markets_news_retry_btn"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, p.lossText),
                            ) {
                                Text(
                                    text = tr("إعادة المحاولة", "Retry"),
                                    style = AppText.body.copy(color = p.lossText, fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }
                }

                is FinancialNewsUiState.Success -> {
                    val feed = newsState.feed
                    if (feed.macroSummary.isNotBlank()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("invest_markets_news_macro"),
                            shape = RoundedCornerShape(12.dp),
                            color = p.heroContainer,
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = tr("ملخص الأسواق · Google Search", "Market Brief · Google Search"),
                                        style = AppText.body.copy(
                                            color = AppColors.BrassLight,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                    Text(
                                        text = feed.fetchedAtLabel,
                                        style = AppText.body.copy(color = p.heroContent.copy(alpha = 0.7f), fontSize = 10.5.sp),
                                    )
                                }
                                Text(
                                    text = feed.macroSummary,
                                    style = AppText.body.copy(color = p.heroContent, fontSize = 12.sp, lineHeight = 18.sp),
                                )
                            }
                        }
                    }

                    val displayed = if (showAllArticles || feed.articles.size <= 3) {
                        feed.articles
                    } else {
                        feed.articles.take(3)
                    }

                    displayed.forEachIndexed { idx, item ->
                        FinancialNewsArticleItemCard(
                            item = item,
                            index = idx,
                            onOpenUrl = ::openSafeUrl,
                        )
                    }

                    if (feed.articles.size > 3) {
                        OutlinedButton(
                            onClick = { showAllArticles = !showAllArticles },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("invest_markets_news_toggle_more_btn"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                text = if (showAllArticles) {
                                    tr("عرض أخبار أقل", "Show Fewer Articles")
                                } else {
                                    tr("عرض كل الأخبار (${feed.articles.size})", "Show All Articles (${feed.articles.size})")
                                },
                                style = AppText.body.copy(color = p.accentBrass, fontWeight = FontWeight.Bold, fontSize = 12.sp),
                            )
                        }
                    }

                    if (feed.groundingSources.isNotEmpty()) {
                        HorizontalDivider(color = p.border)
                        Text(
                            text = tr("المصادر الموثقة من بحث Google", "Grounded Search Sources"),
                            style = AppText.body.copy(color = p.secondaryText, fontWeight = FontWeight.Bold, fontSize = 11.5.sp),
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            feed.groundingSources.take(4).forEachIndexed { idx, source ->
                                FinancialNewsSourceChip(
                                    source = source,
                                    index = idx,
                                    onClick = { openSafeUrl(source.url) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinancialNewsArticleItemCard(
    item: FinancialNewsItem,
    index: Int,
    onOpenUrl: (String) -> Unit,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val (impactBg, impactTint, impactIcon) = when (item.impact) {
        NewsImpactDirection.BULLISH -> Triple(p.gainBackground, p.gainText, Icons.AutoMirrored.Outlined.TrendingUp)
        NewsImpactDirection.BEARISH -> Triple(p.lossBackground, p.lossText, Icons.AutoMirrored.Outlined.TrendingDown)
        NewsImpactDirection.NEUTRAL -> Triple(p.surface, p.secondaryText, Icons.AutoMirrored.Outlined.TrendingFlat)
    }
    val impactLabel = when (item.impact) {
        NewsImpactDirection.BULLISH -> if (isAr) "إيجابي" else "Bullish"
        NewsImpactDirection.BEARISH -> if (isAr) "سلبي" else "Bearish"
        NewsImpactDirection.NEUTRAL -> if (isAr) "متوازن" else "Neutral"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("invest_markets_news_article_$index"),
        shape = RoundedCornerShape(14.dp),
        color = p.surfaceElevated,
        border = BorderStroke(1.dp, p.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = RoundedCornerShape(8.dp), color = impactBg) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = impactIcon,
                            contentDescription = impactLabel,
                            tint = impactTint,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = impactLabel,
                            style = AppText.body.copy(color = impactTint, fontWeight = FontWeight.Bold, fontSize = 10.5.sp),
                        )
                    }
                }
                Text(
                    text = "${item.categoryTag} · ${item.publishedHint}",
                    style = AppText.body.copy(color = p.secondaryText, fontSize = 10.5.sp),
                )
            }

            Text(
                text = item.headline,
                modifier = Modifier.testTag("invest_markets_news_headline_$index"),
                style = AppText.display.copy(fontSize = 14.5.sp, color = p.primaryText),
            )
            Text(
                text = item.snippet,
                modifier = Modifier.testTag("invest_markets_news_snippet_$index"),
                style = AppText.body.copy(color = p.secondaryText, fontSize = 12.sp, lineHeight = 18.sp),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${tr("المصدر", "Source")}: ${item.sourceTitle}",
                    style = AppText.body.copy(color = p.accentBrass, fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (FinancialMarketNewsParser.isSafeHttpUrl(item.sourceUrl)) {
                    TextButton(
                        onClick = { onOpenUrl(item.sourceUrl) },
                        modifier = Modifier.testTag("invest_markets_news_link_$index"),
                    ) {
                        Text(
                            text = tr("قراءة", "Read"),
                            style = AppText.body.copy(color = p.primaryText, fontWeight = FontWeight.Bold, fontSize = 11.sp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = tr("فتح الرابط", "Open article"),
                            tint = p.accentBrass,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FinancialNewsSourceChip(
    source: MarketNewsSource,
    index: Int,
    onClick: () -> Unit,
) {
    val p = LocalInvestPalette.current
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("invest_markets_news_source_$index"),
        shape = RoundedCornerShape(10.dp),
        color = p.surfaceElevated,
        border = BorderStroke(1.dp, p.accentBrass.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = source.title,
                tint = p.accentBrass,
                modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = source.domain.ifBlank { source.title },
                style = AppText.body.copy(color = p.primaryText, fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
