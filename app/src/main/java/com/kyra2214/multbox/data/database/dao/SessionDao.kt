package com.kyra2214.multbox.data.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.kyra2214.multbox.data.database.entity.BoxSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Query("SELECT * FROM box_sessions WHERE boxId = :boxId LIMIT 1")
    suspend fun findByBoxId(boxId: String): BoxSessionEntity?

    /** Synchronous read used only on the worker IPC Binder thread. */
    @Query("SELECT * FROM box_sessions WHERE boxId = :boxId LIMIT 1")
    fun findByBoxIdForWorkerIpc(boxId: String): BoxSessionEntity?

    @Query("SELECT * FROM box_sessions WHERE boxId = :boxId LIMIT 1")
    fun observeByBoxId(boxId: String): Flow<BoxSessionEntity?>

    @Upsert
    suspend fun upsert(entity: BoxSessionEntity)

    @Query("DELETE FROM box_sessions WHERE boxId = :boxId")
    suspend fun deleteByBoxId(boxId: String): Int

    @Query("SELECT COUNT(*) FROM box_sessions")
    suspend fun count(): Int
}
