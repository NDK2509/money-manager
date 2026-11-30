package com.xiaomi.moneymanager.domain

import com.xiaomi.moneymanager.data.ExpenseCategory

/**
 * Per-category percentage weights (summing to 100%) used to automatically split
 * the monthly budget capacity across spending categories.
 */
data class CategoryCapacityWeights(
    val weightsByCategoryId: Map<String, Int> = emptyMap()
) {
    val isConfigured: Boolean
        get() = weightsByCategoryId.values.any { it > 0 }

    val totalPercent: Int
        get() = weightsByCategoryId.values.sumOf { it.coerceIn(0, 100) }

    val isValidTotal: Boolean
        get() = isConfigured && totalPercent == 100

    fun weightFor(categoryId: String): Int =
        (weightsByCategoryId[categoryId] ?: 0).coerceIn(0, 100)

    fun activeCategoryCount(allCategories: List<ExpenseCategory>): Int =
        allCategories.count { weightFor(it.id) > 0 }

    fun withWeight(categoryId: String, percent: Int): CategoryCapacityWeights {
        val cleanId = categoryId.trim()
        if (cleanId.isEmpty()) return this
        val clamped = percent.coerceIn(0, 100)
        val updated = if (clamped == 0) {
            weightsByCategoryId - cleanId
        } else {
            weightsByCategoryId + (cleanId to clamped)
        }
        return copy(weightsByCategoryId = updated)
    }

    /**
     * When a custom category is deleted, transfers any weight assigned to it into [ExpenseCategory.OTHER]
     * so an active 100% split remains valid without losing capacity sync.
     */
    fun withoutCategoryReassigningToOther(categoryId: String): CategoryCapacityWeights {
        val removedWeight = weightFor(categoryId)
        val remaining = weightsByCategoryId - categoryId
        if (removedWeight <= 0 || categoryId == ExpenseCategory.OTHER.id) {
            return copy(weightsByCategoryId = remaining)
        }
        val otherWeight = (remaining[ExpenseCategory.OTHER.id] ?: 0) + removedWeight
        return copy(
            weightsByCategoryId = remaining + (ExpenseCategory.OTHER.id to otherWeight.coerceIn(0, 100))
        )
    }

    fun encode(): String =
        weightsByCategoryId.entries
            .asSequence()
            .filter { (catId, pct) ->
                catId.isNotBlank() && pct > 0 && !catId.contains(',') && !catId.contains(':')
            }
            .sortedBy { it.key }
            .joinToString(",") { (catId, pct) -> "$catId:${pct.coerceIn(0, 100)}" }

    companion object {
        fun decode(raw: String?): CategoryCapacityWeights {
            if (raw.isNullOrBlank()) return CategoryCapacityWeights()
            val parsed = linkedMapOf<String, Int>()
            raw.split(',').forEach { token ->
                val parts = token.split(':', limit = 2)
                if (parts.size != 2) return@forEach
                val catId = parts[0].trim()
                val value = parts[1].trim().toIntOrNull() ?: return@forEach
                if (catId.isNotEmpty() && value in 1..100) {
                    parsed[catId] = value
                }
            }
            if (parsed.isEmpty() || parsed.values.sum() != 100) {
                return CategoryCapacityWeights()
            }
            return CategoryCapacityWeights(parsed)
        }

        fun equalSplit(categories: List<ExpenseCategory>): CategoryCapacityWeights {
            if (categories.isEmpty()) return CategoryCapacityWeights()
            val base = 100 / categories.size
            val remainder = 100 % categories.size
            val map = linkedMapOf<String, Int>()
            categories.forEachIndexed { idx, category ->
                val pct = base + if (idx < remainder) 1 else 0
                if (pct > 0) {
                    map[category.id] = pct
                }
            }
            return CategoryCapacityWeights(map)
        }

        fun smartDefault(categories: List<ExpenseCategory>): CategoryCapacityWeights {
            if (categories.isEmpty()) return CategoryCapacityWeights()
            val preset = mapOf(
                ExpenseCategory.FOOD.id to 25,
                ExpenseCategory.HOUSING.id to 25,
                ExpenseCategory.BILLS.id to 15,
                ExpenseCategory.TRANSPORT.id to 10,
                ExpenseCategory.SHOPPING.id to 10,
                ExpenseCategory.ENTERTAINMENT.id to 5,
                ExpenseCategory.HEALTH.id to 5,
                ExpenseCategory.EDUCATION.id to 5
            )
            val availableIds = categories.map { it.id }.toSet()
            val filtered = preset.filterKeys { it in availableIds }
            return if (filtered.values.sum() == 100) {
                CategoryCapacityWeights(filtered)
            } else {
                equalSplit(categories)
            }
        }
    }
}

data class CategoryCapacityStatus(
    val category: ExpenseCategory,
    val percent: Int,
    val capacityCents: Long,
    val spentCents: Long,
    val remainingCents: Long,
    val usageRatio: Float,
    val alertLevel: BudgetAlertLevel,
    val transactionCount: Int
)

object CategoryCapacityEngine {

    /**
     * Splits [monthlyBudgetCents] across weighted categories and assigns any integer-division
     * remainder cents to the highest-weighted category so the sum equals [monthlyBudgetCents]
     * whenever `weights.isValidTotal` is true.
     */
    fun splitCapacityCents(
        monthlyBudgetCents: Long,
        weights: CategoryCapacityWeights,
        allCategories: List<ExpenseCategory>
    ): Map<ExpenseCategory, Long> {
        val safeBudget = monthlyBudgetCents.coerceAtLeast(0L)
        val weightedCategories = allCategories.filter { weights.weightFor(it.id) > 0 }
        if (weightedCategories.isEmpty()) return emptyMap()

        val shares = linkedMapOf<ExpenseCategory, Long>()
        weightedCategories.forEach { category ->
            val pct = weights.weightFor(category.id).toLong()
            shares[category] = (safeBudget * pct) / 100L
        }

        if (weights.isValidTotal && safeBudget > 0L) {
            val allocated = shares.values.sum()
            val remainder = safeBudget - allocated
            if (remainder > 0L) {
                val primaryCategory = weightedCategories.maxByOrNull { weights.weightFor(it.id) }
                if (primaryCategory != null) {
                    shares[primaryCategory] = (shares[primaryCategory] ?: 0L) + remainder
                }
            }
        }
        return shares
    }

    fun computeStatuses(
        monthlyBudgetCents: Long,
        monthExpenses: List<Expense>,
        weights: CategoryCapacityWeights,
        allCategories: List<ExpenseCategory>
    ): List<CategoryCapacityStatus> {
        if (!weights.isConfigured) return emptyList()
        val capacities = splitCapacityCents(monthlyBudgetCents, weights, allCategories)
        if (capacities.isEmpty()) return emptyList()

        val expensesByCat = monthExpenses.groupBy { it.category.id }

        return capacities.entries
            .map { (category, capacityCents) ->
                val percent = weights.weightFor(category.id)
                val catExpenses = expensesByCat[category.id].orEmpty()
                val spentCents = catExpenses.sumOf { it.amountCents }
                val remainingCents = capacityCents - spentCents
                val usageRatio = when {
                    capacityCents > 0L -> spentCents.toFloat() / capacityCents.toFloat()
                    spentCents > 0L -> 1f
                    else -> 0f
                }
                val alertLevel = when {
                    spentCents > 0L && (capacityCents == 0L || usageRatio >= 1f) -> BudgetAlertLevel.EXCEEDED
                    usageRatio >= 0.8f -> BudgetAlertLevel.WARNING
                    else -> BudgetAlertLevel.SAFE
                }
                CategoryCapacityStatus(
                    category = category,
                    percent = percent,
                    capacityCents = capacityCents,
                    spentCents = spentCents,
                    remainingCents = remainingCents,
                    usageRatio = usageRatio,
                    alertLevel = alertLevel,
                    transactionCount = catExpenses.size
                )
            }
            .sortedWith(compareByDescending<CategoryCapacityStatus> { it.percent }.thenBy { it.category.displayName })
    }

    /**
     * Converts percentage-based capacity splits into repository-ready CategoryBudget limits,
     * omitting entries below the repository's 100-cent minimum cap.
     */
    fun computeCategoryCapSplits(
        monthlyBudgetCents: Long,
        weights: CategoryCapacityWeights,
        allCategories: List<ExpenseCategory>
    ): Map<ExpenseCategory, Long> =
        splitCapacityCents(monthlyBudgetCents, weights, allCategories)
            .filterValues { it >= 100L }
}
