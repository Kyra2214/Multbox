package com.kyra2214.multbox.platform.webview

import android.webkit.WebView
import androidx.webkit.WebViewFeature

data class WebViewProfileCapabilities(
    val providerPackage: String?,
    val providerVersion: String?,
    val multiProfileSupported: Boolean
)

object WebViewProfileCapabilityReader {
    fun inspect(): WebViewProfileCapabilities {
        val provider = WebView.getCurrentWebViewPackage()
        return WebViewProfileCapabilities(
            providerPackage = provider?.packageName,
            providerVersion = provider?.versionName,
            multiProfileSupported = WebViewFeature.isFeatureSupported(
                WebViewFeature.MULTI_PROFILE
            )
        )
    }
}
