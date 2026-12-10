package com.example.ui.screens.invest

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.runtime.rememberCoroutineScope
import com.example.data.InvestmentAccountingEngine
import com.example.data.OrderValidationResult
import com.example.model.HoldingSnapshot
import com.example.model.InvestmentAsset
import com.example.model.InvestmentOrder
import com.example.model.InvestmentOrderStatus
import com.example.model.OrderExecutionMode
import com.example.model.OrderInputMode
import com.example.model.OrderSide
import com.example.security.BiometricSecuritySettings
import com.example.security.BiometricVerificationResult
import com.example.ui.theme.AppText
import kotlinx.coroutines.launch

@Composable
fun TradeTicketScreen(
    asset: InvestmentAsset,
    initialSide: OrderSide,
    availableCashEgp: Double,
    holdingSnapshot: HoldingSnapshot?,
    biometricSettings: BiometricSecuritySettings? = null,
    onVerifyHighValueTrade: (suspend (OrderSide, Double, Boolean) -> BiometricVerificationResult)? = null,
    onBack: () -> Unit,
    onSubmitOrder: (OrderSide, OrderInputMode, OrderExecutionMode, Double) -> InvestmentOrder,
    onOpenOrderHistory: () -> Unit,
    initialInputMode: OrderInputMode = OrderInputMode.QUANTITY,
    initialRawInput: String = "5",
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val coroutineScope = rememberCoroutineScope()

    var side by rememberSaveable(asset.id, initialSide) { mutableStateOf(initialSide) }
    var inputMode by rememberSaveable(asset.id, initialSide, initialInputMode) { mutableStateOf(initialInputMode) }
    var executionMode by rememberSaveable { mutableStateOf(OrderExecutionMode.INSTANT_MARKET) }
    var rawInput by rememberSaveable(asset.id, initialSide, initialInputMode, initialRawInput) { mutableStateOf(initialRawInput) }
    var showReviewDialog by remember { mutableStateOf(false) }
    var isVerifyingTrade by remember { mutableStateOf(false) }
    var tradeBiometricError by remember { mutableStateOf<String?>(null) }
    var executedReceipt by remember { mutableStateOf<InvestmentOrder?>(null) }

    executedReceipt?.let { receipt ->
        OrderConfirmationReceiptScreen(
            order = receipt,
            onViewOrders = onOpenOrderHistory,
            onTradeAgain = { executedReceipt = null },
            onDone = onBack,
        )
        return
    }

    val numericValue = rawInput.replace(",", ".").toDoubleOrNull() ?: 0.0
    val breakdown = remember(asset, side, inputMode, numericValue) {
        InvestmentAccountingEngine.calculateOrderBreakdown(
            asset = asset,
            side = side,
            inputMode = inputMode,
            rawValue = numericValue,
        )
    }

    val ownedUnits = holdingSnapshot?.holding?.units ?: 0.0
    val validation = remember(availableCashEgp, ownedUnits, asset, side, inputMode, numericValue) {
        val tempAccount = com.example.model.InvestmentAccountData(
            virtualCashEgp = availableCashEgp,
            holdings = if (ownedUnits > 0.0) {
                listOf(com.example.model.Holding(asset.id, ownedUnits, holdingSnapshot?.holding?.averageCostEgp ?: asset.currentPriceEgp))
            } else {
                emptyList()
            },
        )
        InvestmentAccountingEngine.validateOrder(tempAccount, asset, side, inputMode, numericValue)
    }
    val requiresBiometricConfirmation = breakdown != null &&
        validation is OrderValidationResult.Valid &&
        biometricSettings?.requiresTradeBiometric(breakdown.netTotalEgp) == true &&
        onVerifyHighValueTrade != null

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(p.background)
            .testTag("invest_trade_ticket_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("invest_trade_back_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("رجوع", "Back"), tint = p.primaryText)
                }
                AssetBadgeAvatar(symbol = asset.symbol, colorHex = asset.badgeColorHex, size = 36.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "${tr("تداول", "Trade")} ${asset.symbol}",
                        style = AppText.display.copy(fontSize = 19.sp, color = p.primaryText),
                    )
                    Text(
                        text = "${tr("السعر التجريبي", "Simulated Price")}: ${formatEgp(asset.currentPriceEgp, isAr)}",
                        style = AppText.body.copy(fontSize = 12.sp, color = p.secondaryText),
                    )
                }
            }
        }

        item {
            PaperTradingStatusBanner()
        }

        // Buy vs Sell Toggle
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OrderSide.entries.forEach { s ->
                    val selected = side == s
                    val activeColor = if (s == OrderSide.BUY) p.gainText else p.lossText
                    FilterChip(
                        selected = selected,
                        onClick = { side = s },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("invest_trade_side_${s.name}"),
                        label = {
                            Text(
                                text = if (isAr) s.labelAr else s.labelEn,
                                style = AppText.body.copy(fontWeight = FontWeight.Bold),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = activeColor,
                            selectedLabelColor = Color.White,
                            containerColor = p.surface,
                            labelColor = p.primaryText,
                        ),
                    )
                }
            }
        }

        // Quantity vs Amount Mode + Input
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = p.surface),
                border = BorderStroke(1.dp, p.border),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = tr("طريقة إدخال الأمر", "Order Input Mode"),
                        style = AppText.body.copy(color = p.primaryText, fontWeight = FontWeight.Bold, fontSize = 13.sp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OrderInputMode.entries.forEach { mode ->
                            val selected = inputMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    inputMode = mode
                                    rawInput = if (mode == OrderInputMode.QUANTITY) "5" else "1000"
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("invest_trade_mode_${mode.name}"),
                                label = {
                                    Text(
                                        text = if (isAr) mode.labelAr else mode.labelEn,
                                        style = AppText.body.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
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

                    OutlinedTextField(
                        value = rawInput,
                        onValueChange = { rawInput = it.filter { ch -> ch.isDigit() || ch == '.' }.take(10) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("invest_trade_amount_input"),
                        label = {
                            Text(
                                text = if (inputMode == OrderInputMode.QUANTITY) {
                                    tr("عدد الأسهم / الوحدات", "Number of Shares / Units")
                                } else {
                                    tr("المبلغ المستهدف (ج.م)", "Target Amount (EGP)")
                                },
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = p.accentBrass,
                            unfocusedBorderColor = p.border,
                            focusedTextColor = p.primaryText,
                            unfocusedTextColor = p.primaryText,
                        ),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val presets = if (inputMode == OrderInputMode.QUANTITY) {
                            listOf("1", "5", "10", "25")
                        } else {
                            listOf("500", "1000", "5000", "10000")
                        }
                        presets.forEach { preset ->
                            OutlinedButton(
                                onClick = { rawInput = preset },
                                modifier = Modifier.weight(1f).testTag("invest_trade_preset_$preset"),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = preset,
                                    style = AppText.body.copy(color = p.primaryText, fontWeight = FontWeight.Bold, fontSize = 12.sp),
                                )
                            }
                        }
                    }

                    InfoPairRow(
                        label = tr("الرصيد النقدي المتاح", "Available Virtual Cash"),
                        value = formatEgp(availableCashEgp, isAr),
                    )
                    InfoPairRow(
                        label = tr("الوحدات المملوكة حالياً", "Owned Units"),
                        value = InvestmentAccountingEngine.formatUnits(ownedUnits),
                    )
                }
            }
        }

        // Execution Mode (Instant vs Pending Queue)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = p.surface),
                border = BorderStroke(1.dp, p.border),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = tr("نوع تنفيذ المحاكاة", "Simulated Execution Mode"),
                        style = AppText.body.copy(color = p.primaryText, fontWeight = FontWeight.Bold, fontSize = 13.sp),
                    )
                    OrderExecutionMode.entries.forEach { mode ->
                        val selected = executionMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { executionMode = mode },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("invest_exec_mode_${mode.name}"),
                            label = {
                                Text(
                                    text = if (isAr) mode.labelAr else mode.labelEn,
                                    style = AppText.body.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = p.heroContainer,
                                selectedLabelColor = Color.White,
                                containerColor = p.surfaceElevated,
                                labelColor = p.primaryText,
                            ),
                        )
                    }
                }
            }
        }

        // Automatic Calculation & Fee Breakdown
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invest_trade_breakdown_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = p.surface),
                border = BorderStroke(1.dp, p.border),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = tr("ملخص التكلفة والعمولات التقديرية", "Order Total & Estimated Fees"),
                        style = AppText.display.copy(fontSize = 15.sp, color = p.primaryText),
                    )
                    InfoPairRow(
                        label = tr("الكمية التقديرية", "Estimated Units"),
                        value = breakdown?.let { InvestmentAccountingEngine.formatUnits(it.units) } ?: "0",
                    )
                    InfoPairRow(
                        label = tr("إجمالي قيمة الأصول", "Subtotal"),
                        value = formatEgp(breakdown?.grossAmountEgp ?: 0.0, isAr),
                    )
                    InfoPairRow(
                        label = tr("عمولة الوساطة التقديرية (0.15%)", "Est. Brokerage Fee (0.15%)"),
                        value = formatEgp(breakdown?.brokerageFeeEgp ?: 0.0, isAr),
                    )
                    InfoPairRow(
                        label = tr("رسوم المقاصة والبورصة (0.05%)", "Clearing & Exchange Fee (0.05%)"),
                        value = formatEgp(breakdown?.clearingFeeEgp ?: 0.0, isAr),
                    )
                    HorizontalDivider(color = p.border)
                    InfoPairRow(
                        label = if (side == OrderSide.BUY) {
                            tr("الإجمالي المطلوب", "Total Debit")
                        } else {
                            tr("الصافي المستحق بعد الرسوم", "Net Proceeds")
                        },
                        value = formatEgp(breakdown?.netTotalEgp ?: 0.0, isAr),
                        valueColor = p.accentBrass,
                    )
                }
            }
        }

        if (validation is OrderValidationResult.Invalid) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.lossBackground)
                        .padding(12.dp)
                        .testTag("invest_trade_validation_error"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = p.lossText)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isAr) validation.reasonAr else validation.reasonEn,
                        style = AppText.body.copy(color = p.lossText, fontWeight = FontWeight.Bold, fontSize = 12.sp),
                    )
                }
            }
        }

        if (requiresBiometricConfirmation) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.accentBrassSoft)
                        .padding(12.dp)
                        .testTag("invest_trade_high_value_badge"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = p.accentBrass)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tr(
                            "صفقة عالية القيمة (≥ ${formatEgp(biometricSettings?.highValueThresholdEgp ?: 10_000.0, true)}) — تتطلب تأكيد البصمة أو Credential Manager قبل التنفيذ.",
                            "High-value trade (≥ ${formatEgp(biometricSettings?.highValueThresholdEgp ?: 10_000.0, false)}) — requires Fingerprint/Face or Credential Manager verification.",
                        ),
                        style = AppText.body.copy(color = p.primaryText, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp),
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        tradeBiometricError = null
                        showReviewDialog = true
                    },
                    enabled = validation is OrderValidationResult.Valid,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("invest_review_order_btn"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (side == OrderSide.BUY) p.gainText else p.lossText,
                        contentColor = Color.White,
                    ),
                ) {
                    Text(
                        text = tr("مراجعة الأمر قبل التأكيد", "Review Order"),
                        style = AppText.body.copy(color = Color.White, fontWeight = FontWeight.ExtraBold),
                    )
                }
            }

            if (validation is OrderValidationResult.Invalid && breakdown != null) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        executedReceipt = onSubmitOrder(side, inputMode, executionMode, numericValue)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("invest_submit_rejected_test_btn"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, p.lossText),
                ) {
                    Text(
                        text = tr("إرسال للتحقق من حالة الرفض (Rejected)", "Submit to View Rejection State"),
                        style = AppText.body.copy(color = p.lossText, fontWeight = FontWeight.Bold, fontSize = 12.sp),
                    )
                }
            }
        }
    }

    if (showReviewDialog && breakdown != null) {
        fun triggerBiometricVerification(useCredentialManager: Boolean) {
            val verifier = onVerifyHighValueTrade ?: return
            if (isVerifyingTrade) return
            tradeBiometricError = null
            isVerifyingTrade = true
            coroutineScope.launch {
                val result = verifier(side, breakdown.netTotalEgp, useCredentialManager)
                isVerifyingTrade = false
                when (result) {
                    is BiometricVerificationResult.Verified -> {
                        showReviewDialog = false
                        executedReceipt = onSubmitOrder(side, inputMode, executionMode, numericValue)
                    }
                    BiometricVerificationResult.Cancelled -> {
                        tradeBiometricError = if (isAr) {
                            "تم إلغاء التحقق الحيوي. لم يتم تنفيذ الصفقة."
                        } else {
                            "Biometric verification cancelled. Order was not submitted."
                        }
                    }
                    is BiometricVerificationResult.Error -> {
                        tradeBiometricError = if (isAr) result.messageAr else result.messageEn
                    }
                }
            }
        }

        AlertDialog(
            onDismissRequest = {
                if (!isVerifyingTrade) {
                    showReviewDialog = false
                    tradeBiometricError = null
                }
            },
            containerColor = p.surface,
            title = {
                Text(
                    text = tr("مراجعة وتأكيد الأمر التجريبي", "Review Paper Order"),
                    style = AppText.display.copy(fontSize = 18.sp, color = p.primaryText),
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfoPairRow(
                        label = tr("الأصل", "Asset"),
                        value = "${asset.symbol} · ${if (isAr) asset.nameAr else asset.nameEn}",
                    )
                    InfoPairRow(
                        label = tr("العملية", "Action"),
                        value = if (isAr) side.labelAr else side.labelEn,
                    )
                    InfoPairRow(
                        label = tr("الكمية", "Units"),
                        value = InvestmentAccountingEngine.formatUnits(breakdown.units),
                    )
                    InfoPairRow(
                        label = tr("إجمالي الرسوم", "Total Fees"),
                        value = formatEgp(breakdown.totalFeeEgp, isAr),
                    )
                    InfoPairRow(
                        label = tr("الصافي", "Net Total"),
                        value = formatEgp(breakdown.netTotalEgp, isAr),
                        valueColor = p.accentBrass,
                    )

                    if (requiresBiometricConfirmation) {
                        Surface(
                            modifier = Modifier.fillMaxWidth().testTag("invest_review_biometric_notice"),
                            shape = RoundedCornerShape(10.dp),
                            color = p.accentBrassSoft,
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = p.accentBrass, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = tr(
                                        "يتطلب تنفيذ هذه الصفقة التحقق بالبصمة / الوجه أو Credential Manager.",
                                        "High-value order: Fingerprint, Face Unlock, or Credential Manager required.",
                                    ),
                                    style = AppText.body.copy(color = p.primaryText, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                )
                            }
                        }

                        tradeBiometricError?.let { err ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().testTag("invest_trade_biometric_error"),
                                shape = RoundedCornerShape(10.dp),
                                color = p.lossBackground,
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = p.lossText, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = err,
                                        style = AppText.body.copy(color = p.lossText, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { triggerBiometricVerification(useCredentialManager = true) },
                            enabled = !isVerifyingTrade,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("invest_trade_cred_mgr_verify_btn"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, p.accentBrass),
                        ) {
                            Icon(Icons.Outlined.Key, contentDescription = null, tint = p.accentBrass, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tr("التحقق عبر Credential Manager", "Verify via Credential Manager"),
                                style = AppText.body.copy(color = p.accentBrass, fontWeight = FontWeight.Bold, fontSize = 12.sp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (requiresBiometricConfirmation) {
                            triggerBiometricVerification(useCredentialManager = false)
                        } else {
                            showReviewDialog = false
                            executedReceipt = onSubmitOrder(side, inputMode, executionMode, numericValue)
                        }
                    },
                    enabled = !isVerifyingTrade,
                    modifier = Modifier.testTag("invest_confirm_execute_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = p.accentBrass, contentColor = Color.White),
                ) {
                    if (isVerifyingTrade) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    } else if (requiresBiometricConfirmation) {
                        Icon(Icons.Outlined.Fingerprint, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = if (requiresBiometricConfirmation) {
                            tr("تأكيد بالبصمة والتنفيذ", "Verify & Execute")
                        } else {
                            tr("تأكيد التنفيذ", "Confirm Order")
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showReviewDialog = false
                        tradeBiometricError = null
                    },
                    enabled = !isVerifyingTrade,
                    modifier = Modifier.testTag("invest_cancel_review_btn"),
                ) {
                    Text(tr("تعديل", "Edit"), color = p.secondaryText)
                }
            },
        )
    }
}

@Composable
fun OrderConfirmationReceiptScreen(
    order: InvestmentOrder,
    onViewOrders: () -> Unit,
    onTradeAgain: () -> Unit,
    onDone: () -> Unit,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val (icon, tint, heading) = when (order.status) {
        InvestmentOrderStatus.COMPLETED -> Triple(
            Icons.Outlined.CheckCircle,
            p.gainText,
            tr("تم تنفيذ الأمر التجريبي بنجاح", "Paper Order Completed"),
        )
        InvestmentOrderStatus.PENDING -> Triple(
            Icons.Outlined.Schedule,
            p.warningText,
            tr("الأمر في قائمة الانتظار (Pending)", "Order Queued as Pending"),
        )
        InvestmentOrderStatus.REJECTED -> Triple(
            Icons.Outlined.ErrorOutline,
            p.lossText,
            tr("تم رفض الأمر", "Order Rejected"),
        )
        InvestmentOrderStatus.CANCELLED -> Triple(
            Icons.Outlined.ErrorOutline,
            p.secondaryText,
            tr("تم إلغاء الأمر", "Order Cancelled"),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
            .testTag("invest_order_confirmation_screen"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = heading,
            tint = tint,
            modifier = Modifier.size(64.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = heading,
            style = AppText.display.copy(fontSize = 20.sp, color = p.primaryText),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isAr) order.statusNoteAr else order.statusNoteEn,
            style = AppText.body.copy(color = p.secondaryText, fontSize = 13.sp),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = p.surface),
            border = BorderStroke(1.dp, p.border),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoPairRow(label = tr("مرجع الأمر", "Order ID"), value = order.id)
                InfoPairRow(label = tr("الأصل", "Asset"), value = order.symbol)
                InfoPairRow(label = tr("النوع", "Side"), value = if (isAr) order.side.labelAr else order.side.labelEn)
                InfoPairRow(
                    label = tr("الكمية", "Units"),
                    value = InvestmentAccountingEngine.formatUnits(order.units),
                )
                InfoPairRow(
                    label = tr("الإجمالي والرسوم", "Net Total"),
                    value = formatEgp(order.netTotalEgp, isAr),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(tr("الحالة", "Status"), style = AppText.body.copy(color = p.secondaryText, fontSize = 12.sp))
                    OrderStatusBadge(status = order.status)
                }
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onViewOrders,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("invest_receipt_view_orders_btn"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = p.accentBrass, contentColor = Color.White),
        ) {
            Text(tr("عرض سجل الأوامر والمعاملات", "View Order History"), fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onTradeAgain,
                modifier = Modifier.weight(1f).height(48.dp).testTag("invest_receipt_trade_again_btn"),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(tr("أمر جديد", "New Order"), color = p.primaryText, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onDone,
                modifier = Modifier.weight(1f).height(48.dp).testTag("invest_receipt_done_btn"),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(tr("عودة", "Done"), color = p.primaryText, fontWeight = FontWeight.Bold)
            }
        }
    }
}
