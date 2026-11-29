package com.xiaomi.moneymanager.data

/**
 * Supported expense categories with stable string IDs for Room persistence
 * and distinct HyperOS-inspired accent colors.
 */
enum class ExpenseCategory(
    val id: String,
    val displayName: String,
    val colorHex: Long
) {
    FOOD("food", "Food & Dining", 0xFFFF6B4A),
    TRANSPORT("transport", "Transport", 0xFF3B82F6),
    SHOPPING("shopping", "Shopping", 0xFFA855F7),
    BILLS("bills", "Bills & Utilities", 0xFFF59E0B),
    ENTERTAINMENT("entertainment", "Entertainment", 0xFFEC4899),
    HEALTH("health", "Health", 0xFF10B981),
    EDUCATION("education", "Education", 0xFF6366F1),
    HOUSING("housing", "Housing", 0xFF14B8A6),
    OTHER("other", "Other", 0xFF64748B);

    companion object {
        fun fromId(id: String): ExpenseCategory =
            entries.firstOrNull { it.id == id } ?: OTHER
    }
}
