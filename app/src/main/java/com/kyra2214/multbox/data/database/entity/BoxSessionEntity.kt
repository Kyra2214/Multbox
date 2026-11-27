package com.kyra2214.multbox.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "box_sessions")
data class BoxSessionEntity(
    @PrimaryKey
    val boxId: String,
    val lastUrl: String,
    val pageTitle: String,
    val scrollX: Int,
    val scrollY: Int,
    val updatedAtEpochMillis: Long
)
