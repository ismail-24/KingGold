package com.example.ui.screens.home

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GoldOrder
import com.example.model.SupportCategory
import com.example.model.SupportMessage
import com.example.model.SupportPriority
import com.example.model.SupportSenderRole
import com.example.model.SupportTicket
import com.example.model.SupportTicketStatus
import com.example.ui.theme.AppColors
import com.example.ui.theme.AppText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun supportStatusColors(status: SupportTicketStatus): Pair<Color, Color> = when (status) {
    SupportTicketStatus.OPEN -> AppColors.ParchmentDeep to AppColors.Seal
    SupportTicketStatus.IN_PROGRESS -> AppColors.Ink to AppColors.BrassLight
    SupportTicketStatus.RESOLVED -> AppColors.TrustSoft to AppColors.Trust
    SupportTicketStatus.CLOSED -> AppColors.ParchmentDeep to AppColors.Muted
}

internal fun formatSupportTimestamp(millis: Long): String {
    if (millis <= 0L) return "الآن"
    return SimpleDateFormat("dd MMM · h:mm a", Locale.forLanguageTag("ar")).format(Date(millis))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SupportTicketComposerCard(
    category: SupportCategory,
    priority: SupportPriority,
    subject: String,
    relatedOrderId: String,
    description: String,
    recentOrders: List<GoldOrder>,
    isBusy: Boolean,
    onCategoryChange: (SupportCategory) -> Unit,
    onPriorityChange: (SupportPriority) -> Unit,
    onSubjectChange: (String) -> Unit,
    onRelatedOrderIdChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSubmit: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("support_composer_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, AppColors.Brass.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "تفاصيل تذكرة خدمة العملاء",
                style = AppText.display.copy(fontSize = 16.sp),
            )

            Text(
                text = "نوع الطلب أو المشكلة",
                style = AppText.body.copy(fontWeight = FontWeight.Bold, fontSize = 12.5.sp),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SupportCategory.entries.forEach { cat ->
                    val selected = category == cat
                    FilterChip(
                        selected = selected,
                        onClick = { onCategoryChange(cat) },
                        label = {
                            Text(
                                text = cat.arabicLabel,
                                style = AppText.body.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                            )
                        },
                        modifier = Modifier.testTag("support_cat_${cat.name}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AppColors.Ink,
                            selectedLabelColor = AppColors.BrassLight,
                        ),
                    )
                }
            }

            Text(
                text = "الأولوية",
                style = AppText.body.copy(fontWeight = FontWeight.Bold, fontSize = 12.5.sp),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SupportPriority.entries.forEach { pri ->
                    val selected = priority == pri
                    FilterChip(
                        selected = selected,
                        onClick = { onPriorityChange(pri) },
                        label = {
                            Text(
                                text = pri.arabicLabel,
                                style = AppText.body.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                            )
                        },
                        modifier = Modifier.testTag("support_pri_${pri.name}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AppColors.ParchmentDeep,
                            selectedLabelColor = AppColors.Seal,
                        ),
                    )
                }
            }

            OutlinedTextField(
                value = subject,
                onValueChange = onSubjectChange,
                label = { Text("عنوان المشكلة أو الاستفسار") },
                placeholder = { Text("مثال: تأخر تسليم الطلب أو استفسار عن التحويل") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("support_subject_input"),
            )

            OutlinedTextField(
                value = relatedOrderId,
                onValueChange = onRelatedOrderIdChange,
                label = { Text("رقم الطلب أو المرجع (اختياري)") },
                placeholder = { Text("مثال: KG-20485") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("support_order_ref_input"),
            )

            if (recentOrders.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    recentOrders.take(3).forEach { order ->
                        FilterChip(
                            selected = relatedOrderId.trim() == order.id,
                            onClick = { onRelatedOrderIdChange(order.id) },
                            label = {
                                Text(
                                    text = "ربط طلب ${order.id}",
                                    style = AppText.body.copy(fontSize = 11.sp),
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.ReceiptLong,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                            },
                            modifier = Modifier.testTag("support_pick_order_${order.id}"),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = onDescriptionChange,
                label = { Text("شرح المشكلة بالتفصيل") },
                placeholder = { Text("اكتب كل التفاصيل (10 أحرف على الأقل) لمساعدة الفريق على خدمتك سريعاً") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("support_description_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("إلغاء", style = AppText.body.copy(fontWeight = FontWeight.Bold))
                }
                Button(
                    onClick = onSubmit,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("support_submit_ticket_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.Brass,
                        contentColor = Color.White,
                    ),
                ) {
                    Text(
                        text = if (isBusy) "جاري الإرسال..." else "إرسال التذكرة",
                        style = AppText.body.copy(color = Color.White, fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@Composable
internal fun SupportTicketSummaryCard(
    ticket: SupportTicket,
    onClick: () -> Unit,
) {
    val (badgeBg, badgeFg) = supportStatusColors(ticket.status)
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White)
            .border(1.dp, AppColors.Line, shape)
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("support_ticket_card_${ticket.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = ticket.ticketRef,
                    style = AppText.body.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppColors.Seal),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = ticket.category.arabicLabel,
                    style = AppText.body.copy(fontSize = 11.sp, color = AppColors.Muted),
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(badgeBg)
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Text(
                    text = ticket.status.arabicLabel,
                    style = AppText.body.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                    ),
                )
            }
        }

        Text(
            text = ticket.subject,
            style = AppText.body.copy(fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (!ticket.relatedOrderId.isNullOrBlank()) {
            Text(
                text = "مرجع مرتبط: ${ticket.relatedOrderId}",
                style = AppText.body.copy(fontSize = 11.5.sp, color = AppColors.Seal, fontWeight = FontWeight.SemiBold),
            )
        }

        Text(
            text = ticket.lastMessagePreview.ifBlank { ticket.description },
            style = AppText.body.copy(fontSize = 12.5.sp, color = AppColors.Muted),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Forum,
                    contentDescription = null,
                    tint = AppColors.Muted,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${ticket.messageCount} رسائل · آخر رد: ${ticket.lastSenderRole.arabicLabel}",
                    style = AppText.body.copy(fontSize = 11.sp, color = AppColors.Muted),
                )
            }
            Text(
                text = formatSupportTimestamp(ticket.updatedAtMs.takeIf { it > 0L } ?: ticket.createdAtMs),
                style = AppText.body.copy(fontSize = 11.sp, color = AppColors.Muted),
            )
        }
    }
}

@Composable
internal fun SupportTicketHeaderDetailCard(
    ticket: SupportTicket,
) {
    val (badgeBg, badgeFg) = supportStatusColors(ticket.status)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("support_detail_header"),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, AppColors.Line),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${ticket.ticketRef} · ${ticket.category.arabicLabel}",
                    style = AppText.body.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppColors.Seal),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(badgeBg)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = ticket.status.arabicLabel,
                        style = AppText.body.copy(
                            color = badgeFg,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
            Text(
                text = ticket.subject,
                style = AppText.display.copy(fontSize = 17.sp),
            )
            Text(
                text = "الأولوية: ${ticket.priority.arabicLabel}" +
                    if (!ticket.relatedOrderId.isNullOrBlank()) " · مرجع الطلب: ${ticket.relatedOrderId}" else "",
                style = AppText.body.copy(color = AppColors.Muted, fontSize = 12.sp),
            )
            if (!ticket.resolutionNote.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppColors.TrustSoft)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "ملاحظة الحل",
                        tint = AppColors.Trust,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ملخص الحل: ${ticket.resolutionNote}",
                        style = AppText.body.copy(color = AppColors.Trust, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@Composable
internal fun SupportMessageBubble(message: SupportMessage) {
    val isAgent = message.senderRole == SupportSenderRole.AGENT
    val bubbleShape = RoundedCornerShape(14.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("support_msg_${message.id}"),
        shape = bubbleShape,
        color = if (isAgent) AppColors.Ink else Color.White,
        border = BorderStroke(
            width = 1.dp,
            color = if (isAgent) AppColors.Brass else AppColors.Line,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isAgent) {
                        Icon(
                            imageVector = Icons.Outlined.SupportAgent,
                            contentDescription = "فريق خدمة العملاء",
                            tint = AppColors.BrassLight,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = if (isAgent) "${message.senderName} (${message.senderRole.arabicLabel})" else message.senderName,
                        style = AppText.body.copy(
                            color = if (isAgent) AppColors.BrassLight else AppColors.Seal,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                        ),
                    )
                }
                Text(
                    text = formatSupportTimestamp(message.createdAtMs),
                    style = AppText.body.copy(
                        color = if (isAgent) Color.White.copy(alpha = 0.7f) else AppColors.Muted,
                        fontSize = 11.sp,
                    ),
                )
            }
            Text(
                text = message.body,
                style = AppText.body.copy(
                    color = if (isAgent) Color.White else AppColors.Ink,
                    fontSize = 13.5.sp,
                ),
            )
        }
    }
}

@Composable
internal fun SupportReplyComposerSection(
    ticket: SupportTicket,
    replyText: String,
    isBusy: Boolean,
    onReplyChange: (String) -> Unit,
    onSendReply: () -> Unit,
    onCloseTicket: () -> Unit,
    onReopenTicket: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, AppColors.Line),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (ticket.status == SupportTicketStatus.CLOSED) {
                Text(
                    text = "هذه التذكرة مغلقة حالياً. إذا كنت بحاجة لمتابعة إضافية يمكنك إعادة فتحها.",
                    style = AppText.body.copy(color = AppColors.Muted, fontSize = 12.5.sp),
                )
                OutlinedButton(
                    onClick = onReopenTicket,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("support_reopen_ticket_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LockOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إعادة فتح التذكرة", style = AppText.body.copy(fontWeight = FontWeight.Bold))
                }
            } else {
                OutlinedTextField(
                    value = replyText,
                    onValueChange = onReplyChange,
                    label = { Text("أضف رداً أو توضيحاً") },
                    placeholder = { Text("اكتب رسالتك لفريق خدمة العملاء...") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("support_reply_input"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onCloseTicket,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("support_close_ticket_button"),
                    ) {
                        Text(
                            text = "إغلاق التذكرة",
                            style = AppText.body.copy(color = AppColors.Muted, fontWeight = FontWeight.Bold),
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = onSendReply,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("support_send_reply_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppColors.Brass,
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isBusy) "جاري الإرسال..." else "إرسال الرد",
                            style = AppText.body.copy(color = Color.White, fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }
    }
}
