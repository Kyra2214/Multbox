package com.kyra2214.multbox.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.kyra2214.multbox.data.database.dao.BoxDao
import com.kyra2214.multbox.data.database.entity.BoxEntity
import com.kyra2214.multbox.data.database.entity.BoxSessionEntity
import com.kyra2214.multbox.data.database.entity.AppStateEntity
import com.kyra2214.multbox.data.database.entity.BoxAccountEntity
import com.kyra2214.multbox.data.database.entity.ContextDocumentEntity

@Database(
    entities = [BoxEntity::class, BoxSessionEntity::class, AppStateEntity::class, BoxAccountEntity::class, ContextDocumentEntity::class],
    version = 6,
    exportSchema = true
)
abstract class MultboxDatabase : RoomDatabase() {
    abstract fun boxDao(): BoxDao
    abstract fun sessionDao(): com.kyra2214.multbox.data.database.dao.SessionDao
    abstract fun appStateDao(): com.kyra2214.multbox.data.database.dao.AppStateDao
    abstract fun accountAssociationDao(): com.kyra2214.multbox.data.database.dao.AccountAssociationDao
    abstract fun contextDocumentDao(): com.kyra2214.multbox.data.database.dao.ContextDocumentDao
}
