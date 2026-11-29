package com.xiaomi.moneymanager.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "expenses",
    indices = [
        Index(value = ["dateEpochDay"]),
        Index(value = ["categoryId"]),
        Index(value = ["walletId"]),
        Index(value = ["recurringRuleId"])
    ]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val amountCents: Long,
    val categoryId: String,
    val dateEpochDay: Long,
    val note: String = "",
    val createdAtMillis: Long,
    val walletId: String = PaymentWallet.CASH.id,
    val recurringRuleId: Long? = null
)
