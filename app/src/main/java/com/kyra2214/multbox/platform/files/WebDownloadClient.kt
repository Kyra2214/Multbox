package com.kyra2214.multbox.platform.files

import android.content.ContentResolver
import android.net.Uri
import android.webkit.URLUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Streams a confirmed WebView download to a user-selected document URI.
 *
 * Redirects are handled manually so cookies are re-read from the originating
 * Box profile for each destination host instead of forwarding a Cookie header
 * blindly across redirects.
 */
class WebDownloadClient(
    private val contentResolver: ContentResolver
) {
    suspend fun download(
        request: WebDownloadRequest,
        destination: Uri
    ) = withContext(Dispatchers.IO) {
        val jobContext = currentCoroutineContext()
        try {
            var currentUrl = URL(request.url)
            require(currentUrl.userInfo == null) { "URLs with embedded credentials are not allowed." }
            var currentReferer = request.referer
            var redirects = 0

            while (true) {
                jobContext.ensureActive()
                require(currentUrl.protocol.equals("https", ignoreCase = true)) {
                    "Downloads are restricted to HTTPS addresses."
                }

                val connection = currentUrl.openConnection() as HttpURLConnection
                try {
                    connection.instanceFollowRedirects = false
                    connection.connectTimeout = CONNECT_TIMEOUT_MS
                    connection.readTimeout = READ_TIMEOUT_MS
                    connection.requestMethod = "GET"
                    request.userAgent?.takeIf(String::isNotBlank)?.let {
                        connection.setRequestProperty("User-Agent", it)
                    }
                    currentReferer?.takeIf { it.startsWith("https://", ignoreCase = true) }?.let {
                        connection.setRequestProperty("Referer", it)
                    }
                    request.cookieManager.getCookie(currentUrl.toString())
                        ?.takeIf(String::isNotBlank)
                        ?.let { connection.setRequestProperty("Cookie", it) }

                    val status = connection.responseCode
                    if (status in REDIRECT_CODES) {
                        if (redirects >= MAX_REDIRECTS) {
                            error("O servidor excedeu o limite de redirecionamentos do download.")
                        }
                        val location = connection.getHeaderField("Location")
                            ?: error("O servidor enviou um redirecionamento sem destino.")
                        val redirectedUrl = URL(currentUrl, location)
                        require(redirectedUrl.userInfo == null) { "Redirects with embedded credentials are not allowed." }
                        if (!redirectedUrl.host.equals(currentUrl.host, ignoreCase = true)) {
                            currentReferer = null
                        }
                        currentUrl = redirectedUrl
                        redirects += 1
                        continue
                    }

                    if (status !in 200..299) {
                        error("O servidor respondeu com HTTP $status ao baixar o arquivo.")
                    }

                    val output = contentResolver.openOutputStream(destination, "w")
                        ?: error("Não foi possível abrir o destino escolhido para gravação.")
                    connection.inputStream.use { input ->
                        output.use { target ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            while (true) {
                                jobContext.ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                target.write(buffer, 0, count)
                            }
                            target.flush()
                        }
                    }
                    break
                } finally {
                    connection.disconnect()
                }
            }
        } catch (error: Exception) {
            // Keep the user-selected document intact if the transfer fails or is cancelled.
            // A partial file may remain and can be removed by the user if necessary.
            throw error
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 20_000
        private const val READ_TIMEOUT_MS = 45_000
        private const val MAX_REDIRECTS = 5
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

        fun suggestedFileName(request: WebDownloadRequest): String {
            val guessed = URLUtil.guessFileName(
                request.url,
                request.contentDisposition,
                request.mimeType
            )
            return guessed
                .replace(Regex("""[\\/:*?"<>|]"""), "_")
                .take(180)
                .ifBlank { "download" }
        }
    }
}
