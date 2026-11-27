package com.kyra2214.multbox.data.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.kyra2214.multbox.data.database.entity.BoxAccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountAssociationDao {
    @Query("SELECT * FROM box_accounts WHERE boxId = :boxId ORDER BY providerKey")
    fun observeForBox(boxId: String): Flow<List<BoxAccountEntity>>

    @Query("SELECT * FROM box_accounts WHERE boxId = :boxId AND providerKey = :providerKey LIMIT 1")
    suspend fun find(boxId: String, providerKey: String): BoxAccountEntity?

    @Upsert
    suspend fun upsert(entity: BoxAccountEntity)

    @Query("DELETE FROM box_accounts WHERE boxId = :boxId AND providerKey = :providerKey")
    suspend fun delete(boxId: String, providerKey: String): Int

    @Query("DELETE FROM box_accounts WHERE boxId = :boxId")
    suspend fun deleteForBox(boxId: String): Int

    @Query("SELECT COUNT(*) FROM box_accounts")
    suspend fun count(): Int
}
