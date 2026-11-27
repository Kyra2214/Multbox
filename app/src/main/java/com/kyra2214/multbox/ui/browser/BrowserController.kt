package com.kyra2214.multbox.ui.browser

import android.net.Uri
import android.webkit.WebView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BrowserUiState(
    val currentUrl: String = "",
    val pageTitle: String = "",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false
)

class BrowserController {
    private var webView: WebView? = null

    private val _state = MutableStateFlow(BrowserUiState())
    val state: StateFlow<BrowserUiState> = _state.asStateFlow()

    fun attach(view: WebView) {
        webView = view
        updateNavigationAvailability(view)
        _state.value = _state.value.copy(currentUrl = view.url.orEmpty())
    }

    fun detach(view: WebView) {
        if (webView === view) webView = null
    }

    fun navigate(address: String): Boolean {
        val normalized = normalizeAddress(address) ?: return false
        val view = webView ?: return false
        view.loadUrl(normalized)
        _state.value = _state.value.copy(currentUrl = normalized)
        return true
    }

    fun goBack() {
        webView?.takeIf(WebView::canGoBack)?.goBack()
    }

    fun goForward() {
        webView?.takeIf(WebView::canGoForward)?.goForward()
    }

    fun reload() {
        webView?.reload()
    }

    fun stop() {
        webView?.stopLoading()
        _state.value = _state.value.copy(isLoading = false)
    }

    fun onPageStarted(view: WebView, url: String?) {
        _state.value = _state.value.copy(
            currentUrl = url.orEmpty(),
            isLoading = true,
            progress = 0
        )
        updateNavigationAvailability(view)
    }

    fun onPageFinished(view: WebView, url: String?) {
        _state.value = _state.value.copy(
            currentUrl = url.orEmpty(),
            isLoading = false,
            progress = 100
        )
        updateNavigationAvailability(view)
    }

    fun onProgressChanged(progress: Int) {
        _state.value = _state.value.copy(
            progress = progress.coerceIn(0, 100),
            isLoading = progress < 100
        )
    }

    fun onTitleReceived(title: String?) {
        _state.value = _state.value.copy(pageTitle = title.orEmpty())
    }

    fun onLoadFailed(view: WebView) {
        _state.value = _state.value.copy(isLoading = false)
        updateNavigationAvailability(view)
    }

    fun onRendererGone(view: WebView) {
        detach(view)
        _state.value = _state.value.copy(
            isLoading = false,
            canGoBack = false,
            canGoForward = false
        )
    }

    private fun updateNavigationAvailability(view: WebView) {
        _state.value = _state.value.copy(
            canGoBack = view.canGoBack(),
            canGoForward = view.canGoForward()
        )
    }

    private fun normalizeAddress(address: String): String? {
        val input = address.trim()
        if (input.isEmpty()) return null

        val candidate = if (input.startsWith("http://", ignoreCase = true) ||
            input.startsWith("https://", ignoreCase = true)
        ) {
            input
        } else {
            "https://$input"
        }

        val uri = Uri.parse(candidate)
        if (uri.scheme !in setOf("http", "https") || uri.host.isNullOrBlank()) {
            return null
        }
        return uri.toString()
    }
}
