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

    private val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS project_memory (projectKey TEXT NOT NULL PRIMARY KEY, projectName TEXT NOT NULL, objective TEXT, instructionsJson TEXT NOT NULL, decisionsJson TEXT NOT NULL, progressJson TEXT NOT NULL, pendingTasksJson TEXT NOT NULL, problemsJson TEXT NOT NULL, attemptsJson TEXT NOT NULL, nextTask TEXT, uncertaintiesJson TEXT NOT NULL, updatedAtEpochMillis INTEGER NOT NULL)"
            )
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS project_references (id TEXT NOT NULL PRIMARY KEY, projectKey TEXT NOT NULL, label TEXT NOT NULL, url TEXT NOT NULL, addedAtEpochMillis INTEGER NOT NULL)"
            )
            database.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS index_project_references_projectKey_url ON project_references(projectKey, url)"
            )
        }
    }

    private val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS dom_fingerprints (id TEXT NOT NULL PRIMARY KEY, providerKey TEXT NOT NULL, fingerprintHash TEXT NOT NULL, testIdsJson TEXT NOT NULL, candidateCount INTEGER NOT NULL, observedAtEpochMillis INTEGER NOT NULL)"
            )
            database.execSQL(
                "CREATE INDEX IF NOT EXISTS index_dom_fingerprints_providerKey_observedAtEpochMillis ON dom_fingerprints(providerKey, observedAtEpochMillis)"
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
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                .build()
                .also { database ->
                    instance = database
                }
        }
    }
}
