package com.kyra2214.multbox.data.database.entity

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "boxes",
    indices = [Index(value = ["updatedAtEpochMillis"])]
)
data class BoxEntity(
    @PrimaryKey
    val id: String,
    val displayName: String,
    val iconKey: String?,
    @ColumnInfo(defaultValue = "'venice'")
    val providerKey: String,
    @ColumnInfo(defaultValue = "0")
    val profileGeneration: Int,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val lastUsedAtEpochMillis: Long?,
    val startUrl: String?,
    val lifecycleState: String,
    val lastError: String?
)
