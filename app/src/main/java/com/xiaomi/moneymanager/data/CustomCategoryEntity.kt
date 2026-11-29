package com.xiaomi.moneymanager.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_categories")
data class CustomCategoryEntity(
    @PrimaryKey
    val id: String,
    val displayName: String,
    val colorHex: Long,
    val iconKey: String,
    val createdAtMillis: Long
)
