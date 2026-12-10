package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAlert
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AlertTradeIntent
import com.example.model.PreciousMetal
import com.example.model.PreciousMetalQuote
import com.example.model.PriceAlertEvaluator
import com.example.model.PriceAlertRule
import com.example.model.TriggeredPriceAlertLog
import com.example.ui.state.KingGoldUiState
import com.example.ui.theme.AppColors
import com.example.ui.theme.AppText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val NON_GOLD_METALS = listOf(
    PreciousMetal.SILVER,
    PreciousMetal.PLATINUM,
    PreciousMetal.PALLADIUM,
)

@Composable
fun PreciousMetalsBoardCard(
    quotes: Map<PreciousMetal, PreciousMetalQuote>,
    goldFeedStatus: GoldFeedStatus,
    isMonitoringActive: Boolean,
    lastMonitorTickAtMs: Long?,
    onRefresh: (() -> Unit)?,
    onQuickSelectMetal: (PreciousMetal) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(16.dp)
    val pulseTransition = rememberInfiniteTransition(label = "metals_pulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "metals_dot_alpha",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(AppColors.Ink)
            .padding(16.dp)
            .testTag("precious_metals_board_card"),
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
                        .size(8.dp)
                        .alpha(if (isMonitoringActive || goldFeedStatus is GoldFeedStatus.Live) dotAlpha else 1f)
                        .clip(CircleShape)
                        .background(
                            if (goldFeedStatus is GoldFeedStatus.OfflineFallback) AppColors.Brass else AppColors.LiveDot,
                        ),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "المعادن الثمينة المباشرة (XAG · XPT · XPD)",
                        style = AppText.display.copy(color = Color.White, fontSize = 15.sp),
                    )
                    val tickText = lastMonitorTickAtMs?.let { ts ->
                        "آخر فحص: ${formatClockTime(ts)}"
                    } ?: when (goldFeedStatus) {
                        is GoldFeedStatus.Live -> "مرتبط بسعر الصرف (${formatCurrency(goldFeedStatus.usdToEgpRate, 2)} ج.م/$)"
                        is GoldFeedStatus.Loading -> "جاري الاتصال ببورصة المعادن..."
                        is GoldFeedStatus.OfflineFallback -> "تعذّر الجلب المباشر — أعد المحاولة"
                    }
                    Text(
                        text = tickText,
                        style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.sp),
                    )
                }
            }
            if (onRefresh != null) {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("precious_metals_refresh_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "تحديث أسعار المعادن الثمينة",
                        tint = AppColors.BrassLight,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NON_GOLD_METALS.forEach { metal ->
                val quote = quotes[metal]
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppColors.InkSoft)
                        .border(1.dp, AppColors.Brass.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                        .padding(10.dp)
                        .testTag("metal_quote_tile_${metal.name}"),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = metal.shortLabel,
                        style = AppText.body.copy(
                            color = AppColors.BrassLight,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    if (quote != null && quote.pricePerGramEgp > 0.0) {
                        Text(
                            text = "${formatMetalPriceValue(quote.pricePerGramEgp)} ج.م/جم",
                            style = AppText.display.copy(color = Color.White, fontSize = 14.sp),
                        )
                        Text(
                            text = "$${formatCurrency(quote.pricePerOunceUsd, 2)}/oz",
                            style = AppText.body.copy(color = AppColors.LiveGainDark, fontSize = 10.5.sp),
                        )
                    } else {
                        Text(
                            text = if (goldFeedStatus is GoldFeedStatus.Loading) "جاري الجلب..." else "غير متاح",
                            style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.5.sp),
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(AppColors.Brass.copy(alpha = 0.22f))
                            .clickable { onQuickSelectMetal(metal) }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("quick_alert_metal_${metal.name}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "ضبط تنبيه",
                            style = AppText.body.copy(
                                color = AppColors.BrassLight,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TargetBuySellAlertsSection(
    uiState: KingGoldUiState,
    selectedMetal: PreciousMetal,
    onSelectMetal: (PreciousMetal) -> Unit,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onCreateAlert: (
        metal: PreciousMetal,
        intent: AlertTradeIntent,
        targetPriceText: String,
        repeatAfterRearm: Boolean,
        note: String,
        onSuccess: () -> Unit,
    ) -> Unit,
    onToggleAlert: (rule: PriceAlertRule, enabled: Boolean) -> Unit,
    onRearmAlert: (rule: PriceAlertRule) -> Unit,
    onDeleteAlert: (ruleId: String) -> Unit,
    onCheckNow: () -> Unit,
    onTestAlertNotification: (rule: PriceAlertRule) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isComposerExpanded by rememberSaveable { mutableStateOf(true) }
    var selectedIntent by rememberSaveable { mutableStateOf(AlertTradeIntent.BUY_TARGET) }
    var targetPriceText by rememberSaveable { mutableStateOf("") }
    var noteText by rememberSaveable { mutableStateOf("") }
    var repeatAfterRearm by rememberSaveable { mutableStateOf(true) }
    var targetError by remember { mutableStateOf<String?>(null) }

    val cardShape = RoundedCornerShape(16.dp)
    val currentLivePrice = uiState.metalPrice(selectedMetal)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(AppColors.CardWhite)
            .border(1.dp, AppColors.Line, cardShape)
            .padding(16.dp)
            .testTag("target_buy_sell_alerts_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "منبهات الشراء والبيع المستهدفة",
                    style = AppText.display.copy(fontSize = 16.sp),
                )
                Text(
                    text = "${uiState.activePriceAlertCount} تنبيه نشط · إجمالي ${uiState.priceAlerts.size} تنبيه محفوظ",
                    style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.5.sp),
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (uiState.isRealTimeMonitoringActive) AppColors.TrustSoft else AppColors.ParchmentDeep)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("realtime_monitor_status_pill"),
            ) {
                Text(
                    text = if (uiState.isRealTimeMonitoringActive) "مراقبة فورية 45ث" else "مراقبة فورية",
                    style = AppText.body.copy(
                        color = if (uiState.isRealTimeMonitoringActive) AppColors.Trust else AppColors.Ink,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onCheckNow,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("alerts_check_now_button"),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = null,
                    tint = AppColors.Brass,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "فحص الأسعار الآن",
                    style = AppText.body.copy(color = AppColors.Ink, fontWeight = FontWeight.Bold, fontSize = 12.sp),
                )
            }

            Button(
                onClick = { isComposerExpanded = !isComposerExpanded },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("add_price_alert_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppColors.Ink,
                    contentColor = AppColors.BrassLight,
                ),
            ) {
                Icon(
                    imageVector = Icons.Outlined.AddAlert,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isComposerExpanded) "إخفاء النموذج" else "تنبيه شراء/بيع جديد",
                    style = AppText.body.copy(
                        color = AppColors.BrassLight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    ),
                )
            }
        }

        if (!hasNotificationPermission) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppColors.AlertSoft)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsOff,
                    contentDescription = null,
                    tint = AppColors.Alert,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "فعّل إذن الإشعارات لاستلام تنبيهات الشراء والبيع لحظياً",
                    modifier = Modifier.weight(1f),
                    style = AppText.body.copy(color = AppColors.Alert, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                )
                OutlinedButton(
                    onClick = onRequestNotificationPermission,
                    modifier = Modifier.testTag("multi_alerts_permission_button"),
                ) {
                    Text(
                        text = "السماح",
                        style = AppText.body.copy(color = AppColors.Alert, fontWeight = FontWeight.Bold, fontSize = 11.sp),
                    )
                }
            }
        }

        AnimatedVisibility(visible = isComposerExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(AppColors.Parchment)
                    .border(1.dp, AppColors.Line, RoundedCornerShape(14.dp))
                    .padding(14.dp)
                    .testTag("price_alert_composer_card"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "1. اختر المعدن أو العيار",
                    style = AppText.body.copy(fontWeight = FontWeight.Bold, fontSize = 12.5.sp),
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PreciousMetal.entries.forEach { metal ->
                        FilterChip(
                            selected = selectedMetal == metal,
                            onClick = {
                                onSelectMetal(metal)
                                targetError = null
                            },
                            modifier = Modifier.testTag("alert_metal_chip_${metal.name}"),
                            label = {
                                Text(
                                    text = metal.shortLabel,
                                    style = AppText.body.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AppColors.Ink,
                                selectedLabelColor = AppColors.BrassLight,
                                containerColor = AppColors.CardWhite,
                                labelColor = AppColors.Ink,
                            ),
                        )
                    }
                }

                Text(
                    text = if (currentLivePrice > 0.0) {
                        "السعر الحالي لـ ${selectedMetal.arabicName}: ${formatMetalPriceValue(currentLivePrice)} ${selectedMetal.unitLabel}"
                    } else {
                        "لا يتوفر سعر لحظي حالياً لـ ${selectedMetal.arabicName} — أدخل السعر المستهدف يدوياً"
                    },
                    modifier = Modifier.testTag("composer_live_price_ref"),
                    style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.5.sp),
                )

                Text(
                    text = "2. نوع التنبيه المستهدف",
                    style = AppText.body.copy(fontWeight = FontWeight.Bold, fontSize = 12.5.sp),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AlertTradeIntent.entries.forEach { intent ->
                        val isSelected = selectedIntent == intent
                        val bgColor = when {
                            isSelected && intent == AlertTradeIntent.BUY_TARGET -> AppColors.TrustSoft
                            isSelected && intent == AlertTradeIntent.SELL_TARGET -> AppColors.BrassLight.copy(alpha = 0.25f)
                            else -> AppColors.CardWhite
                        }
                        val borderColor = when {
                            isSelected && intent == AlertTradeIntent.BUY_TARGET -> AppColors.Trust
                            isSelected && intent == AlertTradeIntent.SELL_TARGET -> AppColors.Seal
                            else -> AppColors.Line
                        }
                        val contentColor = when {
                            isSelected && intent == AlertTradeIntent.BUY_TARGET -> AppColors.Trust
                            isSelected && intent == AlertTradeIntent.SELL_TARGET -> AppColors.Seal
                            else -> AppColors.Ink
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(bgColor)
                                .border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
                                .clickable { selectedIntent = intent }
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .testTag("alert_intent_${intent.name}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = if (intent == AlertTradeIntent.BUY_TARGET) {
                                    Icons.Outlined.TrendingDown
                                } else {
                                    Icons.Outlined.TrendingUp
                                },
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${intent.arabicLabel} (${intent.operatorSymbol})",
                                style = AppText.body.copy(
                                    color = contentColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                ),
                            )
                        }
                    }
                }

                if (currentLivePrice > 0.0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val offsets = listOf(
                            "-3%" to 0.97,
                            "-1%" to 0.99,
                            "+1%" to 1.01,
                            "+3%" to 1.03,
                        )
                        offsets.forEach { (label, factor) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AppColors.CardWhite)
                                    .border(1.dp, AppColors.Line, RoundedCornerShape(8.dp))
                                    .clickable {
                                        val suggested = currentLivePrice * factor
                                        targetPriceText = if (suggested < 500.0) {
                                            String.format(Locale.US, "%.2f", suggested)
                                        } else {
                                            suggested.toInt().toString()
                                        }
                                        selectedIntent = if (factor < 1.0) {
                                            AlertTradeIntent.BUY_TARGET
                                        } else {
                                            AlertTradeIntent.SELL_TARGET
                                        }
                                        targetError = null
                                    }
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = AppText.body.copy(
                                        color = AppColors.Ink,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = targetPriceText,
                    onValueChange = { raw ->
                        targetPriceText = sanitizeDecimalInput(raw)
                        targetError = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("multi_alert_target_input"),
                    label = {
                        Text(
                            text = "السعر المستهدف (${selectedMetal.unitLabel})",
                            style = AppText.body.copy(fontSize = 12.sp),
                        )
                    },
                    placeholder = {
                        val hint = if (selectedMetal == PreciousMetal.SILVER) "مثال: 54.50" else "مثال: 6150"
                        Text(text = hint, style = AppText.body.copy(color = AppColors.Muted))
                    },
                    singleLine = true,
                    isError = targetError != null,
                    supportingText = targetError?.let { err ->
                        {
                            Text(
                                text = err,
                                modifier = Modifier.testTag("multi_alert_target_error"),
                                style = AppText.body.copy(color = AppColors.Alert, fontSize = 11.sp),
                            )
                        }
                    },
                    suffix = {
                        Text(
                            text = "ج.م",
                            style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.5.sp),
                        )
                    },
                    textStyle = AppText.body.copy(fontWeight = FontWeight.Bold, textAlign = TextAlign.Start),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AppColors.Brass,
                        unfocusedBorderColor = AppColors.Line,
                        focusedContainerColor = AppColors.CardWhite,
                        unfocusedContainerColor = AppColors.CardWhite,
                    ),
                )

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it.take(PriceAlertEvaluator.MAX_NOTE_LENGTH) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("multi_alert_note_input"),
                    label = {
                        Text(
                            text = "ملاحظة (اختياري)",
                            style = AppText.body.copy(fontSize = 12.sp),
                        )
                    },
                    placeholder = {
                        Text(text = "مثلاً: هدف شراء سبيكة 10 جرام", style = AppText.body.copy(color = AppColors.Muted))
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AppColors.Brass,
                        unfocusedBorderColor = AppColors.Line,
                        focusedContainerColor = AppColors.CardWhite,
                        unfocusedContainerColor = AppColors.CardWhite,
                    ),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "إعادة تسليح تلقائياً بعد ارتداد السعر",
                        style = AppText.body.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = repeatAfterRearm,
                        onCheckedChange = { repeatAfterRearm = it },
                        modifier = Modifier.testTag("multi_alert_repeat_switch"),
                        colors = SwitchDefaults.colors(checkedTrackColor = AppColors.Brass),
                    )
                }

                Button(
                    onClick = {
                        val validationErr = PriceAlertEvaluator.validateRuleInput(targetPriceText, noteText)
                        if (validationErr != null) {
                            targetError = validationErr
                            return@Button
                        }
                        targetError = null
                        onRequestNotificationPermission()
                        onCreateAlert(
                            selectedMetal,
                            selectedIntent,
                            targetPriceText,
                            repeatAfterRearm,
                            noteText,
                        ) {
                            targetPriceText = ""
                            noteText = ""
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("confirm_add_price_alert_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedIntent == AlertTradeIntent.BUY_TARGET) AppColors.Trust else AppColors.Brass,
                        contentColor = Color.White,
                    ),
                ) {
                    Text(
                        text = "تفعيل تنبيه ${selectedIntent.arabicLabel}",
                        style = AppText.body.copy(color = Color.White, fontWeight = FontWeight.Bold),
                    )
                }
            }
        }

        if (uiState.priceAlerts.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppColors.Parchment)
                    .padding(16.dp)
                    .testTag("price_alerts_empty_state"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "لا توجد تنبيهات شراء أو بيع نشطة حالياً",
                    style = AppText.body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                )
                Text(
                    text = "أضف هدفاً سعرياً للذهب أو الفضة أو البلاتين أو البلاديوم وسنرسل لك إشعاراً فورياً عند الوصول إليه.",
                    style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.5.sp),
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                uiState.priceAlerts.forEach { rule ->
                    val liveMetalPrice = uiState.metalPrice(rule.metal)
                    PriceAlertRuleItemCard(
                        rule = rule,
                        currentMarketPriceEgp = liveMetalPrice,
                        onToggle = { enabled -> onToggleAlert(rule, enabled) },
                        onRearm = { onRearmAlert(rule) },
                        onDelete = { onDeleteAlert(rule.id) },
                        onTest = { onTestAlertNotification(rule) },
                    )
                }
            }
        }

        if (uiState.triggeredAlertHistory.isNotEmpty()) {
            HorizontalDivider(color = AppColors.Line)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("triggered_alerts_history_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "سجل التنبيهات المتحققة (${uiState.triggeredAlertHistory.size})",
                    style = AppText.display.copy(fontSize = 14.sp),
                )
                uiState.triggeredAlertHistory.take(6).forEach { log ->
                    val isBuy = log.intent == AlertTradeIntent.BUY_TARGET
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AppColors.Parchment)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${log.metal.arabicName} · ${log.intent.arabicLabel}",
                                style = AppText.body.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (isBuy) AppColors.Trust else AppColors.Seal,
                                ),
                            )
                            Text(
                                text = "السعر الفعلي: ${formatMetalPriceValue(log.triggeredPriceEgp)} ج.م (الهدف ${formatMetalPriceValue(log.targetPriceEgp)})",
                                style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.sp),
                            )
                        }
                        Text(
                            text = formatClockTime(log.triggeredAtMs),
                            style = AppText.body.copy(color = AppColors.Muted, fontSize = 10.5.sp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceAlertRuleItemCard(
    rule: PriceAlertRule,
    currentMarketPriceEgp: Double,
    onToggle: (Boolean) -> Unit,
    onRearm: () -> Unit,
    onDelete: () -> Unit,
    onTest: () -> Unit,
) {
    val isBuy = rule.intent == AlertTradeIntent.BUY_TARGET
    val intentBg = if (isBuy) AppColors.TrustSoft else AppColors.BrassLight.copy(alpha = 0.24f)
    val intentFg = if (isBuy) AppColors.Trust else AppColors.Seal
    val itemShape = RoundedCornerShape(12.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(itemShape)
            .background(if (rule.wasTriggered) AppColors.AlertSoft.copy(alpha = 0.55f) else AppColors.Parchment)
            .border(
                width = 1.dp,
                color = if (rule.wasTriggered) AppColors.Alert.copy(alpha = 0.45f) else AppColors.Line,
                shape = itemShape,
            )
            .padding(12.dp)
            .testTag("price_alert_item_${rule.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(intentBg)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = rule.intent.shortBadge,
                        style = AppText.body.copy(color = intentFg, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    )
                }
                Column {
                    Text(
                        text = rule.metal.arabicName,
                        style = AppText.body.copy(fontWeight = FontWeight.Bold, fontSize = 13.5.sp),
                    )
                    Text(
                        text = "الهدف: ${formatMetalPriceValue(rule.targetPriceEgp)} ${rule.metal.unitLabel}",
                        style = AppText.display.copy(fontSize = 14.5.sp, color = AppColors.Ink),
                    )
                }
            }
            Switch(
                checked = rule.enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("toggle_price_alert_${rule.id}"),
                colors = SwitchDefaults.colors(checkedTrackColor = AppColors.Brass),
            )
        }

        val distanceSummary = PriceAlertEvaluator.formatArabicDistanceSummary(
            intent = rule.intent,
            currentPriceEgp = currentMarketPriceEgp,
            targetPriceEgp = rule.targetPriceEgp,
        )
        Text(
            text = if (currentMarketPriceEgp > 0.0) {
                "السوق الآن: ${formatMetalPriceValue(currentMarketPriceEgp)} ${rule.metal.unitLabel} · $distanceSummary"
            } else {
                distanceSummary
            },
            style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.5.sp),
        )

        if (rule.note.isNotBlank()) {
            Text(
                text = "ملاحظة: ${rule.note}",
                style = AppText.body.copy(color = AppColors.InkSoft, fontSize = 11.5.sp),
            )
        }

        if (rule.wasTriggered) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(AppColors.AlertSoft)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "تم الإشعار عند ${formatMetalPriceValue(rule.lastTriggeredPriceEgp ?: rule.targetPriceEgp)} ج.م",
                    style = AppText.body.copy(color = AppColors.Alert, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onRearm,
                    modifier = Modifier.testTag("rearm_price_alert_${rule.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Replay,
                        contentDescription = null,
                        tint = AppColors.Trust,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "إعادة تسليح",
                        style = AppText.body.copy(color = AppColors.Trust, fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onTest,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("test_price_alert_${rule.id}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsActive,
                    contentDescription = null,
                    tint = AppColors.Brass,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "اختبار الإشعار",
                    style = AppText.body.copy(color = AppColors.Ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                )
            }

            TextButton(
                onClick = onDelete,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("delete_price_alert_${rule.id}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "حذف التنبيه",
                    tint = AppColors.Alert,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "حذف",
                    style = AppText.body.copy(color = AppColors.Alert, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

private fun sanitizeDecimalInput(raw: String): String {
    val sb = StringBuilder()
    var hasDot = false
    for (ch in raw) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if (ch == '.' && !hasDot && sb.isNotEmpty()) {
            hasDot = true
            sb.append('.')
        }
        if (sb.length >= 10) break
    }
    return sb.toString()
}

private fun formatMetalPriceValue(value: Double): String {
    val decimals = if (value < 500.0) 2 else 0
    return formatCurrency(value, decimals = decimals)
}

private fun formatClockTime(timeMs: Long): String {
    val sdf = SimpleDateFormat("h:mm a", Locale.forLanguageTag("ar"))
    return sdf.format(Date(timeMs))
}
