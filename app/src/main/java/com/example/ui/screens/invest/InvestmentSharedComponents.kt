package com.example.ui.screens.invest

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CategoryAllocation
import com.example.model.InvestmentAsset
import com.example.model.InvestmentOrderStatus
import com.example.model.PortfolioPerformancePoint
import com.example.model.TimeframeRange
import com.example.ui.theme.AppText
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.marker.rememberDefaultCartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.compose.common.shader.verticalGradient
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.core.common.shader.ShaderProvider
import com.patrykandpatrick.vico.core.common.shape.CorneredShape
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

@Composable
fun PaperTradingStatusBanner(
    modifier: Modifier = Modifier,
) {
    val p = LocalInvestPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(p.warningBackground)
            .border(1.dp, p.accentBrass.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("paper_trading_notice_banner"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Science,
            contentDescription = tr("وضع التداول التجريبي", "Paper trading mode"),
            tint = p.warningText,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = tr(
                "تداول تجريبي بأموال افتراضية · الأسعار والتنفيذ لأغراض المحاكاة والتعليم ولا تمس خزنتك الفعلية",
                "Paper Trading Mode · Simulated market prices & virtual funds only (separate from physical gold vault)",
            ),
            style = AppText.body.copy(
                color = p.warningText,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 16.sp,
            ),
        )
    }
}

@Composable
fun AssetBadgeAvatar(
    symbol: String,
    colorHex: Long,
    size: Dp = 42.dp,
) {
    val bg = Color(colorHex)
    val shortLabel = symbol.take(4)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = shortLabel,
            style = AppText.body.copy(
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (shortLabel.length <= 3) 12.sp else 10.sp,
            ),
            maxLines = 1,
        )
    }
}

@Composable
fun AssetMarketRowCard(
    asset: InvestmentAsset,
    isWatchlisted: Boolean,
    onOpenAsset: () -> Unit,
    onToggleWatchlist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val isGain = asset.dayChangePct >= 0.0
    val changeColor = if (isGain) p.gainText else p.lossText
    val changeBg = if (isGain) p.gainBackground else p.lossBackground

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("invest_asset_card_${asset.id}")
            .clickable(onClick = onOpenAsset),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = p.surface),
        border = BorderStroke(1.dp, p.border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AssetBadgeAvatar(symbol = asset.symbol, colorHex = asset.badgeColorHex)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = asset.symbol,
                        style = AppText.body.copy(
                            color = p.primaryText,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                        ),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(p.surfaceElevated)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (isAr) asset.category.titleAr else asset.category.titleEn,
                            style = AppText.body.copy(color = p.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                        )
                    }
                }
                Text(
                    text = if (isAr) asset.nameAr else asset.nameEn,
                    style = AppText.body.copy(color = p.primaryText, fontSize = 12.5.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isAr) asset.sectorAr else asset.sectorEn,
                    style = AppText.body.copy(color = p.secondaryText, fontSize = 11.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatEgp(asset.currentPriceEgp, isAr),
                    style = AppText.body.copy(
                        color = p.primaryText,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp,
                    ),
                )
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(changeBg)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = formatSignedPct(asset.dayChangePct),
                        style = AppText.body.copy(
                            color = changeColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
            IconButton(
                onClick = onToggleWatchlist,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("watchlist_toggle_${asset.id}"),
            ) {
                Icon(
                    imageVector = if (isWatchlisted) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (isWatchlisted) {
                        tr("إزالة من قائمة المتابعة", "Remove from watchlist")
                    } else {
                        tr("إضافة إلى قائمة المتابعة", "Add to watchlist")
                    },
                    tint = if (isWatchlisted) p.lossText else p.secondaryText,
                )
            }
        }
    }
}

@Composable
fun InvestmentLineChartCard(
    title: String,
    subtitle: String,
    points: List<PortfolioPerformancePoint>,
    selectedRange: TimeframeRange,
    onSelectRange: (TimeframeRange) -> Unit,
    isGain: Boolean,
    chartTestTag: String,
    modifier: Modifier = Modifier,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val lineColor = if (isGain) p.gainText else p.lossText

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag(chartTestTag),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = p.surface),
        border = BorderStroke(1.dp, p.border),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = AppText.display.copy(fontSize = 15.5.sp, color = p.primaryText),
                    )
                    Text(
                        text = subtitle,
                        style = AppText.body.copy(fontSize = 11.5.sp, color = p.secondaryText),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TimeframeRange.entries.forEach { range ->
                    val selected = range == selectedRange
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectRange(range) },
                        modifier = Modifier.testTag("${chartTestTag}_range_${range.code}"),
                        label = {
                            Text(
                                text = if (isAr) range.labelAr else range.labelEn,
                                style = AppText.body.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.accentBrass,
                            selectedLabelColor = Color.White,
                            containerColor = p.surfaceElevated,
                            labelColor = p.primaryText,
                        ),
                    )
                }
            }

            val plotted = remember(points) {
                if (points.size >= 2) points else listOf(
                    PortfolioPerformancePoint("0", 100.0),
                    PortfolioPerformancePoint("1", 100.0),
                )
            }
            val values = remember(plotted) { plotted.map { it.valueEgp } }
            val labels = remember(plotted) { plotted.map { it.label } }
            val minV = values.minOrNull() ?: 0.0
            val maxV = values.maxOrNull() ?: 100.0
            val pad = ((maxV - minV) * 0.22).coerceAtLeast(10.0)
            val minY = floor((minV - pad).coerceAtLeast(0.0))
            val maxY = maxOf(ceil(maxV + pad), minY + 10.0)

            val modelProducer = remember { CartesianChartModelProducer() }
            LaunchedEffect(values) {
                modelProducer.runTransaction {
                    lineSeries {
                        series(values)
                    }
                }
            }

            val rangeProvider = remember(minY, maxY) {
                CartesianLayerRangeProvider.fixed(minY = minY, maxY = maxY)
            }
            val yFormatter = remember {
                CartesianValueFormatter { _, v, _ -> String.format(Locale.US, "%,.0f", v) }
            }
            val xFormatter = remember(labels) {
                CartesianValueFormatter { _, v, _ ->
                    val idx = v.roundToInt().coerceIn(0, labels.lastIndex)
                    labels[idx]
                }
            }

            CartesianChartHost(
                chart = rememberCartesianChart(
                    rememberLineCartesianLayer(
                        lineProvider = LineCartesianLayer.LineProvider.series(
                            LineCartesianLayer.rememberLine(
                                fill = LineCartesianLayer.LineFill.single(fill(lineColor)),
                                areaFill = LineCartesianLayer.AreaFill.single(
                                    fill(
                                        ShaderProvider.verticalGradient(
                                            lineColor.copy(alpha = 0.28f).toArgb(),
                                            Color.Transparent.toArgb(),
                                        ),
                                    ),
                                ),
                                pointConnector = LineCartesianLayer.PointConnector.cubic(),
                            ),
                        ),
                        rangeProvider = rangeProvider,
                    ),
                    startAxis = VerticalAxis.rememberStart(
                        line = null,
                        tick = null,
                        guideline = rememberLineComponent(
                            fill = fill(p.border.copy(alpha = 0.55f)),
                            thickness = 0.8.dp,
                        ),
                        label = rememberTextComponent(
                            color = p.secondaryText,
                            textSize = 10.sp,
                        ),
                        valueFormatter = yFormatter,
                    ),
                    bottomAxis = HorizontalAxis.rememberBottom(
                        line = rememberLineComponent(fill = fill(p.border), thickness = 1.dp),
                        tick = null,
                        guideline = null,
                        label = rememberTextComponent(
                            color = p.secondaryText,
                            textSize = 10.sp,
                        ),
                        valueFormatter = xFormatter,
                    ),
                    marker = rememberDefaultCartesianMarker(
                        label = rememberTextComponent(
                            color = Color.White,
                            textSize = 11.sp,
                            background = rememberShapeComponent(
                                fill = fill(p.heroContainer),
                                shape = CorneredShape.Pill,
                            ),
                        ),
                    ),
                ),
                modelProducer = modelProducer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .semantics { contentDescription = title },
            )
        }
    }
}

@Composable
fun PortfolioAllocationDonutChart(
    allocations: List<CategoryAllocation>,
    totalHoldingsValueEgp: Double,
    modifier: Modifier = Modifier,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("portfolio_allocation_chart_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = p.surface),
        border = BorderStroke(1.dp, p.border),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = tr("توزيع المحفظة حسب الفئة", "Portfolio Asset Allocation"),
                style = AppText.display.copy(fontSize = 15.5.sp, color = p.primaryText),
            )
            if (allocations.isEmpty() || totalHoldingsValueEgp <= 0.0) {
                Text(
                    text = tr("لا توجد مراكز مفتوحة بعد لعرض التوزيع.", "No open holdings yet to display allocation."),
                    style = AppText.body.copy(color = p.secondaryText, fontSize = 12.5.sp),
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier.size(116.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(
                            modifier = Modifier
                                .size(110.dp)
                                .semantics {
                                    contentDescription = if (isAr) "مخطط توزيع المحفظة" else "Portfolio allocation chart"
                                },
                        ) {
                            val strokeWidth = 18.dp.toPx()
                            val diameter = size.minDimension - strokeWidth
                            val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                            val arcSize = Size(diameter, diameter)
                            var startAngle = -90f
                            allocations.forEach { alloc ->
                                val sweep = ((alloc.allocationPct / 100.0) * 360.0).toFloat().coerceAtLeast(4f)
                                drawArc(
                                    color = Color(alloc.category.colorHex),
                                    startAngle = startAngle,
                                    sweepAngle = (sweep - 2f).coerceAtLeast(2f),
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                                )
                                startAngle += sweep
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${allocations.size}",
                                style = AppText.display.copy(fontSize = 17.sp, color = p.primaryText),
                            )
                            Text(
                                text = tr("فئات", "Classes"),
                                style = AppText.body.copy(fontSize = 10.sp, color = p.secondaryText),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        allocations.forEach { alloc ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(alloc.category.colorHex)),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isAr) alloc.category.titleAr else alloc.category.titleEn,
                                        style = AppText.body.copy(
                                            color = p.primaryText,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = String.format(Locale.US, "%.1f%%", alloc.allocationPct),
                                    style = AppText.body.copy(
                                        color = p.primaryText,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                    ),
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
fun OrderStatusBadge(status: InvestmentOrderStatus) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val (bg, fg) = when (status) {
        InvestmentOrderStatus.COMPLETED -> p.gainBackground to p.gainText
        InvestmentOrderStatus.PENDING -> p.warningBackground to p.warningText
        InvestmentOrderStatus.REJECTED -> p.lossBackground to p.lossText
        InvestmentOrderStatus.CANCELLED -> p.surfaceElevated to p.secondaryText
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = if (isAr) status.labelAr else status.labelEn,
            style = AppText.body.copy(color = fg, fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
        )
    }
}
