package com.example.ui.screens.invest

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.InvestmentAccountingEngine
import com.example.model.InvestmentLanguage
import com.example.model.InvestmentOrderStatus
import com.example.ui.state.InvestmentUiState
import com.example.ui.theme.AppText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ActivitySegment { ORDERS, LEDGER }

@Composable
fun InvestmentTransactionsScreen(
    uiState: InvestmentUiState,
    onFillPendingOrder: (String) -> Unit,
    onCancelPendingOrder: (String) -> Unit,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    var segment by rememberSaveable { mutableStateOf(ActivitySegment.ORDERS) }
    var statusFilter by rememberSaveable { mutableStateOf<InvestmentOrderStatus?>(null) }

    val orders = uiState.accountData.orders.filter { statusFilter == null || it.status == statusFilter }
    val txs = uiState.accountData.transactions

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("invest_transactions_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = tr("سجل الأوامر والمعاملات", "Orders & Transaction Ledger"),
                style = AppText.display.copy(fontSize = 18.sp, color = p.primaryText),
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = segment == ActivitySegment.ORDERS,
                    onClick = { segment = ActivitySegment.ORDERS },
                    modifier = Modifier.weight(1f).testTag("invest_segment_orders"),
                    label = {
                        Text(
                            text = tr("الأوامر (${uiState.accountData.orders.size})", "Orders (${uiState.accountData.orders.size})"),
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = p.heroContainer,
                        selectedLabelColor = Color.White,
                        containerColor = p.surface,
                        labelColor = p.primaryText,
                    ),
                )
                FilterChip(
                    selected = segment == ActivitySegment.LEDGER,
                    onClick = { segment = ActivitySegment.LEDGER },
                    modifier = Modifier.weight(1f).testTag("invest_segment_ledger"),
                    label = {
                        Text(
                            text = tr("المعاملات (${txs.size})", "Ledger (${txs.size})"),
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = p.heroContainer,
                        selectedLabelColor = Color.White,
                        containerColor = p.surface,
                        labelColor = p.primaryText,
                    ),
                )
            }
        }

        if (segment == ActivitySegment.ORDERS) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text(tr("الكل", "All"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold) },
                    )
                    InvestmentOrderStatus.entries.forEach { st ->
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = if (statusFilter == st) null else st },
                            modifier = Modifier.testTag("invest_order_status_filter_${st.name}"),
                            label = {
                                Text(
                                    text = if (isAr) st.labelAr else st.labelEn,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            },
                        )
                    }
                }
            }

            items(orders, key = { it.id }) { order ->
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("invest_order_card_${order.id}"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = p.surface),
                    border = BorderStroke(1.dp, p.border),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "${if (isAr) order.side.labelAr else order.side.labelEn} · ${order.symbol}",
                                    style = AppText.display.copy(fontSize = 15.sp, color = p.primaryText),
                                )
                                Text(
                                    text = formatTimestamp(order.createdAtMs),
                                    style = AppText.body.copy(color = p.secondaryText, fontSize = 11.sp),
                                )
                            }
                            OrderStatusBadge(status = order.status)
                        }
                        InfoPairRow(
                            label = tr("الكمية والسعر", "Units @ Price"),
                            value = "${InvestmentAccountingEngine.formatUnits(order.units)} × ${formatEgp(order.unitPriceEgp, isAr)}",
                        )
                        InfoPairRow(
                            label = tr("الرسوم التقديرية", "Est. Fees"),
                            value = formatEgp(order.feeEgp, isAr),
                        )
                        InfoPairRow(
                            label = tr("الإجمالي الصافي", "Net Total"),
                            value = formatEgp(order.netTotalEgp, isAr),
                        )
                        Text(
                            text = if (isAr) order.statusNoteAr else order.statusNoteEn,
                            style = AppText.body.copy(color = p.secondaryText, fontSize = 11.5.sp),
                        )
                        if (order.status == InvestmentOrderStatus.PENDING) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = { onFillPendingOrder(order.id) },
                                    modifier = Modifier.weight(1f).height(44.dp).testTag("invest_fill_pending_${order.id}"),
                                    colors = ButtonDefaults.buttonColors(containerColor = p.gainText, contentColor = Color.White),
                                ) {
                                    Text(tr("تنفيذ تجريبي الآن", "Simulate Fill"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { onCancelPendingOrder(order.id) },
                                    modifier = Modifier.weight(1f).height(44.dp).testTag("invest_cancel_pending_${order.id}"),
                                ) {
                                    Text(tr("إلغاء الأمر", "Cancel Order"), color = p.lossText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            items(txs, key = { it.id }) { tx ->
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("invest_tx_card_${tx.id}"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = p.surface),
                    border = BorderStroke(1.dp, p.border),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isAr) tx.titleAr else tx.titleEn,
                                modifier = Modifier.weight(1f),
                                style = AppText.body.copy(color = p.primaryText, fontWeight = FontWeight.Bold, fontSize = 13.sp),
                            )
                            OrderStatusBadge(status = tx.status)
                        }
                        InfoPairRow(
                            label = tr("نوع القيد", "Type"),
                            value = if (isAr) tx.type.labelAr else tx.type.labelEn,
                        )
                        InfoPairRow(
                            label = tr("العمولة / الرسوم", "Commission & Fees"),
                            value = formatEgp(tx.feeEgp, isAr),
                        )
                        InfoPairRow(
                            label = tr("الصافي", "Net Amount"),
                            value = formatEgp(tx.netAmountEgp, isAr),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InvestmentWalletScreen(
    uiState: InvestmentUiState,
    onVirtualTopUp: () -> Unit,
    onResetPortfolio: () -> Unit,
    onOpenTransactions: () -> Unit,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val summary = uiState.portfolioSummary

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("invest_wallet_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PaperTradingStatusBanner()
        }

        // Virtual Paper Cash Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("invest_wallet_balance_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = p.heroContainer),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = tr("الرصيد النقدي الافتراضي للتداول (Paper Cash)", "Available Virtual Paper Cash"),
                        style = AppText.body.copy(color = p.heroContent.copy(alpha = 0.78f), fontSize = 12.sp),
                    )
                    Text(
                        text = formatEgp(summary.availableCashEgp, isAr),
                        modifier = Modifier.testTag("invest_wallet_cash_text"),
                        style = AppText.display.copy(color = p.heroContent, fontSize = 24.sp),
                    )
                    if (summary.reservedCashEgp > 0.0) {
                        Text(
                            text = "${tr("محجوز لأوامر معلقة", "Reserved for Pending Orders")}: ${formatEgp(summary.reservedCashEgp, isAr)}",
                            style = AppText.body.copy(color = p.accentBrass, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onVirtualTopUp,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("invest_virtual_topup_btn"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = p.accentBrass, contentColor = Color.White),
                        ) {
                            Icon(Icons.Outlined.Savings, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("+25,000 افتراضي", "+25,000 Virtual"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onResetPortfolio,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("invest_reset_paper_btn"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Outlined.RestartAlt, contentDescription = null, tint = p.heroContent)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("إعادة ضبط", "Reset Account"), color = p.heroContent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Real-Money Deposit & Withdrawal Explicitly Disabled until PSP & Licensed Broker Integration
        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("invest_real_money_disabled_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = p.surface),
                border = BorderStroke(1.dp, p.lossText.copy(alpha = 0.45f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = tr("معطّل لحين الترخيص", "Disabled until licensed"),
                            tint = p.lossText,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = tr("الإيداع والسحب الحقيقي (معطّل مؤقتاً)", "Real-Money Deposit & Withdrawal (Disabled)"),
                            style = AppText.display.copy(fontSize = 15.5.sp, color = p.primaryText),
                        )
                    }
                    Text(
                        text = tr(
                            "الإيداع والسحب بأموال حقيقية معطّل تماماً في هذه المرحلة لحين استكمال الربط مع مزود دفع مرخص، وبوابة وساطة مالية خاضعة للرقابة، وتوثيق KYC/AML على الخادم.",
                            "Actual deposits and withdrawals remain disabled until a licensed Payment Service Provider (PSP), regulated brokerage execution API, and server-side KYC/AML compliance are integrated.",
                        ),
                        style = AppText.body.copy(color = p.secondaryText, fontSize = 12.sp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("invest_real_deposit_disabled_btn"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(tr("إيداع حقيقي (معطّل)", "Deposit (Disabled)"), fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("invest_real_withdraw_disabled_btn"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(tr("سحب حقيقي (معطّل)", "Withdraw (Disabled)"), fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onOpenTransactions,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("invest_wallet_view_tx_btn"),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(tr("عرض سجل العمليات والرسوم الكامل", "View Full Transaction & Fee Ledger"), color = p.primaryText, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun InvestmentSettingsScreen(
    uiState: InvestmentUiState,
    onSetLanguage: (InvestmentLanguage) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleLiveSimulation: (Boolean) -> Unit,
    biometricState: com.example.ui.state.BiometricSecurityUiState? = null,
    onToggleAppLock: (Boolean) -> Unit = {},
    onToggleHighValueTradeConfirm: (Boolean) -> Unit = {},
    onSelectBiometricThreshold: (Double) -> Unit = {},
    onTestBiometric: () -> Unit = {},
    onTestCredentialManager: () -> Unit = {},
    onOpenBiometricEnrollment: () -> Unit = {},
    onLockAppNow: () -> Unit = {},
) {
    val p = LocalInvestPalette.current
    val settings = uiState.accountData.settings

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("invest_settings_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = tr("إعدادات منصة الاستثمار", "Investment Platform Settings"),
            style = AppText.display.copy(fontSize = 18.sp, color = p.primaryText),
        )

        // Language & RTL/LTR toggle
        Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = p.surface),
                border = BorderStroke(1.dp, p.border),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = tr("اللغة واتجاه الواجهة", "Language & Layout Direction"),
                        style = AppText.display.copy(fontSize = 15.sp, color = p.primaryText),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InvestmentLanguage.entries.forEach { lang ->
                            val selected = settings.language == lang
                            FilterChip(
                                selected = selected,
                                onClick = { onSetLanguage(lang) },
                                modifier = Modifier.weight(1f).testTag("invest_lang_${lang.name}"),
                                label = {
                                    Text(
                                        text = if (uiState.isArabic) lang.labelAr else lang.labelEn,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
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
                }
        }

        // Dark Mode & Live Price Simulation toggles
        Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = p.surface),
                border = BorderStroke(1.dp, p.border),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("الوضع الداكن (Dark Mode)", "Dark Theme"),
                                style = AppText.body.copy(color = p.primaryText, fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = tr("تبديل ألوان لوحة الاستثمار بين النهاري والليلي", "Switch Investment Hub between Light and Dark theme"),
                                style = AppText.body.copy(color = p.secondaryText, fontSize = 11.5.sp),
                            )
                        }
                        Switch(
                            checked = settings.darkMode,
                            onCheckedChange = onToggleDarkMode,
                            modifier = Modifier.testTag("invest_dark_mode_switch"),
                            colors = SwitchDefaults.colors(checkedTrackColor = p.accentBrass),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("محاكاة حركة الأسعار التلقائية", "Simulated Live Quote Ticks"),
                                style = AppText.body.copy(color = p.primaryText, fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = tr("تحديث دوري تجريبي للأسعار لأغراض العرض والتدريب", "Periodic simulated price updates for paper trading"),
                                style = AppText.body.copy(color = p.secondaryText, fontSize = 11.5.sp),
                            )
                        }
                        Switch(
                            checked = settings.liveMarketSimulation,
                            onCheckedChange = onToggleLiveSimulation,
                            modifier = Modifier.testTag("invest_live_sim_switch"),
                            colors = SwitchDefaults.colors(checkedTrackColor = p.accentBrass),
                        )
                    }
                }
        }

        if (biometricState != null) {
            com.example.ui.components.BiometricSecurityControlsCard(
                uiState = biometricState,
                isArabic = uiState.isArabic,
                surfaceColor = p.surface,
                elevatedColor = p.surfaceElevated,
                primaryTextColor = p.primaryText,
                secondaryTextColor = p.secondaryText,
                accentColor = p.accentBrass,
                borderColor = p.border,
                onToggleAppLock = onToggleAppLock,
                onToggleHighValueTradeConfirm = onToggleHighValueTradeConfirm,
                onSelectThreshold = onSelectBiometricThreshold,
                onTestBiometric = onTestBiometric,
                onTestCredentialManager = onTestCredentialManager,
                onOpenEnrollmentSettings = onOpenBiometricEnrollment,
                onLockAppNow = onLockAppNow,
            )
        }

        // Production Licensing & Architecture Notice
        Card(
                modifier = Modifier.fillMaxWidth().testTag("invest_licensing_notice_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = p.surfaceElevated),
                border = BorderStroke(1.dp, p.border),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = p.accentBrass)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = tr("متطلبات التشغيل الحقيقي والترخيص", "Production & Regulatory Requirements"),
                            style = AppText.display.copy(fontSize = 15.sp, color = p.primaryText),
                        )
                    }
                    Text(
                        text = tr(
                            "• ربط بيانات السوق المرخصة (EGX / مزود تسعير فوري) بديلاً عن المحاكاة.\n• تنفيذ الأوامر عبر وسيط مالي مرخص من الهيئة العامة للرقابة المالية.\n• تفعيل بوابة دفع مرخصة وحسابات حفظ وتصفية وفحص KYC/AML.",
                            "• Replace SimulatedMarketDataProvider with licensed EGX/real-time market feeds.\n• Route real orders through an FRA-licensed brokerage API with server-side ledgering.\n• Enable KYC/AML verification and a licensed Payment Service Provider before activating real deposits or withdrawals.",
                        ),
                        style = AppText.body.copy(color = p.secondaryText, fontSize = 12.sp, lineHeight = 19.sp),
                    )
            }
        }
    }
}

private fun formatTimestamp(ms: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(ms))
