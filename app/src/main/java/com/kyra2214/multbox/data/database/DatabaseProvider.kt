package com.kyra2214.multbox.data.database

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseProvider {
    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "ALTER TABLE boxes ADD COLUMN profileGeneration INTEGER NOT NULL DEFAULT 0"
            )
        }
    }

    @Volatile
    private var instance: MultboxDatabase? = null

    fun get(context: Context): MultboxDatabase {
        return instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                MultboxDatabase::class.java,
                "multbox.db"
            )
                .addMigrations(MIGRATION_1_2)
                .build()
                .also { database ->
                    instance = database
                }
        }
    }
}
