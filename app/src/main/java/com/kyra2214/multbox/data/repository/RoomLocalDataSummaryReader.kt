package com.kyra2214.multbox.data.repository

import com.kyra2214.multbox.core.privacy.LocalDataSummary
import com.kyra2214.multbox.core.privacy.LocalDataSummaryReader
import com.kyra2214.multbox.data.database.MultboxDatabase

class RoomLocalDataSummaryReader(private val database: MultboxDatabase) : LocalDataSummaryReader {
    override suspend fun read(): LocalDataSummary = LocalDataSummary(
        boxes = database.boxDao().count(),
        navigationSnapshots = database.sessionDao().count(),
        accountAssociations = database.accountAssociationDao().count(),
        contextDocuments = database.contextDocumentDao().count(),
        projectMemories = database.projectMemoryDao().countMemories(),
        projectReferences = database.projectMemoryDao().countReferences(),
        domFingerprints = database.domFingerprintDao().count()
    )
}
