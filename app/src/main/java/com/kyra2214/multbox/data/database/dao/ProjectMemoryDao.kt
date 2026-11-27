package com.kyra2214.multbox.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.kyra2214.multbox.data.database.entity.ProjectMemoryEntity
import com.kyra2214.multbox.data.database.entity.ProjectReferenceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectMemoryDao {
    @Query("SELECT * FROM project_memory WHERE projectKey = :projectKey LIMIT 1")
    suspend fun findMemory(projectKey: String): ProjectMemoryEntity?

    @Query("SELECT * FROM project_memory WHERE projectKey = :projectKey LIMIT 1")
    fun observeMemory(projectKey: String): Flow<ProjectMemoryEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(entity: ProjectMemoryEntity)

    @Query("SELECT * FROM project_references WHERE projectKey = :projectKey ORDER BY addedAtEpochMillis DESC")
    fun observeReferences(projectKey: String): Flow<List<ProjectReferenceEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReference(entity: ProjectReferenceEntity)

    @Query("DELETE FROM project_references WHERE id = :id")
    suspend fun deleteReference(id: String): Int

    @Query("SELECT COUNT(*) FROM project_memory")
    suspend fun countMemories(): Int

    @Query("SELECT COUNT(*) FROM project_references")
    suspend fun countReferences(): Int
}
