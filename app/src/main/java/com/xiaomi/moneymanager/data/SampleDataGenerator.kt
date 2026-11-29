package com.xiaomi.moneymanager.data

import com.xiaomi.moneymanager.domain.CategoryBudget
import com.xiaomi.moneymanager.domain.Expense
import com.xiaomi.moneymanager.domain.ExpenseTemplate
import com.xiaomi.moneymanager.domain.RecurringFrequency
import com.xiaomi.moneymanager.domain.RecurringRule
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

data class SampleSupportingDefaults(
    val categoryBudgets: List<CategoryBudget>,
    val recurringRules: List<RecurringRule>,
    val templates: List<ExpenseTemplate>
)

/**
 * Generates deterministic, realistic multi-month expenses anchored to [referenceDate]
 * so the Calendar, Category Charts, Wallet Breakdown, Budgets, Recurring Rules,
 * Quick Templates, and 2-Duration Monthly Comparison work out of the box.
 */
object SampleDataGenerator {

    private data class SeedTemplate(
        val dayOfMonth: Int,
        val title: String,
        val baseCents: Long,
        val category: ExpenseCategory,
        val wallet: PaymentWallet,
        val note: String = ""
    )

    private val templates = listOf(
        SeedTemplate(1, "Apartment Rent", 650_00L, ExpenseCategory.HOUSING, PaymentWallet.BANK_CARD, "Monthly lease"),
        SeedTemplate(2, "Morning Espresso & Toast", 7_50L, ExpenseCategory.FOOD, PaymentWallet.CASH),
        SeedTemplate(3, "Metro Commute Pass", 32_00L, ExpenseCategory.TRANSPORT, PaymentWallet.E_WALLET, "Monthly transit"),
        SeedTemplate(4, "Fresh Groceries", 58_40L, ExpenseCategory.FOOD, PaymentWallet.E_WALLET, "Market & produce"),
        SeedTemplate(5, "Electric & Water Bill", 74_20L, ExpenseCategory.BILLS, PaymentWallet.BANK_CARD),
        SeedTemplate(7, "Running Shoes", 89_00L, ExpenseCategory.SHOPPING, PaymentWallet.CREDIT_CARD),
        SeedTemplate(9, "Dinner with Friends", 42_60L, ExpenseCategory.FOOD, PaymentWallet.CREDIT_CARD),
        SeedTemplate(10, "Fiber Internet", 35_00L, ExpenseCategory.BILLS, PaymentWallet.BANK_CARD),
        SeedTemplate(12, "Cinema & Popcorn", 24_50L, ExpenseCategory.ENTERTAINMENT, PaymentWallet.E_WALLET),
        SeedTemplate(13, "Pharmacy Vitamins", 19_80L, ExpenseCategory.HEALTH, PaymentWallet.CASH),
        SeedTemplate(15, "Online Kotlin Course", 29_00L, ExpenseCategory.EDUCATION, PaymentWallet.CREDIT_CARD),
        SeedTemplate(16, "Ride Share Airport", 26_40L, ExpenseCategory.TRANSPORT, PaymentWallet.E_WALLET),
        SeedTemplate(18, "Weekly Supermarket", 64_10L, ExpenseCategory.FOOD, PaymentWallet.BANK_CARD),
        SeedTemplate(20, "Cloud Storage & Music", 14_99L, ExpenseCategory.ENTERTAINMENT, PaymentWallet.CREDIT_CARD),
        SeedTemplate(22, "Dental Checkup", 48_00L, ExpenseCategory.HEALTH, PaymentWallet.BANK_CARD),
        SeedTemplate(24, "Coffee & Pastry", 9_20L, ExpenseCategory.FOOD, PaymentWallet.CASH),
        SeedTemplate(25, "Casual Jacket", 54_00L, ExpenseCategory.SHOPPING, PaymentWallet.CREDIT_CARD),
        SeedTemplate(27, "Fuel Refill", 41_50L, ExpenseCategory.TRANSPORT, PaymentWallet.CREDIT_CARD),
        SeedTemplate(28, "Tech Book Bundle", 22_00L, ExpenseCategory.EDUCATION, PaymentWallet.E_WALLET)
    )

    fun generate(referenceDate: LocalDate = LocalDate.now()): List<Expense> {
        val currentMonth = YearMonth.from(referenceDate)
        val result = mutableListOf<Expense>()

        // Generate 4 months: current month + 3 prior months with realistic variance
        for (monthOffset in 0..3) {
            val ym = currentMonth.minusMonths(monthOffset.toLong())
            val maxDay = if (monthOffset == 0) referenceDate.dayOfMonth else ym.lengthOfMonth()

            templates.forEachIndexed { index, seed ->
                if (seed.dayOfMonth <= maxDay) {
                    val date = ym.atDay(seed.dayOfMonth)
                    val factor = when {
                        seed.category == ExpenseCategory.HOUSING -> 1.0
                        monthOffset == 0 && seed.category == ExpenseCategory.SHOPPING -> 0.72
                        monthOffset == 1 && seed.category == ExpenseCategory.SHOPPING -> 1.38
                        monthOffset == 0 && seed.category == ExpenseCategory.FOOD -> 1.12
                        monthOffset == 2 && seed.category == ExpenseCategory.ENTERTAINMENT -> 1.45
                        monthOffset == 3 && seed.category == ExpenseCategory.TRANSPORT -> 1.25
                        else -> 0.90 + ((index + monthOffset) % 5) * 0.06
                    }
                    val adjustedCents = ((seed.baseCents * factor).toLong()).coerceAtLeast(100L)
                    val createdMillis = date.atTime(9 + (index % 11), (index * 7) % 60)
                        .toInstant(ZoneOffset.UTC)
                        .toEpochMilli()

                    result += Expense(
                        id = 0L,
                        title = seed.title,
                        amountCents = adjustedCents,
                        category = seed.category,
                        date = date,
                        note = seed.note,
                        createdAtMillis = createdMillis,
                        wallet = seed.wallet,
                        recurringRuleId = null
                    )
                }
            }
        }
        return result
    }

    fun generateSupportingDefaults(referenceDate: LocalDate = LocalDate.now()): SampleSupportingDefaults {
        val nowMillis = referenceDate.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val budgets = listOf(
            CategoryBudget(ExpenseCategory.FOOD, 220_00L, nowMillis),
            CategoryBudget(ExpenseCategory.TRANSPORT, 110_00L, nowMillis),
            CategoryBudget(ExpenseCategory.SHOPPING, 160_00L, nowMillis),
            CategoryBudget(ExpenseCategory.BILLS, 130_00L, nowMillis),
            CategoryBudget(ExpenseCategory.ENTERTAINMENT, 60_00L, nowMillis)
        )

        val nextMonthFirst = YearMonth.from(referenceDate).plusMonths(1).atDay(1)
        val inThreeDays = referenceDate.plusDays(3)
        val inEightDays = referenceDate.plusDays(8)
        val inTwelveDays = referenceDate.plusDays(12)

        val rules = listOf(
            RecurringRule(
                title = "Apartment Rent",
                amountCents = 650_00L,
                category = ExpenseCategory.HOUSING,
                wallet = PaymentWallet.BANK_CARD,
                note = "Monthly lease",
                frequency = RecurringFrequency.MONTHLY,
                dayOfMonth = 1,
                dayOfWeek = nextMonthFirst.dayOfWeek.value,
                nextDueDate = nextMonthFirst,
                isActive = true,
                autoPost = true,
                createdAtMillis = nowMillis
            ),
            RecurringRule(
                title = "Fiber Internet",
                amountCents = 35_00L,
                category = ExpenseCategory.BILLS,
                wallet = PaymentWallet.BANK_CARD,
                note = "Home broadband",
                frequency = RecurringFrequency.MONTHLY,
                dayOfMonth = inThreeDays.dayOfMonth,
                dayOfWeek = inThreeDays.dayOfWeek.value,
                nextDueDate = inThreeDays,
                isActive = true,
                autoPost = true,
                createdAtMillis = nowMillis
            ),
            RecurringRule(
                title = "Cloud Storage & Music",
                amountCents = 14_99L,
                category = ExpenseCategory.ENTERTAINMENT,
                wallet = PaymentWallet.CREDIT_CARD,
                note = "Family subscription",
                frequency = RecurringFrequency.MONTHLY,
                dayOfMonth = inEightDays.dayOfMonth,
                dayOfWeek = inEightDays.dayOfWeek.value,
                nextDueDate = inEightDays,
                isActive = true,
                autoPost = true,
                createdAtMillis = nowMillis
            ),
            RecurringRule(
                title = "Weekly Meal Prep Box",
                amountCents = 28_00L,
                category = ExpenseCategory.FOOD,
                wallet = PaymentWallet.E_WALLET,
                note = "Weekly delivery",
                frequency = RecurringFrequency.WEEKLY,
                dayOfMonth = inTwelveDays.dayOfMonth,
                dayOfWeek = inTwelveDays.dayOfWeek.value,
                nextDueDate = inTwelveDays,
                isActive = true,
                autoPost = false,
                createdAtMillis = nowMillis
            )
        )

        val quickTemplates = listOf(
            ExpenseTemplate(
                title = "Morning Espresso",
                amountCents = 4_50L,
                category = ExpenseCategory.FOOD,
                wallet = PaymentWallet.CASH,
                note = "Daily coffee",
                usageCount = 14,
                createdAtMillis = nowMillis
            ),
            ExpenseTemplate(
                title = "Lunch Bowl",
                amountCents = 12_50L,
                category = ExpenseCategory.FOOD,
                wallet = PaymentWallet.E_WALLET,
                note = "Workday lunch",
                usageCount = 9,
                createdAtMillis = nowMillis
            ),
            ExpenseTemplate(
                title = "Metro Ride",
                amountCents = 2_75L,
                category = ExpenseCategory.TRANSPORT,
                wallet = PaymentWallet.E_WALLET,
                note = "Commute",
                usageCount = 6,
                createdAtMillis = nowMillis
            ),
            ExpenseTemplate(
                title = "Grocery Top-Up",
                amountCents = 24_00L,
                category = ExpenseCategory.FOOD,
                wallet = PaymentWallet.BANK_CARD,
                note = "Produce & essentials",
                usageCount = 3,
                createdAtMillis = nowMillis
            )
        )

        return SampleSupportingDefaults(
            categoryBudgets = budgets,
            recurringRules = rules,
            templates = quickTemplates
        )
    }
}
