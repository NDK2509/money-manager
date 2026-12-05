package com.xiaomi.moneymanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoneyOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.MoneyFormatter
import com.xiaomi.moneymanager.data.PaymentWallet
import com.xiaomi.moneymanager.domain.AiCoreAvailability
import com.xiaomi.moneymanager.domain.Debt
import com.xiaomi.moneymanager.domain.DebtDirection
import com.xiaomi.moneymanager.domain.Expense
import com.xiaomi.moneymanager.domain.PaymentAppTarget
import com.xiaomi.moneymanager.domain.QuickChatActionRecord
import com.xiaomi.moneymanager.domain.QuickChatDraft
import com.xiaomi.moneymanager.domain.QuickChatMessage
import com.xiaomi.moneymanager.domain.QuickChatRecordKind
import com.xiaomi.moneymanager.domain.QuickChatSender
import com.xiaomi.moneymanager.ui.theme.MoneyColors
import com.xiaomi.moneymanager.ui.theme.color
import java.time.format.DateTimeFormatter
import java.util.Locale

private val quickExamples = listOf(
    "Lunch \$15 via card",
    "Coffee \$5 yesterday",
    "Owe Alex \$50",
    "Sam owes me \$30"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickChatSheet(
    currency: CurrencyConfig,
    messages: List<QuickChatMessage>,
    pendingDraft: QuickChatDraft?,
    aiCoreAvailability: AiCoreAvailability,
    aiCoreDownloadBytes: Long?,
    isProcessing: Boolean,
    onDismiss: () -> Unit,
    onSendMessage: (String) -> Unit,
    onClearChat: () -> Unit,
    onDownloadAiCore: () -> Unit,
    onEditExpense: (Expense) -> Unit,
    onEditDebt: (Debt) -> Unit,
    onUndoRecord: (String) -> Unit,
    onOpenPaymentApp: (PaymentAppTarget) -> Unit = {},
    onSelectPaymentApp: (messageId: String, target: PaymentAppTarget) -> Unit = { _, _ -> }
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    var composerText by remember { mutableStateOf("") }

    LaunchedEffect(messages.size, isProcessing) {
        val targetIndex = (messages.size + if (isProcessing) 1 else 0) - 1
        if (targetIndex >= 0) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .imePadding()
                .navigationBarsPadding()
        ) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(MoneyColors.PeriodBViolet, MoneyColors.BluePrimary)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "AI Quick Chat",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        AiCoreStatusBadge(
                            availability = aiCoreAvailability,
                            downloadBytes = aiCoreDownloadBytes,
                            onDownload = onDownloadAiCore
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClearChat) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "New chat"
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close"
                        )
                    }
                }
            }

            // Quick Example Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickExamples.forEach { example ->
                    Surface(
                        onClick = { if (!isProcessing) onSendMessage(example) },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = example,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            if (pendingDraft != null && pendingDraft.hasAnyField) {
                PendingDraftBanner(draft = pendingDraft, currency = currency)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            // Message Thread
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    ChatMessageItem(
                        message = msg,
                        currency = currency,
                        onEditExpense = onEditExpense,
                        onEditDebt = onEditDebt,
                        onUndo = { onUndoRecord(msg.id) },
                        onOpenPaymentApp = onOpenPaymentApp,
                        onSelectPaymentApp = { target -> onSelectPaymentApp(msg.id, target) }
                    )
                }

                if (isProcessing) {
                    item(key = "typing_indicator") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = "Analyzing…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Input Bar
            Surface(
                tonalElevation = 3.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = composerText,
                        onValueChange = { composerText = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text(
                                text = "e.g., Lunch \$15 via card, or Owe Alex \$50…",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(22.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                val text = composerText.trim()
                                if (text.isNotEmpty() && !isProcessing) {
                                    composerText = ""
                                    onSendMessage(text)
                                }
                            }
                        )
                    )

                    val canSend = composerText.isNotBlank() && !isProcessing
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) {
                                    Brush.linearGradient(
                                        listOf(MoneyColors.PeriodBViolet, MoneyColors.BluePrimary)
                                    )
                                } else {
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.surfaceVariant,
                                            MaterialTheme.colorScheme.surfaceVariant
                                        )
                                    )
                                }
                            )
                            .clickable(enabled = canSend) {
                                val text = composerText.trim()
                                if (text.isNotEmpty()) {
                                    composerText = ""
                                    onSendMessage(text)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send",
                            tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiCoreStatusBadge(
    availability: AiCoreAvailability,
    downloadBytes: Long?,
    onDownload: () -> Unit
) {
    val badgeColor = when (availability) {
        AiCoreAvailability.AVAILABLE -> MoneyColors.EmeraldSaving
        AiCoreAvailability.DOWNLOADABLE, AiCoreAvailability.DOWNLOADING -> MoneyColors.AmberWarning
        AiCoreAvailability.CHECKING -> MoneyColors.BluePrimary
        AiCoreAvailability.UNAVAILABLE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = badgeColor.copy(alpha = 0.14f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (availability == AiCoreAvailability.CHECKING || availability == AiCoreAvailability.DOWNLOADING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(10.dp),
                        strokeWidth = 1.6.dp,
                        color = badgeColor
                    )
                }
                val label = when {
                    availability == AiCoreAvailability.DOWNLOADING && downloadBytes != null && downloadBytes > 0L -> {
                        val mb = downloadBytes / (1024.0 * 1024.0)
                        String.format(Locale.US, "Downloading %.1f MB", mb)
                    }
                    else -> availability.label
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = badgeColor
                )
            }
        }

        if (availability == AiCoreAvailability.DOWNLOADABLE) {
            Surface(
                onClick = onDownload,
                shape = RoundedCornerShape(50),
                color = MoneyColors.BluePrimary.copy(alpha = 0.12f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = MoneyColors.BluePrimary,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "Download model",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MoneyColors.BluePrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun PendingDraftBanner(
    draft: QuickChatDraft,
    currency: CurrencyConfig
) {
    val parts = buildList {
        when (draft.kind) {
            QuickChatRecordKind.EXPENSE -> add("Expense")
            QuickChatRecordKind.DEBT -> add(
                if (draft.debtDirection == DebtDirection.OWED_TO_ME) "Owed to Me" else "Debt"
            )
            null -> Unit
        }
        draft.personName?.takeIf { it.isNotBlank() }?.let { add(it) }
        draft.title?.takeIf { it.isNotBlank() }?.let { add(it) }
        draft.amountCents?.takeIf { it > 0L }?.let { add(MoneyFormatter.format(it, currency)) }
    }
    if (parts.isEmpty()) return

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        color = MoneyColors.BluePrimary.copy(alpha = 0.08f)
    ) {
        Text(
            text = "Draft: ${parts.joinToString(" · ")}",
            style = MaterialTheme.typography.labelMedium,
            color = MoneyColors.BluePrimary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ChatMessageItem(
    message: QuickChatMessage,
    currency: CurrencyConfig,
    onEditExpense: (Expense) -> Unit,
    onEditDebt: (Debt) -> Unit,
    onUndo: () -> Unit,
    onOpenPaymentApp: (PaymentAppTarget) -> Unit,
    onSelectPaymentApp: (PaymentAppTarget) -> Unit
) {
    val isUser = message.sender == QuickChatSender.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier.widthIn(max = 310.dp),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = if (isUser) {
                    RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp)
                } else {
                    RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp)
                },
                color = when {
                    isUser -> MoneyColors.BluePrimary
                    message.isError -> MoneyColors.CoralDanger.copy(alpha = 0.12f)
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = when {
                            isUser -> Color.White
                            message.isError -> MoneyColors.CoralDanger
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )

                    if (!isUser && message.usedAiCore) {
                        Text(
                            text = "Parsed by Gemini Nano (AICore)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                        )
                    }

                    message.addedRecord?.let { record ->
                        AddedRecordCard(
                            record = record,
                            currency = currency,
                            onEditExpense = onEditExpense,
                            onEditDebt = onEditDebt,
                            onUndo = onUndo,
                            onOpenPaymentApp = onOpenPaymentApp,
                            onSelectPaymentApp = onSelectPaymentApp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddedRecordCard(
    record: QuickChatActionRecord,
    currency: CurrencyConfig,
    onEditExpense: (Expense) -> Unit,
    onEditDebt: (Debt) -> Unit,
    onUndo: () -> Unit,
    onOpenPaymentApp: (PaymentAppTarget) -> Unit,
    onSelectPaymentApp: (PaymentAppTarget) -> Unit
) {
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US) }

    val (title, amountCents, subtitle, note, accentColor, isExpense) = when (record.kind) {
        QuickChatRecordKind.EXPENSE -> {
            val exp = record.expense ?: return
            RecordCardData(
                title = exp.title,
                amountCents = exp.amountCents,
                subtitle = "${exp.category.displayName} · ${exp.wallet.displayName} · ${exp.date.format(dateFormatter)}",
                note = exp.note,
                accentColor = exp.category.color(),
                isExpense = true
            )
        }

        QuickChatRecordKind.DEBT -> {
            val debt = record.debt ?: return
            val dir = if (debt.direction == DebtDirection.OWED_TO_ME) "Owed to Me" else "I Owe"
            RecordCardData(
                title = debt.title,
                amountCents = debt.amountCents,
                subtitle = "$dir · ${debt.date.format(dateFormatter)}",
                note = debt.note,
                accentColor = if (debt.direction == DebtDirection.OWED_TO_ME) {
                    MoneyColors.EmeraldSaving
                } else {
                    MoneyColors.CoralDanger
                },
                isExpense = false
            )
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.30f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isExpense) {
                            Icons.AutoMirrored.Rounded.ReceiptLong
                        } else {
                            Icons.Rounded.MoneyOff
                        },
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (note.isNotBlank()) {
                        Text(
                            text = "Note: $note",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = MoneyFormatter.format(amountCents, currency),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }

            if (record.isUndone) {
                Text(
                    text = "Undone · Record removed",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (isExpense) {
                                record.expense?.let(onEditExpense)
                            } else {
                                record.debt?.let(onEditDebt)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    TextButton(
                        onClick = onUndo,
                        modifier = Modifier.height(34.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = null,
                            tint = MoneyColors.CoralDanger,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Undo",
                            style = MaterialTheme.typography.labelMedium,
                            color = MoneyColors.CoralDanger
                        )
                    }
                }
                record.paymentApp?.let { paymentApp ->
                    OutlinedButton(
                        onClick = { onOpenPaymentApp(paymentApp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MoneyColors.BluePrimary.copy(alpha = 0.35f))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = MoneyColors.BluePrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Open ${paymentApp.displayName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MoneyColors.BluePrimary
                        )
                    }
                } ?: if (record.paymentAppChoices.isNotEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Pay with:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(record.paymentAppChoices, key = { it.id }) { app ->
                                val isWallet = app.walletId == PaymentWallet.E_WALLET.id
                                val chipTint = if (isWallet) {
                                    MoneyColors.PeriodBViolet
                                } else {
                                    MoneyColors.BluePrimary
                                }
                                Surface(
                                    onClick = { onSelectPaymentApp(app) },
                                    shape = RoundedCornerShape(50),
                                    color = chipTint.copy(alpha = 0.11f),
                                    border = BorderStroke(1.dp, chipTint.copy(alpha = 0.32f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isWallet) {
                                                Icons.Rounded.AccountBalanceWallet
                                            } else {
                                                Icons.Rounded.AccountBalance
                                            },
                                            contentDescription = null,
                                            tint = chipTint,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = app.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = chipTint
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Unit
                }
            }
        }
    }
}

private data class RecordCardData(
    val title: String,
    val amountCents: Long,
    val subtitle: String,
    val note: String,
    val accentColor: Color,
    val isExpense: Boolean
)
