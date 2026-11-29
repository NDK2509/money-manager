package com.xiaomi.moneymanager

import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.data.PaymentWallet
import com.xiaomi.moneymanager.domain.BudgetAlertLevel
import com.xiaomi.moneymanager.domain.CategoryBudget
import com.xiaomi.moneymanager.domain.Expense
import com.xiaomi.moneymanager.domain.ExpenseAnalytics
import com.xiaomi.moneymanager.domain.InsightType
import com.xiaomi.moneymanager.domain.MonthlyDuration
import com.xiaomi.moneymanager.domain.RecurringFrequency
import com.xiaomi.moneymanager.domain.RecurringRule
import com.xiaomi.moneymanager.domain.SpendPaceStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ExpenseAnalyticsTest {

    private fun expense(
        amountCents: Long,
        category: ExpenseCategory,
        date: LocalDate,
        title: String = category.displayName,
        wallet: PaymentWallet = PaymentWallet.CASH,
        recurringRuleId: Long? = null
    ) = Expense(
        id = 1L,
        title = title,
        amountCents = amountCents,
        category = category,
        date = date,
        note = "",
        wallet = wallet,
        recurringRuleId = recurringRuleId
    )

    @Test
    fun monthlyDuration_normalizesReversedOrder() {
        val d = MonthlyDuration.of(YearMonth.of(2026, 11), YearMonth.of(2026, 9))
        assertEquals(YearMonth.of(2026, 9), d.start)
        assertEquals(YearMonth.of(2026, 11), d.end)
        assertEquals(3, d.monthCount)
        assertEquals(
            listOf(YearMonth.of(2026, 9), YearMonth.of(2026, 10), YearMonth.of(2026, 11)),
            d.months()
        )
    }

    @Test
    fun calendarStats_computesTotalsIntensitiesAndPeakDay() {
        val expenses = listOf(
            expense(20_00L, ExpenseCategory.FOOD, LocalDate.of(2026, 10, 3)),
            expense(30_00L, ExpenseCategory.TRANSPORT, LocalDate.of(2026, 10, 3)),
            expense(100_00L, ExpenseCategory.SHOPPING, LocalDate.of(2026, 10, 12)),
            expense(50_00L, ExpenseCategory.BILLS, LocalDate.of(2026, 9, 30))
        )

        val stats = ExpenseAnalytics.computeMonthlyCalendarStats(
            expenses = expenses,
            yearMonth = YearMonth.of(2026, 10),
            today = LocalDate.of(2026, 11, 5)
        )

        assertEquals(150_00L, stats.totalSpentCents)
        assertEquals(3, stats.transactionCount)
        assertEquals(2, stats.activeDaysCount)
        assertEquals(100_00L, stats.maxDailySpentCents)
        assertEquals(LocalDate.of(2026, 10, 12), stats.peakDay)
        assertEquals(75_00L, stats.activeDayAverageCents)
        assertEquals(150_00L / 31L, stats.dailyAverageCents)

        val day3 = stats.dailySummaries[LocalDate.of(2026, 10, 3)]
        assertNotNull(day3)
        assertEquals(50_00L, day3!!.totalCents)
        assertEquals(0.5f, day3.intensity, 0.001f)
        assertEquals(ExpenseCategory.TRANSPORT, day3.topCategory)
    }

    @Test
    fun calendarStats_handlesLeapYearFebruaryAndEmptyMonth() {
        val feb2024 = YearMonth.of(2024, 2)
        val series = ExpenseAnalytics.computeDailySeries(emptyList(), feb2024)
        assertEquals(29, series.size)

        val emptyStats = ExpenseAnalytics.computeMonthlyCalendarStats(
            expenses = emptyList(),
            yearMonth = feb2024,
            today = LocalDate.of(2026, 1, 1)
        )
        assertEquals(0L, emptyStats.totalSpentCents)
        assertEquals(0, emptyStats.activeDaysCount)
        assertNull(emptyStats.peakDay)
    }

    @Test
    fun categoryBreakdown_sortsDescendingAndSumsAnglesTo360() {
        val expenses = listOf(
            expense(10_00L, ExpenseCategory.TRANSPORT, LocalDate.of(2026, 11, 1)),
            expense(60_00L, ExpenseCategory.FOOD, LocalDate.of(2026, 11, 2)),
            expense(30_00L, ExpenseCategory.BILLS, LocalDate.of(2026, 11, 3))
        )

        val slices = ExpenseAnalytics.computeCategoryBreakdown(expenses)
        assertEquals(3, slices.size)
        assertEquals(ExpenseCategory.FOOD, slices[0].category)
        assertEquals(ExpenseCategory.BILLS, slices[1].category)
        assertEquals(ExpenseCategory.TRANSPORT, slices[2].category)

        val totalPct = slices.sumOf { it.percentage.toDouble() }
        val totalSweep = slices.sumOf { it.sweepAngle.toDouble() }
        assertEquals(100.0, totalPct, 0.05)
        assertEquals(360.0, totalSweep, 0.05)

        assertTrue(ExpenseAnalytics.computeCategoryBreakdown(emptyList()).isEmpty())
    }

    @Test
    fun walletBreakdown_computesPercentagesSortedDescending() {
        val expenses = listOf(
            expense(50_00L, ExpenseCategory.FOOD, LocalDate.of(2026, 11, 1), wallet = PaymentWallet.CASH),
            expense(150_00L, ExpenseCategory.HOUSING, LocalDate.of(2026, 11, 1), wallet = PaymentWallet.BANK_CARD),
            expense(50_00L, ExpenseCategory.SHOPPING, LocalDate.of(2026, 11, 2), wallet = PaymentWallet.CREDIT_CARD)
        )

        val slices = ExpenseAnalytics.computeWalletBreakdown(expenses)
        assertEquals(3, slices.size)
        assertEquals(PaymentWallet.BANK_CARD, slices[0].wallet)
        assertEquals(60f, slices[0].percentage, 0.01f)
        assertEquals(1, slices[0].transactionCount)
    }

    @Test
    fun categoryBudgetStatuses_classifiesSafeWarningExceededAndSortsByRatio() {
        val ym = YearMonth.of(2026, 11)
        val expenses = listOf(
            expense(50_00L, ExpenseCategory.FOOD, ym.atDay(3)),
            expense(85_00L, ExpenseCategory.TRANSPORT, ym.atDay(4)),
            expense(120_00L, ExpenseCategory.SHOPPING, ym.atDay(5))
        )
        val budgets = listOf(
            CategoryBudget(ExpenseCategory.FOOD, 100_00L),      // 50% SAFE
            CategoryBudget(ExpenseCategory.TRANSPORT, 100_00L), // 85% WARNING
            CategoryBudget(ExpenseCategory.SHOPPING, 100_00L)   // 120% EXCEEDED
        )

        val statuses = ExpenseAnalytics.computeCategoryBudgetStatuses(expenses, ym, budgets)
        assertEquals(3, statuses.size)
        assertEquals(ExpenseCategory.SHOPPING, statuses[0].category)
        assertEquals(BudgetAlertLevel.EXCEEDED, statuses[0].alertLevel)
        assertEquals(-20_00L, statuses[0].remainingCents)

        assertEquals(ExpenseCategory.TRANSPORT, statuses[1].category)
        assertEquals(BudgetAlertLevel.WARNING, statuses[1].alertLevel)

        assertEquals(ExpenseCategory.FOOD, statuses[2].category)
        assertEquals(BudgetAlertLevel.SAFE, statuses[2].alertLevel)
    }

    @Test
    fun spendForecast_computesExactProjectionAndPastMonthFallback() {
        val today = LocalDate.of(2026, 11, 15) // 30 days in Nov -> elapsed = 15, remaining = 15
        val ym = YearMonth.of(2026, 11)
        val expenses = listOf(
            // Paid recurring: 600.00
            expense(600_00L, ExpenseCategory.HOUSING, ym.atDay(1), recurringRuleId = 1L),
            // Variable spend: 300.00 over 15 days -> 20.00/day -> projected variable = 20 * 30 = 600.00
            expense(300_00L, ExpenseCategory.FOOD, ym.atDay(10), recurringRuleId = null)
        )
        val rules = listOf(
            RecurringRule(
                id = 2L,
                title = "Internet",
                amountCents = 100_00L,
                category = ExpenseCategory.BILLS,
                nextDueDate = LocalDate.of(2026, 11, 20),
                isActive = true,
                autoPost = true
            )
        )

        // Budget = 1,500.00 -> projected = 600 + 100 + 600 = 1,300.00 (CAUTION >= 85% = 1,275)
        // Safe daily = (1,500 - 900 - 100) / 15 = 500 / 15 = 33.33 -> 3333 cents
        val forecast = ExpenseAnalytics.computeSpendForecast(
            expenses = expenses,
            yearMonth = ym,
            monthlyBudgetCents = 1500_00L,
            recurringRules = rules,
            today = today
        )

        assertTrue(forecast.isCurrentMonth)
        assertEquals(900_00L, forecast.totalSpentCents)
        assertEquals(600_00L, forecast.recurringPaidCents)
        assertEquals(100_00L, forecast.upcomingRecurringCents)
        assertEquals(1300_00L, forecast.projectedMonthEndCents)
        assertEquals(15, forecast.remainingDays)
        assertEquals(500_00L / 15L, forecast.safeDailyAllowanceCents)
        assertEquals(SpendPaceStatus.CAUTION, forecast.paceStatus)

        // Past month check
        val pastForecast = ExpenseAnalytics.computeSpendForecast(
            expenses = expenses,
            yearMonth = YearMonth.of(2026, 10),
            monthlyBudgetCents = 1500_00L,
            recurringRules = rules,
            today = today
        )
        assertFalse(pastForecast.isCurrentMonth)
        assertEquals(0L, pastForecast.projectedMonthEndCents)
    }

    @Test
    fun spendingInsights_emitsAnomalySurgeSavingAndWalletConcentration() {
        val ym = YearMonth.of(2026, 11)
        val prevYm = ym.minusMonths(1)
        val today = LocalDate.of(2026, 11, 20)

        val currentExpenses = listOf(
            expense(10_00L, ExpenseCategory.FOOD, ym.atDay(1), wallet = PaymentWallet.E_WALLET),
            expense(10_00L, ExpenseCategory.FOOD, ym.atDay(2), wallet = PaymentWallet.E_WALLET),
            expense(10_00L, ExpenseCategory.FOOD, ym.atDay(3), wallet = PaymentWallet.E_WALLET),
            // Huge spike on Nov 5 (300.00 vs ~72 avg -> >2.2x)
            expense(300_00L, ExpenseCategory.FOOD, ym.atDay(5), wallet = PaymentWallet.E_WALLET),
            // Shopping down sharply vs last month (20 vs 200)
            expense(20_00L, ExpenseCategory.SHOPPING, ym.atDay(6), wallet = PaymentWallet.CASH)
        )
        val previousExpenses = listOf(
            expense(100_00L, ExpenseCategory.FOOD, prevYm.atDay(5)),
            expense(200_00L, ExpenseCategory.SHOPPING, prevYm.atDay(10))
        )
        val forecast = ExpenseAnalytics.computeSpendForecast(currentExpenses, ym, 500_00L, emptyList(), today)

        val insights = ExpenseAnalytics.computeSpendingInsights(
            expenses = currentExpenses,
            yearMonth = ym,
            previousMonthExpenses = previousExpenses,
            monthlyBudgetCents = 500_00L,
            categoryBudgetStatuses = emptyList(),
            forecast = forecast,
            today = today,
            currency = CurrencyConfig.USD
        )

        val types = insights.map { it.type }.toSet()
        assertTrue(InsightType.ANOMALY_SPIKE in types)
        assertTrue(InsightType.CATEGORY_SURGE in types)
        assertTrue(InsightType.CATEGORY_SAVING in types)
        assertTrue(InsightType.WALLET_CONCENTRATION in types)

        // Empty month returns empty list
        assertTrue(
            ExpenseAnalytics.computeSpendingInsights(
                expenses = emptyList(),
                yearMonth = ym,
                previousMonthExpenses = previousExpenses,
                monthlyBudgetCents = 500_00L,
                categoryBudgetStatuses = emptyList(),
                forecast = forecast,
                today = today
            ).isEmpty()
        )
    }

    @Test
    fun compareMonthlyDurations_computesDeltasMonthlyAvgAndInsights() {
        val periodA = MonthlyDuration.of(YearMonth.of(2026, 8), YearMonth.of(2026, 9))
        val periodB = MonthlyDuration.singleMonth(YearMonth.of(2026, 10))

        val expenses = listOf(
            expense(60_00L, ExpenseCategory.FOOD, LocalDate.of(2026, 8, 10)),
            expense(40_00L, ExpenseCategory.FOOD, LocalDate.of(2026, 9, 10)),
            expense(200_00L, ExpenseCategory.SHOPPING, LocalDate.of(2026, 9, 15)),
            expense(150_00L, ExpenseCategory.FOOD, LocalDate.of(2026, 10, 5)),
            expense(80_00L, ExpenseCategory.SHOPPING, LocalDate.of(2026, 10, 12)),
            expense(40_00L, ExpenseCategory.HEALTH, LocalDate.of(2026, 10, 20))
        )

        val result = ExpenseAnalytics.compareMonthlyDurations(expenses, periodA, periodB)

        assertEquals(300_00L, result.totalACents)
        assertEquals(270_00L, result.totalBCents)
        assertEquals(-30_00L, result.deltaCents)
        assertEquals(-10.0, result.deltaPercent!!, 0.001)

        assertEquals(150_00L, result.monthlyAvgACents)
        assertEquals(270_00L, result.monthlyAvgBCents)
        assertEquals(120_00L, result.avgDeltaCents)
        assertEquals(80.0, result.avgDeltaPercent!!, 0.001)

        assertEquals(ExpenseCategory.FOOD, result.biggestIncrease?.category)
        assertEquals(50_00L, result.biggestIncrease?.deltaCents)

        assertEquals(ExpenseCategory.SHOPPING, result.biggestSaving?.category)
        assertEquals(-120_00L, result.biggestSaving?.deltaCents)

        val healthComp = result.categoryComparisons.first { it.category == ExpenseCategory.HEALTH }
        assertEquals(0L, healthComp.amountACents)
        assertEquals(40_00L, healthComp.amountBCents)
        assertNull(healthComp.deltaPercent)

        assertEquals(2, result.monthlySeriesA.size)
        assertEquals(1, result.monthlySeriesB.size)
    }

    @Test
    fun csvExport_escapesCommasQuotesAndFormulaInjection() {
        val expenses = listOf(
            expense(12_50L, ExpenseCategory.FOOD, LocalDate.of(2026, 11, 2), title = "Lunch, \"Cafe\""),
            expense(20_00L, ExpenseCategory.OTHER, LocalDate.of(2026, 11, 3), title = "=SUM(A1:A2)")
        )
        val csv = ExpenseAnalytics.buildCsvExport(expenses, CurrencyConfig.USD)
        assertTrue(csv.contains("\"Lunch, \"\"Cafe\"\"\""))
        assertTrue(csv.contains("12.50"))
        assertTrue(csv.contains("'=SUM(A1:A2)"))
    }

    @Test
    fun customCategory_worksInBreakdownComparisonBudgetsAndInsights() {
        val pets = ExpenseCategory(
            id = "custom_pets",
            displayName = "Pets",
            colorHex = 0xFF10B981,
            iconKey = "pets",
            isBuiltIn = false
        )
        val prevYm = YearMonth.of(2026, 10)
        val currYm = YearMonth.of(2026, 11)
        val prevExpenses = listOf(expense(50_00L, pets, prevYm.atDay(10)))
        val currExpenses = listOf(expense(100_00L, pets, currYm.atDay(5)))

        val slices = ExpenseAnalytics.computeCategoryBreakdown(currExpenses)
        assertEquals(1, slices.size)
        assertEquals(pets, slices[0].category)

        val comparison = ExpenseAnalytics.compareMonthlyDurations(
            prevExpenses + currExpenses,
            MonthlyDuration.singleMonth(prevYm),
            MonthlyDuration.singleMonth(currYm)
        )
        assertEquals(pets, comparison.biggestIncrease?.category)
        assertEquals(50_00L, comparison.biggestIncrease?.deltaCents)

        val forecast = ExpenseAnalytics.computeSpendForecast(currExpenses, currYm, 200_00L, emptyList(), currYm.atDay(15))
        val insights = ExpenseAnalytics.computeSpendingInsights(
            expenses = currExpenses,
            yearMonth = currYm,
            previousMonthExpenses = prevExpenses,
            monthlyBudgetCents = 200_00L,
            categoryBudgetStatuses = emptyList(),
            forecast = forecast,
            today = currYm.atDay(15)
        )
        assertTrue(insights.any { it.type == InsightType.CATEGORY_SURGE && it.id == "surge_custom_pets" })
    }
}
