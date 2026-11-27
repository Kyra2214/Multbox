package com.kyra2214.multbox.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.kyra2214.multbox.data.database.dao.BoxDao
import com.kyra2214.multbox.data.database.entity.BoxEntity

@Database(
    entities = [BoxEntity::class],
    version = 2,
    exportSchema = true
)
abstract class MultboxDatabase : RoomDatabase() {
    abstract fun boxDao(): BoxDao
}
