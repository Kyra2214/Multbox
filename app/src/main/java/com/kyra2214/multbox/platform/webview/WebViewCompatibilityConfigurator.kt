package com.kyra2214.multbox.platform.webview

import android.os.Build
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.WebViewCompat

data class SiteCompatibilityPolicy(
    val javaScriptEnabled: Boolean = true,
    val domStorageEnabled: Boolean = true,
    val thirdPartyCookiesEnabled: Boolean = false
)

class WebViewCompatibilityConfigurator {
    fun configure(
        webView: WebView,
        policy: SiteCompatibilityPolicy = SiteCompatibilityPolicy()
    ) {
        applySettings(webView, policy)

        // Apply cookie policy to this WebView profile, never to a process-wide
        // default CookieManager shared by unrelated browser profiles.
        val profileCookieManager = WebViewCompat.getProfile(webView).cookieManager
        profileCookieManager.setAcceptCookie(true)
        profileCookieManager.setAcceptThirdPartyCookies(
            webView,
            policy.thirdPartyCookiesEnabled
        )
    }

    /**
     * Configuration for a WebView in an isolated worker process (fallback strategy).
     * The process-wide CookieManager is safe here because the process owns a dedicated
     * data directory (see WebViewDataDirectoryConfigurator). Must not be used in the main process.
     */
    fun configureForIsolatedProcess(
        webView: WebView,
        policy: SiteCompatibilityPolicy = SiteCompatibilityPolicy()
    ) {
        applySettings(webView, policy)
        val cookieManager = android.webkit.CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, policy.thirdPartyCookiesEnabled)
    }

    private fun applySettings(webView: WebView, policy: SiteCompatibilityPolicy) {
        webView.settings.apply {
            javaScriptEnabled = policy.javaScriptEnabled
            domStorageEnabled = policy.domStorageEnabled
            databaseEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                safeBrowsingEnabled = true
            }
            mediaPlaybackRequiresUserGesture = true
            loadsImagesAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            cacheMode = WebSettings.LOAD_DEFAULT
        }
    }
}
