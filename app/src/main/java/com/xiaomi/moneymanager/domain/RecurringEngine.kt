package com.xiaomi.moneymanager.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.math.min
import kotlin.math.roundToLong

data class DueOccurrenceBatch(
    val expenses: List<Expense>,
    val updatedRules: List<RecurringRule>
)

/**
 * Pure Kotlin scheduling and occurrence generation engine for recurring expenses & subscriptions.
 */
object RecurringEngine {

    fun advanceDate(
        current: LocalDate,
        frequency: RecurringFrequency,
        dayOfMonth: Int,
        dayOfWeek: Int
    ): LocalDate {
        return when (frequency) {
            RecurringFrequency.WEEKLY -> current.plusWeeks(1)

            RecurringFrequency.MONTHLY -> {
                val nextMonth = YearMonth.from(current).plusMonths(1)
                val clampedDay = min(dayOfMonth.coerceIn(1, 31), nextMonth.lengthOfMonth())
                nextMonth.atDay(clampedDay)
            }

            RecurringFrequency.YEARLY -> {
                val nextMonth = YearMonth.of(current.year + 1, current.month)
                val clampedDay = min(dayOfMonth.coerceIn(1, 31), nextMonth.lengthOfMonth())
                nextMonth.atDay(clampedDay)
            }
        }
    }

    fun generateDueOccurrences(
        rules: List<RecurringRule>,
        today: LocalDate,
        maxPerRule: Int = 12
    ): DueOccurrenceBatch {
        if (rules.isEmpty() || maxPerRule <= 0) {
            return DueOccurrenceBatch(emptyList(), emptyList())
        }

        val dueExpenses = mutableListOf<Expense>()
        val updatedRules = mutableListOf<RecurringRule>()

        for (rule in rules) {
            if (!rule.isActive || !rule.autoPost || rule.nextDueDate.isAfter(today)) {
                continue
            }

            var cursor = rule.nextDueDate
            var lastPosted: LocalDate? = rule.lastPostedDate
            var generatedCount = 0

            while (!cursor.isAfter(today) && generatedCount < maxPerRule) {
                dueExpenses += Expense(
                    id = 0L,
                    title = rule.title,
                    amountCents = rule.amountCents,
                    category = rule.category,
                    date = cursor,
                    note = rule.note,
                    createdAtMillis = cursor.atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli(),
                    wallet = rule.wallet,
                    recurringRuleId = rule.id
                )
                lastPosted = cursor
                cursor = advanceDate(cursor, rule.frequency, rule.dayOfMonth, rule.dayOfWeek)
                generatedCount++
            }

            // If device clock jumped far into the future, advance cursor strictly past today
            var safety = 0
            while (!cursor.isAfter(today) && safety < 2400) {
                cursor = advanceDate(cursor, rule.frequency, rule.dayOfMonth, rule.dayOfWeek)
                safety++
            }

            updatedRules += rule.copy(
                nextDueDate = cursor,
                lastPostedDate = lastPosted
            )
        }

        return DueOccurrenceBatch(
            expenses = dueExpenses,
            updatedRules = updatedRules
        )
    }

    fun computeUpcomingBills(
        rules: List<RecurringRule>,
        today: LocalDate,
        windowDays: Long = 14
    ): List<UpcomingBill> {
        val windowEnd = today.plusDays(windowDays.coerceAtLeast(0L))
        return rules
            .filter { rule ->
                rule.isActive &&
                    !rule.nextDueDate.isBefore(today) &&
                    !rule.nextDueDate.isAfter(windowEnd)
            }
            .map { rule ->
                UpcomingBill(
                    rule = rule,
                    dueDate = rule.nextDueDate,
                    daysUntilDue = ChronoUnit.DAYS.between(today, rule.nextDueDate)
                )
            }
            .sortedWith(compareBy<UpcomingBill> { it.dueDate }.thenBy { it.rule.title })
    }

    fun computeMonthlyCommitmentCents(rules: List<RecurringRule>): Long {
        return rules
            .filter { it.isActive }
            .sumOf { rule ->
                when (rule.frequency) {
                    RecurringFrequency.MONTHLY -> rule.amountCents
                    RecurringFrequency.WEEKLY -> (rule.amountCents * 52.0 / 12.0).roundToLong()
                    RecurringFrequency.YEARLY -> (rule.amountCents / 12.0).roundToLong()
                }
            }
    }

    /**
     * Computes the sum of active recurring rule occurrences falling strictly after [today]
     * and within [yearMonth], used for month-end spending projection.
     */
    fun computeRemainingMonthRecurringCents(
        rules: List<RecurringRule>,
        yearMonth: YearMonth,
        today: LocalDate
    ): Long {
        if (YearMonth.from(today) != yearMonth) return 0L

        var totalCents = 0L
        for (rule in rules) {
            if (!rule.isActive) continue
            var cursor = rule.nextDueDate
            var guard = 0

            // Advance past overdue or today's date to count only strictly future occurrences in this month
            while (!cursor.isAfter(today) && guard < 120) {
                cursor = advanceDate(cursor, rule.frequency, rule.dayOfMonth, rule.dayOfWeek)
                guard++
            }

            while (YearMonth.from(cursor) == yearMonth && cursor.isAfter(today) && guard < 120) {
                totalCents += rule.amountCents
                cursor = advanceDate(cursor, rule.frequency, rule.dayOfMonth, rule.dayOfWeek)
                guard++
            }
        }
        return totalCents
    }

    /**
     * Returns active recurring due dates falling within [yearMonth] for Calendar visual markers.
     */
    fun computeScheduledDatesInMonth(
        rules: List<RecurringRule>,
        yearMonth: YearMonth
    ): Map<LocalDate, List<RecurringRule>> {
        val result = linkedMapOf<LocalDate, MutableList<RecurringRule>>()
        val monthEnd = yearMonth.atEndOfMonth()

        for (rule in rules) {
            if (!rule.isActive) continue
            var cursor = rule.nextDueDate
            var guard = 0
            while (!cursor.isAfter(monthEnd) && guard < 120) {
                if (YearMonth.from(cursor) == yearMonth) {
                    result.getOrPut(cursor) { mutableListOf() }.add(rule)
                }
                cursor = advanceDate(cursor, rule.frequency, rule.dayOfMonth, rule.dayOfWeek)
                guard++
            }
        }
        return result
    }
}
