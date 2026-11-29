package com.xiaomi.moneymanager.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringRuleDao {

    @Query("SELECT * FROM recurring_rules ORDER BY isActive DESC, nextDueEpochDay ASC, id ASC")
    fun observeAll(): Flow<List<RecurringRuleEntity>>

    @Query("SELECT * FROM recurring_rules WHERE isActive = 1")
    suspend fun getAllActiveOnce(): List<RecurringRuleEntity>

    @Query("SELECT * FROM recurring_rules ORDER BY isActive DESC, nextDueEpochDay ASC, id ASC")
    suspend fun getAllOnce(): List<RecurringRuleEntity>

    @Query("SELECT * FROM recurring_rules WHERE id = :id")
    suspend fun getById(id: Long): RecurringRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RecurringRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<RecurringRuleEntity>)

    @Update
    suspend fun update(entity: RecurringRuleEntity)

    @Update
    suspend fun updateAll(entities: List<RecurringRuleEntity>)

    @Query("DELETE FROM recurring_rules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recurring_rules")
    suspend fun deleteAll()

    @Query("UPDATE recurring_rules SET categoryId = :fallbackId WHERE categoryId = :oldId")
    suspend fun reassignCategory(oldId: String, fallbackId: String)
}
