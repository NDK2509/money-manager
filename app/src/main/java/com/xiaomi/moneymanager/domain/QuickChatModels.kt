package com.xiaomi.moneymanager.domain

import java.time.LocalDate
import java.util.UUID

enum class AiCoreAvailability(val label: String) {
    CHECKING("Checking AI Core…"),
    AVAILABLE("AI Core · Gemini Nano"),
    DOWNLOADABLE("AI Core · Download model"),
    DOWNLOADING("Downloading AI Core…"),
    UNAVAILABLE("Local Smart Parser")
}

enum class QuickChatRecordKind {
    EXPENSE,
    DEBT
}

data class QuickChatDraft(
    val kind: QuickChatRecordKind? = null,
    val title: String? = null,
    val amountCents: Long? = null,
    val categoryId: String? = null,
    val walletId: String? = null,
    val date: LocalDate? = null,
    val note: String = "",
    val debtDirection: DebtDirection? = null,
    val personName: String? = null,
    val paymentAppId: String? = null,
    val shouldOpenPaymentApp: Boolean = false
) {
    val hasAnyField: Boolean
        get() = kind != null ||
            !title.isNullOrBlank() ||
            (amountCents != null && amountCents > 0L) ||
            categoryId != null ||
            walletId != null ||
            date != null ||
            !personName.isNullOrBlank() ||
            paymentAppId != null

    fun isComplete(): Boolean {
        val validAmount = amountCents != null && amountCents > 0L
        if (!validAmount) return false
        return when (kind) {
            QuickChatRecordKind.EXPENSE -> !title.isNullOrBlank()
            QuickChatRecordKind.DEBT -> !personName.isNullOrBlank() || !title.isNullOrBlank()
            null -> false
        }
    }
}

data class QuickChatActionRecord(
    val kind: QuickChatRecordKind,
    val expense: Expense? = null,
    val debt: Debt? = null,
    val paymentApp: PaymentAppTarget? = null,
    val paymentAppChoices: List<PaymentAppTarget> = emptyList(),
    val isUndone: Boolean = false
)

enum class QuickChatSender {
    USER,
    ASSISTANT
}

data class QuickChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val sender: QuickChatSender,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val addedRecord: QuickChatActionRecord? = null,
    val usedAiCore: Boolean = false,
    val isError: Boolean = false
)

data class QuickChatParseOutcome(
    val draft: QuickChatDraft,
    val assistantReply: String? = null,
    val usedAiCore: Boolean = false
)
