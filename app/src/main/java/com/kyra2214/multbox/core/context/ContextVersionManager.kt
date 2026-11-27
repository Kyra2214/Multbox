package com.kyra2214.multbox.core.context

import java.util.UUID

class ContextVersionManager(
    private val repository: ContextRepository
) {
    suspend fun save(
        capture: RawPageCapture,
        metadata: ContextMetadata,
        document: ContextDocument
    ): SavedContextDocument {
        val projectName = metadata.projectName.trim().ifBlank {
            capture.pageTitle.ifBlank { "Projeto sem nome" }
        }
        val version = repository.latestVersion(capture.boxId, projectName) + 1
        val saved = SavedContextDocument(
            id = UUID.randomUUID().toString(),
            boxId = capture.boxId,
            providerKey = capture.providerKey,
            projectName = projectName,
            title = capture.pageTitle.ifBlank { projectName },
            sourceUrl = capture.pageUrl,
            markdown = document.markdown,
            version = version,
            createdAtEpochMillis = System.currentTimeMillis()
        )
        repository.insert(saved)
        return saved
    }
}
