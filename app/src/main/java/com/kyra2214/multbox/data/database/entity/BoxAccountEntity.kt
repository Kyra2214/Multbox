package com.kyra2214.multbox.data.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "box_accounts",
    indices = [Index(value = ["boxId", "providerKey"], unique = true)]
)
data class BoxAccountEntity(
    @PrimaryKey
    val id: String,
    val boxId: String,
    val providerKey: String,
    val displayLabel: String?,
    val authMethod: String,
    val sessionStatus: String,
    val updatedAtEpochMillis: Long
)
