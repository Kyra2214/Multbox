package com.kyra2214.multbox.data.repository

import com.kyra2214.multbox.core.session.BoxSessionSnapshot
import com.kyra2214.multbox.core.session.SessionRepository
import com.kyra2214.multbox.data.database.dao.AppStateDao
import com.kyra2214.multbox.data.database.dao.SessionDao
import com.kyra2214.multbox.data.database.entity.AppStateEntity
import com.kyra2214.multbox.data.database.entity.BoxSessionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomSessionRepository(
    private val sessionDao: SessionDao,
    private val appStateDao: AppStateDao
) : SessionRepository {
    override fun observeSnapshot(boxId: String): Flow<BoxSessionSnapshot?> =
        sessionDao.observeByBoxId(boxId).map { it?.toDomain() }

    override suspend fun getSnapshot(boxId: String): BoxSessionSnapshot? =
        sessionDao.findByBoxId(boxId)?.toDomain()

    override suspend fun saveSnapshot(snapshot: BoxSessionSnapshot) {
        sessionDao.upsert(snapshot.toEntity())
    }

    override suspend fun deleteSnapshot(boxId: String) {
        sessionDao.deleteByBoxId(boxId)
    }

    override suspend fun getSelectedBoxId(): String? =
        appStateDao.getValue(SELECTED_BOX_KEY)

    override suspend fun setSelectedBoxId(boxId: String?) {
        if (boxId == null) {
            appStateDao.delete(SELECTED_BOX_KEY)
        } else {
            appStateDao.upsert(AppStateEntity(SELECTED_BOX_KEY, boxId))
        }
    }

    private fun BoxSessionEntity.toDomain() = BoxSessionSnapshot(
        boxId = boxId,
        lastUrl = lastUrl,
        pageTitle = pageTitle,
        scrollX = scrollX,
        scrollY = scrollY,
        updatedAtEpochMillis = updatedAtEpochMillis
    )

    private fun BoxSessionSnapshot.toEntity() = BoxSessionEntity(
        boxId = boxId,
        lastUrl = lastUrl,
        pageTitle = pageTitle,
        scrollX = scrollX,
        scrollY = scrollY,
        updatedAtEpochMillis = updatedAtEpochMillis
    )

    private companion object {
        const val SELECTED_BOX_KEY = "selected_box_id"
    }
}
