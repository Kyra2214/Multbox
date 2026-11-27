package com.kyra2214.multbox.data.repository

import com.kyra2214.multbox.core.context.ProjectMemory
import com.kyra2214.multbox.core.context.ProjectMemoryRepository
import com.kyra2214.multbox.core.context.ProjectReference
import com.kyra2214.multbox.data.database.dao.ProjectMemoryDao
import com.kyra2214.multbox.data.database.entity.ProjectMemoryEntity
import com.kyra2214.multbox.data.database.entity.ProjectReferenceEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray

class RoomProjectMemoryRepository(
    private val dao: ProjectMemoryDao
) : ProjectMemoryRepository {
    override suspend fun findMemory(projectKey: String): ProjectMemory? =
        dao.findMemory(projectKey)?.toDomain()

    override fun observeMemory(projectKey: String): Flow<ProjectMemory?> =
        dao.observeMemory(projectKey).map { it?.toDomain() }

    override suspend fun saveMemory(memory: ProjectMemory) {
        dao.upsertMemory(memory.toEntity())
    }

    override fun observeReferences(projectKey: String): Flow<List<ProjectReference>> =
        dao.observeReferences(projectKey).map { rows -> rows.map(ProjectReferenceEntity::toDomain) }

    override suspend fun addReference(reference: ProjectReference) {
        dao.insertReference(reference.toEntity())
    }

    override suspend fun deleteReference(id: String) {
        dao.deleteReference(id)
    }
}

private fun ProjectMemoryEntity.toDomain() = ProjectMemory(
    projectKey = projectKey,
    projectName = projectName,
    objective = objective,
    instructions = instructionsJson.toStringList(),
    decisions = decisionsJson.toStringList(),
    progress = progressJson.toStringList(),
    pendingTasks = pendingTasksJson.toStringList(),
    problems = problemsJson.toStringList(),
    attempts = attemptsJson.toStringList(),
    nextTask = nextTask,
    uncertainties = uncertaintiesJson.toStringList(),
    updatedAtEpochMillis = updatedAtEpochMillis
)

private fun ProjectMemory.toEntity() = ProjectMemoryEntity(
    projectKey = projectKey,
    projectName = projectName,
    objective = objective,
    instructionsJson = instructions.toJson(),
    decisionsJson = decisions.toJson(),
    progressJson = progress.toJson(),
    pendingTasksJson = pendingTasks.toJson(),
    problemsJson = problems.toJson(),
    attemptsJson = attempts.toJson(),
    nextTask = nextTask,
    uncertaintiesJson = uncertainties.toJson(),
    updatedAtEpochMillis = updatedAtEpochMillis
)

private fun ProjectReferenceEntity.toDomain() = ProjectReference(
    id = id,
    projectKey = projectKey,
    label = label,
    url = url,
    addedAtEpochMillis = addedAtEpochMillis
)

private fun ProjectReference.toEntity() = ProjectReferenceEntity(
    id = id,
    projectKey = projectKey,
    label = label,
    url = url,
    addedAtEpochMillis = addedAtEpochMillis
)

private fun List<String>.toJson(): String = JSONArray(this).toString()

private fun String.toStringList(): List<String> {
    val array = JSONArray(this)
    return buildList {
        for (index in 0 until array.length()) {
            array.optString(index).takeIf(String::isNotBlank)?.let(::add)
        }
    }
}
