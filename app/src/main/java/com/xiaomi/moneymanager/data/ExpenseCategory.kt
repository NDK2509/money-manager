package com.xiaomi.moneymanager.data

/**
 * Expense category model supporting both the 9 built-in default categories
 * and user-created custom categories persisted in Room.
 */
data class ExpenseCategory(
    val id: String,
    val displayName: String,
    val colorHex: Long,
    val iconKey: String = id,
    val isBuiltIn: Boolean = false
) {
    companion object {
        val FOOD = ExpenseCategory("food", "Food & Dining", 0xFFFF6B4A, "food", isBuiltIn = true)
        val TRANSPORT = ExpenseCategory("transport", "Transport", 0xFF3B82F6, "transport", isBuiltIn = true)
        val SHOPPING = ExpenseCategory("shopping", "Shopping", 0xFFA855F7, "shopping", isBuiltIn = true)
        val BILLS = ExpenseCategory("bills", "Bills & Utilities", 0xFFF59E0B, "bills", isBuiltIn = true)
        val ENTERTAINMENT = ExpenseCategory("entertainment", "Entertainment", 0xFFEC4899, "entertainment", isBuiltIn = true)
        val HEALTH = ExpenseCategory("health", "Health", 0xFF10B981, "health", isBuiltIn = true)
        val EDUCATION = ExpenseCategory("education", "Education", 0xFF6366F1, "education", isBuiltIn = true)
        val HOUSING = ExpenseCategory("housing", "Housing", 0xFF14B8A6, "housing", isBuiltIn = true)
        val OTHER = ExpenseCategory("other", "Other", 0xFF64748B, "other", isBuiltIn = true)

        val entries: List<ExpenseCategory> = listOf(
            FOOD,
            TRANSPORT,
            SHOPPING,
            BILLS,
            ENTERTAINMENT,
            HEALTH,
            EDUCATION,
            HOUSING,
            OTHER
        )

        fun fromId(
            id: String,
            customCategories: List<ExpenseCategory> = emptyList()
        ): ExpenseCategory =
            customCategories.firstOrNull { it.id == id }
                ?: entries.firstOrNull { it.id == id }
                ?: OTHER

        fun isBuiltInId(id: String): Boolean = entries.any { it.id == id }
    }
}

object CategoryPalette {
    val colorSwatches: List<Long> = listOf(
        0xFF2563EB, // HyperOS Blue
        0xFF0EA5E9, // Sky
        0xFF14B8A6, // Teal
        0xFF10B981, // Emerald
        0xFF84CC16, // Lime
        0xFFF59E0B, // Amber
        0xFFFF6B4A, // Coral
        0xFFEF4444, // Red
        0xFFEC4899, // Pink
        0xFFA855F7, // Purple
        0xFF6366F1, // Indigo
        0xFF64748B  // Slate
    )

    val iconKeys: List<String> = listOf(
        "food",
        "coffee",
        "transport",
        "flight",
        "shopping",
        "gift",
        "bills",
        "phone",
        "entertainment",
        "gaming",
        "music",
        "health",
        "fitness",
        "education",
        "work",
        "housing",
        "pets",
        "savings",
        "laundry",
        "grocery",
        "drinks",
        "fuel",
        "motorbike",
        "parking",
        "clothes",
        "beauty",
        "cleaning",
        "electricity",
        "water",
        "wifi",
        "medicine",
        "baby",
        "repair",
        "books",
        "hotel",
        "charity"
    )
}
