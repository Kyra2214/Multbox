package com.kyra2214.multbox.poc

import android.content.Context
import android.webkit.WebView
import androidx.annotation.MainThread
import androidx.webkit.Profile
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.security.MessageDigest

/**
 * Source-level proof of concept for one persistent AndroidX WebKit profile per Box.
 *
 * The runtime WebView provider must support MULTI_PROFILE. Call createForBox() on
 * the main thread and do not use the returned WebView before its profile is assigned.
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

        val profileName = profileNameFor(boxId)
        ProfileStore.getInstance().getOrCreateProfile(profileName)

        val webView = WebView(context)
        try {
            // Must be the first WebView operation, before settings, navigation or JS.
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

    private fun profileNameFor(boxId: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(boxId.toByteArray(Charsets.UTF_8))
        val stableId = digest.joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
        return "multbox_${stableId.take(32)}"
    }
}
