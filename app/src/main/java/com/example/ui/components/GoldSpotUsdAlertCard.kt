package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GoldSpotUsdAlertRule
import com.example.model.GoldSpotUsdEvaluator
import com.example.ui.theme.AppColors
import com.example.ui.theme.AppText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoldSpotUsdAlertCard(
    rule: GoldSpotUsdAlertRule,
    liveSpotUsdPerOz: Double?,
    backgroundMonitorEnabled: Boolean,
    lastBackgroundCheckAtMs: Long?,
    lastBackgroundCheckStatus: String?,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onSaveSpotAlert: (
        enabled: Boolean,
        isAbove: Boolean,
        targetUsdText: String,
        repeatAfterRearm: Boolean,
    ) -> Unit,
    onRearmSpotAlert: () -> Unit,
    onToggleBackgroundMonitor: (Boolean) -> Unit,
    onTestSpotNotification: (thresholdUsd: Double, isAbove: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var enabled by remember(rule.enabled) { mutableStateOf(rule.enabled) }
    var isAbove by remember(rule.isAbove) { mutableStateOf(rule.isAbove) }
    var repeatAfterRearm by remember(rule.repeatAfterRearm) { mutableStateOf(rule.repeatAfterRearm) }
    var targetText by remember(rule.targetUsdPerOz) {
        mutableStateOf(formatSpotUsdInput(rule.targetUsdPerOz))
    }
    var targetError by remember { mutableStateOf<String?>(null) }

    val cardShape = RoundedCornerShape(16.dp)
    val baseSpot = liveSpotUsdPerOz?.takeIf { it > 0.0 }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(Color.White)
            .border(1.dp, AppColors.Line, cardShape)
            .padding(16.dp)
            .testTag("gold_spot_usd_alert_card"),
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
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppColors.Ink),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Public,
                        contentDescription = "تنبيه أونصة الذهب الفوري",
                        tint = AppColors.BrassLight,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "تنبيه السعر العالمي الفوري (XAU/USD)",
                        style = AppText.display.copy(fontSize = 15.sp),
                    )
                    Text(
                        text = if (baseSpot != null) {
                            "السعر الفوري للأونصة: $${formatCurrency(baseSpot, 2)} / oz"
                        } else {
                            "اربط إشعاراً بسعر الأونصة العالمية بالدولار"
                        },
                        style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.5.sp),
                        modifier = Modifier.testTag("spot_usd_live_price_label"),
                    )
                }
            }
            Switch(
                checked = enabled,
                onCheckedChange = { checked ->
                    enabled = checked
                    if (checked) {
                        onRequestNotificationPermission()
                        val err = GoldSpotUsdEvaluator.validateTargetInput(targetText)
                        if (err != null && baseSpot != null) {
                            targetText = formatSpotUsdInput(
                                if (isAbove) baseSpot * 1.01 else baseSpot * 0.99,
                            )
                            targetError = null
                        }
                    }
                    if (GoldSpotUsdEvaluator.validateTargetInput(targetText) == null || !checked) {
                        onSaveSpotAlert(checked, isAbove, targetText, repeatAfterRearm)
                    }
                },
                modifier = Modifier.testTag("spot_usd_alert_enable_switch"),
                colors = SwitchDefaults.colors(checkedTrackColor = AppColors.Brass),
            )
        }

        if (rule.enabled && rule.wasTriggered) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppColors.Alert.copy(alpha = 0.10f))
                    .border(1.dp, AppColors.Alert.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("spot_usd_triggered_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsActive,
                    contentDescription = null,
                    tint = AppColors.Alert,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    val lastPrice = rule.lastTriggeredUsdPerOz ?: baseSpot ?: rule.targetUsdPerOz
                    Text(
                        text = "تحقق حد الأونصة الفوري عند $${formatCurrency(lastPrice, 2)}",
                        style = AppText.body.copy(
                            color = AppColors.Alert,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Text(
                        text = "الحد المضبوط: ${if (rule.isAbove) "≥" else "≤"} $${formatCurrency(rule.targetUsdPerOz, 2)}/أونصة",
                        style = AppText.body.copy(color = AppColors.Ink, fontSize = 11.sp),
                    )
                }
                OutlinedButton(
                    onClick = onRearmSpotAlert,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("spot_usd_rearm_button"),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Replay,
                        contentDescription = "إعادة تسليح التنبيه",
                        tint = AppColors.Ink,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "تسليح",
                        style = AppText.body.copy(
                            color = AppColors.Ink,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }

        if (enabled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = isAbove,
                    onClick = { isAbove = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("spot_usd_direction_above"),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.TrendingUp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = {
                        Text(
                            text = "صعود ≥ ($/oz)",
                            style = AppText.body.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AppColors.Ink,
                        selectedLabelColor = AppColors.BrassLight,
                        selectedLeadingIconColor = AppColors.BrassLight,
                        containerColor = AppColors.ParchmentDeep,
                        labelColor = AppColors.Ink,
                    ),
                )
                FilterChip(
                    selected = !isAbove,
                    onClick = { isAbove = false },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("spot_usd_direction_below"),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.TrendingDown,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = {
                        Text(
                            text = "هبوط ≤ ($/oz)",
                            style = AppText.body.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AppColors.Ink,
                        selectedLabelColor = AppColors.BrassLight,
                        selectedLeadingIconColor = AppColors.BrassLight,
                        containerColor = AppColors.ParchmentDeep,
                        labelColor = AppColors.Ink,
                    ),
                )
            }

            OutlinedTextField(
                value = targetText,
                onValueChange = { raw ->
                    targetText = filterDecimalUsdInput(raw)
                    targetError = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("spot_usd_target_input"),
                label = { Text("السعر المستهدف للأونصة ($/oz)") },
                singleLine = true,
                isError = targetError != null,
                supportingText = targetError?.let { err ->
                    {
                        Text(
                            text = err,
                            modifier = Modifier.testTag("spot_usd_target_error"),
                            style = AppText.body.copy(color = AppColors.Alert, fontSize = 11.sp),
                        )
                    }
                },
                suffix = {
                    Text(
                        text = "$/oz",
                        style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.5.sp),
                    )
                },
                textStyle = AppText.body.copy(textAlign = TextAlign.Center, fontWeight = FontWeight.Bold),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AppColors.Brass,
                    unfocusedBorderColor = AppColors.Line,
                ),
            )

            val referenceSpot = baseSpot ?: rule.targetUsdPerOz
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    -0.02 to "-2%",
                    -0.01 to "-1%",
                    0.01 to "+1%",
                    0.02 to "+2%",
                ).forEach { (delta, label) ->
                    val candidate = referenceSpot * (1.0 + delta)
                    FilterChip(
                        selected = false,
                        onClick = {
                            isAbove = delta > 0
                            targetText = formatSpotUsdInput(candidate)
                            targetError = null
                        },
                        modifier = Modifier.testTag("spot_usd_preset_${label.replace("%", "pct")}"),
                        label = {
                            Text(
                                text = "$label ($${formatCurrency(candidate, 0)})",
                                style = AppText.body.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                            )
                        },
                    )
                }
            }

            val parsedTargetPreview = targetText.toDoubleOrNull() ?: rule.targetUsdPerOz
            Text(
                text = GoldSpotUsdEvaluator.formatArabicDistanceSummary(
                    isAbove = isAbove,
                    currentUsdPerOz = baseSpot,
                    targetUsdPerOz = parsedTargetPreview,
                ),
                style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.5.sp),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "إعادة تسليح تلقائي بعد ارتداد السعر",
                    style = AppText.body.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = repeatAfterRearm,
                    onCheckedChange = { repeatAfterRearm = it },
                    modifier = Modifier.testTag("spot_usd_repeat_switch"),
                    colors = SwitchDefaults.colors(checkedTrackColor = AppColors.Brass),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        val err = GoldSpotUsdEvaluator.validateTargetInput(targetText)
                        if (err != null) {
                            targetError = err
                            return@Button
                        }
                        targetError = null
                        onRequestNotificationPermission()
                        onSaveSpotAlert(true, isAbove, targetText, repeatAfterRearm)
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .testTag("spot_usd_save_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.Brass,
                        contentColor = Color.White,
                    ),
                ) {
                    Text(
                        text = "حفظ حد الأونصة",
                        style = AppText.body.copy(color = Color.White, fontWeight = FontWeight.Bold),
                    )
                }

                OutlinedButton(
                    onClick = {
                        if (!hasNotificationPermission) {
                            onRequestNotificationPermission()
                        } else {
                            val threshold = targetText.toDoubleOrNull() ?: rule.targetUsdPerOz
                            onTestSpotNotification(threshold, isAbove)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("spot_usd_test_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = if (hasNotificationPermission) {
                            Icons.Outlined.NotificationsActive
                        } else {
                            Icons.Outlined.NotificationsOff
                        },
                        contentDescription = null,
                        tint = AppColors.Brass,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "اختبار",
                        style = AppText.body.copy(color = AppColors.Ink, fontWeight = FontWeight.Bold),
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = "المراقبة الدورية في الخلفية",
                    tint = AppColors.Brass,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "المراقبة التلقائية في الخلفية (كل 15 دقيقة)",
                        style = AppText.body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                    )
                    val bgText = when {
                        !backgroundMonitorEnabled -> "متوقفة — تفعّل التنبيه الفوري أثناء فتح التطبيق فقط"
                        !lastBackgroundCheckStatus.isNullOrBlank() -> lastBackgroundCheckStatus
                        lastBackgroundCheckAtMs != null -> {
                            val t = SimpleDateFormat("h:mm a", Locale.forLanguageTag("ar"))
                                .format(Date(lastBackgroundCheckAtMs))
                            "آخر فحص مجدول في الخلفية: $t"
                        }
                        else -> "مجدولة تلقائياً لفحص الأونصة والعيارات وإرسال الإشعار"
                    }
                    Text(
                        text = bgText,
                        style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.sp),
                        modifier = Modifier.testTag("spot_background_status_text"),
                    )
                }
            }
            Switch(
                checked = backgroundMonitorEnabled,
                onCheckedChange = onToggleBackgroundMonitor,
                modifier = Modifier.testTag("spot_background_monitor_switch"),
                colors = SwitchDefaults.colors(checkedTrackColor = AppColors.Trust),
            )
        }
    }
}

private fun filterDecimalUsdInput(raw: String): String {
    val sb = StringBuilder()
    var hasDot = false
    for (ch in raw) {
        when {
            ch.isDigit() -> sb.append(ch)
            ch == '.' && !hasDot -> {
                sb.append('.')
                hasDot = true
            }
        }
    }
    return sb.toString().take(8)
}

private fun formatSpotUsdInput(value: Double): String {
    if (!value.isFinite() || value <= 0.0) return "2750"
    val roundedTwo = kotlin.math.round(value * 100.0) / 100.0
    return if (roundedTwo % 1.0 == 0.0) {
        roundedTwo.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", roundedTwo)
    }
}
