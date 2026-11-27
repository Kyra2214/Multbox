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

    private val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS box_accounts (id TEXT NOT NULL PRIMARY KEY, boxId TEXT NOT NULL, providerKey TEXT NOT NULL, displayLabel TEXT, authMethod TEXT NOT NULL, sessionStatus TEXT NOT NULL, updatedAtEpochMillis INTEGER NOT NULL)"
            )
            database.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS index_box_accounts_boxId_providerKey ON box_accounts(boxId, providerKey)"
            )
        }
    }

    private val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "ALTER TABLE boxes ADD COLUMN providerKey TEXT NOT NULL DEFAULT 'venice'"
            )
        }
    }

    private val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS context_documents (id TEXT NOT NULL PRIMARY KEY, boxId TEXT NOT NULL, providerKey TEXT NOT NULL, projectName TEXT NOT NULL, title TEXT NOT NULL, sourceUrl TEXT NOT NULL, markdown TEXT NOT NULL, version INTEGER NOT NULL, createdAtEpochMillis INTEGER NOT NULL)"
            )
            database.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS index_context_documents_boxId_projectName_version ON context_documents(boxId, projectName, version)"
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS index_context_documents_boxId_createdAtEpochMillis ON context_documents(boxId, createdAtEpochMillis)"
            )
        }
    }

    @Volatile
    private var instance: MultboxDatabase? = null

    fun closeAndReset() {
        synchronized(this) {
            instance?.close()
            instance = null
        }
    }

    fun get(context: Context): MultboxDatabase {
        return instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                MultboxDatabase::class.java,
                "multbox.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .build()
                .also { database ->
                    instance = database
                }
        }
    }
}
