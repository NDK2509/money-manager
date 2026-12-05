package com.xiaomi.moneymanager

import com.xiaomi.moneymanager.domain.Creditor
import com.xiaomi.moneymanager.domain.Debt
import com.xiaomi.moneymanager.domain.DebtDirection
import com.xiaomi.moneymanager.domain.DebtLedgerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DebtLedgerEngineTest {

    @Test
    fun computeSummary_aggregatesTwoWayTotalsNetBalanceAndPaidHistory() {
        val minh = Creditor(id = 1L, name = "Minh", phone = "0901234567")
        val lan = Creditor(id = 2L, name = "Lan", note = "Coworker")
        val creditors = listOf(minh, lan)

        val debts = listOf(
            Debt(
                id = 10L,
                title = "Dinner split",
                amountCents = 250_000_00L,
                date = LocalDate.of(2026, 12, 1),
                creditorId = 1L,
                creditorName = "Minh",
                isPaid = false,
                direction = DebtDirection.I_OWE
            ),
            Debt(
                id = 11L,
                title = "Lent to Minh",
                amountCents = 400_000_00L,
                date = LocalDate.of(2026, 12, 2),
                creditorId = 1L,
                creditorName = "Minh",
                isPaid = false,
                direction = DebtDirection.OWED_TO_ME
            ),
            Debt(
                id = 12L,
                title = "Taxi owed to Lan",
                amountCents = 120_000_00L,
                date = LocalDate.of(2026, 12, 3),
                creditorId = 2L,
                creditorName = "Lan",
                isPaid = false,
                direction = DebtDirection.I_OWE
            ),
            Debt(
                id = 13L,
                title = "Old Rent I Owed",
                amountCents = 500_000_00L,
                date = LocalDate.of(2026, 11, 15),
                creditorId = 1L,
                creditorName = "Minh (Snapshot)",
                isPaid = true,
                paidAtMillis = 1733000000000L,
                direction = DebtDirection.I_OWE
            ),
            Debt(
                id = 14L,
                title = "Hoa paid me back",
                amountCents = 80_000_00L,
                date = LocalDate.of(2026, 11, 28),
                creditorId = null,
                creditorName = "Hoa",
                isPaid = true,
                paidAtMillis = 1733200000000L,
                direction = DebtDirection.OWED_TO_ME
            ),
            Debt(
                id = 15L,
                title = "Unassigned I Owe",
                amountCents = 30_000_00L,
                date = LocalDate.of(2026, 12, 4),
                creditorId = null,
                isPaid = false,
                direction = DebtDirection.I_OWE
            ),
            Debt(
                id = 16L,
                title = "Unassigned Owed to Me",
                amountCents = 90_000_00L,
                date = LocalDate.of(2026, 12, 5),
                creditorId = null,
                isPaid = false,
                direction = DebtDirection.OWED_TO_ME
            )
        )

        val summary = DebtLedgerEngine.computeSummary(creditors, debts)

        // Grand active totals:
        // I Owe: 250k + 120k + 30k = 400k
        // Owed to Me: 400k + 90k = 490k
        // Net: +90k
        assertEquals(400_000_00L, summary.totalIOweCents)
        assertEquals(490_000_00L, summary.totalOwedToMeCents)
        assertEquals(90_000_00L, summary.netBalanceCents)
        assertEquals(3, summary.iOweActiveCount)
        assertEquals(2, summary.owedToMeActiveCount)
        assertEquals(5, summary.activeDebtCount)

        // Paid history totals
        assertEquals(500_000_00L, summary.totalPaidIOweCents)
        assertEquals(80_000_00L, summary.totalPaidOwedToMeCents)
        assertEquals(580_000_00L, summary.totalPaidDebtCents)
        assertEquals(2, summary.paidDebtCount)

        // Per-person summaries
        assertEquals(2, summary.creditorSummaries.size)
        val minhSummary = summary.creditorSummaries[0]
        assertEquals(minh.id, minhSummary.creditor.id)
        assertEquals(250_000_00L, minhSummary.iOweActiveTotalCents)
        assertEquals(400_000_00L, minhSummary.owedToMeActiveTotalCents)
        assertEquals(150_000_00L, minhSummary.netBalanceCents)
        assertEquals(500_000_00L, minhSummary.paidTotalCents)

        val lanSummary = summary.creditorSummaries[1]
        assertEquals(lan.id, lanSummary.creditor.id)
        assertEquals(120_000_00L, lanSummary.iOweActiveTotalCents)
        assertEquals(0L, lanSummary.owedToMeActiveTotalCents)
        assertEquals(-120_000_00L, lanSummary.netBalanceCents)

        // Unassigned active splits
        assertEquals(1, summary.unassignedIOweDebts.size)
        assertEquals(30_000_00L, summary.unassignedIOweTotalCents)
        assertEquals(1, summary.unassignedOwedToMeDebts.size)
        assertEquals(90_000_00L, summary.unassignedOwedToMeTotalCents)

        // Paid history ordered newest settled first (both directions)
        assertEquals(listOf(14L, 13L), summary.paidHistory.map { it.id })
    }

    @Test
    fun resolveCreditorDisplayName_preservesImmutableSnapshotForPaidDebts() {
        val minhRenamed = Creditor(id = 1L, name = "Minh Updated")
        val map = mapOf(1L to minhRenamed)

        val paidDebt = Debt(
            id = 1L,
            title = "Settled",
            amountCents = 10_000L,
            date = LocalDate.of(2026, 12, 1),
            creditorId = 1L,
            creditorName = "Minh Original",
            isPaid = true,
            paidAtMillis = 1733000000000L,
            direction = DebtDirection.OWED_TO_ME
        )
        val activeDebt = paidDebt.copy(id = 2L, isPaid = false, paidAtMillis = null)

        // Paid debt keeps its locked snapshot name; active debt reflects live person name
        assertEquals("Minh Original", DebtLedgerEngine.resolveCreditorDisplayName(paidDebt, map))
        assertEquals("Minh Updated", DebtLedgerEngine.resolveCreditorDisplayName(activeDebt, map))
        assertTrue(paidDebt.isPaid)
    }
}
