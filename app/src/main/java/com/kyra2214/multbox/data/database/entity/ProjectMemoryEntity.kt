package com.kyra2214.multbox.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "project_memory")
data class ProjectMemoryEntity(
    @PrimaryKey val projectKey: String,
    val projectName: String,
    val objective: String?,
    val instructionsJson: String,
    val decisionsJson: String,
    val progressJson: String,
    val pendingTasksJson: String,
    val problemsJson: String,
    val attemptsJson: String,
    val nextTask: String?,
    val uncertaintiesJson: String,
    val updatedAtEpochMillis: Long
)
