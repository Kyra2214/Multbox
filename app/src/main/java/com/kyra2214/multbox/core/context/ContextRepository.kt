package com.kyra2214.multbox.core.context

import kotlinx.coroutines.flow.Flow

interface ContextRepository {
    fun observeForBox(boxId: String): Flow<List<SavedContextDocument>>
    suspend fun findById(id: String): SavedContextDocument?
    suspend fun latestVersion(boxId: String, projectName: String): Int
    suspend fun insert(document: SavedContextDocument)
    suspend fun delete(id: String)
    suspend fun deleteForBox(boxId: String)
}
