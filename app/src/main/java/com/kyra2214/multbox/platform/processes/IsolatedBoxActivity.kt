package com.kyra2214.multbox.platform.processes

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Bundle
import android.os.Process
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import com.kyra2214.multbox.core.isolation.WorkerProcessSlot
import com.kyra2214.multbox.platform.browser.ExternalNavigationHandler
import com.kyra2214.multbox.platform.browser.ExternalNavigationResult
import com.kyra2214.multbox.platform.browser.GoogleSignInCompatibility
import com.kyra2214.multbox.platform.browser.VeniceKeyboardPolicy
import com.kyra2214.multbox.platform.webview.SiteCompatibilityPolicy
import com.kyra2214.multbox.platform.webview.PagePulseProbe
import com.kyra2214.multbox.platform.webview.PassivePageErrorProbe
import com.kyra2214.multbox.platform.webview.WebGpuCompatibility
import com.kyra2214.multbox.platform.webview.WebViewCompatibilityConfigurator
import com.kyra2214.multbox.platform.webview.WebViewDataDirectoryConfigurator
import com.kyra2214.multbox.platform.webview.WebViewDataDirectoryResult
import com.kyra2214.multbox.platform.system.BoxDiagnosticLogger
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Hosts one Box inside an isolated worker process (fallback for WebView providers without
 * MULTI_PROFILE). Each concrete subclass is declared in the manifest with its own
 * `android:process`, so the WebView data directory suffix applied by
 * [WebViewDataDirectoryConfigurator] is unique per slot.
 *
 * Safety rules enforced here:
 * - no WebView is created unless the process matches the expected slot and the suffix was applied;
 * - only HTTPS URLs without embedded credentials are loaded or followed;
 * - SSL errors cancel the load; web permissions need an explicit dialog and the current HTTPS origin;
 * - when the Activity finishes, cookies are flushed and the process is killed so the next
 *   launch starts a fresh process with the slot's directory.
 *
 * Downloads, file chooser and web permissions run inside the worker (IsolatedBoxWebFeatures);
 * snapshots go to the main process via IPC; manual context capture (copy/share/save) runs in the
 * worker (IsolatedContextCapture), and the generated document can be saved to the history over IPC.
 * Account association stays in the main-process dashboard; ProjectMemory rules/decisions are edited
 * only in the main-process UI.
 */
abstract class IsolatedBoxActivity(private val expectedSlotIndex: Int) : ComponentActivity() {
    private var webView: WebView? = null
    private var sessionClient: IsolatedSessionClient? = null
    private var features: IsolatedBoxWebFeatures? = null
    private var contextCapture: IsolatedContextCapture? = null
    private var boxId: String? = null
    private var pendingScroll: Pair<Int, Int>? = null
    private var thirdPartyCookiesEnabled: Boolean = false
    private var rendererRecoveryCount: Int = 0

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val view = webView
                if (view != null && view.canGoBack()) view.goBack() else finish()
            }
        })

        val slot = WorkerProcessSlot(expectedSlotIndex)
        val boxId_ = intent.getStringExtra(EXTRA_BOX_ID)
        val url = intent.getStringExtra(EXTRA_URL)
        thirdPartyCookiesEnabled = intent.getBooleanExtra(EXTRA_THIRD_PARTY_COOKIES, false)
        rendererRecoveryCount = intent.getIntExtra(EXTRA_RENDERER_RECOVERY_COUNT, 0)

        val failure = validate(slot, boxId_, url)
        if (failure != null) {
            showMessage("Não foi possível abrir a Box isolada: $failure")
            return
        }

        val view = WebView(this)
        webView = view
        try {
            WebViewCompatibilityConfigurator().configureForIsolatedProcess(
                view,
                SiteCompatibilityPolicy(
                    thirdPartyCookiesEnabled = this@IsolatedBoxActivity.thirdPartyCookiesEnabled
                )
            )
            WebGpuCompatibility.install(view)
            PagePulseProbe.install(view)
            PassivePageErrorProbe.install(view)
            boxId = boxId_
            BoxDiagnosticLogger.record(this, boxId_!!, "isolated_box_opened", url.orEmpty())
            pendingScroll = Pair(
                intent.getIntExtra(EXTRA_SCROLL_X, 0).coerceAtLeast(0),
                intent.getIntExtra(EXTRA_SCROLL_Y, 0).coerceAtLeast(0)
            ).takeIf { it.first > 0 || it.second > 0 }
            sessionClient = IsolatedSessionClient(this).also { it.bind() }
            features = IsolatedBoxWebFeatures(this, boxId_!!) { webView }.also {
                view.webChromeClient = it.chromeClient
                view.setDownloadListener(it.downloadListener)
            }
            view.webViewClient = IsolatedClient(
                onFatal = { message -> runOnUiThread { showMessage(message) } },
                onGoogleAuth = { url -> runOnUiThread { showGoogleGuidance(url) } },
                onExternal = { url -> runOnUiThread { openExternal(url) } },
                onFinished = { loaded ->
                    pendingScroll?.let { (x, y) -> loaded.scrollTo(x, y); pendingScroll = null }
                    sendSnapshot()
                }
            )
            contextCapture = IsolatedContextCapture(
                activity = this,
                currentWebView = { webView },
                boxId = boxId_!!,
                providerKey = intent.getStringExtra(EXTRA_PROVIDER_KEY).orEmpty(),
                boxName = intent.getStringExtra(EXTRA_BOX_NAME).orEmpty(),
                sessionClient = { sessionClient }
            )
            setContentView(buildLayout(view))
            view.loadUrl(url!!)
        } catch (error: RuntimeException) {
            BoxDiagnosticLogger.record(
                this, boxId_!!, "isolated_webview_create_failed", url.orEmpty(),
                error.message ?: "erro desconhecido", "ERROR"
            )
            webView = null
            view.destroy()
            showMessage("Falha ao iniciar a Box isolada: ${error.message ?: "erro desconhecido"}")
        }
    }

    private fun validate(slot: WorkerProcessSlot, boxId: String?, url: String?): String? {
        if (boxId.isNullOrBlank()) return "Box não informada."
        if (!isSafeHttpsUrl(url)) return "URL inicial inválida ou não HTTPS."
        val runningSlot = WorkerProcessSlot.fromProcessName(Application.getProcessName(), packageName)
        if (runningSlot != slot) return "Processo não corresponde ao slot esperado."
        return when (val result = WebViewDataDirectoryConfigurator.lastResult()) {
            is WebViewDataDirectoryResult.Configured ->
                if (result.slot == slot) null else "Sufixo configurado para outro slot."
            is WebViewDataDirectoryResult.Failed -> "Sufixo de dados não aplicado: ${result.reason}"
            WebViewDataDirectoryResult.MainProcessSkipped, null -> "Sufixo de dados não configurado."
        }
    }

    @Deprecated("Delegates to the isolated web features.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (contextCapture?.onActivityResult(requestCode, resultCode, data) == true) return
        features?.onActivityResult(requestCode, resultCode, data)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        features?.onRequestPermissionsResult(requestCode, permissions, grantResults)
    }

    private fun buildLayout(view: WebView): LinearLayout {
        val switchBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.END
            setPadding(16, 8, 16, 8)
            addView(Button(this@IsolatedBoxActivity).apply {
                text = "Trocar Box"
                setOnClickListener { showBoxSwitcher() }
            })
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(
                switchBar,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
            addView(view, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ))
            // Keep Android system navigation/status bars available while respecting edge-to-edge insets.
            setOnApplyWindowInsetsListener { root, insets ->
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    // adjustResize is ignored when edge-to-edge is enforced (targetSdk 35+), so the
                    // keyboard height must be applied here or the chat input stays under the IME.
                    val bars = insets.getInsets(
                        android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.ime()
                    )
                    root.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                } else {
                    @Suppress("DEPRECATION")
                    root.setPadding(
                        insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                        insets.systemWindowInsetRight, insets.systemWindowInsetBottom
                    )
                }
                insets
            }
        }
    }

    private fun showBoxSwitcher() {
        val currentId = boxId ?: return
        val client = sessionClient
        if (client == null) {
            android.widget.Toast.makeText(this, "Conexão de sessões indisponível.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        val loading = AlertDialog.Builder(this)
            .setTitle("Trocar de Box")
            .setMessage("Carregando Boxes…")
            .setNegativeButton("Cancelar", null)
            .create()
        loading.show()
        Thread {
            val boxes = client.listBoxes(currentId)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                loading.dismiss()
                if (boxes == null) {
                    android.widget.Toast.makeText(this, "Não foi possível carregar as Boxes.", android.widget.Toast.LENGTH_LONG).show()
                    return@runOnUiThread
                }
                val targets = boxes.filter { it.id != currentId }
                if (targets.isEmpty()) {
                    AlertDialog.Builder(this)
                        .setTitle("Trocar de Box")
                        .setMessage("Não há outra Box cadastrada.")
                        .setPositiveButton("OK", null)
                        .show()
                    return@runOnUiThread
                }
                AlertDialog.Builder(this)
                    .setTitle("Abrir outra Box")
                    .setItems(targets.map { "${it.name} · ${it.providerKey}" }.toTypedArray()) { _, index ->
                        val selected = targets[index]
                        sendSnapshot()
                        Thread {
                            val target = client.resolveSwitchTarget(currentId, selected.id)
                            runOnUiThread {
                                if (target != null) {
                                    val launch = Intent(
                                        this,
                                        IsolatedBoxLauncher.activityClass(WorkerProcessSlot(target.slotIndex))
                                    )
                                        .putExtra(EXTRA_BOX_ID, target.id)
                                        .putExtra(EXTRA_URL, target.url)
                                        .putExtra(EXTRA_PROVIDER_KEY, target.providerKey)
                                        .putExtra(EXTRA_BOX_NAME, target.name)
                                        .putExtra(EXTRA_SCROLL_X, target.scrollX)
                                        .putExtra(EXTRA_SCROLL_Y, target.scrollY)
                                        .putExtra(EXTRA_THIRD_PARTY_COOKIES, thirdPartyCookiesEnabled)
                                    runCatching { startActivity(launch) }
                                        .onSuccess { finish() }
                                        .onFailure { error -> android.widget.Toast.makeText(
                                            this, error.message ?: "Não foi possível abrir a Box.", android.widget.Toast.LENGTH_LONG
                                        ).show() }
                                } else android.widget.Toast.makeText(
                                    this,
                                    "Não foi possível abrir a Box. Verifique o limite de quatro processos e o endereço inicial.",
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                        }.start()
                    }
                    .setNegativeButton("Cancelar", null)
                    .show()
            }
        }.start()
    }

    private fun showGoogleGuidance(url: String) {
        AlertDialog.Builder(this)
            .setTitle("Autenticação Google")
            .setMessage(GoogleSignInCompatibility.USER_GUIDANCE)
            .setPositiveButton("Continuar na Box", null)
            .setNeutralButton("Abrir externamente") { _, _ -> openExternal(url) }
            .show()
    }

    private fun openExternal(url: String) {
        val message = when (val result = ExternalNavigationHandler(this).open(url)) {
            ExternalNavigationResult.Opened -> null
            is ExternalNavigationResult.Blocked -> result.reason
            is ExternalNavigationResult.Failed -> result.reason
        }
        if (message != null) android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_LONG).show()
    }

    private fun sendSnapshot() {
        val view = webView ?: return
        val id = boxId ?: return
        runCatching {
            sessionClient?.sendSnapshot(id, view.url, view.title, view.scrollX, view.scrollY)
        }
    }

    override fun onPause() {
        sendSnapshot()
        // Never touch CookieManager unless this process created its WebView: that would initialize
        // WebView before the slot's data directory suffix was verified.
        if (webView != null) CookieManager.getInstance().flush()
        webView?.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        webView?.onResume()
    }

    override fun onDestroy() {
        val finishing = isFinishing
        val finalUrl = webView?.url
        val hadWebView = webView != null
        if (finishing) {
            boxId?.let { BoxDiagnosticLogger.record(this, it, "isolated_box_closed", finalUrl) }
        }
        webView?.let {
            runCatching { (it.parent as? ViewGroup)?.removeView(it) }
            runCatching { it.destroy() }
        }
        webView = null
        contextCapture?.destroy()
        contextCapture = null
        features?.destroy()
        features = null
        sessionClient?.unbind()
        sessionClient = null
        super.onDestroy()
        if (finishing) {
            // Releases the process-wide data directory lock so the slot can be reused cleanly.
            if (hadWebView) CookieManager.getInstance().flush()
            Process.killProcess(Process.myPid())
        }
    }

    private fun showMessage(message: String) {
        setContentView(
            FrameLayout(this).apply {
                addView(TextView(this@IsolatedBoxActivity).apply {
                    text = message
                    setPadding(48, 96, 48, 48)
                })
            }
        )
    }

    private inner class IsolatedClient(
        private val onFatal: (String) -> Unit,
        private val onGoogleAuth: (String) -> Unit,
        private val onExternal: (String) -> Unit,
        private val onFinished: (WebView) -> Unit
    ) : WebViewClient() {
        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            BoxDiagnosticLogger.record(this@IsolatedBoxActivity, boxId.orEmpty(), "isolated_page_started", url)
            if (!isSafeHttpsUrl(url)) view.stopLoading()
        }

        override fun onPageFinished(view: WebView, url: String?) {
            BoxDiagnosticLogger.record(this@IsolatedBoxActivity, boxId.orEmpty(), "isolated_page_finished", url)
            val finishedUrl = url.orEmpty()
            val responsivenessReply = AtomicBoolean(false)
            runCatching {
                view.evaluateJavascript("1 + 1") { responsivenessReply.set(true) }
            }
            view.postDelayed({
                if (!responsivenessReply.get() && view.url == finishedUrl) {
                    BoxDiagnosticLogger.record(
                        this@IsolatedBoxActivity, boxId.orEmpty(),
                        "isolated_renderer_unresponsive_suspected", finishedUrl,
                        "Sem resposta ao JavaScript em 3s; sem reload automático.",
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
                            var meaningful=b.querySelector('canvas,video,svg,iframe,img,input,textarea,button,[role="button"],[data-testid]');
                            return !(b.innerText||'').trim() && !meaningful;
                        })()""".trimIndent()
                        ) { result ->
                        if (result == "true") {
                            BoxDiagnosticLogger.record(
                                this@IsolatedBoxActivity, boxId.orEmpty(),
                                "isolated_blank_dom_suspected", finishedUrl,
                                "DOM sem conteúdo após 8s; nenhuma recarga automática foi feita.",
                                "WARN"
                            )
                        }
                        }
                    }
                }
            }, 8_000L)
            VeniceKeyboardPolicy.install(view, url)
            onFinished(view)
        }

        override fun onReceivedError(
            view: WebView,
            request: WebResourceRequest,
            error: android.webkit.WebResourceError
        ) {
            BoxDiagnosticLogger.record(
                this@IsolatedBoxActivity, boxId.orEmpty(), "isolated_web_resource_error",
                request.url.toString(),
                "description=" + error.description + " mainFrame=" + request.isForMainFrame,
                "WARN"
            )
        }

        override fun onReceivedHttpError(
            view: WebView,
            request: WebResourceRequest,
            errorResponse: android.webkit.WebResourceResponse
        ) {
            if (errorResponse.statusCode >= 400) {
                BoxDiagnosticLogger.record(
                    this@IsolatedBoxActivity, boxId.orEmpty(), "isolated_http_error",
                    request.url.toString(),
                    "status=" + errorResponse.statusCode + " mainFrame=" + request.isForMainFrame,
                    "WARN"
                )
            }
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            if (isSafeHttpsUrl(uri.toString())) {
                // Same policy as the main-process browser: warn, never bypass the provider restriction.
                if (request.isForMainFrame && GoogleSignInCompatibility.isGoogleEmbeddedSignIn(uri)) {
                    onGoogleAuth(uri.toString())
                }
                return false
            }
            // Cleartext and unsafe URLs are never loaded in the Box. Other schemes are handed to
            // the external navigation handler only after a direct user gesture.
            val scheme = uri.scheme?.lowercase()
            if (request.isForMainFrame && request.hasGesture() && scheme != null && scheme != "http" && scheme != "https") {
                onExternal(uri.toString())
            }
            return true
        }

        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
            handler.cancel()
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            android.util.Log.e("MultboxWorker", "Renderer gone (didCrash=${detail.didCrash()}) url=${view.url}")
            BoxDiagnosticLogger.record(
                this@IsolatedBoxActivity, boxId.orEmpty(), "isolated_renderer_gone",
                view.url,
                "didCrash=" + detail.didCrash() + " scroll=" + view.scrollX + "," + view.scrollY,
                "ERROR"
            )
            if (rendererRecoveryCount < MAX_RENDERER_RECOVERIES) {
                sendSnapshot()
                rendererRecoveryCount += 1
                intent.putExtra(EXTRA_RENDERER_RECOVERY_COUNT, rendererRecoveryCount)
                view.url?.takeIf { isSafeHttpsUrl(it) }?.let { intent.putExtra(EXTRA_URL, it) }
                intent.putExtra(EXTRA_SCROLL_X, view.scrollX.coerceAtLeast(0))
                intent.putExtra(EXTRA_SCROLL_Y, view.scrollY.coerceAtLeast(0))
                BoxDiagnosticLogger.record(
                    this@IsolatedBoxActivity, boxId.orEmpty(), "isolated_renderer_recovery_started",
                    view.url,
                    "attempt=" + rendererRecoveryCount + "; same worker slot/profile retained",
                    "WARN"
                )
                runOnUiThread { if (!isFinishing && !isDestroyed) recreate() }
            } else {
                BoxDiagnosticLogger.record(
                    this@IsolatedBoxActivity, boxId.orEmpty(), "isolated_renderer_recovery_exhausted",
                    view.url,
                    "attempts=" + rendererRecoveryCount,
                    "ERROR"
                )
                onFatal("O renderizador da Box foi encerrado repetidamente. Feche e abra a Box novamente.")
            }
            return true
        }
    }

    companion object {
        const val EXTRA_BOX_ID = "com.kyra2214.multbox.extra.BOX_ID"
        const val EXTRA_URL = "com.kyra2214.multbox.extra.URL"
        const val EXTRA_PROVIDER_KEY = "com.kyra2214.multbox.extra.PROVIDER_KEY"
        const val EXTRA_BOX_NAME = "com.kyra2214.multbox.extra.BOX_NAME"
        const val EXTRA_SCROLL_X = "com.kyra2214.multbox.extra.SCROLL_X"
        const val EXTRA_SCROLL_Y = "com.kyra2214.multbox.extra.SCROLL_Y"
        const val EXTRA_THIRD_PARTY_COOKIES = "com.kyra2214.multbox.extra.THIRD_PARTY_COOKIES"
        const val EXTRA_RENDERER_RECOVERY_COUNT = "com.kyra2214.multbox.extra.RENDERER_RECOVERY_COUNT"
        private const val MAX_RENDERER_RECOVERIES = 2

        fun isSafeHttpsUrl(url: String?): Boolean {
            if (url.isNullOrBlank()) return false
            val uri = Uri.parse(url)
            return uri.scheme.equals("https", ignoreCase = true) &&
                !uri.host.isNullOrBlank() &&
                uri.userInfo == null
        }
    }
}

class IsolatedBoxActivity0 : IsolatedBoxActivity(0)
class IsolatedBoxActivity1 : IsolatedBoxActivity(1)
class IsolatedBoxActivity2 : IsolatedBoxActivity(2)
class IsolatedBoxActivity3 : IsolatedBoxActivity(3)
