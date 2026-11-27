package com.kyra2214.multbox.core.identity

import java.util.UUID

class IdentityManager(
    private val repository: AccountAssociationRepository
) {
    fun observeForBox(boxId: String) = repository.observeForBox(boxId)

    suspend fun getAssociation(
        boxId: String,
        providerKey: String
    ): AccountAssociation? = repository.find(boxId, providerKey)

    suspend fun associate(
        boxId: String,
        providerKey: String,
        displayLabel: String?,
        authMethod: AuthMethod
    ): AccountAssociation {
        require(boxId.isNotBlank()) { "Box id must not be blank." }
        val normalizedProvider = providerKey.trim().lowercase()
        require(normalizedProvider.isNotBlank()) { "Provider key must not be blank." }

        val existing = repository.find(boxId, normalizedProvider)
        val association = AccountAssociation(
            id = existing?.id ?: UUID.randomUUID().toString(),
            boxId = boxId,
            providerKey = normalizedProvider,
            displayLabel = displayLabel?.trim()?.takeIf(String::isNotEmpty),
            authMethod = authMethod,
            sessionStatus = existing?.sessionStatus ?: AccountSessionStatus.UNKNOWN,
            updatedAtEpochMillis = System.currentTimeMillis()
        )
        repository.save(association)
        return association
    }

    suspend fun setSessionStatus(
        boxId: String,
        providerKey: String,
        status: AccountSessionStatus
    ): Boolean {
        val existing = repository.find(boxId, providerKey) ?: return false
        repository.save(
            existing.copy(
                sessionStatus = status,
                updatedAtEpochMillis = System.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun removeAssociation(boxId: String, providerKey: String) {
        repository.delete(boxId, providerKey)
    }
}
