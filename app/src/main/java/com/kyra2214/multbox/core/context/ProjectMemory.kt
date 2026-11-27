package com.kyra2214.multbox.core.context

data class ProjectMemory(
    val projectKey: String,
    val projectName: String,
    val objective: String?,
    val instructions: List<String>,
    val decisions: List<String>,
    val progress: List<String>,
    val pendingTasks: List<String>,
    val problems: List<String>,
    val attempts: List<String>,
    val nextTask: String?,
    val uncertainties: List<String>,
    val updatedAtEpochMillis: Long
)

data class ProjectReference(
    val id: String,
    val projectKey: String,
    val label: String,
    val url: String,
    val addedAtEpochMillis: Long
)

fun ProjectMemory.toContextMetadata() = ContextMetadata(
    projectName = projectName,
    objective = objective,
    instructions = instructions,
    decisions = decisions,
    progress = progress,
    pendingTasks = pendingTasks,
    problems = problems,
    attempts = attempts,
    nextTask = nextTask,
    uncertainties = uncertainties
)
