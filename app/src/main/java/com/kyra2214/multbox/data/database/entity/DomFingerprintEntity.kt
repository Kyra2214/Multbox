package com.kyra2214.multbox.data.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "dom_fingerprints",
    indices = [Index(value = ["providerKey", "observedAtEpochMillis"])]
)
data class DomFingerprintEntity(
    @PrimaryKey val id: String,
    val providerKey: String,
    val fingerprintHash: String,
    val testIdsJson: String,
    val candidateCount: Int,
    val observedAtEpochMillis: Long
)
