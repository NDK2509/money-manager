package com.xiaomi.moneymanager.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recurring_rules",
    indices = [
        Index(value = ["nextDueEpochDay"])
    ]
)
data class RecurringRuleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val amountCents: Long,
    val categoryId: String,
    val walletId: String,
    val note: String = "",
    val frequency: String,
    val dayOfMonth: Int,
    val dayOfWeek: Int,
    val nextDueEpochDay: Long,
    val isActive: Boolean = true,
    val autoPost: Boolean = true,
    val lastPostedEpochDay: Long? = null,
    val createdAtMillis: Long
)
