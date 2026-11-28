package com.kyra2214.multbox.ui.browser

import android.net.http.SslError
import android.util.Log
import android.view.ViewGroup
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.PermissionRequest
import android.webkit.GeolocationPermissions
import android.webkit.ValueCallback
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewCompat
import com.kyra2214.multbox.platform.webview.WebViewProfileFactory
import com.kyra2214.multbox.platform.webview.SiteCompatibilityPolicy
import com.kyra2214.multbox.platform.webview.PagePulseProbe
import com.kyra2214.multbox.platform.webview.PassivePageErrorProbe
import com.kyra2214.multbox.platform.webview.WebGpuCompatibility
import com.kyra2214.multbox.platform.webview.WebViewCompatibilityConfigurator
import com.kyra2214.multbox.platform.browser.GoogleSignInCompatibility
import com.kyra2214.multbox.platform.browser.VeniceKeyboardPolicy
import com.kyra2214.multbox.platform.files.WebDownloadRequest
import com.kyra2214.multbox.platform.system.BoxDiagnosticLogger
import com.kyra2214.multbox.core.session.BoxSessionSnapshot
import com.kyra2214.multbox.core.session.SessionManager
import kotlinx.coroutines.CancellationException
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun BoxWebViewHost(
    boxId: String,
    profileGeneration: Int,
    initialUrl: String?,
    initialScrollX: Int,
    initialScrollY: Int,
    controller: BrowserController,
    sessionManager: SessionManager,
    onMediaPermissionRequest: (PermissionRequest) -> Unit,
    onGeolocationRequest: (String, GeolocationPermissions.Callback) -> Unit,
    onFileChooserRequest: (ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams) -> Boolean,
    onDownloadRequest: (WebDownloadRequest) -> Unit,
    onExternalNavigation: (String) -> Unit,
    onGoogleAuthDetected: (String) -> Unit,
    onError: (String, String) -> Unit,
    thirdPartyCookiesEnabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val latestOnError by rememberUpdatedState(onError)
    val latestOnMediaPermissionRequest by rememberUpdatedState(onMediaPermissionRequest)
    val latestOnGeolocationRequest by rememberUpdatedState(onGeolocationRequest)
    val latestOnFileChooserRequest by rememberUpdatedState(onFileChooserRequest)
    val latestOnDownloadRequest by rememberUpdatedState(onDownloadRequest)
    val latestOnExternalNavigation by rememberUpdatedState(onExternalNavigation)
    val latestOnGoogleAuthDetected by rememberUpdatedState(onGoogleAuthDetected)
    var webView by remember(boxId, profileGeneration) { mutableStateOf<WebView?>(null) }
    var creationError by remember(boxId, profileGeneration) { mutableStateOf<String?>(null) }
    var rendererRecoveryUrl by remember(boxId, profileGeneration) { mutableStateOf<String?>(null) }
    var rendererRecoveryScroll by remember(boxId, profileGeneration) { mutableStateOf(initialScrollX to initialScrollY) }
    var rendererRecoveryAttempt by remember(boxId, profileGeneration) { mutableStateOf(0) }

    // Temporary on-screen diagnostics: shows the last page errors (JS console, blocked or failed
    // sub-resources) so a blank page can be investigated without logcat. Set to false to disable.
    val diagnosticLines = remember(boxId, profileGeneration) { ArrayDeque<String>() }
    fun reportDiagnostic(view: WebView?, line: String) {
        Log.w("MultboxWebView", "box=$boxId $line")
        BoxDiagnosticLogger.record(
            context = context,
            boxId = boxId,
            event = "page_diagnostic",
            url = view?.url,
            detail = line,
            level = "WARN"
        )
        if (!PAGE_DIAGNOSTICS) return
        if (diagnosticLines.contains(line)) return
        diagnosticLines.addLast(line.take(220))
        while (diagnosticLines.size > 6) diagnosticLines.removeFirst()
        controller.onLoadFailed(
            view,
            "Diagnóstico da página",
            diagnosticLines.joinToString("\n"),
            view?.url
        )
    }

    fun saveSnapshot(view: WebView) {
        val state = controller.state.value
        sessionManager.scheduleSnapshotSave(
            BoxSessionSnapshot(
                boxId = boxId,
                lastUrl = view.url ?: state.currentUrl,
                pageTitle = view.title ?: state.pageTitle,
                scrollX = view.scrollX,
                scrollY = view.scrollY,
                updatedAtEpochMillis = System.currentTimeMillis()
            )
        )
    }

    LaunchedEffect(boxId, profileGeneration, rendererRecoveryAttempt) {
        var candidate: WebView? = null
        creationError = null
        val targetUrl = rendererRecoveryUrl?.takeIf(String::isNotBlank)
            ?: initialUrl?.takeIf(String::isNotBlank) ?: "about:blank"
        val targetScroll = if (rendererRecoveryAttempt > 0) rendererRecoveryScroll else (initialScrollX to initialScrollY)
        BoxDiagnosticLogger.record(
            context, boxId,
            event = if (rendererRecoveryAttempt > 0) "renderer_recovery_create" else "webview_create",
            url = targetUrl,
            detail = "attempt=" + rendererRecoveryAttempt
        )
        try {
            val created = WebViewProfileFactory(context).createForBox(boxId, profileGeneration)
            candidate = created
            created.apply {
                var restoredScroll = false
                WebViewCompatibilityConfigurator().configure(
                    this,
                    SiteCompatibilityPolicy(thirdPartyCookiesEnabled = thirdPartyCookiesEnabled)
                )
                WebGpuCompatibility.install(this)
                PagePulseProbe.install(this)
                PassivePageErrorProbe.install(this)
                val profileCookieManager = WebViewCompat.getProfile(this).cookieManager
                setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
                    val downloadUri = Uri.parse(url)
                    if (downloadUri.scheme.equals("https", ignoreCase = true) &&
                        !downloadUri.host.isNullOrBlank()
                    ) {
                        val pageUri = Uri.parse(this.url.orEmpty())
                        val safeReferer = if (
                            pageUri.scheme.equals("https", ignoreCase = true) &&
                            pageUri.host.equals(downloadUri.host, ignoreCase = true) &&
                            pageUri.port == downloadUri.port
                        ) {
                            Uri.Builder()
                                .scheme("https")
                                .encodedAuthority(
                                    buildString {
                                        append(pageUri.host)
                                        if (pageUri.port >= 0) append(':').append(pageUri.port)
                                    }
                                )
                                .build()
                                .toString()
                        } else {
                            null
                        }
                        latestOnDownloadRequest(
                            WebDownloadRequest(
                                url = url,
                                userAgent = userAgent,
                                contentDisposition = contentDisposition,
                                mimeType = mimeType,
                                contentLength = contentLength,
                                referer = safeReferer,
                                cookieManager = profileCookieManager
                            )
                        )
                    } else {
                        latestOnError(
                            "Download bloqueado",
                            "O Multbox permite downloads somente por HTTPS."
                        )
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val navigation = request ?: return false
                        val uri = navigation.url
                        val scheme = uri.scheme?.lowercase()
                        if (scheme == "http" || scheme == "https") {
                            if (navigation.isForMainFrame && GoogleSignInCompatibility.isGoogleEmbeddedSignIn(uri)) {
                                latestOnGoogleAuthDetected(uri.toString())
                            }
                            return false
                        }
                        if (!navigation.isForMainFrame) return true
                        if (navigation.hasGesture()) {
                            latestOnExternalNavigation(uri.toString())
                        } else {
                            latestOnError(
                                "Navegação externa bloqueada",
                                "O site tentou abrir um endereço externo sem ação direta do usuário."
                            )
                        }
                        return true
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                        if (view != null) {
                            BoxDiagnosticLogger.record(context, boxId, "page_started", url)
                            controller.onPageStarted(view, url)
                        }
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        if (view != null) {
                            BoxDiagnosticLogger.record(
                                context, boxId, "page_finished", url,
                                "title=" + view.title.orEmpty().take(100)
                            )
                            // Passive DOM health check. It does not patch fetch/XHR or page APIs.
                            // A suspicion is logged only; no automatic reload can discard a draft.
                            val finishedUrl = url.orEmpty()
                            val responsivenessReply = AtomicBoolean(false)
                            runCatching {
                                view.evaluateJavascript("1 + 1") { responsivenessReply.set(true) }
                            }
                            view.postDelayed({
                                if (!responsivenessReply.get() && view.url == finishedUrl) {
                                    BoxDiagnosticLogger.record(
                                        context, boxId, "renderer_unresponsive_suspected", finishedUrl,
                                        "WebView não respondeu à avaliação JavaScript em 3s; sem reload automático.",
                                        "ERROR"
                                    )
                                }
                            }, 3_000L)
                            view.postDelayed({
                                if (view.url == finishedUrl) {
                                    runCatching {
                                        view.evaluateJavascript(
                                        """(function(){
                                            var b=document.body;
                                            if(!b) return true;
                                            var meaningful=b.querySelector('canvas,video,svg,iframe,img,input,button,[role="button"]');
                                            return b.children.length===0 &&
                                                !(b.innerText||'').trim() &&
                                                !meaningful;
                                        })()""".trimIndent()
                                        ) { result ->
                                        if (result == "true") {
                                            BoxDiagnosticLogger.record(
                                                context, boxId, "blank_dom_suspected", finishedUrl,
                                                "DOM sem conteúdo após 8s; nenhuma recarga automática foi feita.",
                                                "WARN"
                                            )
                                        }
                                        }
                                    }
                                }
                            }, 8_000L)
                            if (!restoredScroll) {
                                view.scrollTo(targetScroll.first, targetScroll.second)
                                restoredScroll = true
                            }
                            VeniceKeyboardPolicy.install(view, url)
                            controller.onPageFinished(view, url)
                            saveSnapshot(view)
                        }
                    }

                    override fun onReceivedSslError(
                        view: WebView?,
                        handler: SslErrorHandler?,
                        error: SslError?
                    ) {
                        handler?.cancel()
                        view?.let(::saveSnapshot)
                        controller.onLoadFailed(
                            view,
                            "Conexão segura bloqueada",
                            "O certificado SSL do site não foi aceito. A navegação foi cancelada.",
                            error?.url
                        )
                        latestOnError(
                            "Conexão segura bloqueada",
                            "O certificado SSL do site não foi aceito. A navegação foi cancelada."
                        )
                    }

                    override fun onReceivedHttpError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        errorResponse: WebResourceResponse?
                    ) {
                        val status = errorResponse?.statusCode ?: return
                        if (status >= 400) {
                            BoxDiagnosticLogger.record(
                                context, boxId, "http_error", request?.url?.toString(),
                                "status=" + status + " mainFrame=" + request?.isForMainFrame,
                                "WARN"
                            )
                        }
                        if (request?.isForMainFrame == false && status >= 400) {
                            reportDiagnostic(view, "HTTP $status ${request.url.host}${request.url.path}")
                        }
                        if (request?.isForMainFrame == true && status >= 400) {
                            val description = "O servidor respondeu com HTTP $status."
                            view?.let(::saveSnapshot)
                            controller.onLoadFailed(
                                view,
                                "Resposta HTTP com erro",
                                description,
                                request.url.toString()
                            )
                            latestOnError("Resposta HTTP com erro", description)
                        }
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: android.webkit.WebResourceError?
                    ) {
                        BoxDiagnosticLogger.record(
                            context, boxId, "web_resource_error", request?.url?.toString(),
                            "description=" + error?.description + " mainFrame=" + request?.isForMainFrame,
                            "WARN"
                        )
                        if (request?.isForMainFrame == false) {
                            reportDiagnostic(
                                view,
                                "Falha ${error?.description} em ${request.url.host}${request.url.path}"
                            )
                        }
                        if (request?.isForMainFrame == true) {
                            val description = error?.description?.toString() ?: "Não foi possível carregar este endereço."
                            view?.let(::saveSnapshot)
                            controller.onLoadFailed(
                                view,
                                "Falha ao carregar a página",
                                description,
                                request.url.toString()
                            )
                            latestOnError("Falha ao carregar a página", description)
                        }
                    }

                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: android.webkit.RenderProcessGoneDetail?
                    ): Boolean {
                        val crashed = detail?.didCrash() == true
                        Log.e("MultboxWebView", "box=$boxId Renderer gone (didCrash=$crashed) url=${view?.url}")
                        BoxDiagnosticLogger.record(
                            context, boxId, "renderer_gone", view?.url,
                            "didCrash=" + crashed + " scroll=" + view?.scrollX + "," + view?.scrollY,
                            "ERROR"
                        )
                        if (view != null) {
                            saveSnapshot(view)
                            rendererRecoveryUrl = view.url ?: targetUrl
                            rendererRecoveryScroll = view.scrollX to view.scrollY
                            controller.detach(view)
                            (view.parent as? ViewGroup)?.removeView(view)
                            runCatching { view.destroy() }
                            webView = null
                            if (rendererRecoveryAttempt < 2) {
                                rendererRecoveryAttempt += 1
                                BoxDiagnosticLogger.record(
                                    context, boxId, "renderer_recovery_started", rendererRecoveryUrl,
                                    "attempt=" + rendererRecoveryAttempt + "; profile and cookies preserved",
                                    "WARN"
                                )
                                latestOnError(
                                    "Restaurando a página",
                                    if (crashed) "O renderizador da página travou. O Multbox está recriando a Box e restaurando a conversa."
                                    else "O Android encerrou o renderizador (provável falta de memória). O Multbox está recriando a Box e restaurando a conversa."
                                )
                            } else {
                                controller.onRendererGone(view)
                                BoxDiagnosticLogger.record(
                                    context, boxId, "renderer_recovery_exhausted", view.url,
                                    "attempts=" + rendererRecoveryAttempt,
                                    "ERROR"
                                )
                                creationError = "A página encerrou o renderizador repetidamente. Feche e abra esta Box para continuar."
                                latestOnError("Falha ao restaurar a página", creationError.orEmpty())
                            }
                        }
                        return true
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onPermissionRequest(request: PermissionRequest) {
                        val requested = request.resources.toSet()
                        val supported = setOf(
                            PermissionRequest.RESOURCE_VIDEO_CAPTURE,
                            PermissionRequest.RESOURCE_AUDIO_CAPTURE
                        )
                        if (requested.isNotEmpty() && supported.containsAll(requested)) {
                            latestOnMediaPermissionRequest(request)
                        } else {
                            request.deny()
                        }
                    }

                    override fun onGeolocationPermissionsShowPrompt(
                        origin: String?,
                        callback: GeolocationPermissions.Callback?
                    ) {
                        if (origin != null && callback != null) {
                            latestOnGeolocationRequest(origin, callback)
                        } else {
                            callback?.invoke(origin.orEmpty(), false, false)
                        }
                    }

                    override fun onShowFileChooser(
                        view: WebView?,
                        filePathCallback: ValueCallback<Array<Uri>>?,
                        fileChooserParams: FileChooserParams?
                    ): Boolean {
                        if (filePathCallback == null || fileChooserParams == null) return false
                        return latestOnFileChooserRequest(filePathCallback, fileChooserParams)
                    }

                    override fun onPermissionRequestCanceled(request: PermissionRequest?) {
                        // The request was already cancelled by the page; a late deny() may throw.
                        runCatching { request?.deny() }
                    }
                    override fun onConsoleMessage(message: android.webkit.ConsoleMessage?): Boolean {
                        if (message != null && message.messageLevel() != android.webkit.ConsoleMessage.MessageLevel.ERROR) {
                            Log.i("MultboxWebView", "JS ${message.messageLevel()}: ${message.message()}")
                        }
                        if (message?.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR) {
                            Log.e("MultboxWebView", "box=$boxId JS: " + message.message() + " @" + message.sourceId() + ":" + message.lineNumber())
                            BoxDiagnosticLogger.record(
                                context, boxId, "javascript_error", controller.state.value.currentUrl,
                                message.message() + " @" + message.sourceId().substringAfterLast('/') + ":" + message.lineNumber(),
                                "ERROR"
                            )
                            reportDiagnostic(
                                view = null,
                                line = "JS: ${message.message()} (${message.sourceId().substringAfterLast('/')}:${message.lineNumber()})"
                            )
                        }
                        return false
                    }

                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        controller.onProgressChanged(newProgress)
                    }

                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        controller.onTitleReceived(title)
                        view?.let(::saveSnapshot)
                    }
                }
                controller.attach(this)
                setOnScrollChangeListener { view, scrollX, scrollY, _, _ ->
                    controller.onScrollChanged(scrollX, scrollY)
                    (view as? WebView)?.let(::saveSnapshot)
                }
                loadUrl(targetUrl)
            }
            webView = created
            candidate = null
        } catch (cancelled: CancellationException) {
            candidate?.let { view ->
                runCatching { view.stopLoading() }
                runCatching { view.destroy() }
            }
            throw cancelled
        } catch (error: Exception) {
            candidate?.let { view ->
                runCatching { view.stopLoading() }
                runCatching { view.destroy() }
            }
            creationError = error.message ?: "Não foi possível iniciar o perfil de navegação."
            BoxDiagnosticLogger.record(
                context, boxId, "webview_create_failed", targetUrl,
                creationError.orEmpty(), "ERROR"
            )
            latestOnError("Box indisponível", creationError.orEmpty())
        }
    }

    val currentWebView = webView
    if (currentWebView != null) {
        AndroidView(
            modifier = modifier.fillMaxSize(),
            factory = { currentWebView }
        )
        DisposableEffect(currentWebView) {
            onDispose {
                val state = controller.state.value
                sessionManager.saveSnapshotImmediately(
                    BoxSessionSnapshot(
                        boxId = boxId,
                        lastUrl = currentWebView.url ?: state.currentUrl,
                        pageTitle = currentWebView.title ?: state.pageTitle,
                        scrollX = currentWebView.scrollX,
                        scrollY = currentWebView.scrollY,
                        updatedAtEpochMillis = System.currentTimeMillis()
                    )
                )
                runCatching { currentWebView.stopLoading() }
                controller.detach(currentWebView)
                runCatching { (currentWebView.parent as? ViewGroup)?.removeView(currentWebView) }
                runCatching { currentWebView.destroy() }
                if (webView === currentWebView) webView = null
            }
        }
    } else {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (creationError == null) {
                CircularProgressIndicator()
            } else {
                Text(
                    text = creationError.orEmpty(),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private const val PAGE_DIAGNOSTICS = false
