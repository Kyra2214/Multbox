package com.kyra2214.multbox.platform.system

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads this app's own logcat. Android only returns entries from the calling UID, so no special
 * permission is needed and it covers the main process and every isolated worker process.
 */
object LogcatReader {
    /** @param minLevel one of V, D, I, W, E. */
    suspend fun read(minLevel: Char = 'V', maxLines: Int = 3000): Result<List<String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val process = ProcessBuilder(
                    "logcat", "-d", "-v", "time", "-t", maxLines.toString(), "*:$minLevel"
                ).redirectErrorStream(true).start()
                try {
                    process.inputStream.bufferedReader().useLines { it.toList() }
                } finally {
                    process.destroy()
                }
            }
        }
}
