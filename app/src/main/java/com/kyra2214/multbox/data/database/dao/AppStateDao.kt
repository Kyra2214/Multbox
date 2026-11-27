package com.kyra2214.multbox.data.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.kyra2214.multbox.data.database.entity.AppStateEntity

@Dao
interface AppStateDao {
    @Query("SELECT value FROM app_state WHERE key = :key LIMIT 1")
    suspend fun getValue(key: String): String?

    @Upsert
    suspend fun upsert(entity: AppStateEntity)

    @Query("DELETE FROM app_state WHERE key = :key")
    suspend fun delete(key: String)
}
