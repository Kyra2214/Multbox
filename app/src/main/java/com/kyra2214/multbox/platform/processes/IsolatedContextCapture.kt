package com.kyra2214.multbox.platform.processes

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.webkit.WebView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.kyra2214.multbox.core.context.ContextDocument
import com.kyra2214.multbox.core.context.ContextEngine
import com.kyra2214.multbox.core.context.ContextMetadata
import com.kyra2214.multbox.core.context.ConversationExtractionValidator
import com.kyra2214.multbox.platform.browser.RawPageCaptureParser
import com.kyra2214.multbox.platform.browser.RawPageCaptureScript
import com.kyra2214.multbox.platform.files.ContextFileShareManager
import com.kyra2214.multbox.providers.venice.VeniceConversationExtractionParser
import com.kyra2214.multbox.providers.venice.VeniceConversationExtractor

/**
 * Manual context capture for a Box running in an isolated worker process.
 *
 * Runs only when the user taps "Gerar contexto" (nothing is collected continuously). The same
 * scripts, parsers, validator and [ContextEngine] used in the main process are reused; the
 * Markdown is composed inside the worker and never stored automatically. The user can review it,
 * then copy, share or save it as a file.
 *
 * "Salvar no histórico" sends the Markdown to the main process by IPC, which stores it as a new
 * context version and indexes its links. Documents above the Binder-safe size limit must be saved
 * as a file instead. Project rules/decisions (ProjectMemory fields) are only editable in the main UI.
 */
class IsolatedContextCapture(
    private val activity: Activity,
    private val currentWebView: () -> WebView?,
    private val boxId: String,
    private val providerKey: String,
    private val boxName: String,
    private val sessionClient: () -> IsolatedSessionClient?
) {
    private val engine = ContextEngine()
    private var dialog: AlertDialog? = null
    private var pending: ContextDocument? = null
    private var capturing = false

    fun generate() {
        val view = currentWebView() ?: return
        if (capturing) return
        capturing = true
        val metadata = ContextMetadata(projectName = boxName.ifBlank { "Box isolada" })

        if (providerKey == VENICE_KEY) {
            view.evaluateJavascript(VeniceConversationExtractor.script) { result ->
                val extracted = runCatching {
                    val snapshot = VeniceConversationExtractionParser.parse(result.orEmpty(), boxId, providerKey)
                    snapshot to ConversationExtractionValidator().assess(snapshot)
                }.getOrNull()
                if (extracted != null && extracted.second.isComplete) {
                    val document = engine.compose(
                        extracted.first.copy(extractionWarnings = extracted.second.warnings),
                        metadata
                    )
                    present(document)
                } else {
                    val warnings = extracted?.second?.warnings
                        ?: listOf("O extrator Venice não retornou uma estrutura legível.")
                    captureRaw(view, metadata, warnings)
                }
            }
        } else {
            captureRaw(view, metadata, emptyList())
        }
    }

    private fun captureRaw(view: WebView, metadata: ContextMetadata, warnings: List<String>) {
        view.evaluateJavascript(RawPageCaptureScript.source) { result ->
            runCatching {
                val capture = RawPageCaptureParser.parse(result.orEmpty(), boxId, providerKey)
                engine.composeRawCapture(capture, metadata, warnings)
            }.onSuccess(::present).onFailure { error ->
                capturing = false
                toast("Não foi possível gerar o contexto: ${error.message ?: "a página não pôde ser capturada."}")
            }
        }
    }

    private fun present(document: ContextDocument) {
        capturing = false
        pending = document
        val preview = document.markdown.let {
            if (it.length > PREVIEW_LIMIT) it.take(PREVIEW_LIMIT) + "\n\n[Prévia truncada; copiar, compartilhar e salvar usam o texto completo.]"
            else it
        }
        val text = TextView(activity).apply {
            this.text = preview
            typeface = Typeface.MONOSPACE
            textSize = 12f
            setTextIsSelectable(true)
            setPadding(48, 24, 48, 24)
        }
        dialog?.dismiss()
        val actions = android.widget.HorizontalScrollView(activity).apply {
            addView(android.widget.LinearLayout(activity).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
                listOf<Pair<String, () -> Unit>>(
                    "Compartilhar" to {
                        runCatching { ContextFileShareManager.share(activity, document.markdown, fileName()) }
                            .onFailure { toast("Não foi possível compartilhar: ${it.message ?: "erro desconhecido"}") }
                    },
                    "Copiar" to {
                        val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Contexto Multbox", document.markdown))
                        toast("Contexto copiado.")
                    },
                    "Salvar .md" to { launchSave() },
                    "Salvar no histórico" to { saveToHistory(document) }
                ).forEach { (label, action) ->
                    addView(android.widget.Button(activity).apply {
                        this.text = label
                        setOnClickListener { action() }
                    })
                }
            })
        }
        val content = android.widget.LinearLayout(activity).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            addView(ScrollView(activity).apply { addView(text) }, android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, (activity.resources.displayMetrics.heightPixels * 0.5).toInt()
            ))
            addView(actions)
        }
        dialog = AlertDialog.Builder(activity)
            .setTitle("Contexto gerado (${document.messageCount} mensagens)")
            .setView(content)
            .setNegativeButton("Fechar", null)
            .show()
    }

    private fun saveToHistory(document: ContextDocument) {
        val view = currentWebView()
        val url = view?.url
        val sent = url != null && sessionClient()?.sendContext(
            boxId = boxId,
            providerKey = providerKey,
            projectName = boxName.ifBlank { "Box isolada" },
            title = view.title.orEmpty(),
            sourceUrl = url,
            markdown = document.markdown
        ) == true
        toast(
            if (sent) "Contexto enviado ao histórico do app."
            else "Não foi possível salvar no histórico (documento grande demais ou app principal indisponível). Use Salvar .md."
        )
    }

    private fun launchSave() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("text/markdown")
            .putExtra(Intent.EXTRA_TITLE, fileName())
        try {
            activity.startActivityForResult(intent, REQUEST_SAVE_CONTEXT)
        } catch (_: android.content.ActivityNotFoundException) {
            toast("Nenhum aplicativo disponível para salvar o arquivo.")
        }
    }

    /** Returns `true` if the result belonged to this class. */
    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean {
        if (requestCode != REQUEST_SAVE_CONTEXT) return false
        val document = pending ?: return true
        val uri: Uri = data?.data ?: return true
        if (resultCode != Activity.RESULT_OK) return true
        runCatching {
            activity.contentResolver.openOutputStream(uri, "w")?.use { it.write(document.markdown.toByteArray(Charsets.UTF_8)) }
                ?: error("Não foi possível abrir o destino.")
        }.onSuccess { toast("Contexto salvo.") }
            .onFailure { toast("Falha ao salvar: ${it.message ?: "erro desconhecido"}") }
        return true
    }

    fun destroy() {
        dialog?.dismiss()
        dialog = null
        pending = null
    }

    private fun fileName(): String =
        "contexto-" + boxName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "box" } + ".md"

    private fun toast(message: String) = Toast.makeText(activity, message, Toast.LENGTH_LONG).show()

    private companion object {
        const val VENICE_KEY = "venice"
        const val REQUEST_SAVE_CONTEXT = 7105
        const val PREVIEW_LIMIT = 30_000
    }
}
