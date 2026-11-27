package com.kyra2214.multbox.data.repository

import com.kyra2214.multbox.core.box.model.BoxLifecycleState
import com.kyra2214.multbox.core.box.model.BoxProfile
import com.kyra2214.multbox.core.box.repository.BoxRepository
import com.kyra2214.multbox.data.database.dao.BoxDao
import com.kyra2214.multbox.data.database.entity.BoxEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomBoxRepository(
    private val boxDao: BoxDao
) : BoxRepository {

    override fun observeAll(): Flow<List<BoxProfile>> =
        boxDao.observeAll().map { entities -> entities.map(BoxEntity::toDomain) }

    override suspend fun findById(id: String): BoxProfile? =
        boxDao.findById(id)?.toDomain()

    override suspend fun insert(profile: BoxProfile) {
        boxDao.insert(profile.toEntity())
    }

    override suspend fun update(profile: BoxProfile) {
        boxDao.update(profile.toEntity())
    }

    override suspend fun deleteMetadata(id: String): Boolean =
        boxDao.deleteById(id) > 0
}

private fun BoxEntity.toDomain(): BoxProfile {
    val state = runCatching { BoxLifecycleState.valueOf(lifecycleState) }
        .getOrElse { error ->
            throw IllegalStateException("Unknown persisted Box state: $lifecycleState", error)
        }

    return BoxProfile(
        id = id,
        displayName = displayName,
        iconKey = iconKey,
        providerKey = providerKey,
        profileGeneration = profileGeneration,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
        lastUsedAtEpochMillis = lastUsedAtEpochMillis,
        startUrl = startUrl,
        lifecycleState = state,
        lastError = lastError
    )
}

private fun BoxProfile.toEntity(): BoxEntity =
    BoxEntity(
        id = id,
        displayName = displayName,
        iconKey = iconKey,
        providerKey = providerKey,
        profileGeneration = profileGeneration,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
        lastUsedAtEpochMillis = lastUsedAtEpochMillis,
        startUrl = startUrl,
        lifecycleState = lifecycleState.name,
        lastError = lastError
    )
