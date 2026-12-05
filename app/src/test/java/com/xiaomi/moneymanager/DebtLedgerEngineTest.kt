package com.xiaomi.moneymanager

import com.xiaomi.moneymanager.domain.Creditor
import com.xiaomi.moneymanager.domain.Debt
import com.xiaomi.moneymanager.domain.DebtLedgerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DebtLedgerEngineTest {

    @Test
    fun computeSummary_aggregatesPerCreditorGrandTotalAndPaidHistory() {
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
                isPaid = false
            ),
            Debt(
                id = 11L,
                title = "Coffee",
                amountCents = 50_000_00L,
                date = LocalDate.of(2026, 12, 2),
                creditorId = 1L,
                creditorName = "Minh",
                isPaid = false
            ),
            Debt(
                id = 12L,
                title = "Taxi",
                amountCents = 120_000_00L,
                date = LocalDate.of(2026, 12, 3),
                creditorId = 2L,
                creditorName = "Lan",
                isPaid = false
            ),
            Debt(
                id = 13L,
                title = "Old Rent",
                amountCents = 500_000_00L,
                date = LocalDate.of(2026, 11, 15),
                creditorId = 1L,
                creditorName = "Minh (Snapshot)",
                isPaid = true,
                paidAtMillis = 1733000000000L
            ),
            Debt(
                id = 14L,
                title = "Recent Lunch",
                amountCents = 80_000_00L,
                date = LocalDate.of(2026, 11, 28),
                creditorId = null,
                creditorName = "Hoa",
                isPaid = true,
                paidAtMillis = 1733200000000L
            ),
            Debt(
                id = 15L,
                title = "Unassigned active",
                amountCents = 30_000_00L,
                date = LocalDate.of(2026, 12, 4),
                creditorId = null,
                isPaid = false
            )
        )

        val summary = DebtLedgerEngine.computeSummary(creditors, debts)

        // Grand active total excludes paid debts (250k + 50k + 120k + 30k = 450k)
        assertEquals(450_000_00L, summary.totalActiveDebtCents)
        assertEquals(4, summary.activeDebtCount)
        assertEquals(580_000_00L, summary.totalPaidDebtCents)
        assertEquals(2, summary.paidDebtCount)

        // Ordered by activeTotalCents DESC -> Minh (300k), then Lan (120k)
        assertEquals(2, summary.creditorSummaries.size)
        assertEquals(minh.id, summary.creditorSummaries[0].creditor.id)
        assertEquals(300_000_00L, summary.creditorSummaries[0].activeTotalCents)
        assertEquals(500_000_00L, summary.creditorSummaries[0].paidTotalCents)
        assertEquals(lan.id, summary.creditorSummaries[1].creditor.id)
        assertEquals(120_000_00L, summary.creditorSummaries[1].activeTotalCents)

        // Unassigned active
        assertEquals(1, summary.unassignedActiveDebts.size)
        assertEquals(30_000_00L, summary.unassignedActiveTotalCents)

        // Paid history ordered newest settled first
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
            paidAtMillis = 1733000000000L
        )
        val activeDebt = paidDebt.copy(id = 2L, isPaid = false, paidAtMillis = null)

        // Paid debt keeps its locked snapshot name; active debt reflects live creditor name
        assertEquals("Minh Original", DebtLedgerEngine.resolveCreditorDisplayName(paidDebt, map))
        assertEquals("Minh Updated", DebtLedgerEngine.resolveCreditorDisplayName(activeDebt, map))
        assertTrue(paidDebt.isPaid)
    }
}
