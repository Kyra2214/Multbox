package com.kyra2214.multbox.core.identity

import kotlinx.coroutines.flow.Flow

interface AccountAssociationRepository {
    fun observeForBox(boxId: String): Flow<List<AccountAssociation>>
    suspend fun find(boxId: String, providerKey: String): AccountAssociation?
    suspend fun save(association: AccountAssociation)
    suspend fun delete(boxId: String, providerKey: String)
    suspend fun deleteForBox(boxId: String)
}
