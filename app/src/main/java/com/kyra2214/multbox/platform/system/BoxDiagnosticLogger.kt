package com.kyra2214.multbox.platform.system

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Small cross-process diagnostic journal. Each Box writes to its own daily JSONL file under
 * app-private storage. It never reads or writes cookies, WebView storage, page content or tokens.
 * Files are retained until the user explicitly removes them.
 */
object BoxDiagnosticLogger {
    private const val DIRECTORY = "box-diagnostics"
    private const val MAX_DETAIL_LENGTH = 600

    @Synchronized
    fun record(
        context: Context,
        boxId: String,
        event: String,
        url: String? = null,
        detail: String? = null,
        level: String = "INFO"
    ) {
        if (boxId.isBlank()) return
        runCatching {
            val directory = File(context.applicationContext.filesDir, DIRECTORY).apply { mkdirs() }
            val day = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
            val file = File(directory, "box-${stableId(boxId)}-$day.jsonl")
            val safeUrl = sanitizeUrl(url)
            val line = JSONObject()
                .put("timestamp", System.currentTimeMillis())
                .put("boxId", boxId.take(100))
                .put("event", event.take(80))
                .put("level", level.take(12))
                .put("url", safeUrl)
                .put("detail", sanitizeDetail(detail))
                .toString() + "\n"
            FileOutputStream(file, true).use { stream ->
                stream.channel.lock().use {
                    stream.write(line.toByteArray(Charsets.UTF_8))
                    stream.flush()
                }
            }
        }
    }

    fun readAll(context: Context, maxLines: Int = 500): List<String> = runCatching {
        val directory = File(context.applicationContext.filesDir, DIRECTORY)
        directory.listFiles()
            .orEmpty()
            .filter { it.isFile && it.name.endsWith(".jsonl") }
            .sortedBy { it.lastModified() }
            .flatMap { file ->
                file.useLines { lines ->
                    lines.mapNotNull { raw ->
                        runCatching {
                            val item = JSONObject(raw)
                            val timestamp = item.optLong("timestamp")
                            val time = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)
                                .format(Date(timestamp))
                            val box = item.optString("boxId", "?")
                            val level = item.optString("level", "INFO")
                            val event = item.optString("event", "event")
                            val url = item.optString("url").takeIf(String::isNotBlank)
                            val detail = item.optString("detail").takeIf(String::isNotBlank)
                            buildString {
                                append(time).append(" BOX/").append(level).append(" [").append(box).append("] ")
                                append(event)
                                if (url != null) append(" url=").append(url)
                                if (detail != null) append(" · ").append(detail)
                            }
                        }.getOrNull()
                    }.toList()
                }
            }
            .takeLast(maxLines)
    }.getOrDefault(emptyList())

    private fun stableId(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .take(12)
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private fun sanitizeDetail(value: String?): String {
        if (value.isNullOrBlank()) return ""
        val urls = Regex("""https?://[^\\s?#]+\\?[^\\s#]*""")
        return urls.replace(value.take(MAX_DETAIL_LENGTH)) { match ->
            match.value.substringBefore('?')
        }
    }

    private fun sanitizeUrl(value: String?): String {
        if (value.isNullOrBlank()) return ""
        return runCatching {
            val uri = android.net.Uri.parse(value)
            uri.buildUpon().clearQuery().fragment(null).build().toString().take(240)
        }.getOrDefault(value.substringBefore('?').take(240))
    }
}
