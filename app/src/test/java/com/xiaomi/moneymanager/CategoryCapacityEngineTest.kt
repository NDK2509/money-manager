package com.xiaomi.moneymanager

import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.domain.BudgetAlertLevel
import com.xiaomi.moneymanager.domain.CategoryCapacityEngine
import com.xiaomi.moneymanager.domain.CategoryCapacityWeights
import com.xiaomi.moneymanager.domain.Expense
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CategoryCapacityEngineTest {

    @Test
    fun splitCapacityCents_preservesExactTotalWithRemainder() {
        val weights = CategoryCapacityWeights.smartDefault(ExpenseCategory.entries)
        assertTrue(weights.isValidTotal)
        val budget = 100_003L // non-divisible by 100
        val splits = CategoryCapacityEngine.splitCapacityCents(budget, weights, ExpenseCategory.entries)

        assertEquals(budget, splits.values.sum())
        // Highest-weighted category absorbs remainder cents
        assertEquals(25_000L + 3L, splits[ExpenseCategory.FOOD])
        assertEquals(25_000L, splits[ExpenseCategory.HOUSING])
        assertEquals(15_000L, splits[ExpenseCategory.BILLS])
    }

    @Test
    fun computeStatuses_tracksSpendRemainingAndAlertLevels() {
        val customPets = ExpenseCategory(
            id = "custom_pets",
            displayName = "Pets",
            colorHex = 0xFF10B981,
            iconKey = "pets",
            isBuiltIn = false
        )
        val categories = ExpenseCategory.entries + customPets
        val weights = CategoryCapacityWeights()
            .withWeight(ExpenseCategory.FOOD.id, 50)
            .withWeight(ExpenseCategory.TRANSPORT.id, 30)
            .withWeight(customPets.id, 20)

        val expenses = listOf(
            Expense(
                id = 1L,
                title = "Groceries",
                amountCents = 42_000L,
                category = ExpenseCategory.FOOD,
                date = LocalDate.of(2026, 11, 5)
            ),
            Expense(
                id = 2L,
                title = "Metro",
                amountCents = 33_000L,
                category = ExpenseCategory.TRANSPORT,
                date = LocalDate.of(2026, 11, 6)
            ),
            Expense(
                id = 3L,
                title = "Pet food",
                amountCents = 10_000L,
                category = customPets,
                date = LocalDate.of(2026, 11, 7)
            )
        )

        val statuses = CategoryCapacityEngine.computeStatuses(
            monthlyBudgetCents = 100_000L,
            monthExpenses = expenses,
            weights = weights,
            allCategories = categories
        ).associateBy { it.category }

        val food = statuses.getValue(ExpenseCategory.FOOD)
        assertEquals(50, food.percent)
        assertEquals(50_000L, food.capacityCents)
        assertEquals(42_000L, food.spentCents)
        assertEquals(8_000L, food.remainingCents)
        assertEquals(BudgetAlertLevel.WARNING, food.alertLevel) // 84%

        val transport = statuses.getValue(ExpenseCategory.TRANSPORT)
        assertEquals(30_000L, transport.capacityCents)
        assertEquals(-3_000L, transport.remainingCents)
        assertEquals(BudgetAlertLevel.EXCEEDED, transport.alertLevel)

        val pets = statuses.getValue(customPets)
        assertEquals(20_000L, pets.capacityCents)
        assertEquals(10_000L, pets.remainingCents)
        assertEquals(BudgetAlertLevel.SAFE, pets.alertLevel)
        assertFalse(statuses.containsKey(ExpenseCategory.SHOPPING)) // 0% omitted
    }

    @Test
    fun equalSplitAndReassignOnDelete_alwaysSumTo100() {
        val customA = ExpenseCategory("custom_a", "Custom A", 0xFF2563EB, "work", isBuiltIn = false)
        val categories = ExpenseCategory.entries + customA
        val equal = CategoryCapacityWeights.equalSplit(categories)
        assertTrue(equal.isValidTotal)
        assertEquals(100, equal.totalPercent)

        val afterDelete = equal.withoutCategoryReassigningToOther(customA.id)
        assertTrue(afterDelete.isValidTotal)
        assertEquals(0, afterDelete.weightFor(customA.id))
        assertEquals(equal.weightFor(ExpenseCategory.OTHER.id) + equal.weightFor(customA.id), afterDelete.weightFor(ExpenseCategory.OTHER.id))
    }

    @Test
    fun encodeDecode_roundTripsAndRejectsInvalidTotals() {
        val weights = CategoryCapacityWeights()
            .withWeight(ExpenseCategory.FOOD.id, 60)
            .withWeight(ExpenseCategory.BILLS.id, 40)
        assertTrue(weights.isValidTotal)

        val encoded = weights.encode()
        val decoded = CategoryCapacityWeights.decode(encoded)
        assertEquals(weights.weightsByCategoryId, decoded.weightsByCategoryId)

        // Sum != 100 or garbage falls back to empty unconfigured weights
        assertFalse(CategoryCapacityWeights.decode("food:50,bills:10").isConfigured)
        assertFalse(CategoryCapacityWeights.decode("malformed").isConfigured)
        assertFalse(weights.withWeight(ExpenseCategory.FOOD.id, 80).isValidTotal)
    }
}
