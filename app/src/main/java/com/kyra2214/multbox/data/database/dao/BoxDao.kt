package com.kyra2214.multbox.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.kyra2214.multbox.data.database.entity.BoxEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BoxDao {
    @Query("SELECT * FROM boxes ORDER BY updatedAtEpochMillis DESC")
    fun observeAll(): Flow<List<BoxEntity>>

    @Query("SELECT * FROM boxes WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): BoxEntity?

    /** Synchronous read used only on the worker IPC Binder thread. */
    @Query("SELECT * FROM boxes ORDER BY updatedAtEpochMillis DESC")
    fun findAllForWorkerIpc(): List<BoxEntity>

    /** Synchronous read used only on the worker IPC Binder thread. */
    @Query("SELECT * FROM boxes WHERE id = :id LIMIT 1")
    fun findByIdForWorkerIpc(id: String): BoxEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: BoxEntity)

    @Update(onConflict = OnConflictStrategy.ABORT)
    suspend fun update(entity: BoxEntity)

    @Query("DELETE FROM boxes WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("SELECT COUNT(*) FROM boxes")
    suspend fun count(): Int
}
