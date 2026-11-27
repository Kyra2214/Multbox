package com.kyra2214.multbox.data.repository

import com.kyra2214.multbox.core.context.ContextRepository
import com.kyra2214.multbox.core.context.SavedContextDocument
import com.kyra2214.multbox.data.database.dao.ContextDocumentDao
import com.kyra2214.multbox.data.database.entity.ContextDocumentEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomContextRepository(
    private val dao: ContextDocumentDao
) : ContextRepository {
    override fun observeForBox(boxId: String): Flow<List<SavedContextDocument>> =
        dao.observeForBox(boxId).map { rows -> rows.map(ContextDocumentEntity::toDomain) }

    override suspend fun findById(id: String): SavedContextDocument? =
        dao.findById(id)?.toDomain()

    override suspend fun latestVersion(boxId: String, projectName: String): Int =
        dao.latestVersion(boxId, projectName)

    override suspend fun insert(document: SavedContextDocument) {
        dao.insert(document.toEntity())
    }

    override suspend fun delete(id: String) {
        dao.deleteById(id)
    }

    override suspend fun deleteForBox(boxId: String) {
        dao.deleteForBox(boxId)
    }
}

private fun ContextDocumentEntity.toDomain() = SavedContextDocument(
    id = id,
    boxId = boxId,
    providerKey = providerKey,
    projectName = projectName,
    title = title,
    sourceUrl = sourceUrl,
    markdown = markdown,
    version = version,
    createdAtEpochMillis = createdAtEpochMillis
)

private fun SavedContextDocument.toEntity() = ContextDocumentEntity(
    id = id,
    boxId = boxId,
    providerKey = providerKey,
    projectName = projectName,
    title = title,
    sourceUrl = sourceUrl,
    markdown = markdown,
    version = version,
    createdAtEpochMillis = createdAtEpochMillis
)
