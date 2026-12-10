package com.example.ui.screens.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.KingGoldRepository
import com.example.model.SupportCategory
import com.example.model.SupportPriority
import com.example.model.SupportTicket
import com.example.model.SupportTicketStatus
import com.example.ui.state.KingGoldUiState
import com.example.ui.theme.AppColors
import com.example.ui.theme.AppText

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SupportScreen(
    uiState: KingGoldUiState = KingGoldUiState(),
    onCreateTicket: (
        category: SupportCategory,
        priority: SupportPriority,
        subject: String,
        description: String,
        relatedOrderId: String?,
        onSuccess: (SupportTicket) -> Unit,
    ) -> Unit = { _, _, _, _, _, _ -> },
    onSelectTicket: (SupportTicket?) -> Unit = {},
    onSendReply: (SupportTicket, String, () -> Unit) -> Unit = { _, _, _ -> },
    onCloseOrReopenTicket: (SupportTicket, Boolean) -> Unit = { _, _ -> },
    onClearMessages: () -> Unit = {},
    onClearDraft: () -> Unit = {},
    onOpenAiAdvisor: () -> Unit = {},
    onBack: (() -> Unit)? = null,
) {
    val activeTicket = uiState.selectedSupportTicket

    if (activeTicket != null) {
        BackHandler(enabled = true) {
            onClearMessages()
            onSelectTicket(null)
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showComposer by remember {
        mutableStateOf(
            uiState.supportDraftOrderId != null || uiState.supportDraftSubject.isNotBlank(),
        )
    }
    var draftCategory by remember { mutableStateOf(uiState.supportDraftCategory) }
    var draftPriority by remember { mutableStateOf(SupportPriority.NORMAL) }
    var draftSubject by remember { mutableStateOf(uiState.supportDraftSubject) }
    var draftOrderId by remember { mutableStateOf(uiState.supportDraftOrderId.orEmpty()) }
    var draftDescription by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<SupportTicketStatus?>(null) }

    var replyText by remember(activeTicket?.id) { mutableStateOf("") }

    var helpSearchQuery by remember { mutableStateOf("") }
    var helpCategoryFilter by remember { mutableStateOf<SupportCategory?>(null) }
    var expandedGuideKey by remember { mutableStateOf<String?>(null) }
    var expandedFaqIndex by remember { mutableStateOf<Int?>(0) }

    LaunchedEffect(uiState.supportDraftOrderId, uiState.supportDraftSubject, uiState.supportDraftCategory) {
        val hasDraft = uiState.supportDraftOrderId != null || uiState.supportDraftSubject.isNotBlank()
        if (hasDraft) {
            selectedTab = 0
            showComposer = true
            draftCategory = uiState.supportDraftCategory
            draftOrderId = uiState.supportDraftOrderId.orEmpty()
            if (uiState.supportDraftSubject.isNotBlank()) {
                draftSubject = uiState.supportDraftSubject
            }
            onSelectTicket(null)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Parchment)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 18.dp, top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (activeTicket != null || onBack != null) {
                    IconButton(
                        onClick = {
                            if (activeTicket != null) {
                                onClearMessages()
                                onSelectTicket(null)
                            } else {
                                onBack?.invoke()
                            }
                        },
                        modifier = Modifier.testTag("support_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = AppColors.Ink,
                        )
                    }
                }
                Text(
                    text = if (activeTicket != null) {
                        "محادثة التذكرة ${activeTicket.ticketRef}"
                    } else {
                        "خدمة العملاء والدعم الفني"
                    },
                    style = AppText.display.copy(fontSize = 21.sp),
                    modifier = Modifier.padding(start = if (activeTicket == null && onBack == null) 8.dp else 0.dp),
                )
            }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {

            if (uiState.actionBannerMessage != null || uiState.actionErrorMessage != null) {
                item {
                    val isErr = uiState.actionErrorMessage != null
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isErr) AppColors.AlertSoft else AppColors.TrustSoft)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag(if (isErr) "support_error_banner" else "support_success_banner"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = uiState.actionErrorMessage ?: uiState.actionBannerMessage.orEmpty(),
                            modifier = Modifier.weight(1f),
                            style = AppText.body.copy(
                                color = if (isErr) AppColors.Alert else AppColors.Trust,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                            ),
                        )
                        TextButton(
                            onClick = onClearMessages,
                            modifier = Modifier.testTag("support_clear_message_button"),
                        ) {
                            Text("حسناً", style = AppText.body.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }

            if (activeTicket != null) {
                item {
                    SupportTicketHeaderDetailCard(ticket = activeTicket)
                }

                val thread = uiState.selectedTicketMessages
                if (thread.isEmpty()) {
                    item {
                        SupportMessageBubble(
                            message = com.example.model.SupportMessage(
                                id = "preview_init",
                                ticketId = activeTicket.id,
                                ticketUserId = activeTicket.userId,
                                senderUid = activeTicket.userId,
                                senderName = activeTicket.userName.ifBlank { "العميل" },
                                senderRole = com.example.model.SupportSenderRole.CUSTOMER,
                                body = activeTicket.description,
                                createdAtMs = activeTicket.createdAtMs,
                            ),
                        )
                    }
                } else {
                    items(thread, key = { it.id }) { msg ->
                        SupportMessageBubble(message = msg)
                    }
                }

                item {
                    SupportReplyComposerSection(
                        ticket = activeTicket,
                        replyText = replyText,
                        isBusy = uiState.isActionBusy,
                        onReplyChange = { replyText = it },
                        onSendReply = {
                            onSendReply(activeTicket, replyText) {
                                replyText = ""
                            }
                        },
                        onCloseTicket = { onCloseOrReopenTicket(activeTicket, false) },
                        onReopenTicket = { onCloseOrReopenTicket(activeTicket, true) },
                    )
                }
            } else {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = AppColors.Ink,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SupportAgent,
                                contentDescription = "فريق خدمة العملاء",
                                tint = AppColors.BrassLight,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "فريق خدمة عملاء King Gold متاح يومياً من 9 ص لـ 11 م",
                                    style = AppText.body.copy(color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.5.sp),
                                )
                                Text(
                                    text = if (uiState.openSupportTicketCount > 0) {
                                        "لديك ${uiState.openSupportTicketCount} تذكرة نشطة قيد المتابعة"
                                    } else {
                                        "تُحفظ كل تذاكر الدعم وردود الفريق في حسابك لسهولة المتابعة"
                                    },
                                    style = AppText.body.copy(color = AppColors.BrassLight, fontSize = 11.5.sp),
                                )
                            }
                        }
                    }
                }

                item {
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = AppColors.Parchment,
                        contentColor = AppColors.Seal,
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier.testTag("support_tab_tickets"),
                            text = {
                                Text(
                                    text = "تذاكر الدعم (${uiState.supportTickets.size})",
                                    style = AppText.body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                )
                            },
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier.testTag("support_tab_help"),
                            text = {
                                Text(
                                    text = "مركز المساعدة والأسئلة",
                                    style = AppText.body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                )
                            },
                        )
                    }
                }

                if (selectedTab == 0) {
                    item {
                        Button(
                            onClick = {
                                onClearMessages()
                                showComposer = !showComposer
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("support_new_ticket_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppColors.Brass,
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (showComposer) "إخفاء نموذج التذكرة الجديدة" else "فتح تذكرة خدمة عملاء جديدة",
                                style = AppText.body.copy(color = Color.White, fontWeight = FontWeight.Bold),
                            )
                        }
                    }

                    if (showComposer) {
                        item {
                            SupportTicketComposerCard(
                                category = draftCategory,
                                priority = draftPriority,
                                subject = draftSubject,
                                relatedOrderId = draftOrderId,
                                description = draftDescription,
                                recentOrders = uiState.orders,
                                isBusy = uiState.isActionBusy,
                                onCategoryChange = { draftCategory = it },
                                onPriorityChange = { draftPriority = it },
                                onSubjectChange = { draftSubject = it },
                                onRelatedOrderIdChange = { draftOrderId = it },
                                onDescriptionChange = { draftDescription = it },
                                onCancel = {
                                    showComposer = false
                                    onClearDraft()
                                    onClearMessages()
                                },
                                onSubmit = {
                                    onCreateTicket(
                                        draftCategory,
                                        draftPriority,
                                        draftSubject,
                                        draftDescription,
                                        draftOrderId.takeIf { it.isNotBlank() },
                                    ) { created ->
                                        draftSubject = ""
                                        draftOrderId = ""
                                        draftDescription = ""
                                        showComposer = false
                                        onSelectTicket(created)
                                    }
                                },
                            )
                        }
                    }

                    item {
                        Text(
                            text = "تذاكري (${uiState.supportTickets.size})",
                            style = AppText.display.copy(fontSize = 16.sp),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = statusFilter == null,
                                onClick = { statusFilter = null },
                                label = { Text("الكل (${uiState.supportTickets.size})", fontSize = 11.5.sp) },
                                modifier = Modifier.testTag("support_filter_ALL"),
                            )
                            SupportTicketStatus.entries.forEach { st ->
                                val count = uiState.supportTickets.count { it.status == st }
                                FilterChip(
                                    selected = statusFilter == st,
                                    onClick = { statusFilter = if (statusFilter == st) null else st },
                                    label = { Text("${st.arabicLabel} ($count)", fontSize = 11.5.sp) },
                                    modifier = Modifier.testTag("support_filter_${st.name}"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AppColors.Ink,
                                        selectedLabelColor = AppColors.BrassLight,
                                    ),
                                )
                            }
                        }
                    }

                    val filteredTickets = uiState.supportTickets.filter {
                        statusFilter == null || it.status == statusFilter
                    }
                    if (filteredTickets.isEmpty()) {
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("support_empty_tickets_card"),
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, AppColors.Line),
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = if (uiState.supportTickets.isEmpty()) {
                                            "لا توجد تذاكر دعم مفتوحة حتى الآن"
                                        } else {
                                            "لا توجد تذاكر مطابقة لهذا التصنيف"
                                        },
                                        style = AppText.body.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = "اضغط على \"فتح تذكرة خدمة عملاء جديدة\" لإرسال استفسارك ومتابعته هنا.",
                                        style = AppText.body.copy(color = AppColors.Muted, fontSize = 12.5.sp),
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredTickets, key = { it.id }) { ticket ->
                            SupportTicketSummaryCard(
                                ticket = ticket,
                                onClick = {
                                    onClearMessages()
                                    onSelectTicket(ticket)
                                },
                            )
                        }
                    }
                } else {
                    item {
                        Card(
                            onClick = onOpenAiAdvisor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("support_open_ai_advisor_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, AppColors.Brass.copy(alpha = 0.45f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = "مستشار الملك الذكي",
                                    tint = AppColors.Brass,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "اسأل مستشار الملك الذكي (Gemini)",
                                        style = AppText.body.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = "إجابات فورية حول الضمان، الدمغة، والأسعار",
                                        style = AppText.body.copy(color = AppColors.Muted, fontSize = 11.5.sp),
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = null,
                                    tint = AppColors.Brass,
                                )
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = helpSearchQuery,
                            onValueChange = { helpSearchQuery = it },
                            label = { Text("ابحث في مركز المساعدة") },
                            leadingIcon = {
                                Icon(Icons.Outlined.Search, contentDescription = null)
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("support_help_search_input"),
                        )
                    }

                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = helpCategoryFilter == null,
                                onClick = { helpCategoryFilter = null },
                                label = { Text("كل المواضيع", fontSize = 11.5.sp) },
                            )
                            SupportCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = helpCategoryFilter == cat,
                                    onClick = { helpCategoryFilter = if (helpCategoryFilter == cat) null else cat },
                                    label = { Text(cat.arabicLabel, fontSize = 11.5.sp) },
                                )
                            }
                        }
                    }

                    val filteredGuides = KingGoldRepository.supportHelpGuides.filter { guide ->
                        val matchesCat = helpCategoryFilter == null || guide.category == helpCategoryFilter
                        val q = helpSearchQuery.trim()
                        val matchesQuery = q.isBlank() ||
                            guide.question.contains(q, ignoreCase = true) ||
                            guide.answer.contains(q, ignoreCase = true) ||
                            guide.category.arabicLabel.contains(q, ignoreCase = true)
                        matchesCat && matchesQuery
                    }

                    item {
                        Text(
                            text = "أدلة الخدمة الذاتية",
                            style = AppText.display.copy(fontSize = 16.sp),
                        )
                    }

                    items(filteredGuides, key = { "${it.category.name}_${it.question}" }) { guide ->
                        val key = "${guide.category.name}_${guide.question}"
                        val isExpanded = expandedGuideKey == key
                        SupportAccordionCard(
                            badge = guide.category.arabicLabel,
                            question = guide.question,
                            answer = guide.answer,
                            isExpanded = isExpanded,
                            onToggle = { expandedGuideKey = if (isExpanded) null else key },
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "أسئلة شائعة",
                            style = AppText.display.copy(fontSize = 16.sp),
                        )
                    }

                    val filteredFaqs = KingGoldRepository.supportFaqs.filter { (q, a) ->
                        val query = helpSearchQuery.trim()
                        query.isBlank() || q.contains(query, ignoreCase = true) || a.contains(query, ignoreCase = true)
                    }
                    itemsIndexed(filteredFaqs) { index, (question, answer) ->
                        val isExpanded = expandedFaqIndex == index
                        SupportAccordionCard(
                            badge = null,
                            question = question,
                            answer = answer,
                            isExpanded = isExpanded,
                            onToggle = { expandedFaqIndex = if (isExpanded) null else index },
                        )
                    }

                    item {
                        OutlinedButton(
                            onClick = {
                                selectedTab = 0
                                showComposer = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("support_escalate_from_help_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                text = "لم تجد إجابتك؟ افتح تذكرة لخدمة العملاء",
                                style = AppText.body.copy(fontWeight = FontWeight.Bold),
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
private fun SupportAccordionCard(
    badge: String?,
    question: String,
    answer: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White)
            .border(1.dp, if (isExpanded) AppColors.Brass else AppColors.Line, shape)
            .clickable(onClick = onToggle)
            .padding(14.dp),
    ) {
        if (!badge.isNullOrBlank()) {
            Text(
                text = badge,
                style = AppText.body.copy(color = AppColors.Seal, fontSize = 11.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = Modifier.height(3.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = question,
                modifier = Modifier.weight(1f),
                style = AppText.body.copy(fontWeight = FontWeight.Bold),
            )
            Icon(
                imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (isExpanded) "إخفاء الإجابة" else "عرض الإجابة",
                tint = AppColors.Muted,
            )
        }
        AnimatedVisibility(visible = isExpanded) {
            Column {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = answer,
                    style = AppText.body.copy(color = AppColors.Muted, fontSize = 13.sp),
                )
            }
        }
    }
}
