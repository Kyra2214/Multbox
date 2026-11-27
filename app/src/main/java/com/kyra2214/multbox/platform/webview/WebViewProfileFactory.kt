package com.kyra2214.multbox.platform.webview

import android.content.Context
import android.webkit.WebView
import androidx.annotation.MainThread
import androidx.webkit.Profile
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.security.MessageDigest

/**
 * Creates a WebView bound to the persistent AndroidX WebKit profile for a Box.
 *
 * The installed WebView provider must support MULTI_PROFILE. The profile is assigned
 * before any settings, navigation, JavaScript or other WebView operation.
 */
class WebViewProfileFactory(
    private val context: Context
) {
    @MainThread
    fun createForBox(boxId: String): WebView {
        require(boxId.isNotBlank()) { "boxId must not be blank" }

        check(WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            "The installed Android System WebView does not support MULTI_PROFILE."
        }

        val profileName = BoxWebProfileIdentity.profileName(boxId)

        val webView = WebView(context)
        try {
            WebViewCompat.setProfile(webView, profileName)
            return webView
        } catch (error: RuntimeException) {
            webView.destroy()
            throw error
        }
    }

    @MainThread
    fun profileFor(webView: WebView): Profile {
        check(WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            "The installed Android System WebView does not support MULTI_PROFILE."
        }
        return WebViewCompat.getProfile(webView)
    }

}
