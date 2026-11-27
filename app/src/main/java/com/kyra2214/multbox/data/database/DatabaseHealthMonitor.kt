package com.kyra2214.multbox.data.database

import androidx.room.RoomDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface DatabaseHealthResult {
    data object Healthy : DatabaseHealthResult
    data class Corrupted(val detail: String) : DatabaseHealthResult
    data class Unavailable(val reason: String) : DatabaseHealthResult
}

class DatabaseHealthMonitor(
    private val database: RoomDatabase
) {
    suspend fun inspect(): DatabaseHealthResult = withContext(Dispatchers.IO) {
        try {
            val cursor = database.openHelper.writableDatabase.query("PRAGMA integrity_check")
            cursor.use {
                if (!it.moveToFirst()) {
                    DatabaseHealthResult.Unavailable("O SQLite não retornou o resultado da verificação.")
                } else {
                    val detail = it.getString(0).orEmpty()
                    if (detail.equals("ok", ignoreCase = true)) {
                        DatabaseHealthResult.Healthy
                    } else {
                        DatabaseHealthResult.Corrupted(detail.take(MAX_DETAIL_LENGTH))
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            DatabaseHealthResult.Unavailable(
                error.message ?: "Não foi possível abrir ou verificar o banco de dados."
            )
        }
    }

    private companion object {
        const val MAX_DETAIL_LENGTH = 500
    }
}
