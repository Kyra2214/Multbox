package com.kyra2214.multbox.core.provider

data class DomCandidateNode(
    val tag: String,
    val testId: String?,
    val role: String?
)

data class DomStructureSnapshot(
    val providerKey: String,
    val testIds: List<String>,
    val candidates: List<DomCandidateNode>,
    val observedAtEpochMillis: Long
)

data class DomFingerprintComparison(
    val firstObservation: Boolean,
    val changed: Boolean,
    val previousHash: String?,
    val currentHash: String,
    val testIdCount: Int,
    val candidateCount: Int
)
