package com.xiaomi.moneymanager.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "expense_templates")
data class ExpenseTemplateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val amountCents: Long,
    val categoryId: String,
    val walletId: String,
    val note: String = "",
    val usageCount: Int = 0,
    val createdAtMillis: Long
)
