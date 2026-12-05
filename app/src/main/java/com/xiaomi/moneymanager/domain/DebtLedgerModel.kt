package com.xiaomi.moneymanager.domain

data class Creditor(
    val id: Long = 0L,
    val name: String,
    val phone: String = "",
    val note: String = "",
    val colorHex: Long = 0xFFEF4444L,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class CreditorSummary(
    val creditor: Creditor,
    val activeDebts: List<Debt>,
    val paidDebts: List<Debt>,
    val activeTotalCents: Long,
    val paidTotalCents: Long
)

data class DebtLedgerSummary(
    val totalActiveDebtCents: Long = 0L,
    val totalPaidDebtCents: Long = 0L,
    val activeDebtCount: Int = 0,
    val paidDebtCount: Int = 0,
    val creditorSummaries: List<CreditorSummary> = emptyList(),
    val unassignedActiveDebts: List<Debt> = emptyList(),
    val unassignedActiveTotalCents: Long = 0L,
    val paidHistory: List<Debt> = emptyList()
)

object DebtLedgerEngine {

    fun computeSummary(
        creditors: List<Creditor>,
        debts: List<Debt>
    ): DebtLedgerSummary {
        val activeDebts = debts.filter { !it.isPaid }
        val paidDebts = debts.filter { it.isPaid }
        val knownCreditorIds = creditors.map { it.id }.toSet()

        val activeByCreditor = activeDebts.groupBy { it.creditorId }
        val paidByCreditor = paidDebts.groupBy { it.creditorId }

        val summaries = creditors.map { creditor ->
            val creditorActive = activeByCreditor[creditor.id].orEmpty()
                .sortedWith(compareByDescending<Debt> { it.date }.thenByDescending { it.createdAtMillis })
            val creditorPaid = paidByCreditor[creditor.id].orEmpty()
                .sortedWith(compareByDescending<Debt> { it.paidAtMillis ?: it.createdAtMillis }.thenByDescending { it.id })
            CreditorSummary(
                creditor = creditor,
                activeDebts = creditorActive,
                paidDebts = creditorPaid,
                activeTotalCents = creditorActive.sumOf { it.amountCents },
                paidTotalCents = creditorPaid.sumOf { it.amountCents }
            )
        }.sortedWith(
            compareByDescending<CreditorSummary> { it.activeTotalCents }
                .thenBy { it.creditor.name.lowercase() }
        )

        val unassignedActive = activeDebts
            .filter { it.creditorId == null || it.creditorId !in knownCreditorIds }
            .sortedWith(compareByDescending<Debt> { it.date }.thenByDescending { it.createdAtMillis })

        val sortedPaidHistory = paidDebts.sortedWith(
            compareByDescending<Debt> { it.paidAtMillis ?: it.createdAtMillis }
                .thenByDescending { it.date }
                .thenByDescending { it.id }
        )

        return DebtLedgerSummary(
            totalActiveDebtCents = activeDebts.sumOf { it.amountCents },
            totalPaidDebtCents = paidDebts.sumOf { it.amountCents },
            activeDebtCount = activeDebts.size,
            paidDebtCount = paidDebts.size,
            creditorSummaries = summaries,
            unassignedActiveDebts = unassignedActive,
            unassignedActiveTotalCents = unassignedActive.sumOf { it.amountCents },
            paidHistory = sortedPaidHistory
        )
    }

    fun resolveCreditorDisplayName(
        debt: Debt,
        creditorsById: Map<Long, Creditor>
    ): String {
        if (debt.isPaid) {
            return debt.creditorName.ifBlank {
                debt.creditorId?.let { creditorsById[it]?.name }.orEmpty()
            }
        }
        return debt.creditorId?.let { creditorsById[it]?.name }?.ifBlank { null }
            ?: debt.creditorName
    }
}
