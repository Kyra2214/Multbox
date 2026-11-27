package com.kyra2214.multbox.data.repository

import com.kyra2214.multbox.core.provider.DomFingerprintRepository
import com.kyra2214.multbox.core.provider.StoredDomFingerprint
import com.kyra2214.multbox.data.database.dao.DomFingerprintDao
import com.kyra2214.multbox.data.database.entity.DomFingerprintEntity
import org.json.JSONArray

class RoomDomFingerprintRepository(
    private val dao: DomFingerprintDao
) : DomFingerprintRepository {
    override suspend fun latest(providerKey: String): StoredDomFingerprint? =
        dao.latest(providerKey)?.toDomain()

    override suspend fun insert(fingerprint: StoredDomFingerprint) {
        dao.insert(fingerprint.toEntity())
    }
}

private fun DomFingerprintEntity.toDomain() = StoredDomFingerprint(
    id = id,
    providerKey = providerKey,
    fingerprintHash = fingerprintHash,
    testIds = JSONArray(testIdsJson).toStringList(),
    candidateCount = candidateCount,
    observedAtEpochMillis = observedAtEpochMillis
)

private fun StoredDomFingerprint.toEntity() = DomFingerprintEntity(
    id = id,
    providerKey = providerKey,
    fingerprintHash = fingerprintHash,
    testIdsJson = JSONArray(testIds).toString(),
    candidateCount = candidateCount,
    observedAtEpochMillis = observedAtEpochMillis
)

private fun JSONArray.toStringList(): List<String> = buildList {
    for (index in 0 until length()) {
        optString(index).takeIf(String::isNotBlank)?.let(::add)
    }
}
