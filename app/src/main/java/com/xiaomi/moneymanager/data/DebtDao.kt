package com.xiaomi.moneymanager.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DebtDao {

    @Query("SELECT * FROM debts ORDER BY dateEpochDay DESC, createdAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts ORDER BY dateEpochDay DESC, createdAtMillis DESC, id DESC")
    suspend fun getAllOnce(): List<DebtEntity>

    @Query("SELECT * FROM debts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DebtEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DebtEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<DebtEntity>)

    @Update
    suspend fun update(entity: DebtEntity)

    @Query(
        "UPDATE debts SET isPaid = 1, paidAtMillis = :paidAtMillis, creditorName = :creditorName " +
            "WHERE id = :id AND isPaid = 0"
    )
    suspend fun markPaid(id: Long, creditorName: String, paidAtMillis: Long): Int

    @Query(
        "UPDATE debts SET creditorId = NULL, " +
            "creditorName = CASE WHEN creditorName = '' THEN :fallbackName ELSE creditorName END " +
            "WHERE creditorId = :creditorId"
    )
    suspend fun clearCreditorId(creditorId: Long, fallbackName: String)

    @Query("DELETE FROM debts WHERE id = :id AND isPaid = 0")
    suspend fun deleteUnpaidById(id: Long)

    @Query("DELETE FROM debts")
    suspend fun deleteAll()
}
