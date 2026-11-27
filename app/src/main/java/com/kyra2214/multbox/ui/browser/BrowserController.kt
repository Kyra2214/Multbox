package com.kyra2214.multbox.ui.browser

import android.net.Uri
import android.webkit.WebView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BrowserLoadError(
    val title: String,
    val message: String,
    val failingUrl: String? = null
)

data class BrowserUiState(
    val currentUrl: String = "",
    val pageTitle: String = "",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val scrollX: Int = 0,
    val scrollY: Int = 0,
    val lastError: BrowserLoadError? = null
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
        _state.value = _state.value.copy(lastError = null)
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

    fun evaluateJavascript(script: String, onResult: (String?) -> Unit) {
        val current = webView
        if (current == null) {
            onResult(null)
            return
        }
        current.evaluateJavascript(script) { result -> onResult(result) }
    }

    fun stop() {
        webView?.stopLoading()
        _state.value = _state.value.copy(isLoading = false)
    }

    fun onPageStarted(view: WebView, url: String?) {
        _state.value = _state.value.copy(
            currentUrl = url.orEmpty(),
            isLoading = true,
            progress = 0,
            lastError = null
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
        val normalized = progress.coerceIn(0, 100)
        _state.value = _state.value.copy(
            progress = normalized,
            isLoading = normalized < 100
        )
    }

    fun onTitleReceived(title: String?) {
        _state.value = _state.value.copy(pageTitle = title.orEmpty())
    }

    fun onScrollChanged(x: Int, y: Int) {
        _state.value = _state.value.copy(scrollX = x, scrollY = y)
    }

    fun onLoadFailed(
        view: WebView?,
        title: String,
        message: String,
        failingUrl: String? = null
    ) {
        _state.value = _state.value.copy(
            isLoading = false,
            lastError = BrowserLoadError(title, message, failingUrl)
        )
        view?.let(::updateNavigationAvailability)
    }

    fun onRendererGone(view: WebView) {
        detach(view)
        _state.value = _state.value.copy(
            isLoading = false,
            canGoBack = false,
            canGoForward = false,
            lastError = BrowserLoadError(
                title = "Processo da página encerrado",
                message = "A renderização desta Box foi encerrada. Abra a Box novamente."
            )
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
