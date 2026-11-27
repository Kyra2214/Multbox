package com.kyra2214.multbox.platform.webview

import android.webkit.WebView
import android.webkit.WebSettings
import androidx.webkit.WebViewCompat

data class SiteCompatibilityPolicy(
    val javaScriptEnabled: Boolean = true,
    val domStorageEnabled: Boolean = true,
    val thirdPartyCookiesEnabled: Boolean = false,
    val allowMixedContent: Boolean = false,
    val allowPopups: Boolean = false
)

class WebViewCompatibilityConfigurator {
    fun configure(
        webView: WebView,
        policy: SiteCompatibilityPolicy = SiteCompatibilityPolicy()
    ) {
        webView.settings.apply {
            javaScriptEnabled = policy.javaScriptEnabled
            domStorageEnabled = policy.domStorageEnabled
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(policy.allowPopups)
            mixedContentMode = if (policy.allowMixedContent) {
                WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            } else {
                WebSettings.MIXED_CONTENT_NEVER_ALLOW
            }
            safeBrowsingEnabled = true
            mediaPlaybackRequiresUserGesture = true
            loadsImagesAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            cacheMode = WebSettings.LOAD_DEFAULT
        }

        // Use the CookieManager belonging to this WebView's profile, never the
        // process-wide default CookieManager for profile-specific policy.
        val profileCookieManager = WebViewCompat.getProfile(webView).cookieManager
        profileCookieManager.setAcceptCookie(true)
        profileCookieManager.setAcceptThirdPartyCookies(
            webView,
            policy.thirdPartyCookiesEnabled
        )
    }
}
