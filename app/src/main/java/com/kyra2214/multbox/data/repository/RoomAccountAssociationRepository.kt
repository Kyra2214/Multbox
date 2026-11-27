package com.kyra2214.multbox.data.repository

import com.kyra2214.multbox.core.identity.AccountAssociation
import com.kyra2214.multbox.core.identity.AccountAssociationRepository
import com.kyra2214.multbox.core.identity.AccountSessionStatus
import com.kyra2214.multbox.core.identity.AuthMethod
import com.kyra2214.multbox.data.database.dao.AccountAssociationDao
import com.kyra2214.multbox.data.database.entity.BoxAccountEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomAccountAssociationRepository(
    private val dao: AccountAssociationDao
) : AccountAssociationRepository {
    override fun observeForBox(boxId: String): Flow<List<AccountAssociation>> =
        dao.observeForBox(boxId).map { rows -> rows.map(BoxAccountEntity::toDomain) }

    override suspend fun find(boxId: String, providerKey: String): AccountAssociation? =
        dao.find(boxId, providerKey)?.toDomain()

    override suspend fun save(association: AccountAssociation) {
        dao.upsert(association.toEntity())
    }

    override suspend fun delete(boxId: String, providerKey: String) {
        dao.delete(boxId, providerKey)
    }

    override suspend fun deleteForBox(boxId: String) {
        dao.deleteForBox(boxId)
    }
}

private fun BoxAccountEntity.toDomain() = AccountAssociation(
    id = id,
    boxId = boxId,
    providerKey = providerKey,
    displayLabel = displayLabel,
    authMethod = AuthMethod.valueOf(authMethod),
    sessionStatus = AccountSessionStatus.valueOf(sessionStatus),
    updatedAtEpochMillis = updatedAtEpochMillis
)

private fun AccountAssociation.toEntity() = BoxAccountEntity(
    id = id,
    boxId = boxId,
    providerKey = providerKey,
    displayLabel = displayLabel,
    authMethod = authMethod.name,
    sessionStatus = sessionStatus.name,
    updatedAtEpochMillis = updatedAtEpochMillis
)
