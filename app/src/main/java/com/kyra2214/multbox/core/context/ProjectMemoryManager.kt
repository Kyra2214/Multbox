package com.kyra2214.multbox.core.context

import java.util.UUID

class ProjectMemoryManager(
    private val repository: ProjectMemoryRepository
) {
    suspend fun load(projectName: String): ProjectMemory? =
        repository.findMemory(projectKey(projectName))

    suspend fun save(metadata: ContextMetadata): ProjectMemory {
        val key = projectKey(metadata.projectName)
        val memory = ProjectMemory(
            projectKey = key,
            projectName = metadata.projectName.trim(),
            objective = metadata.objective,
            instructions = metadata.instructions,
            decisions = metadata.decisions,
            progress = metadata.progress,
            pendingTasks = metadata.pendingTasks,
            problems = metadata.problems,
            attempts = metadata.attempts,
            nextTask = metadata.nextTask,
            uncertainties = metadata.uncertainties,
            updatedAtEpochMillis = System.currentTimeMillis()
        )
        repository.saveMemory(memory)
        return memory
    }

    suspend fun addReferences(projectName: String, markdown: String): Int {
        val key = projectKey(projectName)
        val pattern = Regex("\\[([^\\]]+)]\\((https?://[^)\\s]+)\\)")
        val references = pattern.findAll(markdown)
            .map { match ->
                ProjectReference(
                    id = UUID.randomUUID().toString(),
                    projectKey = key,
                    label = match.groupValues[1].trim(),
                    url = match.groupValues[2].trim(),
                    addedAtEpochMillis = System.currentTimeMillis()
                )
            }
            .distinctBy(ProjectReference::url)
            .toList()
        references.forEach { reference -> repository.addReference(reference) }
        return references.size
    }

    suspend fun restoreFromMarkdown(
        markdown: String,
        defaultProjectName: String
    ): ProjectMemory = save(ContextMarkdownParser.parse(markdown, defaultProjectName))

    fun projectKey(projectName: String): String =
        projectName.trim().lowercase().replace(Regex("\\s+"), " ")
}
