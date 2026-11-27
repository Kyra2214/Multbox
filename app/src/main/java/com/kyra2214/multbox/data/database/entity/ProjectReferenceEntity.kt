package com.kyra2214.multbox.data.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "project_references",
    indices = [Index(value = ["projectKey", "url"], unique = true)]
)
data class ProjectReferenceEntity(
    @PrimaryKey val id: String,
    val projectKey: String,
    val label: String,
    val url: String,
    val addedAtEpochMillis: Long
)
