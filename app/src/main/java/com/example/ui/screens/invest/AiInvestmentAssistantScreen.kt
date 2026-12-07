package com.example.ui.screens.invest

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.InvestmentAccountingEngine
import com.example.model.GrowthSimulationInput
import com.example.ui.state.AiInvestmentAdvisorViewModel
import com.example.ui.state.AiInvestmentUiState
import com.example.ui.state.InvestmentUiState
import com.example.ui.theme.AppText

@Composable
fun AiInvestmentAssistantScreen(
    uiState: InvestmentUiState,
    advisorViewModel: AiInvestmentAdvisorViewModel = viewModel(),
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val aiState by advisorViewModel.uiState.collectAsStateWithLifecycle()
    val messages by advisorViewModel.messages.collectAsStateWithLifecycle()

    var inputText by rememberSaveable { mutableStateOf("") }
    var simInitialText by rememberSaveable { mutableStateOf("25000") }
    var simMonthlyText by rememberSaveable { mutableStateOf("2500") }
    var simYears by rememberSaveable { mutableIntStateOf(5) }
    var simReturnPct by rememberSaveable { mutableStateOf("18") }

    val simResult = remember(simInitialText, simMonthlyText, simYears, simReturnPct) {
        InvestmentAccountingEngine.simulatePortfolioGrowth(
            GrowthSimulationInput(
                initialInvestmentEgp = simInitialText.toDoubleOrNull() ?: 25_000.0,
                monthlyContributionEgp = simMonthlyText.toDoubleOrNull() ?: 2_500.0,
                annualReturnPct = simReturnPct.toDoubleOrNull() ?: 18.0,
                horizonYears = simYears,
            ),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.background)
            .testTag("invest_ai_assistant_screen"),
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Mandatory Informational & Educational Disclaimer
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.warningBackground)
                        .padding(12.dp)
                        .testTag("invest_ai_disclaimer_banner"),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = tr("تنويه تعليمي", "Educational Disclaimer"),
                        tint = p.warningText,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tr(
                            "إخلاء مسؤولية: تحليلات المساعد الذكي استرشادية وتعليمية فقط ولا تضمن أي عوائد ولا تُعد نصيحة مالية شخصية أو توصية مباشرة بالبيع أو الشراء.",
                            "Disclaimer: AI-generated insights are informational and educational only, do not guarantee returns, and do not constitute personalized financial advice.",
                        ),
                        style = AppText.body.copy(
                            color = p.warningText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 17.sp,
                        ),
                    )
                }
            }

            // Interactive Hypothetical Growth & Allocation Simulator
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("invest_growth_simulator_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = p.surface),
                    border = BorderStroke(1.dp, p.border),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = tr("محاكي نمو المحفظة الافتراضي", "Hypothetical Portfolio Growth Simulator"),
                            style = AppText.display.copy(fontSize = 15.5.sp, color = p.primaryText),
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = simInitialText,
                                onValueChange = { simInitialText = it.filter(Char::isDigit).take(8) },
                                modifier = Modifier.weight(1f),
                                label = { Text(tr("مبلغ البداية", "Initial"), fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )
                            OutlinedTextField(
                                value = simMonthlyText,
                                onValueChange = { simMonthlyText = it.filter(Char::isDigit).take(7) },
                                modifier = Modifier.weight(1f),
                                label = { Text(tr("استثمار شهري", "Monthly"), fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                Triple("تحفظي 14%", "Conservative 14%", "14"),
                                Triple("متوازن 18%", "Balanced 18%", "18"),
                                Triple("نمو 24%", "Growth 24%", "24"),
                            ).forEach { (ar, en, rate) ->
                                FilterChip(
                                    selected = simReturnPct == rate,
                                    onClick = { simReturnPct = rate },
                                    label = { Text(if (isAr) ar else en, fontSize = 11.5.sp, fontWeight = FontWeight.Bold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = p.accentBrass,
                                        selectedLabelColor = Color.White,
                                    ),
                                )
                            }
                            listOf(3, 5, 10).forEach { yrs ->
                                FilterChip(
                                    selected = simYears == yrs,
                                    onClick = { simYears = yrs },
                                    label = { Text(if (isAr) "$yrs سنوات" else "${yrs}Y", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) },
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(p.surfaceElevated)
                                .padding(12.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                InfoPairRow(
                                    label = tr("القيمة التقديرية الافتراضية", "Projected Hypothetical Value"),
                                    value = formatEgp(simResult.projectedValueEgp, isAr, 0),
                                    valueColor = p.gainText,
                                )
                                InfoPairRow(
                                    label = tr("إجمالي المساهمات", "Total Contributed"),
                                    value = formatEgp(simResult.totalContributedEgp, isAr, 0),
                                )
                                InfoPairRow(
                                    label = tr("العائد التراكمي الافتراضي", "Hypothetical Compounding Gain"),
                                    value = formatEgp(simResult.estimatedGainEgp, isAr, 0),
                                )
                            }
                        }
                    }
                }
            }

            // Quick AI Prompt Starters
            item {
                val quickPrompts = if (isAr) {
                    listOf(
                        "حلّل توزيع محفظتي الحالية ونسبة العائد والمخاطر",
                        "قارن بين صناديق المؤشرات والذهب وأدوات الدخل الثابت",
                        "اقترح أمثلة تنويع تعليمية لهدف متوازن المخاطر",
                    )
                } else {
                    listOf(
                        "Analyze my current paper portfolio diversification and ROI",
                        "Compare ETFs, Gold units, and Fixed Income risk/return",
                        "Explain diversified allocation strategies for moderate risk tolerance",
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    quickPrompts.forEachIndexed { idx, prompt ->
                        OutlinedButton(
                            onClick = {
                                advisorViewModel.askQuestion(
                                    question = prompt,
                                    portfolioSummary = uiState.portfolioSummary,
                                    assets = uiState.assets,
                                    isArabic = isAr,
                                )
                            },
                            modifier = Modifier.testTag("invest_ai_quick_prompt_$idx"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = p.accentBrass, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(prompt, fontSize = 11.5.sp, color = p.primaryText)
                        }
                    }
                }
            }

            // Chat Messages
            items(messages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start,
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(0.88f),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (msg.isUser) p.heroContainer else p.surface,
                        ),
                        border = BorderStroke(1.dp, p.border),
                    ) {
                        Text(
                            text = msg.text,
                            modifier = Modifier.padding(12.dp),
                            style = AppText.body.copy(
                                color = if (msg.isUser) p.heroContent else p.primaryText,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                            ),
                        )
                    }
                }
            }

            when (val st = aiState) {
                is AiInvestmentUiState.Loading -> {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = p.accentBrass, strokeWidth = 2.dp)
                            Text(
                                text = tr("جاري تحليل البيانات عبر Gemini...", "Analyzing with Gemini..."),
                                style = AppText.body.copy(color = p.secondaryText, fontSize = 12.sp),
                            )
                        }
                    }
                }
                is AiInvestmentUiState.Streaming -> {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(0.92f),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = p.surface),
                            border = BorderStroke(1.dp, p.accentBrass.copy(alpha = 0.5f)),
                        ) {
                            Text(
                                text = st.text,
                                modifier = Modifier.padding(12.dp),
                                style = AppText.body.copy(color = p.primaryText, fontSize = 13.sp, lineHeight = 20.sp),
                            )
                        }
                    }
                }
                is AiInvestmentUiState.Error -> {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth().testTag("invest_ai_error_card"),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = p.lossBackground),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = st.message,
                                    modifier = Modifier.weight(1f),
                                    style = AppText.body.copy(color = p.lossText, fontSize = 12.sp),
                                )
                                Button(
                                    onClick = advisorViewModel::retryLastQuestion,
                                    colors = ButtonDefaults.buttonColors(containerColor = p.lossText),
                                ) {
                                    Text(tr("إعادة", "Retry"), fontSize = 11.5.sp)
                                }
                            }
                        }
                    }
                }
                else -> Unit
            }
        }

        // Composer Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.surface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier.weight(1f).testTag("invest_ai_input"),
                placeholder = {
                    Text(
                        text = tr("اسأل عن استثمار أو قارن بين أصلين...", "Ask an investing question or compare assets..."),
                        fontSize = 12.5.sp,
                        color = p.secondaryText,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = p.accentBrass,
                    unfocusedBorderColor = p.border,
                    focusedTextColor = p.primaryText,
                    unfocusedTextColor = p.primaryText,
                ),
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = {
                    val q = inputText.trim()
                    if (q.isNotEmpty()) {
                        inputText = ""
                        advisorViewModel.askQuestion(
                            question = q,
                            portfolioSummary = uiState.portfolioSummary,
                            assets = uiState.assets,
                            isArabic = isAr,
                        )
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.accentBrass)
                    .testTag("invest_ai_send_btn"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = tr("إرسال", "Send"),
                    tint = Color.White,
                )
            }
        }
    }
}
