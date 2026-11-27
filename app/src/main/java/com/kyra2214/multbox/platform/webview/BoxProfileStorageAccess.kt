package com.kyra2214.multbox.platform.webview

import android.webkit.CookieManager
import android.webkit.ServiceWorkerController
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.annotation.MainThread
import androidx.webkit.WebViewCompat

/**
 * Accesses storage APIs through the profile attached to a specific WebView.
 * Never uses process-wide default-profile storage for Box operations.
 */
class BoxProfileStorageAccess {
    fun cookieManager(webView: WebView): CookieManager =
        WebViewCompat.getProfile(webView).cookieManager

    fun webStorage(webView: WebView): WebStorage =
        WebViewCompat.getProfile(webView).webStorage

    fun serviceWorkerController(webView: WebView): ServiceWorkerController =
        WebViewCompat.getProfile(webView).serviceWorkerController

    fun clearCookies(webView: WebView, onComplete: (Boolean) -> Unit) {
        val cookies = cookieManager(webView)
        cookies.removeAllCookies(onComplete)
        cookies.flush()
    }

    fun clearWebStorage(webView: WebView) {
        webStorage(webView).deleteAllData()
    }

    @MainThread
    fun clearHttpCache(webView: WebView) {
        webView.clearCache(true)
    }

    /**
     * Clears the profile-scoped cookies, WebStorage and HTTP cache for the active
     * WebView. Service Worker Cache Storage is not exposed as a direct delete API;
     * full profile deletion is the complete cleanup path for an inactive Box.
     */
    @MainThread
    fun clearActiveProfileData(
        webView: WebView,
        onCookiesCleared: (Boolean) -> Unit
    ) {
        clearWebStorage(webView)
        clearHttpCache(webView)
        clearCookies(webView, onCookiesCleared)
    }
}
