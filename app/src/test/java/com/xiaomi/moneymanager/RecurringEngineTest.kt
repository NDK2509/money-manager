package com.xiaomi.moneymanager

import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.data.PaymentWallet
import com.xiaomi.moneymanager.domain.RecurringEngine
import com.xiaomi.moneymanager.domain.RecurringFrequency
import com.xiaomi.moneymanager.domain.RecurringRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class RecurringEngineTest {

    @Test
    fun advanceDate_clampsMonthEndAndRestoresDay31InMarch() {
        val jan31 = LocalDate.of(2026, 1, 31)
        val feb = RecurringEngine.advanceDate(jan31, RecurringFrequency.MONTHLY, dayOfMonth = 31, dayOfWeek = 6)
        assertEquals(LocalDate.of(2026, 2, 28), feb)

        val mar = RecurringEngine.advanceDate(feb, RecurringFrequency.MONTHLY, dayOfMonth = 31, dayOfWeek = 6)
        assertEquals(LocalDate.of(2026, 3, 31), mar)

        // Leap year February 2024
        val leapFeb = RecurringEngine.advanceDate(
            LocalDate.of(2024, 1, 31),
            RecurringFrequency.MONTHLY,
            dayOfMonth = 31,
            dayOfWeek = 3
        )
        assertEquals(LocalDate.of(2024, 2, 29), leapFeb)
    }

    @Test
    fun advanceDate_handlesWeeklyAndYearlyLeapDates() {
        val monday = LocalDate.of(2026, 11, 2)
        val nextMonday = RecurringEngine.advanceDate(monday, RecurringFrequency.WEEKLY, dayOfMonth = 2, dayOfWeek = 1)
        assertEquals(LocalDate.of(2026, 11, 9), nextMonday)

        val leapDay = LocalDate.of(2024, 2, 29)
        val nextYear = RecurringEngine.advanceDate(leapDay, RecurringFrequency.YEARLY, dayOfMonth = 29, dayOfWeek = 4)
        assertEquals(LocalDate.of(2025, 2, 28), nextYear)
    }

    @Test
    fun generateDueOccurrences_respectsActiveAutoPostAndCapsAtMaxPerRule() {
        val today = LocalDate.of(2026, 11, 29)
        val rules = listOf(
            // Due 2 months ago -> generates 3 occurrences (Sep 15, Oct 15, Nov 15) and advances to Dec 15
            RecurringRule(
                id = 1L,
                title = "Internet",
                amountCents = 35_00L,
                category = ExpenseCategory.BILLS,
                wallet = PaymentWallet.BANK_CARD,
                frequency = RecurringFrequency.MONTHLY,
                dayOfMonth = 15,
                dayOfWeek = 2,
                nextDueDate = LocalDate.of(2026, 9, 15),
                isActive = true,
                autoPost = true
            ),
            // Paused rule -> ignored
            RecurringRule(
                id = 2L,
                title = "Paused Gym",
                amountCents = 50_00L,
                category = ExpenseCategory.HEALTH,
                nextDueDate = LocalDate.of(2026, 10, 1),
                isActive = false,
                autoPost = true
            ),
            // Manual rule -> ignored by auto-posting
            RecurringRule(
                id = 3L,
                title = "Manual Utility",
                amountCents = 40_00L,
                category = ExpenseCategory.BILLS,
                nextDueDate = LocalDate.of(2026, 11, 1),
                isActive = true,
                autoPost = false
            ),
            // Weekly rule 30 weeks overdue -> capped at maxPerRule = 12, nextDueDate advances strictly past today
            RecurringRule(
                id = 4L,
                title = "Weekly Coffee Box",
                amountCents = 15_00L,
                category = ExpenseCategory.FOOD,
                frequency = RecurringFrequency.WEEKLY,
                dayOfMonth = 1,
                dayOfWeek = 1,
                nextDueDate = LocalDate.of(2026, 4, 6),
                isActive = true,
                autoPost = true
            )
        )

        val batch = RecurringEngine.generateDueOccurrences(rules, today, maxPerRule = 12)
        val rule1Expenses = batch.expenses.filter { it.recurringRuleId == 1L }
        assertEquals(3, rule1Expenses.size)
        assertEquals(LocalDate.of(2026, 9, 15), rule1Expenses[0].date)
        assertEquals(LocalDate.of(2026, 10, 15), rule1Expenses[1].date)
        assertEquals(LocalDate.of(2026, 11, 15), rule1Expenses[2].date)

        val updatedRule1 = batch.updatedRules.first { it.id == 1L }
        assertEquals(LocalDate.of(2026, 12, 15), updatedRule1.nextDueDate)
        assertEquals(LocalDate.of(2026, 11, 15), updatedRule1.lastPostedDate)

        // Rule 2 & 3 skipped
        assertTrue(batch.expenses.none { it.recurringRuleId == 2L || it.recurringRuleId == 3L })

        // Rule 4 capped at 12 and advanced past today
        val rule4Expenses = batch.expenses.filter { it.recurringRuleId == 4L }
        assertEquals(12, rule4Expenses.size)
        val updatedRule4 = batch.updatedRules.first { it.id == 4L }
        assertTrue(updatedRule4.nextDueDate.isAfter(today))
    }

    @Test
    fun computeUpcomingBillsAndCommitment_computesWindowAndMonthlyEquivalent() {
        val today = LocalDate.of(2026, 11, 10)
        val rules = listOf(
            RecurringRule(
                id = 1L,
                title = "Rent",
                amountCents = 1200_00L,
                category = ExpenseCategory.HOUSING,
                frequency = RecurringFrequency.MONTHLY,
                nextDueDate = today.plusDays(20), // outside 14d window
                isActive = true
            ),
            RecurringRule(
                id = 2L,
                title = "Streaming",
                amountCents = 12_00L,
                category = ExpenseCategory.ENTERTAINMENT,
                frequency = RecurringFrequency.YEARLY,
                nextDueDate = today.plusDays(5), // inside 14d window
                isActive = true
            ),
            RecurringRule(
                id = 3L,
                title = "Meal Prep",
                amountCents = 30_00L,
                category = ExpenseCategory.FOOD,
                frequency = RecurringFrequency.WEEKLY,
                nextDueDate = today.plusDays(2), // inside 14d window
                isActive = true
            )
        )

        val upcoming = RecurringEngine.computeUpcomingBills(rules, today, windowDays = 14)
        assertEquals(2, upcoming.size)
        assertEquals(3L, upcoming[0].rule.id)
        assertEquals(2L, upcoming[0].daysUntilDue)
        assertEquals(2L, upcoming[1].rule.id)
        assertEquals(5L, upcoming[1].daysUntilDue)

        val commitment = RecurringEngine.computeMonthlyCommitmentCents(rules)
        // 1200_00 + round(12_00 / 12) + round(30_00 * 52 / 12) = 1200_00 + 1_00 + 130_00 = 1331_00
        assertEquals(1331_00L, commitment)

        val remainingNov = RecurringEngine.computeRemainingMonthRecurringCents(
            rules = rules,
            yearMonth = YearMonth.of(2026, 11),
            today = today
        )
        // Rent on Nov 30 (1200_00) + Streaming on Nov 15 (12_00) + Meal Prep on Nov 12, Nov 19, Nov 26 (3 * 30_00 = 90_00) = 1302_00
        assertEquals(1302_00L, remainingNov)
    }
}
