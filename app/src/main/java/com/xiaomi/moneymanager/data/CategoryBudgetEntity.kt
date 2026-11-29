package com.xiaomi.moneymanager.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "category_budgets")
data class CategoryBudgetEntity(
    @PrimaryKey
    val categoryId: String,
    val monthlyLimitCents: Long,
    val updatedAtMillis: Long
)
