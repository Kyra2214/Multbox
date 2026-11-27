package com.kyra2214.multbox.data.database

import android.content.Context
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class DatabaseArchiveResult(
    val filesIncluded: Int,
    val bytesCopied: Long
)

object DatabaseRecoveryArchive {
    private val sidecarSuffixes = listOf("-wal", "-shm", "-journal")

    fun export(context: Context, output: OutputStream): DatabaseArchiveResult {
        val databaseFile = context.getDatabasePath(DATABASE_NAME)
        require(databaseFile.isFile) { "O arquivo principal do banco não foi encontrado." }

        var filesIncluded = 0
        var bytesCopied = 0L
        ZipOutputStream(output).use { zip ->
            val files = buildList {
                add(databaseFile to DATABASE_NAME)
                sidecarSuffixes.forEach { suffix ->
                    val sidecar = File(databaseFile.absolutePath + suffix)
                    if (sidecar.isFile) add(sidecar to sidecar.name)
                }
            }

            files.forEach { (file, entryName) ->
                zip.putNextEntry(ZipEntry(entryName))
                FileInputStream(file).use { input ->
                    bytesCopied += input.copyTo(zip)
                }
                zip.closeEntry()
                filesIncluded += 1
            }

            val metadata = buildString {
                appendLine("Multbox database recovery archive")
                appendLine("Created at: ${System.currentTimeMillis()}")
                appendLine("Database file: $DATABASE_NAME")
                appendLine("Files included: $filesIncluded")
                appendLine("Bytes copied: $bytesCopied")
                appendLine("This archive is a diagnostic copy. It is not a repaired database.")
            }
            zip.putNextEntry(ZipEntry("recovery-info.txt"))
            zip.write(metadata.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }

        return DatabaseArchiveResult(filesIncluded, bytesCopied)
    }

    private const val DATABASE_NAME = "multbox.db"
}
