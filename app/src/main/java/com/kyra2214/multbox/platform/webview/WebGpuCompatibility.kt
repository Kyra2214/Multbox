package com.kyra2214.multbox.platform.webview

import android.util.Log
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * Compatibility experiment: hides `navigator.gpu` from Venice pages so the site falls back to its
 * non-WebGPU path. Logs showed Dawn (WebGPU) starting right before the page went blank on some
 * devices. Only affects venice.ai origins and is installed before any page script runs.
 * Set [ENABLED] to false to restore the WebView's normal WebGPU exposure.
 */
object WebGpuCompatibility {
    const val ENABLED = false
    private const val TAG = "MultboxWebView"

    private val origins = setOf("https://venice.ai", "https://*.venice.ai")

    private const val SCRIPT = """
        (function () {
          try {
            Object.defineProperty(Navigator.prototype, 'gpu', { get: function () { return undefined; }, configurable: true });
          } catch (e) {}
        })();
    """

    fun install(webView: WebView) {
        if (!ENABLED) return
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            Log.w(TAG, "DOCUMENT_START_SCRIPT not supported; WebGPU left enabled")
            return
        }
        runCatching { WebViewCompat.addDocumentStartJavaScript(webView, SCRIPT, origins) }
            .onSuccess { Log.i(TAG, "WebGPU hidden for venice.ai pages") }
            .onFailure { Log.w(TAG, "Could not install WebGPU compatibility script: ${it.message}") }
    }
}
