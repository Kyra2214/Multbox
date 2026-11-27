package com.kyra2214.multbox.core.provider

import java.security.MessageDigest
import java.util.UUID

class DomFingerprintManager(
    private val repository: DomFingerprintRepository
) {
    suspend fun compareAndStore(snapshot: DomStructureSnapshot): DomFingerprintComparison {
        val canonical = buildString {
            appendLine(snapshot.testIds.distinct().sorted().joinToString("|"))
            snapshot.candidates
                .map { "${it.tag}|${it.testId.orEmpty()}|${it.role.orEmpty()}" }
                .sorted()
                .forEach { appendLine(it) }
        }
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
        val previous = repository.latest(snapshot.providerKey)
        val comparison = DomFingerprintComparison(
            firstObservation = previous == null,
            changed = previous != null && previous.fingerprintHash != hash,
            previousHash = previous?.fingerprintHash,
            currentHash = hash,
            testIdCount = snapshot.testIds.distinct().size,
            candidateCount = snapshot.candidates.size
        )
        repository.insert(
            StoredDomFingerprint(
                id = UUID.randomUUID().toString(),
                providerKey = snapshot.providerKey,
                fingerprintHash = hash,
                testIds = snapshot.testIds.distinct().sorted(),
                candidateCount = snapshot.candidates.size,
                observedAtEpochMillis = snapshot.observedAtEpochMillis
            )
        )
        return comparison
    }
}
