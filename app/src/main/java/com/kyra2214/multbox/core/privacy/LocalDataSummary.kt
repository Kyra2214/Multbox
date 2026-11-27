package com.kyra2214.multbox.core.privacy

/** Counts of records the app keeps locally. Never exposes record content. */
data class LocalDataSummary(
    val boxes: Int,
    val navigationSnapshots: Int,
    val accountAssociations: Int,
    val contextDocuments: Int,
    val projectMemories: Int,
    val projectReferences: Int,
    val domFingerprints: Int
)

interface LocalDataSummaryReader {
    suspend fun read(): LocalDataSummary
}
