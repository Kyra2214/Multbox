package com.kyra2214.multbox.ui.browser

import android.Manifest
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kyra2214.multbox.core.box.lifecycle.BoxLifecycleManager
import com.kyra2214.multbox.core.box.lifecycle.BoxResourcePolicy
import com.kyra2214.multbox.core.box.model.BoxProfile
import com.kyra2214.multbox.core.context.ContextEngine
import com.kyra2214.multbox.core.context.ContextDocument
import com.kyra2214.multbox.core.context.ConversationExtractionValidator
import com.kyra2214.multbox.core.context.ContextMetadata
import com.kyra2214.multbox.core.context.ContextVersionManager
import com.kyra2214.multbox.core.context.ContextRepository
import com.kyra2214.multbox.core.context.SavedContextDocument
import com.kyra2214.multbox.core.context.RawPageCapture
import com.kyra2214.multbox.core.context.ProjectMemoryManager
import com.kyra2214.multbox.core.context.toContextMetadata
import com.kyra2214.multbox.core.provider.DomFingerprintManager
import com.kyra2214.multbox.core.box.repository.BoxRepository
import com.kyra2214.multbox.core.provider.ProviderRegistry
import com.kyra2214.multbox.core.session.BoxSessionSnapshot
import com.kyra2214.multbox.core.session.SessionManager
import com.kyra2214.multbox.platform.browser.ExternalNavigationHandler
import com.kyra2214.multbox.platform.browser.ExternalNavigationResult
import com.kyra2214.multbox.platform.browser.GoogleSignInCompatibility
import com.kyra2214.multbox.core.identity.AccountSessionStatus
import com.kyra2214.multbox.core.identity.IdentityManager
import com.kyra2214.multbox.core.settings.PreferencesStore
import com.kyra2214.multbox.core.identity.SessionExpiryDetector
import com.kyra2214.multbox.platform.browser.RawPageCaptureParser
import com.kyra2214.multbox.platform.browser.RawPageCaptureScript
import com.kyra2214.multbox.platform.files.ContextFileShareManager
import com.kyra2214.multbox.platform.files.WebDownloadClient
import com.kyra2214.multbox.platform.files.WebDownloadRequest
import com.kyra2214.multbox.providers.venice.VeniceConversationExtractor
import com.kyra2214.multbox.providers.venice.VeniceConversationExtractionParser
import com.kyra2214.multbox.providers.venice.VeniceDomProbeParser
import com.kyra2214.multbox.platform.system.MemoryMonitor
import com.kyra2214.multbox.platform.webview.WebViewProfileCapabilityReader
import com.kyra2214.multbox.ui.components.MultboxErrorPanel
import com.kyra2214.multbox.ui.components.MultboxUiError
import com.kyra2214.multbox.ui.browser.ContextMetadataDialog
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

private data class PendingMediaPrompt(
    val request: PermissionRequest,
    val origin: String,
    val androidPermissions: List<String>
)

private data class PendingLocationPrompt(
    val origin: String,
    val callback: GeolocationPermissions.Callback
)

private const val MAX_IMPORT_CHARACTERS = 5 * 1024 * 1024

private data class PendingFileChooser(
    val callback: ValueCallback<Array<Uri>>,
    val intent: Intent
)

@Composable
fun BoxBrowserScreen(
    boxId: String,
    repository: BoxRepository,
    sessionManager: SessionManager,
    lifecycleManager: BoxLifecycleManager,
    providerRegistry: ProviderRegistry,
    contextVersionManager: ContextVersionManager,
    contextRepository: ContextRepository,
    projectMemoryManager: ProjectMemoryManager,
    domFingerprintManager: DomFingerprintManager,
    identityManager: IdentityManager,
    preferencesStore: PreferencesStore,
    onError: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    onSwitchBox: (String) -> Unit
) {
    val availableBoxes by repository.observeAll().collectAsState(initial = emptyList())
    var profile by remember(boxId) { mutableStateOf<BoxProfile?>(null) }
    var snapshot by remember(boxId) { mutableStateOf<BoxSessionSnapshot?>(null) }
    var loading by remember(boxId) { mutableStateOf(true) }
    val lifecycleError by lifecycleManager.lastError.collectAsState()
    val sessionSaveError by sessionManager.lastSaveError.collectAsState()

    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val memoryMonitor = remember(context) { MemoryMonitor(context) }
    val profileCapabilities = remember(context) { WebViewProfileCapabilityReader.inspect() }
    val resourcePolicy = remember { BoxResourcePolicy() }
    var isForeground by remember(boxId) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }

    LaunchedEffect(lifecycleError) {
        lifecycleError?.let { message ->
            onError("Falha no ciclo de vida da Box", message)
            lifecycleManager.clearLastError()
        }
    }

    LaunchedEffect(sessionSaveError) {
        sessionSaveError?.let { message ->
            onError("Falha ao salvar a sessão", message)
            sessionManager.clearLastSaveError()
        }
    }

    LaunchedEffect(boxId) {
        loading = true
        try {
            lifecycleManager.updateActiveLimit(
                resourcePolicy.recommendedActiveBoxLimit(memoryMonitor.snapshot())
            )
            sessionManager.awaitPendingSave(boxId)
            profile = repository.findById(boxId)
            snapshot = sessionManager.restoreSnapshot(boxId)
            if (profile != null && isForeground) lifecycleManager.activate(boxId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            onError(
                "Não foi possível restaurar a Box",
                error.message ?: "Os dados da sessão não puderam ser carregados."
            )
            profile = null
            snapshot = null
        } finally {
            loading = false
        }
    }

    DisposableEffect(lifecycleOwner, boxId) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    isForeground = false
                    lifecycleManager.suspend(boxId)
                }
                Lifecycle.Event.ON_START -> {
                    scope.launch {
                        try {
                            lifecycleManager.updateActiveLimit(
                                resourcePolicy.recommendedActiveBoxLimit(memoryMonitor.snapshot())
                            )
                            sessionManager.awaitPendingSave(boxId)
                            snapshot = sessionManager.restoreSnapshot(boxId)
                            isForeground = true
                            lifecycleManager.activate(boxId)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            onError(
                                "Não foi possível retomar a Box",
                                error.message ?: "A sessão não pôde ser restaurada."
                            )
                            isForeground = false
                        }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            lifecycleManager.suspend(boxId)
        }
    }

    when {
        loading -> Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator()
        }
        profile == null -> Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Box não encontrada", style = MaterialTheme.typography.titleLarge)
            Text(
                "A sessão solicitada não existe ou foi removida.",
                color = MaterialTheme.colorScheme.error
            )
        }
        !profileCapabilities.multiProfileSupported -> Column(
            modifier = modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Não é seguro abrir esta Box", style = MaterialTheme.typography.titleLarge)
            Text("O provedor Android System WebView instalado não oferece perfis múltiplos. O Multbox não usará o perfil Default compartilhado.")
            Text(
                "Provedor: ${profileCapabilities.providerPackage ?: "desconhecido"} · versão: ${profileCapabilities.providerVersion ?: "desconhecida"}",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text("Atualize o Android System WebView ou o navegador que fornece o WebView e reabra o Multbox.")
        }
        else -> BrowserWorkspace(
            profile = profile!!,
            snapshot = snapshot,
            sessionManager = sessionManager,
            providerRegistry = providerRegistry,
            contextVersionManager = contextVersionManager,
            contextRepository = contextRepository,
            projectMemoryManager = projectMemoryManager,
            domFingerprintManager = domFingerprintManager,
            identityManager = identityManager,
            preferencesStore = preferencesStore,
            isForeground = isForeground,
            availableBoxes = availableBoxes,
            onSwitchBox = onSwitchBox,
            onError = onError,
            modifier = modifier
        )
    }
}

@Composable
private fun BrowserWorkspace(
    profile: BoxProfile,
    snapshot: BoxSessionSnapshot?,
    sessionManager: SessionManager,
    providerRegistry: ProviderRegistry,
    contextVersionManager: ContextVersionManager,
    contextRepository: ContextRepository,
    projectMemoryManager: ProjectMemoryManager,
    domFingerprintManager: DomFingerprintManager,
    identityManager: IdentityManager,
    preferencesStore: PreferencesStore,
    isForeground: Boolean,
    availableBoxes: List<BoxProfile>,
    onSwitchBox: (String) -> Unit,
    onError: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val externalNavigationHandler = remember(context) { ExternalNavigationHandler(context) }
    val controller = remember(profile.id) { BrowserController() }
    val browserState by controller.state.collectAsState()
    val contextHistory by contextRepository.observeForBox(profile.id).collectAsState(initial = emptyList())
    var activeProjectName by remember(profile.id) { mutableStateOf(profile.displayName) }
    LaunchedEffect(contextHistory.firstOrNull()?.projectName) {
        contextHistory.firstOrNull()?.projectName?.let { activeProjectName = it }
    }
    val projectReferences by projectMemoryManager.observeReferences(activeProjectName).collectAsState(initial = emptyList())

    var address by remember(profile.id) {
        mutableStateOf(snapshot?.lastUrl?.takeIf(String::isNotBlank) ?: profile.startUrl.orEmpty())
    }
    var showBoxSwitcher by remember(profile.id) { mutableStateOf(false) }
    var mediaPrompt by remember(profile.id) { mutableStateOf<PendingMediaPrompt?>(null) }
    var locationPrompt by remember(profile.id) { mutableStateOf<PendingLocationPrompt?>(null) }
    var filePrompt by remember(profile.id) { mutableStateOf<PendingFileChooser?>(null) }
    var googleAuthUrl by remember(profile.id) { mutableStateOf<String?>(null) }
    var domProbeResult by remember(profile.id) { mutableStateOf<String?>(null) }
    var contextPreview by remember(profile.id) { mutableStateOf<String?>(null) }
    var contextWarnings by remember(profile.id) { mutableStateOf<List<String>>(emptyList()) }
    var pendingRawCapture by remember(profile.id) { mutableStateOf<RawPageCapture?>(null) }
    var pendingContextMetadata by remember(profile.id) { mutableStateOf<ContextMetadata?>(null) }
    var pendingContextDocument by remember(profile.id) { mutableStateOf<ContextDocument?>(null) }
    var pendingExportMarkdown by remember(profile.id) { mutableStateOf<String?>(null) }
    var isEditingContext by remember(profile.id) { mutableStateOf(false) }
    var contextEditDraft by remember(profile.id) { mutableStateOf("") }
    var pendingWebDownload by remember(profile.id) { mutableStateOf<WebDownloadRequest?>(null) }
    var downloadAwaitingDestination by remember(profile.id) { mutableStateOf<WebDownloadRequest?>(null) }
    var isCapturingContext by remember(profile.id) { mutableStateOf(false) }
    var showMetadataDialog by remember(profile.id) { mutableStateOf(false) }
    var showContextHistory by remember(profile.id) { mutableStateOf(false) }
    var showProjectReferences by remember(profile.id) { mutableStateOf(false) }
    var initialContextMetadata by remember(profile.id) { mutableStateOf<ContextMetadata?>(null) }
    var showImportTextDialog by remember(profile.id) { mutableStateOf(false) }
    var importPreview by remember(profile.id) { mutableStateOf<String?>(null) }
    var importTitle by remember(profile.id) { mutableStateOf("Contexto importado.md") }
    var importSource by remember(profile.id) { mutableStateOf("manual://paste") }
    val contextEngine = remember { ContextEngine() }

    val domProbeScript = remember(profile.providerKey, providerRegistry) {
        providerRegistry.adapter(profile.providerKey)?.domProbeScript()
    }

    LaunchedEffect(browserState.currentUrl) {
        if (browserState.currentUrl.isNotBlank()) address = browserState.currentUrl
    }

    val appPreferences by preferencesStore.preferences.collectAsState()
    var expiryHintUrl by remember(profile.id) { mutableStateOf<String?>(null) }
    var dismissedExpiryUrl by remember(profile.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(browserState.currentUrl, browserState.isLoading) {
        val url = browserState.currentUrl
        if (browserState.isLoading || url.isBlank() || url == dismissedExpiryUrl) return@LaunchedEffect
        val domains = providerRegistry.get(profile.providerKey)?.domains.orEmpty()
        val status = runCatching { identityManager.getAssociation(profile.id, profile.providerKey)?.sessionStatus }
            .getOrNull()
        if (SessionExpiryDetector.shouldPrompt(status, url, domains)) expiryHintUrl = url
    }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        mediaPrompt?.let { pending ->
            val granted = pending.androidPermissions.all { results[it] == true }
            if (granted) pending.request.grant(pending.request.resources)
            else pending.request.deny()
            mediaPrompt = null
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        locationPrompt?.let { pending ->
            val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            pending.callback.invoke(pending.origin, granted, false)
            locationPrompt = null
        }
    }

    val exportMarkdownLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        val markdown = pendingExportMarkdown
        pendingExportMarkdown = null
        if (uri != null && markdown != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(markdown.toByteArray(Charsets.UTF_8))
                } ?: error("Não foi possível abrir o destino do arquivo.")
            }.onSuccess {
                Toast.makeText(context, "Arquivo Markdown salvo.", Toast.LENGTH_SHORT).show()
            }.onFailure { error ->
                onError("Falha ao exportar Markdown", error.message ?: "Erro ao gravar o arquivo.")
            }
        }
    }

    val webDownloadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val request = downloadAwaitingDestination
        downloadAwaitingDestination = null
        if (uri != null && request != null) {
            scope.launch {
                try {
                    WebDownloadClient(context.contentResolver).download(request, uri)
                    Toast.makeText(context, "Download concluído.", Toast.LENGTH_SHORT).show()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    onError("Falha no download", error.message ?: "Não foi possível salvar o arquivo.")
                }
            }
        }
    }

    val importMarkdownLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            input.bufferedReader(Charsets.UTF_8).use { reader ->
                                val builder = StringBuilder()
                                while (true) {
                                    val line = reader.readLine() ?: break
                                    builder.appendLine(line)
                                    require(builder.length <= MAX_IMPORT_CHARACTERS) {
                                        "O arquivo excede o limite de importação de 5 MB."
                                    }
                                }
                                builder.toString()
                            }
                        } ?: error("Não foi possível abrir o arquivo selecionado.")
                    }
                }.onSuccess { markdown ->
                    if (markdown.isBlank()) {
                        onError("Arquivo vazio", "O documento não contém Markdown para importar.")
                    } else {
                        importTitle = uri.lastPathSegment?.substringAfterLast('/') ?: "Contexto importado.md"
                        importSource = "content://${uri.authority ?: "document"}/${uri.lastPathSegment ?: "imported"}"
                        importPreview = markdown
                    }
                }.onFailure { error ->
                    onError("Falha ao importar Markdown", error.message ?: "Erro desconhecido.")
                }
            }
        }
    }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        filePrompt?.let { pending ->
            val selected = WebChromeClient.FileChooserParams.parseResult(
                result.resultCode,
                result.data
            )
            pending.callback.onReceiveValue(selected)
            filePrompt = null
        }
    }

    val latestMediaPrompt by rememberUpdatedState(mediaPrompt)
    val latestLocationPrompt by rememberUpdatedState(locationPrompt)
    val latestFilePrompt by rememberUpdatedState(filePrompt)

    DisposableEffect(profile.id) {
        onDispose {
            latestMediaPrompt?.request?.deny()
            latestLocationPrompt?.let { prompt ->
                prompt.callback.invoke(prompt.origin, false, false)
            }
            latestFilePrompt?.callback?.onReceiveValue(null)
        }
    }

    fun navigate() {
        if (!controller.navigate(address)) {
            onError("Endereço inválido", "Informe um endereço HTTP ou HTTPS válido.")
        }
    }

    fun openExternal(url: String) {
        when (val result = externalNavigationHandler.open(url)) {
            ExternalNavigationResult.Opened -> Unit
            is ExternalNavigationResult.Blocked -> onError("Navegação bloqueada", result.reason)
            is ExternalNavigationResult.Failed -> onError(
                "Não foi possível abrir externamente",
                result.reason
            )
        }
    }

    fun showContextPreview(
        capture: RawPageCapture,
        metadata: ContextMetadata,
        document: ContextDocument
    ) {
        pendingRawCapture = capture
        pendingContextMetadata = metadata
        pendingContextDocument = document
        contextPreview = document.markdown
        contextWarnings = document.warnings
    }

    fun captureRawPage(metadata: ContextMetadata, extractionWarnings: List<String>) {
        controller.evaluateJavascript(RawPageCaptureScript.source) { result ->
            runCatching {
                val capture = RawPageCaptureParser.parse(
                    result.orEmpty(),
                    profile.id,
                    profile.providerKey
                )
                capture to contextEngine.composeRawCapture(capture, metadata, extractionWarnings)
            }.onSuccess { (capture, document) ->
                showContextPreview(capture, metadata, document)
            }.onFailure { error ->
                onError(
                    "Não foi possível gerar o contexto",
                    error.message ?: "A página não pôde ser capturada."
                )
            }
            isCapturingContext = false
        }
    }

    fun captureContext(metadata: ContextMetadata) {
        isCapturingContext = true
        if (profile.providerKey == "venice") {
            controller.evaluateJavascript(VeniceConversationExtractor.script) { result ->
                val extracted = runCatching {
                    val snapshot = VeniceConversationExtractionParser.parse(
                        result.orEmpty(),
                        profile.id,
                        profile.providerKey
                    )
                    val assessment = ConversationExtractionValidator().assess(snapshot)
                    snapshot to assessment
                }.getOrNull()

                if (extracted != null && extracted.second.isComplete) {
                    val snapshot = extracted.first.copy(
                        extractionWarnings = extracted.second.warnings
                    )
                    val document = contextEngine.compose(snapshot, metadata)
                    val capture = RawPageCapture(
                        boxId = snapshot.boxId,
                        providerKey = snapshot.providerKey,
                        pageTitle = snapshot.conversationTitle ?: profile.displayName,
                        pageUrl = snapshot.sourceUrl,
                        capturedAtEpochMillis = snapshot.capturedAtEpochMillis,
                        rawMarkdown = document.markdown
                    )
                    showContextPreview(capture, metadata, document)
                    isCapturingContext = false
                } else {
                    val warnings = extracted?.second?.warnings
                        ?: listOf("O extrator Venice não retornou uma estrutura legível.")
                    captureRawPage(metadata, warnings)
                }
            }
        } else {
            captureRawPage(metadata, emptyList())
        }
    }

    if (!isForeground) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Box suspensa", style = MaterialTheme.typography.titleLarge)
            Text("A sessão será retomada quando o aplicativo voltar ao primeiro plano.")
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text("Endereço") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go
                ),
                keyboardActions = KeyboardActions(onGo = { navigate() })
            )
            Button(onClick = { navigate() }) { Text("Ir") }
            TextButton(onClick = { showBoxSwitcher = true }) { Text("Boxes") }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = controller::goBack, enabled = browserState.canGoBack) {
                Text("Voltar")
            }
            TextButton(onClick = controller::goForward, enabled = browserState.canGoForward) {
                Text("Avançar")
            }
            TextButton(onClick = controller::reload) { Text("Atualizar") }
            TextButton(onClick = controller::stop, enabled = browserState.isLoading) {
                Text("Parar")
            }
            if (domProbeScript != null) {
                TextButton(onClick = {
                    controller.evaluateJavascript(domProbeScript) { result ->
                        if (result == null) {
                            domProbeResult = "A WebView não está disponível para inspeção."
                        } else {
                            scope.launch {
                                runCatching {
                                    val snapshot = VeniceDomProbeParser.parse(result, profile.providerKey)
                                    domFingerprintManager.compareAndStore(snapshot)
                                }.onSuccess { comparison ->
                                    val status = when {
                                        comparison.firstObservation -> "Primeira estrutura registrada."
                                        comparison.changed -> "A estrutura mudou desde a última inspeção. O extrator pode precisar de revisão."
                                        else -> "Estrutura compatível com a última inspeção registrada."
                                    }
                                    domProbeResult = "$result\\n\\n$ status\\nTest IDs: ${comparison.testIdCount} · Nós candidatos: ${comparison.candidateCount}"
                                }.onFailure { error ->
                                    onError("Falha ao comparar estrutura do site", error.message ?: "Não foi possível registrar a inspeção.")
                                    domProbeResult = result
                                }
                            }
                        }
                    }
                }) {
                    Text("Inspecionar DOM")
                }
            }
            TextButton(onClick = { showContextHistory = true }) {
                Text("Histórico")
            }
            TextButton(onClick = { showProjectReferences = true }) {
                Text("Referências")
            }
            TextButton(onClick = {
                importMarkdownLauncher.launch(arrayOf("text/markdown", "text/plain", "application/octet-stream"))
            }) {
                Text("Importar arquivo")
            }
            TextButton(onClick = { showImportTextDialog = true }) {
                Text("Importar texto")
            }
            TextButton(
                enabled = !isCapturingContext,
                onClick = {
                    scope.launch {
                        val projectName = contextHistory.firstOrNull()?.projectName ?: profile.displayName
                        initialContextMetadata = runCatching {
                            projectMemoryManager.load(projectName)?.toContextMetadata()
                        }.getOrNull()
                        showMetadataDialog = true
                    }
                }
            ) {
                Text(if (isCapturingContext) "Capturando…" else "Gerar Contexto .MD")
            }
            TextButton(
                onClick = { openExternal(browserState.currentUrl) },
                enabled = browserState.currentUrl.startsWith("http://") ||
                    browserState.currentUrl.startsWith("https://")
            ) {
                Text("Abrir externo")
            }
        }

        if (browserState.isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        browserState.lastError?.let { error ->
            MultboxErrorPanel(
                error = MultboxUiError(error.title, error.message),
                modifier = Modifier.fillMaxWidth()
            )
        }

        BoxWebViewHost(
            thirdPartyCookiesEnabled = appPreferences.thirdPartyCookiesEnabled,
            boxId = profile.id,
            profileGeneration = profile.profileGeneration,
            initialUrl = snapshot?.lastUrl?.takeIf(String::isNotBlank) ?: profile.startUrl,
            initialScrollX = snapshot?.scrollX ?: 0,
            initialScrollY = snapshot?.scrollY ?: 0,
            controller = controller,
            sessionManager = sessionManager,
            onMediaPermissionRequest = { request ->
                val resources = request.resources.toSet()
                val required = buildList {
                    if (PermissionRequest.RESOURCE_VIDEO_CAPTURE in resources) {
                        add(Manifest.permission.CAMERA)
                    }
                    if (PermissionRequest.RESOURCE_AUDIO_CAPTURE in resources) {
                        add(Manifest.permission.RECORD_AUDIO)
                    }
                }
                if (required.isEmpty()) request.deny()
                else mediaPrompt = PendingMediaPrompt(
                    request = request,
                    origin = request.origin.toString(),
                    androidPermissions = required
                )
            },
            onGeolocationRequest = { origin, callback ->
                locationPrompt = PendingLocationPrompt(origin, callback)
            },
            onFileChooserRequest = { callback, params ->
                runCatching { params.createIntent() }
                    .onSuccess { intent -> filePrompt = PendingFileChooser(callback, intent) }
                    .onFailure { error ->
                        callback.onReceiveValue(null)
                        onError(
                            "Seletor de arquivos indisponível",
                            error.message ?: "Não foi possível abrir os arquivos."
                        )
                    }
                true
            },
            onDownloadRequest = { request -> pendingWebDownload = request },
            onExternalNavigation = ::openExternal,
            onGoogleAuthDetected = { googleAuthUrl = it },
            onError = onError,
            modifier = Modifier.weight(1f)
        )
    }

    if (showBoxSwitcher) {
        AlertDialog(
            onDismissRequest = { showBoxSwitcher = false },
            title = { Text("Trocar de Box") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    availableBoxes.forEach { box ->
                        TextButton(
                            onClick = {
                                showBoxSwitcher = false
                                if (box.id != profile.id) onSwitchBox(box.id)
                            },
                            enabled = box.id != profile.id,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (box.id == profile.id) "${box.displayName} · atual"
                                else "${box.displayName} · ${box.providerKey}"
                            )
                        }
                    }
                    if (availableBoxes.isEmpty()) {
                        Text("Nenhuma outra Box foi encontrada.")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBoxSwitcher = false }) { Text("Fechar") }
            }
        )
    }

    pendingWebDownload?.let { pending ->
        val fileName = WebDownloadClient.suggestedFileName(pending)
        val sizeDescription = if (pending.contentLength > 0L) {
            "Tamanho informado: ${pending.contentLength / 1024L} KB"
        } else {
            "O tamanho do arquivo não foi informado pelo site."
        }
        AlertDialog(
            onDismissRequest = { pendingWebDownload = null },
            title = { Text("Salvar arquivo?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(fileName, style = MaterialTheme.typography.titleMedium)
                    Text(sizeDescription, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "O arquivo será baixado somente após sua confirmação. Cookies serão obtidos do perfil desta Box para cada endereço HTTPS de redirecionamento.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    downloadAwaitingDestination = pending
                    pendingWebDownload = null
                    webDownloadLauncher.launch(fileName)
                }) { Text("Escolher destino") }
            },
            dismissButton = {
                TextButton(onClick = { pendingWebDownload = null }) { Text("Cancelar") }
            }
        )
    }

    mediaPrompt?.let { pending ->
        AlertDialog(
            onDismissRequest = {
                pending.request.deny()
                mediaPrompt = null
            },
            title = { Text("Permissão do site") },
            text = {
                Text("${pending.origin} solicitou acesso à câmera e/ou ao microfone. Você permite?")
            },
            confirmButton = {
                Button(onClick = {
                    mediaPermissionLauncher.launch(pending.androidPermissions.toTypedArray())
                }) { Text("Permitir") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pending.request.deny()
                    mediaPrompt = null
                }) { Text("Negar") }
            }
        )
    }

    locationPrompt?.let { pending ->
        AlertDialog(
            onDismissRequest = {
                pending.callback.invoke(pending.origin, false, false)
                locationPrompt = null
            },
            title = { Text("Compartilhar localização?") },
            text = {
                Text("${pending.origin} solicitou acesso à localização deste dispositivo.")
            },
            confirmButton = {
                Button(onClick = {
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        )
                    )
                }) { Text("Permitir") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pending.callback.invoke(pending.origin, false, false)
                    locationPrompt = null
                }) { Text("Negar") }
            }
        )
    }

    filePrompt?.let { pending ->
        AlertDialog(
            onDismissRequest = {
                pending.callback.onReceiveValue(null)
                filePrompt = null
            },
            title = { Text("Selecionar arquivo") },
            text = { Text("O site solicitou que você escolha um arquivo no dispositivo.") },
            confirmButton = {
                Button(onClick = { fileChooserLauncher.launch(pending.intent) }) {
                    Text("Abrir seletor")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pending.callback.onReceiveValue(null)
                    filePrompt = null
                }) { Text("Cancelar") }
            }
        )
    }

    expiryHintUrl?.let { hintUrl ->
        AlertDialog(
            onDismissRequest = { dismissedExpiryUrl = hintUrl; expiryHintUrl = null },
            title = { Text("A sessão pode ter expirado") },
            text = { Text("Você marcou esta conta como conectada, mas a página atual parece ser de login. Deseja marcar a sessão como expirada? Nada é apagado; você pode alterar o estado depois no painel da Box.") },
            confirmButton = {
                TextButton(onClick = {
                    expiryHintUrl = null
                    dismissedExpiryUrl = hintUrl
                    scope.launch {
                        runCatching {
                            identityManager.setSessionStatus(profile.id, profile.providerKey, AccountSessionStatus.EXPIRED)
                        }.onFailure { onError("Não foi possível atualizar a sessão", it.message ?: "Erro desconhecido.") }
                    }
                }) { Text("Marcar como expirada") }
            },
            dismissButton = {
                TextButton(onClick = { dismissedExpiryUrl = hintUrl; expiryHintUrl = null }) { Text("Manter conectada") }
            }
        )
    }

    googleAuthUrl?.let { authUrl ->
        AlertDialog(
            onDismissRequest = { googleAuthUrl = null },
            title = { Text("Autenticação Google") },
            text = { Text(GoogleSignInCompatibility.USER_GUIDANCE) },
            confirmButton = {
                TextButton(onClick = { googleAuthUrl = null }) {
                    Text("Continuar na Box")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    openExternal(authUrl)
                    googleAuthUrl = null
                }) {
                    Text("Abrir externamente")
                }
            }
        )
    }

    if (showMetadataDialog) {
        ContextMetadataDialog(
            projectName = activeProjectName,
            initialMetadata = initialContextMetadata,
            onDismiss = { showMetadataDialog = false },
            onGenerate = { metadata ->
                showMetadataDialog = false
                activeProjectName = metadata.projectName
                scope.launch {
                    runCatching { projectMemoryManager.save(metadata) }
                        .onFailure { error -> onError("Não foi possível salvar a memória do projeto", error.message ?: "Erro desconhecido.") }
                    captureContext(metadata)
                }
            }
        )
    }

    if (showImportTextDialog) {
        ImportContextTextDialog(
            onDismiss = { showImportTextDialog = false },
            onPreview = { markdown ->
                importTitle = "Texto importado.md"
                importSource = "manual://paste"
                importPreview = markdown
                showImportTextDialog = false
            }
        )
    }

    importPreview?.let { markdown ->
        ImportContextPreviewDialog(
            title = importTitle,
            markdown = markdown,
            defaultProjectName = activeProjectName,
            onDismiss = { importPreview = null },
            onConfirm = { projectName ->
                activeProjectName = projectName
                scope.launch {
                    runCatching {
                        val saved = contextVersionManager.saveImported(
                            boxId = profile.id,
                            providerKey = profile.providerKey,
                            projectName = projectName,
                            title = importTitle,
                            sourceUrl = importSource,
                            markdown = markdown
                        )
                        projectMemoryManager.restoreFromMarkdown(markdown, projectName)
                        projectMemoryManager.addReferences(projectName, markdown)
                        saved
                    }.onSuccess { saved ->
                        Toast.makeText(
                            context,
                            "Contexto importado · versão ${saved.version}.",
                            Toast.LENGTH_SHORT
                        ).show()
                        importPreview = null
                    }.onFailure { error ->
                        onError("Não foi possível importar o contexto", error.message ?: "Erro desconhecido.")
                    }
                }
            }
        )
    }

    if (showProjectReferences) {
        ProjectReferencesDialog(
            references = projectReferences,
            onOpen = ::openExternal,
            onDelete = { id ->
                scope.launch {
                    runCatching { projectMemoryManager.deleteReference(id) }
                        .onFailure { error -> onError("Não foi possível remover a referência", error.message ?: "Erro desconhecido.") }
                }
            },
            onDismiss = { showProjectReferences = false }
        )
    }

    if (showContextHistory) {
        ContextHistoryDialog(
            documents = contextHistory,
            onOpen = { document ->
                pendingRawCapture = null
                pendingContextMetadata = null
                pendingContextDocument = null
                contextWarnings = emptyList()
                contextPreview = document.markdown
                showContextHistory = false
            },
            onDismiss = { showContextHistory = false }
        )
    }

    contextPreview?.let { markdown ->
        AlertDialog(
            onDismissRequest = { contextPreview = null; isEditingContext = false },
            title = { Text(if (isEditingContext) "Editar contexto Markdown" else "Prévia do contexto Markdown") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    contextWarnings.forEach { warning ->
                        Text(
                            "Aviso: $warning",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (isEditingContext) {
                        OutlinedTextField(
                            value = contextEditDraft,
                            onValueChange = { if (it.length <= MAX_IMPORT_CHARACTERS) contextEditDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Markdown") }
                        )
                        Text(
                            "Suas edições valem para copiar, exportar, compartilhar e salvar. A captura original não é alterada.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        SelectionContainer {
                            Text(markdown, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                if (isEditingContext) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            enabled = contextEditDraft.isNotBlank(),
                            onClick = {
                                val edited = contextEditDraft
                                pendingContextDocument = pendingContextDocument?.copy(markdown = edited)
                                contextPreview = edited
                                isEditingContext = false
                            }
                        ) { Text("Aplicar edição") }
                        TextButton(onClick = { isEditingContext = false }) { Text("Descartar edição") }
                    }
                } else Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = {
                            contextEditDraft = markdown
                            isEditingContext = true
                        }) { Text("Editar") }
                        TextButton(onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Contexto Multbox", markdown))
                            Toast.makeText(context, "Markdown copiado.", Toast.LENGTH_SHORT).show()
                        }) { Text("Copiar") }
                        TextButton(onClick = {
                            pendingExportMarkdown = markdown
                            val fileName = profile.displayName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "multbox-context" }
                            exportMarkdownLauncher.launch("$fileName.md")
                        }) { Text("Exportar .MD") }
                        TextButton(onClick = {
                            val fileName = profile.displayName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "multbox-context" }
                            runCatching { ContextFileShareManager.share(context, markdown, fileName) }
                                .onFailure { error -> onError("Não foi possível compartilhar", error.message ?: "Erro desconhecido.") }
                        }) { Text("Compartilhar") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (pendingRawCapture != null && pendingContextMetadata != null && pendingContextDocument != null) {
                            TextButton(onClick = {
                                val capture = pendingRawCapture
                                val metadata = pendingContextMetadata
                                val document = pendingContextDocument
                                if (capture != null && metadata != null && document != null) {
                                    scope.launch {
                                        runCatching {
                                            contextVersionManager.save(capture, metadata, document)
                                        }.onSuccess { saved ->
                                            runCatching {
                                                projectMemoryManager.addReferences(metadata.projectName, document.markdown)
                                            }
                                            Toast.makeText(
                                                context,
                                                "Contexto salvo · versão ${saved.version}.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            pendingRawCapture = null
                                            pendingContextMetadata = null
                                            pendingContextDocument = null
                                        }.onFailure { error ->
                                            onError(
                                                "Não foi possível salvar o contexto",
                                                error.message ?: "Erro desconhecido."
                                            )
                                        }
                                    }
                                }
                            }) {
                                Text("Salvar no Box")
                            }
                        }
                        TextButton(onClick = { contextPreview = null }) { Text("Fechar") }
                    }
                }
            }
        )
    }

    domProbeResult?.let { result ->
        AlertDialog(
            onDismissRequest = { domProbeResult = null },
            title = { Text("Estrutura da página") },
            text = {
                Text(result, style = MaterialTheme.typography.bodySmall)
            },
            confirmButton = {
                TextButton(onClick = { domProbeResult = null }) { Text("Fechar") }
            }
        )
    }
}
