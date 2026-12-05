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
    val iOweActiveDebts: List<Debt>,
    val owedToMeActiveDebts: List<Debt>,
    val paidDebts: List<Debt>,
    val iOweActiveTotalCents: Long,
    val owedToMeActiveTotalCents: Long,
    val netBalanceCents: Long,
    val paidTotalCents: Long
) {
    val activeDebts: List<Debt> get() = iOweActiveDebts
    val activeTotalCents: Long get() = iOweActiveTotalCents
}

data class DebtLedgerSummary(
    val totalIOweCents: Long = 0L,
    val totalOwedToMeCents: Long = 0L,
    val netBalanceCents: Long = 0L,
    val iOweActiveCount: Int = 0,
    val owedToMeActiveCount: Int = 0,
    val activeDebtCount: Int = 0,
    val totalActiveDebtCents: Long = 0L,
    val totalPaidIOweCents: Long = 0L,
    val totalPaidOwedToMeCents: Long = 0L,
    val totalPaidDebtCents: Long = 0L,
    val paidDebtCount: Int = 0,
    val creditorSummaries: List<CreditorSummary> = emptyList(),
    val unassignedIOweDebts: List<Debt> = emptyList(),
    val unassignedOwedToMeDebts: List<Debt> = emptyList(),
    val unassignedIOweTotalCents: Long = 0L,
    val unassignedOwedToMeTotalCents: Long = 0L,
    val paidHistory: List<Debt> = emptyList()
)

object DebtLedgerEngine {

    fun computeSummary(
        creditors: List<Creditor>,
        debts: List<Debt>
    ): DebtLedgerSummary {
        val activeDebts = debts.filter { !it.isPaid }
        val paidDebts = debts.filter { it.isPaid }
        val activeIOwe = activeDebts.filter { it.direction == DebtDirection.I_OWE }
        val activeOwedToMe = activeDebts.filter { it.direction == DebtDirection.OWED_TO_ME }

        val knownCreditorIds = creditors.map { it.id }.toSet()
        val iOweByPerson = activeIOwe.groupBy { it.creditorId }
        val owedToMeByPerson = activeOwedToMe.groupBy { it.creditorId }
        val paidByPerson = paidDebts.groupBy { it.creditorId }

        val summaries = creditors.map { person ->
            val personIOwe = iOweByPerson[person.id].orEmpty()
                .sortedWith(compareByDescending<Debt> { it.date }.thenByDescending { it.createdAtMillis })
            val personOwedToMe = owedToMeByPerson[person.id].orEmpty()
                .sortedWith(compareByDescending<Debt> { it.date }.thenByDescending { it.createdAtMillis })
            val personPaid = paidByPerson[person.id].orEmpty()
                .sortedWith(compareByDescending<Debt> { it.paidAtMillis ?: it.createdAtMillis }.thenByDescending { it.id })

            val iOweSum = personIOwe.sumOf { it.amountCents }
            val owedToMeSum = personOwedToMe.sumOf { it.amountCents }

            CreditorSummary(
                creditor = person,
                iOweActiveDebts = personIOwe,
                owedToMeActiveDebts = personOwedToMe,
                paidDebts = personPaid,
                iOweActiveTotalCents = iOweSum,
                owedToMeActiveTotalCents = owedToMeSum,
                netBalanceCents = owedToMeSum - iOweSum,
                paidTotalCents = personPaid.sumOf { it.amountCents }
            )
        }.sortedWith(
            compareByDescending<CreditorSummary> { it.iOweActiveTotalCents + it.owedToMeActiveTotalCents }
                .thenBy { it.creditor.name.lowercase() }
        )

        val unassignedIOwe = activeIOwe
            .filter { it.creditorId == null || it.creditorId !in knownCreditorIds }
            .sortedWith(compareByDescending<Debt> { it.date }.thenByDescending { it.createdAtMillis })
        val unassignedOwedToMe = activeOwedToMe
            .filter { it.creditorId == null || it.creditorId !in knownCreditorIds }
            .sortedWith(compareByDescending<Debt> { it.date }.thenByDescending { it.createdAtMillis })

        val sortedPaidHistory = paidDebts.sortedWith(
            compareByDescending<Debt> { it.paidAtMillis ?: it.createdAtMillis }
                .thenByDescending { it.date }
                .thenByDescending { it.id }
        )

        val totalIOwe = activeIOwe.sumOf { it.amountCents }
        val totalOwedToMe = activeOwedToMe.sumOf { it.amountCents }
        val totalPaidIOwe = paidDebts.filter { it.direction == DebtDirection.I_OWE }.sumOf { it.amountCents }
        val totalPaidOwedToMe = paidDebts.filter { it.direction == DebtDirection.OWED_TO_ME }.sumOf { it.amountCents }

        return DebtLedgerSummary(
            totalIOweCents = totalIOwe,
            totalOwedToMeCents = totalOwedToMe,
            netBalanceCents = totalOwedToMe - totalIOwe,
            iOweActiveCount = activeIOwe.size,
            owedToMeActiveCount = activeOwedToMe.size,
            activeDebtCount = activeDebts.size,
            totalActiveDebtCents = totalIOwe,
            totalPaidIOweCents = totalPaidIOwe,
            totalPaidOwedToMeCents = totalPaidOwedToMe,
            totalPaidDebtCents = totalPaidIOwe + totalPaidOwedToMe,
            paidDebtCount = paidDebts.size,
            creditorSummaries = summaries,
            unassignedIOweDebts = unassignedIOwe,
            unassignedOwedToMeDebts = unassignedOwedToMe,
            unassignedIOweTotalCents = unassignedIOwe.sumOf { it.amountCents },
            unassignedOwedToMeTotalCents = unassignedOwedToMe.sumOf { it.amountCents },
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
