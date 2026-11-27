package com.kyra2214.multbox.core.context

import java.util.UUID
import kotlinx.coroutines.flow.Flow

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

    fun observeReferences(projectName: String): Flow<List<ProjectReference>> =
        repository.observeReferences(projectKey(projectName))

    suspend fun deleteReference(id: String) = repository.deleteReference(id)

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
    ): ProjectMemory {
        val parsed = ContextMarkdownParser.parse(markdown, defaultProjectName)
            .copy(projectName = defaultProjectName)
        val existing = load(defaultProjectName)
        val merged = parsed.copy(
            objective = parsed.objective ?: existing?.objective,
            instructions = parsed.instructions.ifEmpty { existing?.instructions.orEmpty() },
            decisions = parsed.decisions.ifEmpty { existing?.decisions.orEmpty() },
            progress = parsed.progress.ifEmpty { existing?.progress.orEmpty() },
            pendingTasks = parsed.pendingTasks.ifEmpty { existing?.pendingTasks.orEmpty() },
            problems = parsed.problems.ifEmpty { existing?.problems.orEmpty() },
            attempts = parsed.attempts.ifEmpty { existing?.attempts.orEmpty() },
            nextTask = parsed.nextTask ?: existing?.nextTask,
            uncertainties = parsed.uncertainties.ifEmpty { existing?.uncertainties.orEmpty() }
        )
        return save(merged)
    }

    fun projectKey(projectName: String): String =
        projectName.trim().lowercase().replace(Regex("\\s+"), " ")
}
