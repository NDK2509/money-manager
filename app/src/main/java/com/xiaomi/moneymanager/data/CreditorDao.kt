package com.xiaomi.moneymanager.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CreditorDao {

    @Query("SELECT * FROM creditors ORDER BY name COLLATE NOCASE ASC, id ASC")
    fun observeAll(): Flow<List<CreditorEntity>>

    @Query("SELECT * FROM creditors ORDER BY name COLLATE NOCASE ASC, id ASC")
    suspend fun getAllOnce(): List<CreditorEntity>

    @Query("SELECT * FROM creditors WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CreditorEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CreditorEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<CreditorEntity>): List<Long>

    @Update
    suspend fun update(entity: CreditorEntity)

    @Query("DELETE FROM creditors WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM creditors")
    suspend fun deleteAll()
}
