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

    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS box_sessions (boxId TEXT NOT NULL PRIMARY KEY, lastUrl TEXT NOT NULL, pageTitle TEXT NOT NULL, scrollX INTEGER NOT NULL, scrollY INTEGER NOT NULL, updatedAtEpochMillis INTEGER NOT NULL)"
            )
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS app_state (key TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL)"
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
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
                .also { database ->
                    instance = database
                }
        }
    }
}
