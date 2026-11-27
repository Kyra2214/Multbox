package com.kyra2214.multbox.data.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "context_documents",
    indices = [
        Index(value = ["boxId", "projectName", "version"], unique = true),
        Index(value = ["boxId", "createdAtEpochMillis"])
    ]
)
data class ContextDocumentEntity(
    @PrimaryKey
    val id: String,
    val boxId: String,
    val providerKey: String,
    val projectName: String,
    val title: String,
    val sourceUrl: String,
    val markdown: String,
    val version: Int,
    val createdAtEpochMillis: Long
)
