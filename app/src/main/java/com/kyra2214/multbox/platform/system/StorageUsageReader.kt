package com.kyra2214.multbox.platform.system

import android.content.Context
import java.io.File

data class StorageUsage(
    val databaseBytes: Long,
    val cacheBytes: Long,
    val shareExportBytes: Long
)

/**
 * Measures only what the app itself controls. WebView profile data (cookies, Local Storage,
 * IndexedDB, Service Workers) is owned by the WebView provider and is not measured here.
 */
object StorageUsageReader {
    private const val DATABASE_NAME = "multbox.db"
    const val SHARE_EXPORT_DIRECTORY = "context_exports"

    fun read(context: Context): StorageUsage {
        val database = context.getDatabasePath(DATABASE_NAME)
        val databaseBytes = listOf(
            database,
            File(database.path + "-wal"),
            File(database.path + "-shm")
        ).sumOf { if (it.isFile) it.length() else 0L }
        return StorageUsage(
            databaseBytes = databaseBytes,
            cacheBytes = sizeOf(context.cacheDir),
            shareExportBytes = sizeOf(File(context.cacheDir, SHARE_EXPORT_DIRECTORY))
        )
    }

    fun sizeOf(file: File): Long = when {
        file.isFile -> file.length()
        file.isDirectory -> file.listFiles().orEmpty().sumOf { sizeOf(it) }
        else -> 0L
    }

    fun format(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "%.1f KB".format(bytes / 1024.0)
        else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    }
}

/** Removes only the temporary Markdown files created for sharing; never touches saved contexts. */
object ShareExportCache {
    fun clear(context: Context): Long {
        val directory = File(context.cacheDir, StorageUsageReader.SHARE_EXPORT_DIRECTORY)
        if (!directory.isDirectory) return 0L
        var freed = 0L
        directory.listFiles().orEmpty().forEach { file ->
            if (file.isFile) {
                val size = file.length()
                if (file.delete()) freed += size
            }
        }
        return freed
    }
}
