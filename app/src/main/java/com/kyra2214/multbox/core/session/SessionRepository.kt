package com.kyra2214.multbox.core.session

import kotlinx.coroutines.flow.Flow

interface SessionRepository {
    fun observeSnapshot(boxId: String): Flow<BoxSessionSnapshot?>
    suspend fun getSnapshot(boxId: String): BoxSessionSnapshot?
    suspend fun saveSnapshot(snapshot: BoxSessionSnapshot)
    suspend fun deleteSnapshot(boxId: String)
    suspend fun getSelectedBoxId(): String?
    suspend fun setSelectedBoxId(boxId: String?)
}
