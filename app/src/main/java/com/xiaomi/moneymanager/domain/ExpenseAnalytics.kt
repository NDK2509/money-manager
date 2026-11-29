package com.xiaomi.moneymanager.domain

import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.data.MoneyFormatter
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Pure Kotlin analytics engine for calendar statistics, category & wallet charts,
 * category budgets, month-end spend forecasting, smart insights, and 2-duration comparison.
 */
object ExpenseAnalytics {

    fun filterByDuration(expenses: List<Expense>, duration: MonthlyDuration): List<Expense> =
        expenses.filter { duration.contains(it.date) }

    fun computeMonthlyCalendarStats(
        expenses: List<Expense>,
        yearMonth: YearMonth,
        today: LocalDate = LocalDate.now()
    ): MonthlyCalendarStats {
        val monthExpenses = expenses.filter { YearMonth.from(it.date) == yearMonth }
        val groupedByDay = monthExpenses.groupBy { it.date }

        val rawTotals = groupedByDay.mapValues { (_, list) ->
            list.sumOf { it.amountCents }
        }
        val maxDaily = rawTotals.values.maxOrNull() ?: 0L

        val summaries = groupedByDay.mapValues { (date, list) ->
            val total = list.sumOf { it.amountCents }
            val topCat = list.groupBy { it.category }
                .maxByOrNull { (_, catList) -> catList.sumOf { it.amountCents } }
                ?.key
            val intensity = if (maxDaily > 0L) {
                (total.toFloat() / maxDaily.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            DaySpendingSummary(
                date = date,
                totalCents = total,
                transactionCount = list.size,
                topCategory = topCat,
                intensity = intensity
            )
        }

        val totalSpent = monthExpenses.sumOf { it.amountCents }
        val activeDays = summaries.count { it.value.totalCents > 0L }

        val elapsedDaysInMonth = when {
            yearMonth == YearMonth.from(today) -> today.dayOfMonth.coerceAtLeast(1)
            else -> yearMonth.lengthOfMonth()
        }

        val dailyAverage = if (totalSpent > 0L) totalSpent / elapsedDaysInMonth else 0L
        val activeDayAverage = if (activeDays > 0) totalSpent / activeDays else 0L
        val peakEntry = summaries.maxByOrNull { it.value.totalCents }

        return MonthlyCalendarStats(
            yearMonth = yearMonth,
            totalSpentCents = totalSpent,
            transactionCount = monthExpenses.size,
            activeDaysCount = activeDays,
            dailyAverageCents = dailyAverage,
            activeDayAverageCents = activeDayAverage,
            maxDailySpentCents = maxDaily,
            peakDay = if ((peakEntry?.value?.totalCents ?: 0L) > 0L) peakEntry?.key else null,
            dailySummaries = summaries
        )
    }

    fun computeCategoryBreakdown(expenses: List<Expense>): List<CategorySlice> {
        val total = expenses.sumOf { it.amountCents }
        if (total <= 0L) return emptyList()

        return expenses.groupBy { it.category }
            .mapNotNull { (category, list) ->
                val catTotal = list.sumOf { it.amountCents }
                if (catTotal <= 0L) return@mapNotNull null
                val fraction = catTotal.toFloat() / total.toFloat()
                CategorySlice(
                    category = category,
                    totalCents = catTotal,
                    percentage = fraction * 100f,
                    sweepAngle = fraction * 360f,
                    transactionCount = list.size
                )
            }
            .sortedByDescending { it.totalCents }
    }

    fun computeWalletBreakdown(expenses: List<Expense>): List<WalletSlice> {
        val total = expenses.sumOf { it.amountCents }
        if (total <= 0L) return emptyList()

        return expenses.groupBy { it.wallet }
            .mapNotNull { (wallet, list) ->
                val walletTotal = list.sumOf { it.amountCents }
                if (walletTotal <= 0L) return@mapNotNull null
                val fraction = walletTotal.toFloat() / total.toFloat()
                WalletSlice(
                    wallet = wallet,
                    totalCents = walletTotal,
                    percentage = fraction * 100f,
                    transactionCount = list.size
                )
            }
            .sortedByDescending { it.totalCents }
    }

    fun computeCategoryBudgetStatuses(
        expenses: List<Expense>,
        yearMonth: YearMonth,
        budgets: List<CategoryBudget>
    ): List<CategoryBudgetStatus> {
        if (budgets.isEmpty()) return emptyList()

        val spentByCategory = expenses
            .filter { YearMonth.from(it.date) == yearMonth }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amountCents } }

        return budgets
            .filter { it.monthlyLimitCents > 0L }
            .map { budget ->
                val spent = spentByCategory[budget.category] ?: 0L
                val ratio = spent.toFloat() / budget.monthlyLimitCents.toFloat()
                val alert = when {
                    ratio >= 1.00f -> BudgetAlertLevel.EXCEEDED
                    ratio >= 0.80f -> BudgetAlertLevel.WARNING
                    else -> BudgetAlertLevel.SAFE
                }
                CategoryBudgetStatus(
                    category = budget.category,
                    limitCents = budget.monthlyLimitCents,
                    spentCents = spent,
                    remainingCents = budget.monthlyLimitCents - spent,
                    usageRatio = ratio,
                    alertLevel = alert
                )
            }
            .sortedWith(compareByDescending<CategoryBudgetStatus> { it.usageRatio }.thenByDescending { it.spentCents })
    }

    fun computeSpendForecast(
        expenses: List<Expense>,
        yearMonth: YearMonth,
        monthlyBudgetCents: Long,
        recurringRules: List<RecurringRule>,
        today: LocalDate = LocalDate.now()
    ): SpendForecast {
        val monthExpenses = expenses.filter { YearMonth.from(it.date) == yearMonth }
        val totalSpentCents = monthExpenses.sumOf { it.amountCents }
        val recurringPaidCents = monthExpenses
            .filter { it.recurringRuleId != null }
            .sumOf { it.amountCents }

        val currentYm = YearMonth.from(today)
        if (yearMonth != currentYm) {
            val paceStatus = when {
                monthlyBudgetCents <= 0L -> SpendPaceStatus.ON_TRACK
                totalSpentCents > monthlyBudgetCents -> SpendPaceStatus.OVER_PACE
                totalSpentCents >= (monthlyBudgetCents * 0.85).roundToLong() -> SpendPaceStatus.CAUTION
                else -> SpendPaceStatus.ON_TRACK
            }
            return SpendForecast(
                isCurrentMonth = false,
                totalSpentCents = totalSpentCents,
                recurringPaidCents = recurringPaidCents,
                upcomingRecurringCents = 0L,
                projectedMonthEndCents = totalSpentCents,
                safeDailyAllowanceCents = max(0L, monthlyBudgetCents - totalSpentCents),
                remainingDays = 0,
                paceStatus = paceStatus
            )
        }

        val elapsedDays = today.dayOfMonth.coerceAtLeast(1)
        val totalDays = yearMonth.lengthOfMonth()
        val remainingDays = (totalDays - today.dayOfMonth).coerceAtLeast(0)
        val variableSpentCents = (totalSpentCents - recurringPaidCents).coerceAtLeast(0L)
        val upcomingRecurringCents = RecurringEngine.computeRemainingMonthRecurringCents(
            rules = recurringRules,
            yearMonth = yearMonth,
            today = today
        )

        val projectedVariable = ((variableSpentCents.toDouble() / elapsedDays.toDouble()) * totalDays.toDouble())
            .roundToLong()
        val projectedMonthEndCents = recurringPaidCents + upcomingRecurringCents + projectedVariable

        val safeDailyAllowanceCents = if (remainingDays > 0) {
            max(0L, monthlyBudgetCents - totalSpentCents - upcomingRecurringCents) / remainingDays
        } else {
            max(0L, monthlyBudgetCents - totalSpentCents)
        }

        val paceStatus = when {
            monthlyBudgetCents <= 0L -> SpendPaceStatus.ON_TRACK
            projectedMonthEndCents > monthlyBudgetCents -> SpendPaceStatus.OVER_PACE
            projectedMonthEndCents >= (monthlyBudgetCents * 0.85).roundToLong() -> SpendPaceStatus.CAUTION
            else -> SpendPaceStatus.ON_TRACK
        }

        return SpendForecast(
            isCurrentMonth = true,
            totalSpentCents = totalSpentCents,
            recurringPaidCents = recurringPaidCents,
            upcomingRecurringCents = upcomingRecurringCents,
            projectedMonthEndCents = projectedMonthEndCents,
            safeDailyAllowanceCents = safeDailyAllowanceCents,
            remainingDays = remainingDays,
            paceStatus = paceStatus
        )
    }

    fun computeSpendingInsights(
        expenses: List<Expense>,
        yearMonth: YearMonth,
        previousMonthExpenses: List<Expense>,
        monthlyBudgetCents: Long,
        categoryBudgetStatuses: List<CategoryBudgetStatus>,
        forecast: SpendForecast,
        today: LocalDate = LocalDate.now(),
        currency: CurrencyConfig = CurrencyConfig.USD
    ): List<SpendingInsight> {
        val monthExpenses = expenses.filter { YearMonth.from(it.date) == yearMonth }
        if (monthExpenses.isEmpty()) return emptyList()

        val insights = mutableListOf<SpendingInsight>()
        val totalSpent = monthExpenses.sumOf { it.amountCents }

        // 1. ANOMALY_SPIKE: single day or single expense spike >= 2.2x average
        val dailyTotals = monthExpenses.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.amountCents } }
        if (dailyTotals.size >= 3 && totalSpent > 0L) {
            val avgActiveDay = totalSpent / dailyTotals.size
            val peakEntry = dailyTotals.maxByOrNull { it.value }
            if (peakEntry != null && avgActiveDay > 0L && peakEntry.value >= (avgActiveDay * 2.2).roundToLong()) {
                val ratio = peakEntry.value.toDouble() / avgActiveDay.toDouble()
                val dayFmt = DateTimeFormatter.ofPattern("MMM d", Locale.US)
                insights += SpendingInsight(
                    id = "anomaly_${peakEntry.key}",
                    type = InsightType.ANOMALY_SPIKE,
                    severity = InsightSeverity.WARNING,
                    title = "Spending spike on ${peakEntry.key.format(dayFmt)}",
                    detail = "${MoneyFormatter.formatCompact(peakEntry.value, currency)} (${String.format(Locale.US, "%.1fx", ratio)} your ${MoneyFormatter.formatCompact(avgActiveDay, currency)} active-day avg)"
                )
            }
        } else if (monthExpenses.size >= 3 && totalSpent > 0L) {
            val avgItem = totalSpent / monthExpenses.size
            val maxItem = monthExpenses.maxByOrNull { it.amountCents }
            if (maxItem != null && avgItem > 0L && maxItem.amountCents >= (avgItem * 2.5).roundToLong()) {
                insights += SpendingInsight(
                    id = "anomaly_item_${maxItem.id}",
                    type = InsightType.ANOMALY_SPIKE,
                    severity = InsightSeverity.WARNING,
                    title = "Large purchase: ${maxItem.title}",
                    detail = "${MoneyFormatter.formatCompact(maxItem.amountCents, currency)} accounts for ${((maxItem.amountCents * 100L) / totalSpent)}% of this month"
                )
            }
        }

        // 2 & 3. CATEGORY_SURGE & CATEGORY_SAVING vs previous month
        if (previousMonthExpenses.isNotEmpty()) {
            val currByCat = monthExpenses.groupBy { it.category }.mapValues { (_, l) -> l.sumOf { it.amountCents } }
            val prevByCat = previousMonthExpenses.groupBy { it.category }.mapValues { (_, l) -> l.sumOf { it.amountCents } }

            val categoriesInScope = (currByCat.keys + prevByCat.keys)

            val surge = categoriesInScope
                .mapNotNull { cat ->
                    val prev = prevByCat[cat] ?: 0L
                    val curr = currByCat[cat] ?: 0L
                    if (prev > 0L && curr > prev) {
                        val pct = ((curr - prev).toDouble() / prev.toDouble()) * 100.0
                        if (pct >= 25.0) Triple(cat, curr - prev, pct) else null
                    } else null
                }
                .maxByOrNull { it.second }

            if (surge != null) {
                insights += SpendingInsight(
                    id = "surge_${surge.first.id}",
                    type = InsightType.CATEGORY_SURGE,
                    severity = InsightSeverity.WARNING,
                    title = "${surge.first.displayName} up ${String.format(Locale.US, "%.0f%%", surge.third)}",
                    detail = "+${MoneyFormatter.formatCompact(surge.second, currency)} compared to last month"
                )
            }

            val saving = categoriesInScope
                .mapNotNull { cat ->
                    val prev = prevByCat[cat] ?: 0L
                    val curr = currByCat[cat] ?: 0L
                    if (prev > 0L && curr < prev) {
                        val pct = ((prev - curr).toDouble() / prev.toDouble()) * 100.0
                        if (pct >= 20.0) Triple(cat, prev - curr, pct) else null
                    } else null
                }
                .maxByOrNull { it.second }

            if (saving != null) {
                insights += SpendingInsight(
                    id = "saving_${saving.first.id}",
                    type = InsightType.CATEGORY_SAVING,
                    severity = InsightSeverity.POSITIVE,
                    title = "${saving.first.displayName} down ${String.format(Locale.US, "%.0f%%", saving.third)}",
                    detail = "Saved ${MoneyFormatter.formatCompact(saving.second, currency)} vs last month"
                )
            }
        }

        // 4. WALLET_CONCENTRATION: top wallet >= 65% of monthly spend
        if (monthExpenses.size >= 2 && totalSpent > 0L) {
            val topWallet = computeWalletBreakdown(monthExpenses).firstOrNull()
            if (topWallet != null && topWallet.percentage >= 65f) {
                insights += SpendingInsight(
                    id = "wallet_${topWallet.wallet.id}",
                    type = InsightType.WALLET_CONCENTRATION,
                    severity = InsightSeverity.INFO,
                    title = "${topWallet.wallet.displayName} leads (${String.format(Locale.US, "%.0f%%", topWallet.percentage)})",
                    detail = "${MoneyFormatter.formatCompact(topWallet.totalCents, currency)} across ${topWallet.transactionCount} transactions"
                )
            }
        }

        return insights
    }

    fun computeDailySeries(
        expenses: List<Expense>,
        yearMonth: YearMonth
    ): List<ChartBarPoint> {
        val fullFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
        val totalsByDay = expenses
            .filter { YearMonth.from(it.date) == yearMonth }
            .groupBy { it.date.dayOfMonth }
            .mapValues { (_, list) -> list.sumOf { it.amountCents } }

        val daysInMonth = yearMonth.lengthOfMonth()
        return (1..daysInMonth).map { day ->
            val date = yearMonth.atDay(day)
            ChartBarPoint(
                label = day.toString(),
                fullLabel = date.format(fullFormatter),
                amountCents = totalsByDay[day] ?: 0L,
                key = date.toString()
            )
        }
    }

    fun computeMonthlySeries(
        expenses: List<Expense>,
        duration: MonthlyDuration
    ): List<MonthTotal> {
        val grouped = expenses
            .filter { duration.contains(it.date) }
            .groupBy { YearMonth.from(it.date) }

        return duration.months().map { ym ->
            val list = grouped[ym].orEmpty()
            MonthTotal(
                yearMonth = ym,
                totalCents = list.sumOf { it.amountCents },
                transactionCount = list.size
            )
        }
    }

    fun compareMonthlyDurations(
        expenses: List<Expense>,
        periodA: MonthlyDuration,
        periodB: MonthlyDuration
    ): DurationComparisonResult {
        val expensesA = filterByDuration(expenses, periodA)
        val expensesB = filterByDuration(expenses, periodB)

        val totalA = expensesA.sumOf { it.amountCents }
        val totalB = expensesB.sumOf { it.amountCents }
        val avgA = totalA / periodA.monthCount
        val avgB = totalB / periodB.monthCount

        val delta = totalB - totalA
        val deltaPct = computeDeltaPercent(totalA, totalB)
        val avgDelta = avgB - avgA
        val avgDeltaPct = computeDeltaPercent(avgA, avgB)

        val mapA = expensesA.groupBy { it.category }.mapValues { (_, l) -> l.sumOf { it.amountCents } }
        val mapB = expensesB.groupBy { it.category }.mapValues { (_, l) -> l.sumOf { it.amountCents } }

        val comparisons = (mapA.keys + mapB.keys)
            .mapNotNull { category ->
                val a = mapA[category] ?: 0L
                val b = mapB[category] ?: 0L
                if (a == 0L && b == 0L) return@mapNotNull null
                CategoryComparison(
                    category = category,
                    amountACents = a,
                    amountBCents = b,
                    deltaCents = b - a,
                    deltaPercent = computeDeltaPercent(a, b),
                    shareA = if (totalA > 0L) a.toFloat() / totalA.toFloat() else 0f,
                    shareB = if (totalB > 0L) b.toFloat() / totalB.toFloat() else 0f
                )
            }
            .sortedByDescending { max(it.amountACents, it.amountBCents) }

        val biggestIncrease = comparisons
            .filter { it.deltaCents > 0L }
            .maxByOrNull { it.deltaCents }

        val biggestSaving = comparisons
            .filter { it.deltaCents < 0L }
            .minByOrNull { it.deltaCents }

        return DurationComparisonResult(
            periodA = periodA,
            periodB = periodB,
            totalACents = totalA,
            totalBCents = totalB,
            monthlyAvgACents = avgA,
            monthlyAvgBCents = avgB,
            deltaCents = delta,
            deltaPercent = deltaPct,
            avgDeltaCents = avgDelta,
            avgDeltaPercent = avgDeltaPct,
            transactionCountA = expensesA.size,
            transactionCountB = expensesB.size,
            categoryComparisons = comparisons,
            monthlySeriesA = computeMonthlySeries(expensesA, periodA),
            monthlySeriesB = computeMonthlySeries(expensesB, periodB),
            biggestIncrease = biggestIncrease,
            biggestSaving = biggestSaving
        )
    }

    fun computeDeltaPercent(baseline: Long, current: Long): Double? = when {
        baseline == 0L && current == 0L -> 0.0
        baseline == 0L -> null
        else -> ((current - baseline).toDouble() / baseline.toDouble()) * 100.0
    }

    fun buildCsvExport(expenses: List<Expense>, currency: CurrencyConfig): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Title,Category,Wallet,Amount (${currency.code}),Formatted,Note")
        val sorted = expenses.sortedWith(compareByDescending<Expense> { it.date }.thenByDescending { it.createdAtMillis })
        for (expense in sorted) {
            val major = if (currency.showDecimals) {
                String.format(Locale.US, "%.2f", expense.amountCents / 100.0)
            } else {
                (expense.amountCents / 100L).toString()
            }
            val formatted = MoneyFormatter.format(expense.amountCents, currency)
            sb.appendLine(
                listOf(
                    expense.date.toString(),
                    escapeCsv(expense.title),
                    escapeCsv(expense.category.displayName),
                    escapeCsv(expense.wallet.displayName),
                    major,
                    escapeCsv(formatted),
                    escapeCsv(expense.note)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val neutralized = if (
            value.isNotEmpty() &&
            (value[0] == '=' || value[0] == '+' || value[0] == '-' || value[0] == '@' || value[0] == '\t' || value[0] == '\r')
        ) {
            "'$value"
        } else {
            value
        }
        val needsQuotes = neutralized.contains(',') || neutralized.contains('"') || neutralized.contains('\n') || neutralized.contains('\r')
        return if (needsQuotes) {
            "\"${neutralized.replace("\"", "\"\"")}\""
        } else {
            neutralized
        }
    }
}
