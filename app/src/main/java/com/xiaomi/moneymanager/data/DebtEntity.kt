package com.xiaomi.moneymanager.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "debts",
    indices = [Index(value = ["dateEpochDay"])]
)
data class DebtEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val amountCents: Long,
    val dateEpochDay: Long,
    val note: String = "",
    val createdAtMillis: Long
)
