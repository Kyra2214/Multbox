package com.kyra2214.multbox.core.provider

data class StoredDomFingerprint(
    val id: String,
    val providerKey: String,
    val fingerprintHash: String,
    val testIds: List<String>,
    val candidateCount: Int,
    val observedAtEpochMillis: Long
)

interface DomFingerprintRepository {
    suspend fun latest(providerKey: String): StoredDomFingerprint?
    suspend fun insert(fingerprint: StoredDomFingerprint)
}
