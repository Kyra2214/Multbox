package com.kyra2214.multbox.platform.webview

import android.util.Log
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * Passive JavaScript diagnostics for Venice pages. Listens for uncaught exceptions and rejected
 * promises, forwarding short messages to the native WebChromeClient console callback.
 * It does not replace fetch/XHR, patch prototypes, inspect storage or alter network requests.
 */
object PassivePageErrorProbe {
    private const val TAG = "MultboxWebView"
    private val origins = setOf("https://venice.ai", "https://*.venice.ai")

    private const val SCRIPT = """
(function () {
  if (window.__multboxPageErrors) return;
  window.__multboxPageErrors = true;
  function report(kind, value, source, line) {
    try {
      var message = String(value == null ? '' : value).slice(0, 400);
      console.error('[MultboxPageError] ' + kind + ': ' + message +
        (source ? ' @' + String(source).slice(-160) + ':' + (line || 0) : ''));
    } catch (ignored) {}
  }
  window.addEventListener('error', function (event) {
    var target = event && event.target;
    if (target && target !== window) {
      report('resource_error', target.src || target.href || target.tagName, '', 0);
    } else {
      report('uncaught_exception', event && event.message, event && event.filename, event && event.lineno);
    }
  }, true);
  window.addEventListener('unhandledrejection', function (event) {
    var reason = event && event.reason;
    report('unhandled_rejection', reason && (reason.stack || reason.message || reason), '', 0);
  });
})();
"""

    fun install(webView: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            Log.w(TAG, "Document-start scripts unavailable; native console diagnostics remain active")
            return
        }
        runCatching { WebViewCompat.addDocumentStartJavaScript(webView, SCRIPT, origins) }
            .onFailure { Log.w(TAG, "Passive page error probe unavailable: ${it.message}") }
    }
}
