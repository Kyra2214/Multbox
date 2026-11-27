package com.kyra2214.multbox.platform.files

import android.webkit.CookieManager

/**
 * A user-initiated download request from one Box's WebView.
 * CookieManager is profile-scoped and remains in memory only for the transfer.
 */
data class WebDownloadRequest(
    val url: String,
    val userAgent: String?,
    val contentDisposition: String?,
    val mimeType: String?,
    val contentLength: Long,
    val referer: String?,
    val cookieManager: CookieManager
)
