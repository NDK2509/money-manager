package com.xiaomi.moneymanager.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "creditors")
data class CreditorEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val phone: String = "",
    val note: String = "",
    val colorHex: Long = 0xFFEF4444L,
    val createdAtMillis: Long
)
