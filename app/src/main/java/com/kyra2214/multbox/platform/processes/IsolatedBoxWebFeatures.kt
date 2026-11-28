package com.kyra2214.multbox.platform.processes

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.Toast
import com.kyra2214.multbox.platform.files.WebDownloadClient
import com.kyra2214.multbox.platform.files.WebDownloadRequest
import com.kyra2214.multbox.platform.system.BoxDiagnosticLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Downloads, web permissions and file chooser for a Box hosted in an isolated worker process.
 *
 * Everything runs inside the worker: cookies never leave the process (the download uses the
 * worker's process-wide CookieManager, which belongs to the slot's own data directory), so no
 * IPC is required. Policy mirrors the main-process Box browser:
 * - downloads need HTTPS, no embedded credentials, explicit confirmation and a destination
 *   chosen by the user through the Storage Access Framework;
 * - camera, microphone and location are granted only to the HTTPS origin currently shown,
 *   after an explicit dialog and the Android runtime permission;
 * - the file chooser is launched only in response to the page's own request.
 */
class IsolatedBoxWebFeatures(
    private val activity: Activity,
    private val boxId: String,
    private val currentWebView: () -> WebView?
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val downloadClient = WebDownloadClient(activity.contentResolver)
    private var dialog: AlertDialog? = null

    private var pendingDownload: WebDownloadRequest? = null
    private var pendingFileChooser: ValueCallback<Array<Uri>>? = null
    private var pendingMedia: PendingMedia? = null
    private var pendingGeo: PendingGeo? = null
    private var downloadJob: Job? = null

    private class PendingMedia(val request: PermissionRequest, val resources: List<String>)
    private class PendingGeo(val origin: String, val callback: GeolocationPermissions.Callback)

    val downloadListener = DownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
        val uri = Uri.parse(url)
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank() || uri.userInfo != null) {
            toast("Download bloqueado: somente HTTPS sem credenciais.")
            return@DownloadListener
        }
        val page = Uri.parse(currentWebView()?.url.orEmpty())
        val referer = if (
            page.scheme.equals("https", ignoreCase = true) &&
            page.host.equals(uri.host, ignoreCase = true) &&
            page.port == uri.port
        ) {
            Uri.Builder().scheme("https").encodedAuthority(
                buildString {
                    append(page.host)
                    if (page.port >= 0) append(':').append(page.port)
                }
            ).build().toString()
        } else null
        val request = WebDownloadRequest(
            url = url,
            userAgent = userAgent,
            contentDisposition = contentDisposition,
            mimeType = mimeType,
            contentLength = contentLength,
            referer = referer,
            cookieManager = CookieManager.getInstance()
        )
        val name = WebDownloadClient.suggestedFileName(request)
        showDialog("Baixar arquivo?", "Arquivo: $name\nOrigem: ${uri.host}", "Escolher destino") {
            pendingDownload = request
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType(mimeType?.takeIf(String::isNotBlank) ?: "application/octet-stream")
                .putExtra(Intent.EXTRA_TITLE, name)
            launch(intent, REQUEST_CREATE_DOCUMENT) { pendingDownload = null }
        }
    }

    val chromeClient = object : WebChromeClient() {
        override fun onConsoleMessage(message: android.webkit.ConsoleMessage): Boolean {
            if (message.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR) {
                BoxDiagnosticLogger.record(
                    activity, boxId, "javascript_error", currentWebView()?.url,
                    message.message() + " @" + message.sourceId().substringAfterLast('/') + ":" + message.lineNumber(),
                    "ERROR"
                )
            }
            return false
        }

        override fun onPermissionRequest(request: PermissionRequest) {
            activity.runOnUiThread { handleMediaRequest(request) }
        }

        override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) {
            activity.runOnUiThread { handleGeolocation(origin, callback) }
        }

        override fun onShowFileChooser(
            webView: WebView,
            filePathCallback: ValueCallback<Array<Uri>>,
            fileChooserParams: FileChooserParams
        ): Boolean {
            pendingFileChooser?.onReceiveValue(null)
            pendingFileChooser = filePathCallback
            return launch(fileChooserParams.createIntent(), REQUEST_FILE_CHOOSER) {
                pendingFileChooser?.onReceiveValue(null)
                pendingFileChooser = null
            }
        }
    }

    private fun isCurrentHttpsOrigin(origin: Uri): Boolean {
        val page = Uri.parse(currentWebView()?.url.orEmpty())
        return origin.scheme.equals("https", ignoreCase = true) &&
            page.scheme.equals("https", ignoreCase = true) &&
            origin.host.equals(page.host, ignoreCase = true)
    }

    private fun handleMediaRequest(request: PermissionRequest) {
        val wanted = request.resources.filter {
            it == PermissionRequest.RESOURCE_VIDEO_CAPTURE || it == PermissionRequest.RESOURCE_AUDIO_CAPTURE
        }
        if (wanted.isEmpty() || !isCurrentHttpsOrigin(request.origin)) {
            request.deny()
            return
        }
        val label = wanted.joinToString(" e ") {
            if (it == PermissionRequest.RESOURCE_VIDEO_CAPTURE) "a câmera" else "o microfone"
        }
        showDialog(
            "Permitir acesso?", "${request.origin.host} quer usar $label nesta Box.", "Permitir",
            onCancel = { request.deny() }
        ) {
            val needed = wanted.map {
                if (it == PermissionRequest.RESOURCE_VIDEO_CAPTURE) Manifest.permission.CAMERA
                else Manifest.permission.RECORD_AUDIO
            }.filter { activity.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
            if (needed.isEmpty()) {
                request.grant(wanted.toTypedArray())
            } else {
                pendingMedia?.request?.deny()
                pendingMedia = PendingMedia(request, wanted)
                activity.requestPermissions(needed.toTypedArray(), REQUEST_MEDIA_PERMISSIONS)
            }
        }
    }

    private fun handleGeolocation(origin: String, callback: GeolocationPermissions.Callback) {
        val uri = Uri.parse(origin)
        if (!isCurrentHttpsOrigin(uri)) {
            callback.invoke(origin, false, false)
            return
        }
        showDialog(
            "Permitir localização?", "${uri.host} quer saber sua localização nesta Box.", "Permitir",
            onCancel = { callback.invoke(origin, false, false) }
        ) {
            if (activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                activity.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            ) {
                callback.invoke(origin, true, false)
            } else {
                pendingGeo?.callback?.invoke(pendingGeo?.origin, false, false)
                pendingGeo = PendingGeo(origin, callback)
                activity.requestPermissions(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                    REQUEST_GEOLOCATION_PERMISSIONS
                )
            }
        }
    }

    fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        val granted = permissions.zip(grantResults.toTypedArray())
            .filter { it.second == PackageManager.PERMISSION_GRANTED }.map { it.first }.toSet()
        when (requestCode) {
            REQUEST_MEDIA_PERMISSIONS -> pendingMedia?.let { pending ->
                pendingMedia = null
                val allowed = pending.resources.filter {
                    val permission = if (it == PermissionRequest.RESOURCE_VIDEO_CAPTURE) Manifest.permission.CAMERA
                    else Manifest.permission.RECORD_AUDIO
                    permission in granted || activity.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
                }
                if (allowed.isEmpty()) pending.request.deny() else pending.request.grant(allowed.toTypedArray())
            }
            REQUEST_GEOLOCATION_PERMISSIONS -> pendingGeo?.let { pending ->
                pendingGeo = null
                pending.callback.invoke(pending.origin, granted.isNotEmpty(), false)
            }
        }
    }

    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        when (requestCode) {
            REQUEST_FILE_CHOOSER -> {
                val callback = pendingFileChooser ?: return
                pendingFileChooser = null
                callback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data))
            }
            REQUEST_CREATE_DOCUMENT -> {
                val request = pendingDownload ?: return
                pendingDownload = null
                val destination = data?.data
                if (resultCode != Activity.RESULT_OK || destination == null) return
                downloadJob?.cancel()
                toast("Download iniciado.")
                downloadJob = scope.launch {
                    try {
                        downloadClient.download(request, destination)
                        toast("Download concluído.")
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        toast("Falha no download: ${error.message ?: "erro desconhecido"}")
                    }
                }
            }
        }
    }

    fun destroy() {
        dialog?.dismiss()
        dialog = null
        pendingFileChooser?.onReceiveValue(null)
        pendingFileChooser = null
        pendingMedia?.request?.deny()
        pendingMedia = null
        pendingGeo?.callback?.invoke(pendingGeo?.origin, false, false)
        pendingGeo = null
        scope.cancel()
    }

    private fun launch(intent: Intent, requestCode: Int, onFailure: () -> Unit): Boolean = try {
        activity.startActivityForResult(intent, requestCode)
        true
    } catch (_: android.content.ActivityNotFoundException) {
        onFailure()
        toast("Nenhum aplicativo disponível para esta ação.")
        false
    }

    private fun showDialog(
        title: String,
        message: String,
        positive: String,
        onCancel: (() -> Unit)? = null,
        onConfirm: () -> Unit
    ) {
        dialog?.dismiss()
        var confirmed = false
        dialog = AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(positive) { _, _ -> confirmed = true; onConfirm() }
            .setNegativeButton("Cancelar", null)
            .setOnDismissListener { if (!confirmed) onCancel?.invoke() }
            .show()
    }

    private fun toast(message: String) = Toast.makeText(activity, message, Toast.LENGTH_LONG).show()

    private companion object {
        const val REQUEST_FILE_CHOOSER = 7101
        const val REQUEST_CREATE_DOCUMENT = 7102
        const val REQUEST_MEDIA_PERMISSIONS = 7103
        const val REQUEST_GEOLOCATION_PERMISSIONS = 7104
    }
}
