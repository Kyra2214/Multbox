package com.kyra2214.multbox.core.box.repository

import com.kyra2214.multbox.core.box.model.BoxProfile
import kotlinx.coroutines.flow.Flow

interface BoxRepository {
    fun observeAll(): Flow<List<BoxProfile>>
    suspend fun findById(id: String): BoxProfile?
    suspend fun insert(profile: BoxProfile)
    suspend fun update(profile: BoxProfile)
    suspend fun deleteMetadata(id: String): Boolean
}
