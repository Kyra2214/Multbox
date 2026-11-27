package com.kyra2214.multbox.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.kyra2214.multbox.data.database.entity.DomFingerprintEntity

@Dao
interface DomFingerprintDao {
    @Query("SELECT * FROM dom_fingerprints WHERE providerKey = :providerKey ORDER BY observedAtEpochMillis DESC LIMIT 1")
    suspend fun latest(providerKey: String): DomFingerprintEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: DomFingerprintEntity)

    @Query("SELECT COUNT(*) FROM dom_fingerprints")
    suspend fun count(): Int
}
