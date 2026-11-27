package com.kyra2214.multbox.core.context

import kotlinx.coroutines.flow.Flow

interface ProjectMemoryRepository {
    suspend fun findMemory(projectKey: String): ProjectMemory?
    fun observeMemory(projectKey: String): Flow<ProjectMemory?>
    suspend fun saveMemory(memory: ProjectMemory)
    fun observeReferences(projectKey: String): Flow<List<ProjectReference>>
    suspend fun addReference(reference: ProjectReference)
    suspend fun deleteReference(id: String)
}
