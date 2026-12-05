package com.xiaomi.moneymanager.domain

import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.data.PaymentWallet
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

data class Expense(
    val id: Long = 0L,
    val title: String,
    val amountCents: Long,
    val category: ExpenseCategory,
    val date: LocalDate,
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val wallet: PaymentWallet = PaymentWallet.CASH,
    val recurringRuleId: Long? = null
)

/**
 * Inclusive monthly duration [start]..[end].
 */
data class MonthlyDuration(
    val start: YearMonth,
    val end: YearMonth
) {
    init {
        require(!end.isBefore(start)) { "Duration end ($end) cannot be before start ($start)" }
    }

    val monthCount: Int
        get() = (ChronoUnit.MONTHS.between(start, end).toInt() + 1).coerceAtLeast(1)

    val isSingleMonth: Boolean
        get() = start == end

    fun months(): List<YearMonth> {
        val list = ArrayList<YearMonth>(monthCount)
        var cursor = start
        while (!cursor.isAfter(end)) {
            list.add(cursor)
            cursor = cursor.plusMonths(1)
        }
        return list
    }

    fun contains(date: LocalDate): Boolean {
        val ym = YearMonth.from(date)
        return !ym.isBefore(start) && !ym.isAfter(end)
    }

    fun formatLabel(): String {
        val monthYearFmt = DateTimeFormatter.ofPattern("MMM yyyy", Locale.US)
        val monthOnlyFmt = DateTimeFormatter.ofPattern("MMM", Locale.US)
        return when {
            start == end -> start.format(monthYearFmt)
            start.year == end.year -> "${start.format(monthOnlyFmt)} – ${end.format(monthYearFmt)}"
            else -> "${start.format(monthYearFmt)} – ${end.format(monthYearFmt)}"
        }
    }

    companion object {
        fun singleMonth(ym: YearMonth): MonthlyDuration = MonthlyDuration(ym, ym)

        fun of(a: YearMonth, b: YearMonth): MonthlyDuration =
            if (b.isBefore(a)) MonthlyDuration(b, a) else MonthlyDuration(a, b)
    }
}

data class DaySpendingSummary(
    val date: LocalDate,
    val totalCents: Long,
    val transactionCount: Int,
    val topCategory: ExpenseCategory?,
    val intensity: Float
)

data class MonthlyCalendarStats(
    val yearMonth: YearMonth,
    val totalSpentCents: Long,
    val transactionCount: Int,
    val activeDaysCount: Int,
    val dailyAverageCents: Long,
    val activeDayAverageCents: Long,
    val maxDailySpentCents: Long,
    val peakDay: LocalDate?,
    val dailySummaries: Map<LocalDate, DaySpendingSummary>
)

data class CategorySlice(
    val category: ExpenseCategory,
    val totalCents: Long,
    val percentage: Float,
    val sweepAngle: Float,
    val transactionCount: Int
)

data class WalletSlice(
    val wallet: PaymentWallet,
    val totalCents: Long,
    val percentage: Float,
    val transactionCount: Int
)

data class ChartBarPoint(
    val label: String,
    val fullLabel: String,
    val amountCents: Long,
    val key: String
)

data class MonthTotal(
    val yearMonth: YearMonth,
    val totalCents: Long,
    val transactionCount: Int
)

data class CategoryComparison(
    val category: ExpenseCategory,
    val amountACents: Long,
    val amountBCents: Long,
    val deltaCents: Long,
    val deltaPercent: Double?,
    val shareA: Float,
    val shareB: Float
)

data class DurationComparisonResult(
    val periodA: MonthlyDuration,
    val periodB: MonthlyDuration,
    val totalACents: Long,
    val totalBCents: Long,
    val monthlyAvgACents: Long,
    val monthlyAvgBCents: Long,
    val deltaCents: Long,
    val deltaPercent: Double?,
    val avgDeltaCents: Long,
    val avgDeltaPercent: Double?,
    val transactionCountA: Int,
    val transactionCountB: Int,
    val categoryComparisons: List<CategoryComparison>,
    val monthlySeriesA: List<MonthTotal>,
    val monthlySeriesB: List<MonthTotal>,
    val biggestIncrease: CategoryComparison?,
    val biggestSaving: CategoryComparison?
)

enum class ChartRangePreset(val label: String) {
    ONE_MONTH("1M"),
    THREE_MONTHS("3M"),
    SIX_MONTHS("6M"),
    ONE_YEAR("1Y"),
    CUSTOM("Custom")
}

// --- F3: Per-Category Monthly Budgets ---

data class CategoryBudget(
    val category: ExpenseCategory,
    val monthlyLimitCents: Long,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

enum class BudgetAlertLevel {
    SAFE,
    WARNING,
    EXCEEDED
}

data class CategoryBudgetStatus(
    val category: ExpenseCategory,
    val limitCents: Long,
    val spentCents: Long,
    val remainingCents: Long,
    val usageRatio: Float,
    val alertLevel: BudgetAlertLevel
)

// --- F4: Recurring Expenses & Subscriptions ---

enum class RecurringFrequency(val id: String, val displayName: String) {
    WEEKLY("weekly", "Weekly"),
    MONTHLY("monthly", "Monthly"),
    YEARLY("yearly", "Yearly");

    companion object {
        fun fromId(id: String): RecurringFrequency =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: MONTHLY
    }
}

data class RecurringRule(
    val id: Long = 0L,
    val title: String,
    val amountCents: Long,
    val category: ExpenseCategory,
    val wallet: PaymentWallet = PaymentWallet.CASH,
    val note: String = "",
    val frequency: RecurringFrequency = RecurringFrequency.MONTHLY,
    val dayOfMonth: Int = 1,
    val dayOfWeek: Int = 1,
    val nextDueDate: LocalDate,
    val isActive: Boolean = true,
    val autoPost: Boolean = true,
    val lastPostedDate: LocalDate? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class UpcomingBill(
    val rule: RecurringRule,
    val dueDate: LocalDate,
    val daysUntilDue: Long
)

// --- F5: Spend Forecast & Smart Insights ---

enum class SpendPaceStatus {
    ON_TRACK,
    CAUTION,
    OVER_PACE
}

data class SpendForecast(
    val isCurrentMonth: Boolean,
    val totalSpentCents: Long,
    val recurringPaidCents: Long,
    val upcomingRecurringCents: Long,
    val projectedMonthEndCents: Long,
    val safeDailyAllowanceCents: Long,
    val remainingDays: Int,
    val paceStatus: SpendPaceStatus
)

enum class InsightType {
    ANOMALY_SPIKE,
    CATEGORY_SURGE,
    CATEGORY_SAVING,
    WALLET_CONCENTRATION
}

enum class InsightSeverity {
    INFO,
    POSITIVE,
    WARNING
}

data class SpendingInsight(
    val id: String,
    val type: InsightType,
    val severity: InsightSeverity,
    val title: String,
    val detail: String
)

// --- F6: Quick-Add Templates ---

data class ExpenseTemplate(
    val id: Long = 0L,
    val title: String,
    val amountCents: Long,
    val category: ExpenseCategory,
    val wallet: PaymentWallet = PaymentWallet.CASH,
    val note: String = "",
    val usageCount: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis()
)

// --- Day-by-Day Debt Tracking ---

enum class DebtDirection(val id: String, val displayName: String) {
    I_OWE("i_owe", "I Owe"),
    OWED_TO_ME("owed_to_me", "Owed to Me");

    companion object {
        fun fromId(id: String): DebtDirection =
            entries.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) } ?: I_OWE
    }
}

data class Debt(
    val id: Long = 0L,
    val title: String,
    val amountCents: Long,
    val date: LocalDate,
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val creditorId: Long? = null,
    val creditorName: String = "",
    val isPaid: Boolean = false,
    val paidAtMillis: Long? = null,
    val direction: DebtDirection = DebtDirection.I_OWE
)
