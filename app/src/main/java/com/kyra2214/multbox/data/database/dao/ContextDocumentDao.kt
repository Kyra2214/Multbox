package com.kyra2214.multbox.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.kyra2214.multbox.data.database.entity.ContextDocumentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContextDocumentDao {
    @Query("SELECT * FROM context_documents WHERE boxId = :boxId ORDER BY createdAtEpochMillis DESC")
    fun observeForBox(boxId: String): Flow<List<ContextDocumentEntity>>

    @Query("SELECT * FROM context_documents WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): ContextDocumentEntity?

    @Query("SELECT COALESCE(MAX(version), 0) FROM context_documents WHERE boxId = :boxId AND projectName = :projectName")
    suspend fun latestVersion(boxId: String, projectName: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: ContextDocumentEntity)

    @Query("DELETE FROM context_documents WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("DELETE FROM context_documents WHERE boxId = :boxId")
    suspend fun deleteForBox(boxId: String): Int

    @Query("SELECT COUNT(*) FROM context_documents")
    suspend fun count(): Int
}
