package com.xiaomi.moneymanager.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseTemplateDao {

    @Query("SELECT * FROM expense_templates ORDER BY usageCount DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<ExpenseTemplateEntity>>

    @Query("SELECT * FROM expense_templates ORDER BY usageCount DESC, createdAtMillis DESC")
    suspend fun getAllOnce(): List<ExpenseTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ExpenseTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<ExpenseTemplateEntity>)

    @Query("UPDATE expense_templates SET usageCount = usageCount + 1 WHERE id = :id")
    suspend fun incrementUsage(id: Long)

    @Query("DELETE FROM expense_templates WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM expense_templates")
    suspend fun deleteAll()

    @Query("UPDATE expense_templates SET categoryId = :fallbackId WHERE categoryId = :oldId")
    suspend fun reassignCategory(oldId: String, fallbackId: String)
}
