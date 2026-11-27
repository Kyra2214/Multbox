package com.kyra2214.multbox.data.database

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipInputStream

sealed interface DatabaseRestoreResult {
    data class Restored(val backupDirectory: String) : DatabaseRestoreResult
    data class Failed(val reason: String) : DatabaseRestoreResult
}

object DatabaseRestoreManager {
    private const val DATABASE_NAME = "multbox.db"
    private const val MAX_ARCHIVE_BYTES = 150L * 1024L * 1024L
    private val allowedEntries = setOf(
        DATABASE_NAME,
        "$DATABASE_NAME-wal",
        "$DATABASE_NAME-shm",
        "$DATABASE_NAME-journal",
        "recovery-info.txt"
    )

    suspend fun restore(
        context: Context,
        input: InputStream
    ): DatabaseRestoreResult = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val tempDirectory = File(appContext.cacheDir, "database_restore_${UUID.randomUUID()}")
        var backupDirectory: File? = null
        var replacementStarted = false

        try {
            check(tempDirectory.mkdirs()) { "Não foi possível preparar a restauração temporária." }
            extractSafeArchive(input, tempDirectory)
            val candidateDatabase = File(tempDirectory, DATABASE_NAME)
            require(candidateDatabase.isFile) { "O arquivo multbox.db não está no backup." }
            require(hasSqliteHeader(candidateDatabase)) { "O arquivo principal não possui cabeçalho SQLite válido." }

            DatabaseProvider.closeAndReset()

            val databaseFile = appContext.getDatabasePath(DATABASE_NAME)
            val databaseDirectory = requireNotNull(databaseFile.parentFile)
            check(databaseDirectory.exists() || databaseDirectory.mkdirs()) {
                "Não foi possível acessar a pasta do banco."
            }

            val backup = File(
                appContext.filesDir,
                "multbox_recovery_backups/${System.currentTimeMillis()}_${UUID.randomUUID()}"
            )
            backupDirectory = backup
            check(backup.mkdirs()) { "Não foi possível preservar o banco atual." }

            allowedEntries.filter { it != "recovery-info.txt" }.forEach { name ->
                val current = File(databaseDirectory, name)
                if (current.isFile) current.copyTo(File(backup, name), overwrite = true)
            }

            replacementStarted = true
            allowedEntries.filter { it != "recovery-info.txt" }.forEach { name ->
                File(databaseDirectory, name).delete()
                val candidate = File(tempDirectory, name)
                if (candidate.isFile) {
                    candidate.copyTo(File(databaseDirectory, name), overwrite = true)
                }
            }

            val restoredDatabase = DatabaseProvider.get(appContext)
            when (val health = DatabaseHealthMonitor(restoredDatabase).inspect()) {
                DatabaseHealthResult.Healthy -> DatabaseRestoreResult.Restored(
                    backup.absolutePath
                )
                is DatabaseHealthResult.Corrupted -> {
                    rollback(appContext, databaseDirectory, backup)
                    DatabaseRestoreResult.Failed(
                        "O backup também apresentou corrupção. O banco anterior foi preservado. Detalhe: ${health.detail}"
                    )
                }
                is DatabaseHealthResult.Unavailable -> {
                    rollback(appContext, databaseDirectory, backup)
                    DatabaseRestoreResult.Failed(
                        "Não foi possível abrir o backup. O banco anterior foi restaurado. Detalhe: ${health.reason}"
                    )
                }
            }
        } catch (cancelled: CancellationException) {
            if (replacementStarted) {
                backupDirectory?.let { backup ->
                    runCatching {
                        rollback(
                            appContext,
                            appContext.getDatabasePath(DATABASE_NAME).parentFile!!,
                            backup
                        )
                    }
                }
            }
            throw cancelled
        } catch (error: Exception) {
            if (replacementStarted) {
                backupDirectory?.let { backup ->
                    runCatching {
                        rollback(
                            appContext,
                            appContext.getDatabasePath(DATABASE_NAME).parentFile!!,
                            backup
                        )
                    }
                }
            }
            DatabaseRestoreResult.Failed(
                error.message ?: "Não foi possível restaurar o banco de dados."
            )
        } finally {
            tempDirectory.deleteRecursively()
        }
    }

    private fun extractSafeArchive(input: InputStream, destination: File): Set<String> {
        val extracted = mutableSetOf<String>()
        var totalBytes = 0L
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) {
                    zip.closeEntry()
                    continue
                }
                require(entry.name in allowedEntries) {
                    "O backup contém uma entrada não permitida."
                }
                require(extracted.add(entry.name)) {
                    "O backup contém uma entrada duplicada."
                }

                val outputFile = File(destination, entry.name)
                FileOutputStream(outputFile).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        totalBytes += read
                        require(totalBytes <= MAX_ARCHIVE_BYTES) {
                            "O backup excede o limite de 150 MB."
                        }
                        output.write(buffer, 0, read)
                    }
                }
                zip.closeEntry()
            }
        }
        return extracted
    }

    private fun hasSqliteHeader(file: File): Boolean =
        FileInputStream(file).use { input ->
            val expected = byteArrayOf(
                83, 81, 76, 105, 116, 101, 32, 102,
                111, 114, 109, 97, 116, 32, 51, 0
            )
            val actual = ByteArray(expected.size)
            var offset = 0
            while (offset < actual.size) {
                val read = input.read(actual, offset, actual.size - offset)
                if (read < 0) return@use false
                offset += read
            }
            actual.contentEquals(expected)
        }

    private fun rollback(
        context: Context,
        databaseDirectory: File,
        backupDirectory: File
    ) {
        DatabaseProvider.closeAndReset()
        val names = allowedEntries.filter { it != "recovery-info.txt" }
        names.forEach { name ->
            val destination = File(databaseDirectory, name)
            destination.delete()
            val backup = File(backupDirectory, name)
            if (backup.isFile) backup.copyTo(destination, overwrite = true)
        }
        if (File(backupDirectory, DATABASE_NAME).isFile) {
            DatabaseProvider.get(context)
        }
    }
}
