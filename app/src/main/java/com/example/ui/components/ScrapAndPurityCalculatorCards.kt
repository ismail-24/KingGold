package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Recycling
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GoldCurrencyConverter
import com.example.model.GoldPurityOption
import com.example.model.GoldScrapAndPurityEngine
import com.example.model.GoldWeightUnit
import com.example.model.KaratPrice
import com.example.model.ScrapLotItem
import com.example.ui.theme.AppColors
import com.example.ui.theme.AppText
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScrapGoldCalculatorCard(
    prices: List<KaratPrice>,
    feedStatus: GoldFeedStatus,
    onRefreshPrices: (() -> Unit)? = null,
    onOpenSellGold: (() -> Unit)? = null,
    onOpenAiAdvisor: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var weightText by rememberSaveable { mutableStateOf("10") }
    var selectedUnitName by rememberSaveable { mutableStateOf(GoldWeightUnit.GRAMS.name) }
    var selectedPurityId by rememberSaveable { mutableStateOf(GoldPurityOption.KARAT_21.id) }
    var customFinenessText by rememberSaveable { mutableStateOf("750") }
    var stoneDeductionText by rememberSaveable { mutableStateOf("0") }
    var dealerSpreadText by rememberSaveable { mutableStateOf("2") }
    var refiningFeeText by rememberSaveable { mutableStateOf("0") }
    var useCustomSpotRate by rememberSaveable { mutableStateOf(false) }
    var customSpot24kText by rememberSaveable { mutableStateOf("") }
    var pieceTitleText by rememberSaveable { mutableStateOf("") }
    val scrapLot = remember { mutableStateListOf<ScrapLotItem>() }
    var lotIdCounter by remember { mutableIntStateOf(1) }

    val selectedUnit = GoldWeightUnit.entries.firstOrNull { it.name == selectedUnitName } ?: GoldWeightUnit.GRAMS
    val selectedPurity = GoldPurityOption.entries.firstOrNull { it.id == selectedPurityId } ?: GoldPurityOption.KARAT_21
    val usdToEgpRate = (feedStatus as? GoldFeedStatus.Live)?.usdToEgpRate
        ?: GoldScrapAndPurityEngine.DEFAULT_USD_TO_EGP

    val parsedWeight = GoldCurrencyConverter.normalizeNumericInput(weightText).toDoubleOrNull() ?: 0.0
    val parsedCustomFineness = GoldCurrencyConverter.normalizeNumericInput(customFinenessText).toDoubleOrNull() ?: 750.0
    val parsedStoneDeduction = GoldCurrencyConverter.normalizeNumericInput(stoneDeductionText).toDoubleOrNull() ?: 0.0
    val parsedSpread = GoldCurrencyConverter.normalizeNumericInput(dealerSpreadText).toDoubleOrNull() ?: 0.0
    val parsedRefiningFee = GoldCurrencyConverter.normalizeNumericInput(refiningFeeText).toDoubleOrNull() ?: 0.0
    val parsedCustomSpot = if (useCustomSpotRate) {
        GoldCurrencyConverter.normalizeNumericInput(customSpot24kText).toDoubleOrNull()
    } else {
        null
    }

    val estimate = remember(
        parsedWeight,
        selectedUnit,
        selectedPurity,
        parsedCustomFineness,
        parsedStoneDeduction,
        parsedSpread,
        parsedRefiningFee,
        prices,
        parsedCustomSpot,
        usdToEgpRate,
    ) {
        GoldScrapAndPurityEngine.estimateScrapValue(
            inputWeight = parsedWeight,
            weightUnit = selectedUnit,
            purityOption = selectedPurity,
            customFinenessMillesimal = parsedCustomFineness,
            stoneDeductionGrams = parsedStoneDeduction,
            dealerSpreadPercent = parsedSpread,
            refiningFeePerGramEgp = parsedRefiningFee,
            prices = prices,
            customSpot24kEgp = parsedCustomSpot,
            usdToEgpRate = usdToEgpRate,
        )
    }

    val lotSummary = remember(scrapLot.toList(), usdToEgpRate) {
        GoldScrapAndPurityEngine.summarizeScrapLot(scrapLot.toList(), usdToEgpRate)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("scrap_gold_calculator_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, AppColors.Brass.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(AppColors.Ink),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Recycling,
                        contentDescription = "حاسبة الذهب الكسر",
                        tint = AppColors.BrassLight,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "حاسبة قيمة الذهب الكسر",
                        style = AppText.display.copy(fontSize = 17.sp),
                    )
                    Text(
                        text = "قدّر قيمة الصهر وصافي البيع بالوزن والنقاء وخصم الفصوص",
                        style = AppText.body.copy(color = AppColors.Muted, fontSize = 12.sp),
                    )
                }
            }

            // Live spot rate status bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scrap_spot_status_banner"),
                shape = RoundedCornerShape(10.dp),
                color = AppColors.Parchment,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        useCustomSpotRate && parsedCustomSpot != null -> AppColors.Brass
                                        feedStatus is GoldFeedStatus.Live -> AppColors.LiveDot
                                        else -> AppColors.Brass
                                    },
                                ),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                useCustomSpotRate && parsedCustomSpot != null ->
                                    "سعر فوري مخصص: ${formatCurrency(estimate.spot24kPerGramEgp)} ج.م/جم (24K)"
                                feedStatus is GoldFeedStatus.Live ->
                                    "سعر فوري مباشر · 24K: ${formatCurrency(estimate.spot24kPerGramEgp)} ج.م · ${feedStatus.fetchedAtLabel}"
                                feedStatus is GoldFeedStatus.Loading ->
                                    "جاري جلب السعر الفوري المباشر..."
                                else ->
                                    "آخر سعر فوري مسجّل · 24K: ${formatCurrency(estimate.spot24kPerGramEgp)} ج.م"
                            },
                            style = AppText.body.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                    if (onRefreshPrices != null && !useCustomSpotRate) {
                        TextButton(
                            onClick = onRefreshPrices,
                            modifier = Modifier.testTag("scrap_refresh_spot_button"),
                        ) {
                            Text(
                                text = "تحديث",
                                style = AppText.body.copy(
                                    color = AppColors.Brass,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                ),
                            )
                        }
                    }
                }
            }

            // Custom spot override switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "إدخال سعر جرام 24K يدوياً (اختياري)",
                    style = AppText.body.copy(fontSize = 12.sp, color = AppColors.Muted, fontWeight = FontWeight.SemiBold),
                )
                Switch(
                    checked = useCustomSpotRate,
                    onCheckedChange = { checked ->
                        useCustomSpotRate = checked
                        if (checked && customSpot24kText.isBlank()) {
                            customSpot24kText = estimate.spot24kPerGramEgp.toInt().toString()
                        }
                    },
                    modifier = Modifier.testTag("scrap_custom_spot_toggle"),
                    colors = SwitchDefaults.colors(checkedTrackColor = AppColors.Brass),
                )
            }

            if (useCustomSpotRate) {
                OutlinedTextField(
                    value = customSpot24kText,
                    onValueChange = { input ->
                        if (GoldCurrencyConverter.isValidDecimalInput(input)) {
                            customSpot24kText = input.take(10)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scrap_custom_spot_input"),
                    label = { Text("سعر جرام عيار 24 المرجعي (ج.م)", style = AppText.body.copy(fontSize = 12.sp)) },
                    suffix = { Text("ج.م/جم", style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.5.sp)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AppColors.Brass,
                        unfocusedBorderColor = AppColors.Line,
                    ),
                )
            }

            // Purity selector
            Text(
                text = "العيار أو نسبة النقاء",
                style = AppText.body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GoldPurityOption.entries.forEach { option ->
                    FilterChip(
                        selected = selectedPurity == option,
                        onClick = { selectedPurityId = option.id },
                        modifier = Modifier.testTag("scrap_purity_${option.id}"),
                        label = {
                            Text(
                                text = option.label,
                                style = AppText.body.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AppColors.Ink,
                            selectedLabelColor = AppColors.BrassLight,
                            containerColor = AppColors.Parchment,
                            labelColor = AppColors.Ink,
                        ),
                    )
                }
            }

            if (selectedPurity == GoldPurityOption.CUSTOM) {
                OutlinedTextField(
                    value = customFinenessText,
                    onValueChange = { input ->
                        if (GoldCurrencyConverter.isValidDecimalInput(input)) {
                            customFinenessText = input.take(6)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scrap_custom_fineness_input"),
                    label = { Text("نسبة النقاء بالألف (1 إلى 1000‰)", style = AppText.body.copy(fontSize = 12.sp)) },
                    placeholder = { Text("مثال: 750 لعيار 18 أو 875 لعيار 21", style = AppText.body.copy(color = AppColors.Muted)) },
                    suffix = { Text("‰", style = AppText.body.copy(color = AppColors.Muted, fontWeight = FontWeight.Bold)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AppColors.Brass,
                        unfocusedBorderColor = AppColors.Line,
                    ),
                )
            }

            // Weight + unit
            Text(
                text = "الوزن ووحدة القياس",
                style = AppText.body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GoldWeightUnit.entries.forEach { unit ->
                    FilterChip(
                        selected = selectedUnit == unit,
                        onClick = { selectedUnitName = unit.name },
                        modifier = Modifier.testTag("scrap_unit_${unit.name}"),
                        label = {
                            Text(
                                text = unit.arabicName,
                                style = AppText.body.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AppColors.Brass,
                            selectedLabelColor = Color.White,
                            containerColor = AppColors.Parchment,
                            labelColor = AppColors.Ink,
                        ),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { input ->
                        if (GoldCurrencyConverter.isValidDecimalInput(input)) {
                            weightText = input.take(10)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scrap_weight_input"),
                    label = { Text("الوزن الإجمالي (${selectedUnit.shortLabel})", style = AppText.body.copy(fontSize = 11.5.sp)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AppColors.Brass,
                        unfocusedBorderColor = AppColors.Line,
                    ),
                )

                OutlinedTextField(
                    value = stoneDeductionText,
                    onValueChange = { input ->
                        if (GoldCurrencyConverter.isValidDecimalInput(input)) {
                            stoneDeductionText = input.take(8)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scrap_stone_deduction_input"),
                    label = { Text("خصم فصوص (جم)", style = AppText.body.copy(fontSize = 11.5.sp)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AppColors.Brass,
                        unfocusedBorderColor = AppColors.Line,
                    ),
                )
            }

            // Dealer margin / scrap discount presets
            Text(
                text = "هامش الصائغ / خصم التسييل",
                style = AppText.body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    "0" to "0% (قيمة الصهر)",
                    "1.5" to "1.5% (سبائك)",
                    "2" to "2% (كسر قياسي)",
                    "3.5" to "3.5% (مشغولات)",
                    "5" to "5% (تاجر سريع)",
                ).forEach { (pct, label) ->
                    val tagSuffix = pct.replace('.', '_')
                    FilterChip(
                        selected = dealerSpreadText == pct,
                        onClick = { dealerSpreadText = pct },
                        modifier = Modifier.testTag("scrap_spread_chip_$tagSuffix"),
                        label = { Text(label, style = AppText.body.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AppColors.Ink,
                            selectedLabelColor = AppColors.BrassLight,
                            containerColor = AppColors.Parchment,
                            labelColor = AppColors.Ink,
                        ),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = dealerSpreadText,
                    onValueChange = { input ->
                        if (GoldCurrencyConverter.isValidDecimalInput(input)) {
                            dealerSpreadText = input.take(6)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scrap_spread_input"),
                    label = { Text("نسبة الخصم %", style = AppText.body.copy(fontSize = 11.5.sp)) },
                    suffix = { Text("%", style = AppText.body.copy(color = AppColors.Muted)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AppColors.Brass,
                        unfocusedBorderColor = AppColors.Line,
                    ),
                )

                OutlinedTextField(
                    value = refiningFeeText,
                    onValueChange = { input ->
                        if (GoldCurrencyConverter.isValidDecimalInput(input)) {
                            refiningFeeText = input.take(8)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scrap_refining_fee_input"),
                    label = { Text("مصروف تكرير/جم", style = AppText.body.copy(fontSize = 11.5.sp)) },
                    suffix = { Text("ج.م", style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.sp)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AppColors.Brass,
                        unfocusedBorderColor = AppColors.Line,
                    ),
                )
            }

            // Result panel
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scrap_result_panel"),
                shape = RoundedCornerShape(14.dp),
                color = AppColors.Ink,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "صافي القيمة التقديرية لبيع الكسر (${estimate.purityLabel})",
                        style = AppText.body.copy(color = AppColors.BrassLight, fontSize = 12.sp),
                    )
                    Text(
                        text = "${formatCurrency(estimate.estimatedScrapPayoutEgp)} ج.م",
                        modifier = Modifier.testTag("scrap_result_payout_egp"),
                        style = AppText.display.copy(color = Color.White, fontSize = 24.sp),
                    )
                    Text(
                        text = "≈ $${formatCurrency(estimate.estimatedScrapPayoutUsd)} USD · ${formatCurrency(estimate.effectivePayoutPerGramEgp)} ج.م/جم صافي",
                        modifier = Modifier.testTag("scrap_result_payout_usd"),
                        style = AppText.body.copy(
                            color = AppColors.BrassLight.copy(alpha = 0.92f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )

                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

                    ScrapMetricRow(
                        label = "قيمة الصهر الفورية (0% خصم)",
                        value = "${formatCurrency(estimate.meltSpotValueEgp)} ج.م",
                        valueTag = "scrap_result_melt_value",
                    )
                    ScrapMetricRow(
                        label = "إجمالي خصم التسييل والتكرير",
                        value = "-${formatCurrency(estimate.totalDeductionEgp)} ج.م",
                        valueColor = AppColors.BrassLight,
                        valueTag = "scrap_result_deduction_value",
                    )
                    ScrapMetricRow(
                        label = "الوزن الصافي للذهب (بعد الفصوص)",
                        value = "${formatGrams3(estimate.netGoldWeightGrams)} جم",
                        valueTag = "scrap_result_net_weight",
                    )
                    ScrapMetricRow(
                        label = "الذهب الخالص المكافئ (24K)",
                        value = "${formatGrams3(estimate.pure24kGrams)} جم (${estimate.pure24kMilligrams} مجم)",
                        valueColor = AppColors.BrassLight,
                        valueTag = "scrap_result_pure_24k",
                    )
                }
            }

            // Scrap Lot Builder
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scrap_lot_builder_section"),
                shape = RoundedCornerShape(14.dp),
                color = AppColors.Parchment,
                border = BorderStroke(1.dp, AppColors.Line),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "تجميع قطع متعددة (سلة الكسر)",
                        style = AppText.display.copy(fontSize = 14.5.sp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = pieceTitleText,
                            onValueChange = { pieceTitleText = it.take(40) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("scrap_lot_piece_title_input"),
                            placeholder = { Text("وصف القطعة (مثال: خاتم قديم)", style = AppText.body.copy(fontSize = 12.sp, color = AppColors.Muted)) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AppColors.Brass,
                                unfocusedBorderColor = AppColors.Line,
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White,
                            ),
                        )
                        Button(
                            onClick = {
                                if (estimate.netGoldWeightGrams > 0.0) {
                                    val label = pieceTitleText.trim().ifBlank {
                                        "قطعة #${lotIdCounter} (${estimate.purityLabel})"
                                    }
                                    scrapLot.add(
                                        ScrapLotItem(
                                            id = "lot_${lotIdCounter++}",
                                            title = label,
                                            purityLabel = estimate.purityLabel,
                                            fineness = estimate.fineness,
                                            netWeightGrams = estimate.netGoldWeightGrams,
                                            pure24kGrams = estimate.pure24kGrams,
                                            meltSpotValueEgp = estimate.meltSpotValueEgp,
                                            estimatedPayoutEgp = estimate.estimatedScrapPayoutEgp,
                                        ),
                                    )
                                    pieceTitleText = ""
                                }
                            },
                            enabled = estimate.netGoldWeightGrams > 0.0,
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("scrap_add_to_lot_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppColors.Ink,
                                contentColor = AppColors.BrassLight,
                            ),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("أضف", style = AppText.body.copy(color = AppColors.BrassLight, fontWeight = FontWeight.Bold))
                        }
                    }

                    if (scrapLot.isNotEmpty()) {
                        scrapLot.forEachIndexed { index, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White)
                                    .border(1.dp, AppColors.Line, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = AppText.body.copy(fontWeight = FontWeight.Bold, fontSize = 12.5.sp),
                                    )
                                    Text(
                                        text = "${formatGrams3(item.netWeightGrams)} جم صافي · ذهب خالص ${formatGrams3(item.pure24kGrams)} جم",
                                        style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.sp),
                                    )
                                }
                                Text(
                                    text = "${formatCurrency(item.estimatedPayoutEgp)} ج.م",
                                    style = AppText.body.copy(fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = AppColors.Ink),
                                )
                                IconButton(
                                    onClick = { scrapLot.removeAt(index) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("scrap_lot_remove_$index"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "حذف القطعة",
                                        tint = AppColors.Alert,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = AppColors.Line)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "إجمالي السلة (${lotSummary.itemCount} قطع · ذهب خالص ${formatGrams3(lotSummary.totalPure24kGrams)} جم)",
                                    modifier = Modifier.testTag("scrap_lot_total_pure_grams"),
                                    style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.5.sp),
                                )
                                Text(
                                    text = "${formatCurrency(lotSummary.totalEstimatedPayoutEgp)} ج.م (≈ $${formatCurrency(lotSummary.totalEstimatedPayoutUsd)})",
                                    modifier = Modifier.testTag("scrap_lot_total_payout"),
                                    style = AppText.display.copy(fontSize = 16.sp, color = AppColors.Ink),
                                )
                            }
                            TextButton(
                                onClick = { scrapLot.clear() },
                                modifier = Modifier.testTag("scrap_lot_clear_button"),
                            ) {
                                Text(
                                    text = "مسح الكل",
                                    style = AppText.body.copy(color = AppColors.Alert, fontWeight = FontWeight.Bold, fontSize = 12.sp),
                                )
                            }
                        }
                    }
                }
            }

            if (onOpenSellGold != null) {
                Button(
                    onClick = onOpenSellGold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("scrap_sell_gold_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.Brass,
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(Icons.Outlined.Sell, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "قدّم هذا الذهب للبيع المباشر للمنصة",
                        style = AppText.body.copy(color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp),
                    )
                }
            }

            if (onOpenAiAdvisor != null) {
                OutlinedButton(
                    onClick = {
                        val prompt = "لدي ذهب كسر (${estimate.purityLabel}) بوزن صافي ${formatGrams3(estimate.netGoldWeightGrams)} جم (يعادل ${formatGrams3(estimate.pure24kGrams)} جم ذهب خالص 24K). قيمة الصهر الفورية ${formatCurrency(estimate.meltSpotValueEgp)} ج.م وصافي عرض التاجر بعد خصم ${estimate.dealerSpreadPercent}% هو ${formatCurrency(estimate.estimatedScrapPayoutEgp)} ج.م. هل الخصم عادل؟"
                        onOpenAiAdvisor(prompt)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("scrap_ask_ai_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = AppColors.Brass, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "تحقق مع مستشار Gemini من عدالة تسعير الكسر",
                        style = AppText.body.copy(color = AppColors.Ink, fontWeight = FontWeight.Bold, fontSize = 12.5.sp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PurityWeightCalculatorCard(
    prices: List<KaratPrice>,
    feedStatus: GoldFeedStatus,
    modifier: Modifier = Modifier,
) {
    var weightText by rememberSaveable { mutableStateOf("10") }
    var selectedUnitName by rememberSaveable { mutableStateOf(GoldWeightUnit.GRAMS.name) }
    var selectedPurityId by rememberSaveable { mutableStateOf(GoldPurityOption.KARAT_21.id) }
    var customFinenessText by rememberSaveable { mutableStateOf("750") }
    var targetPureGramsText by rememberSaveable { mutableStateOf("10") }

    val selectedUnit = GoldWeightUnit.entries.firstOrNull { it.name == selectedUnitName } ?: GoldWeightUnit.GRAMS
    val selectedPurity = GoldPurityOption.entries.firstOrNull { it.id == selectedPurityId } ?: GoldPurityOption.KARAT_21
    val usdToEgpRate = (feedStatus as? GoldFeedStatus.Live)?.usdToEgpRate
        ?: GoldScrapAndPurityEngine.DEFAULT_USD_TO_EGP

    val parsedWeight = GoldCurrencyConverter.normalizeNumericInput(weightText).toDoubleOrNull() ?: 0.0
    val parsedCustomFineness = GoldCurrencyConverter.normalizeNumericInput(customFinenessText).toDoubleOrNull() ?: 750.0
    val parsedTargetPure = GoldCurrencyConverter.normalizeNumericInput(targetPureGramsText).toDoubleOrNull() ?: 0.0

    val breakdown = remember(
        parsedWeight,
        selectedUnit,
        selectedPurity,
        parsedCustomFineness,
        prices,
        usdToEgpRate,
    ) {
        GoldScrapAndPurityEngine.analyzePurityAndWeights(
            inputWeight = parsedWeight,
            weightUnit = selectedUnit,
            purityOption = selectedPurity,
            customFinenessMillesimal = parsedCustomFineness,
            prices = prices,
            usdToEgpRate = usdToEgpRate,
        )
    }

    val requiredWeightForTarget = remember(parsedTargetPure, selectedPurity, parsedCustomFineness) {
        GoldScrapAndPurityEngine.requiredWeightForTargetPureGold(
            targetPureGoldGrams = parsedTargetPure,
            targetPurityOption = selectedPurity,
            customFinenessMillesimal = parsedCustomFineness,
        )
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("purity_weight_calculator_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, AppColors.Line),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(AppColors.Ink),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Balance,
                        contentDescription = "حاسبة النقاء والأوزان",
                        tint = AppColors.BrassLight,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "حاسبة النقاء وتحويل الأوزان",
                        style = AppText.display.copy(fontSize = 17.sp),
                    )
                    Text(
                        text = "تحليل الذهب الخالص والشوائب ومكافئ جميع الأعيرة فوراً",
                        style = AppText.body.copy(color = AppColors.Muted, fontSize = 12.sp),
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GoldPurityOption.entries.forEach { option ->
                    FilterChip(
                        selected = selectedPurity == option,
                        onClick = { selectedPurityId = option.id },
                        modifier = Modifier.testTag("purity_option_${option.id}"),
                        label = {
                            Text(
                                text = option.label,
                                style = AppText.body.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AppColors.Ink,
                            selectedLabelColor = AppColors.BrassLight,
                            containerColor = AppColors.Parchment,
                            labelColor = AppColors.Ink,
                        ),
                    )
                }
            }

            if (selectedPurity == GoldPurityOption.CUSTOM) {
                OutlinedTextField(
                    value = customFinenessText,
                    onValueChange = { input ->
                        if (GoldCurrencyConverter.isValidDecimalInput(input)) {
                            customFinenessText = input.take(6)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("purity_custom_fineness_input"),
                    label = { Text("العيار بالألف (‰)", style = AppText.body.copy(fontSize = 12.sp)) },
                    suffix = { Text("‰", style = AppText.body.copy(color = AppColors.Muted)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AppColors.Brass,
                        unfocusedBorderColor = AppColors.Line,
                    ),
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GoldWeightUnit.entries.forEach { unit ->
                    FilterChip(
                        selected = selectedUnit == unit,
                        onClick = { selectedUnitName = unit.name },
                        modifier = Modifier.testTag("purity_unit_${unit.name}"),
                        label = { Text(unit.arabicName, style = AppText.body.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AppColors.Brass,
                            selectedLabelColor = Color.White,
                            containerColor = AppColors.Parchment,
                            labelColor = AppColors.Ink,
                        ),
                    )
                }
            }

            OutlinedTextField(
                value = weightText,
                onValueChange = { input ->
                    if (GoldCurrencyConverter.isValidDecimalInput(input)) {
                        weightText = input.take(10)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("purity_weight_input"),
                label = { Text("أدخل الوزن (${selectedUnit.shortLabel})", style = AppText.body.copy(fontSize = 12.sp)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AppColors.Brass,
                    unfocusedBorderColor = AppColors.Line,
                ),
            )

            // Composition bar
            val pureFraction = breakdown.fineness.toFloat().coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppColors.Parchment)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "نسبة الذهب الخالص: ${String.format(Locale.US, "%.2f", breakdown.purityPercent)}% (${breakdown.millesimal}‰)",
                        modifier = Modifier.testTag("purity_percentage_label"),
                        style = AppText.body.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                    )
                    Text(
                        text = "≈ ${String.format(Locale.US, "%.2f", breakdown.equivalentKarat)}K",
                        style = AppText.body.copy(color = AppColors.Brass, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(AppColors.Line),
                ) {
                    if (pureFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(pureFraction)
                                .fillMaxHeight()
                                .background(AppColors.Brass),
                        )
                    }
                    val alloyFraction = (1f - pureFraction).coerceAtLeast(0f)
                    if (alloyFraction > 0.001f) {
                        Box(
                            modifier = Modifier
                                .weight(alloyFraction)
                                .fillMaxHeight()
                                .background(AppColors.Muted.copy(alpha = 0.35f)),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "ذهب صافي (Au): ${formatGrams3(breakdown.pureGold24kGrams)} جم",
                        modifier = Modifier.testTag("purity_pure_grams_text"),
                        style = AppText.body.copy(color = AppColors.Ink, fontWeight = FontWeight.Bold, fontSize = 11.5.sp),
                    )
                    Text(
                        text = "معادن السبيكة: ${formatGrams3(breakdown.alloyMetalsGrams)} جم",
                        modifier = Modifier.testTag("purity_alloy_grams_text"),
                        style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.5.sp),
                    )
                }
            }

            // Equivalent Karat Weights Matrix
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("purity_equivalence_panel"),
                shape = RoundedCornerShape(14.dp),
                color = AppColors.Ink,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "القيمة الفورية للمعدن",
                            style = AppText.body.copy(color = AppColors.BrassLight, fontSize = 12.sp),
                        )
                        Text(
                            text = "${formatCurrency(breakdown.spotValueEgp)} ج.م · $${formatCurrency(breakdown.spotValueUsd)}",
                            modifier = Modifier.testTag("purity_spot_value_text"),
                            style = AppText.body.copy(color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp),
                        )
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                    Text(
                        text = "الوزن المكافئ بنفس كمية الذهب الخالص (${breakdown.pureGold24kMilligrams} مجم Au):",
                        style = AppText.body.copy(color = AppColors.BrassLight, fontSize = 11.5.sp),
                    )
                    ScrapMetricRow(
                        label = "مكافئ عيار 24 (999.9‰)",
                        value = "${formatGrams3(breakdown.equivalentWeight24kGrams)} جم (${String.format(Locale.US, "%.4f", breakdown.pureGoldTroyOunces)} oz)",
                        valueTag = "purity_equiv_24k",
                    )
                    ScrapMetricRow(
                        label = "مكافئ عيار 22 (916.7‰)",
                        value = "${formatGrams3(breakdown.equivalentWeight22kGrams)} جم",
                        valueTag = "purity_equiv_22k",
                    )
                    ScrapMetricRow(
                        label = "مكافئ عيار 21 (875.0‰)",
                        value = "${formatGrams3(breakdown.equivalentWeight21kGrams)} جم",
                        valueTag = "purity_equiv_21k",
                    )
                    ScrapMetricRow(
                        label = "مكافئ عيار 18 (750.0‰)",
                        value = "${formatGrams3(breakdown.equivalentWeight18kGrams)} جم",
                        valueTag = "purity_equiv_18k",
                    )
                    ScrapMetricRow(
                        label = "مكافئ عيار 14 (583.3‰)",
                        value = "${formatGrams3(breakdown.equivalentWeight14kGrams)} جم",
                        valueTag = "purity_equiv_14k",
                    )
                }
            }

            // Reverse Target Pure Gold calculator
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = AppColors.Parchment,
                border = BorderStroke(1.dp, AppColors.Line),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "حاسبة الهدف العكسي (كم أحتاج للحصول على ذهب خالص؟)",
                        style = AppText.display.copy(fontSize = 13.5.sp),
                    )
                    OutlinedTextField(
                        value = targetPureGramsText,
                        onValueChange = { input ->
                            if (GoldCurrencyConverter.isValidDecimalInput(input)) {
                                targetPureGramsText = input.take(10)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("purity_target_pure_input"),
                        label = { Text("الهدف المطلوب من الذهب الخالص 24K (جم)", style = AppText.body.copy(fontSize = 11.5.sp)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AppColors.Brass,
                            unfocusedBorderColor = AppColors.Line,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                        ),
                    )
                    val targetPurityTitle = GoldScrapAndPurityEngine.purityDisplayLabel(selectedPurity, parsedCustomFineness)
                    Text(
                        text = "للحصول على ${formatGrams3(parsedTargetPure)} جم ذهب خالص تحتاج ${formatGrams3(requiredWeightForTarget)} جم من $targetPurityTitle",
                        modifier = Modifier.testTag("purity_target_required_weight"),
                        style = AppText.body.copy(color = AppColors.Ink, fontWeight = FontWeight.Bold, fontSize = 12.sp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ScrapMetricRow(
    label: String,
    value: String,
    valueTag: String,
    valueColor: Color = Color.White,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = AppText.body.copy(color = Color.White.copy(alpha = 0.78f), fontSize = 11.5.sp),
        )
        Text(
            text = value,
            modifier = Modifier.testTag(valueTag),
            style = AppText.body.copy(color = valueColor, fontWeight = FontWeight.Bold, fontSize = 12.sp),
        )
    }
}

private fun formatGrams3(grams: Double): String {
    val safe = if (grams.isFinite() && grams >= 0.0) grams else 0.0
    return if (safe % 1.0 == 0.0) {
        String.format(Locale.US, "%.2f", safe)
    } else {
        String.format(Locale.US, "%.3f", safe).trimEnd('0').let {
            if (it.endsWith('.')) "${it}00" else it
        }
    }
}
