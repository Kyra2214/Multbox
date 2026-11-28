package com.kyra2214.multbox

import android.app.Activity
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kyra2214.multbox.core.box.lifecycle.BoxLifecycleManager
import com.kyra2214.multbox.core.box.lifecycle.BoxResourceManager
import com.kyra2214.multbox.core.box.usecase.SelectedBoxStore
import com.kyra2214.multbox.core.context.ContextVersionManager
import com.kyra2214.multbox.core.context.ProjectMemoryManager
import com.kyra2214.multbox.core.error.AppErrorController
import com.kyra2214.multbox.core.identity.IdentityManager
import com.kyra2214.multbox.core.provider.ProviderRegistry
import com.kyra2214.multbox.core.settings.PreferencesStore
import com.kyra2214.multbox.core.settings.SharedPreferencesPreferencesStore
import com.kyra2214.multbox.core.provider.DomFingerprintManager
import com.kyra2214.multbox.core.session.SessionManager
import com.kyra2214.multbox.data.database.DatabaseHealthMonitor
import com.kyra2214.multbox.data.database.DatabaseHealthResult
import com.kyra2214.multbox.data.database.DatabaseProvider
import com.kyra2214.multbox.data.database.DatabaseRecoveryArchive
import com.kyra2214.multbox.data.database.DatabaseRestoreManager
import com.kyra2214.multbox.data.database.DatabaseRestoreResult
import com.kyra2214.multbox.data.repository.RoomAccountAssociationRepository
import com.kyra2214.multbox.data.repository.RoomBoxRepository
import com.kyra2214.multbox.data.repository.RoomContextRepository
import com.kyra2214.multbox.data.repository.RoomProjectMemoryRepository
import com.kyra2214.multbox.data.repository.RoomDomFingerprintRepository
import com.kyra2214.multbox.data.repository.RoomLocalDataSummaryReader
import com.kyra2214.multbox.data.repository.RoomSessionRepository
import com.kyra2214.multbox.core.isolation.SharedPreferencesWorkerSlotStore
import com.kyra2214.multbox.core.isolation.WorkerSlotAllocator
import com.kyra2214.multbox.platform.processes.IsolatedBoxLauncher
import com.kyra2214.multbox.platform.processes.IsolatedLaunchResult
import com.kyra2214.multbox.platform.processes.IsolatedSlotDataCleaner
import com.kyra2214.multbox.platform.webview.WebViewProfileDataCleaner
import com.kyra2214.multbox.platform.webview.WebViewProfileCapabilityReader
import com.kyra2214.multbox.ui.browser.BoxBrowserScreen
import com.kyra2214.multbox.ui.dashboard.BoxDashboardScreen
import com.kyra2214.multbox.ui.gecko.GeckoTestScreen
import com.kyra2214.multbox.ui.logs.LogScreen
import com.kyra2214.multbox.ui.settings.SettingsScreen
import com.kyra2214.multbox.ui.theme.MultboxTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val preferencesStore by lazy { SharedPreferencesPreferencesStore(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val preferences by preferencesStore.preferences.collectAsState()
            MultboxTheme(themeMode = preferences.themeMode) {
                MultboxNavigation(preferencesStore)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MultboxNavigation(preferencesStore: PreferencesStore) {
    val navController = rememberNavController()
    val errorController = remember { AppErrorController() }
    val currentError by errorController.currentError.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val compositionScope = rememberCoroutineScope()
    val database = remember(context) { DatabaseProvider.get(context) }
    val repository = remember(database) { RoomBoxRepository(database.boxDao()) }
    val sessionRepository = remember(database) {
        RoomSessionRepository(database.sessionDao(), database.appStateDao())
    }
    val accountRepository = remember(database) {
        RoomAccountAssociationRepository(database.accountAssociationDao())
    }
    val contextRepository = remember(database) {
        RoomContextRepository(database.contextDocumentDao())
    }
    val contextVersionManager = remember(contextRepository) {
        ContextVersionManager(contextRepository)
    }
    val projectMemoryRepository = remember(database) {
        RoomProjectMemoryRepository(database.projectMemoryDao())
    }
    val projectMemoryManager = remember(projectMemoryRepository) {
        ProjectMemoryManager(projectMemoryRepository)
    }
    val domFingerprintRepository = remember(database) {
        RoomDomFingerprintRepository(database.domFingerprintDao())
    }
    val domFingerprintManager = remember(domFingerprintRepository) {
        DomFingerprintManager(domFingerprintRepository)
    }
    val identityManager = remember(accountRepository) {
        IdentityManager(accountRepository)
    }
    val providerRegistry = remember { ProviderRegistry() }
    val sessionManager = remember(sessionRepository, compositionScope) {
        SessionManager(sessionRepository, compositionScope)
    }
    val resourceManager = remember { BoxResourceManager(initialMaxActiveBoxes = 1) }
    val lifecycleManager = remember(repository, resourceManager, compositionScope) {
        BoxLifecycleManager(repository, resourceManager, compositionScope)
    }
    val profileCapabilities = remember { WebViewProfileCapabilityReader.inspect() }
    val workerSlotAllocator = remember(context) {
        WorkerSlotAllocator(SharedPreferencesWorkerSlotStore(context))
    }
    val isolatedSlotCleaner = remember(context, workerSlotAllocator) {
        IsolatedSlotDataCleaner(context, workerSlotAllocator)
    }
    val isolatedBoxLauncher = remember(workerSlotAllocator) { IsolatedBoxLauncher(workerSlotAllocator) }
    // Without MULTI_PROFILE, Boxes live in isolated worker processes and their data is wiped per slot.
    val profileDataCleaner = remember(profileCapabilities, isolatedSlotCleaner) {
        if (profileCapabilities.multiProfileSupported) WebViewProfileDataCleaner() else isolatedSlotCleaner
    }
    val selectedBoxStore = remember(repository, sessionRepository) {
        SelectedBoxStore(repository, sessionRepository)
    }
    val databaseHealthMonitor = remember(database) { DatabaseHealthMonitor(database) }
    var databaseHealth by remember { mutableStateOf<DatabaseHealthResult?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val recoveryExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            runCatching {
                DatabaseProvider.closeAndReset()
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    DatabaseRecoveryArchive.export(context, output)
                } ?: error("Não foi possível abrir o destino do arquivo de recuperação.")
            }.onSuccess {
                Toast.makeText(context, "Arquivo de diagnóstico exportado.", Toast.LENGTH_LONG).show()
            }.onFailure { error ->
                errorController.report(
                    "Falha ao exportar diagnóstico",
                    error.message ?: "O arquivo do banco não pôde ser copiado."
                )
            }
        }
    }

    val recoveryImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> pendingRestoreUri = uri }

    fun recheckDatabase() {
        compositionScope.launch {
            val health = try {
                DatabaseHealthMonitor(DatabaseProvider.get(context)).inspect()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                DatabaseHealthResult.Unavailable(
                    error.message ?: "Não foi possível reabrir o banco."
                )
            }
            databaseHealth = health
            if (health == DatabaseHealthResult.Healthy) {
                Toast.makeText(context, "Banco íntegro. Reabrindo o Multbox.", Toast.LENGTH_SHORT).show()
                (context as? Activity)?.recreate()
            } else {
                val detail = when (health) {
                    is DatabaseHealthResult.Corrupted -> health.detail
                    is DatabaseHealthResult.Unavailable -> health.reason
                    DatabaseHealthResult.Healthy -> ""
                }
                errorController.report("Banco ainda indisponível", detail)
            }
        }
    }

    LaunchedEffect(databaseHealthMonitor) {
        val health = databaseHealthMonitor.inspect()
        databaseHealth = health
        if (health == DatabaseHealthResult.Healthy) {
            lifecycleManager.recoverAfterProcessRestart()
            try {
                selectedBoxStore.restore()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                errorController.report(
                    "Não foi possível restaurar a Box selecionada",
                    error.message ?: "O estado salvo não pôde ser recuperado."
                )
            }
        } else {
            val detail = when (health) {
                is DatabaseHealthResult.Corrupted -> health.detail
                is DatabaseHealthResult.Unavailable -> health.reason
                DatabaseHealthResult.Healthy -> ""
            }
            errorController.report(
                "Banco de dados indisponível",
                "Nenhum dado foi apagado automaticamente. Detalhe: $detail"
            )
        }
    }

    LaunchedEffect(currentError?.id) {
        currentError?.let { error ->
            snackbarHostState.showSnackbar("${error.title}: ${error.message}")
            errorController.clear(error.id)
        }
    }

    Scaffold(
        topBar = {
            val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
            TopAppBar(
                title = { Text("Multbox") },
                actions = {
                    if (databaseHealth == DatabaseHealthResult.Healthy && currentRoute != "logs") {
                        TextButton(onClick = { navController.navigate("logs") }) {
                            Text("Logs")
                        }
                    }
                    if (databaseHealth == DatabaseHealthResult.Healthy && currentRoute != "settings") {
                        TextButton(onClick = { navController.navigate("settings") }) {
                            Text("Configurações")
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { contentPadding ->
        when (val health = databaseHealth) {
            null -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }

            DatabaseHealthResult.Healthy -> NavHost(
                navController = navController,
                startDestination = "dashboard",
                modifier = Modifier.padding(contentPadding)
            ) {
                composable("dashboard") {
                    BoxDashboardScreen(
                        repository = repository,
                        profileDataCleaner = profileDataCleaner,
                        selectedBoxStore = selectedBoxStore,
                        sessionRepository = sessionRepository,
                        accountRepository = accountRepository,
                        identityManager = identityManager,
                        providerRegistry = providerRegistry,
                        profileCapabilities = profileCapabilities,
                        onError = errorController::report,
                        onOpen = { boxId -> navController.navigate("box/$boxId") },
                        onOpenIsolated = { box ->
                            compositionScope.launch {
                            val snapshot = runCatching { sessionRepository.getSnapshot(box.id) }.getOrNull()
                                ?.takeIf { com.kyra2214.multbox.core.isolation.IsolatedSnapshotValidator.isSafeHttpsUrl(it.lastUrl) }
                            val url = snapshot?.lastUrl ?: box.startUrl ?: providerRegistry.get(box.providerKey)?.startUrl
                            if (url == null) {
                                errorController.report("Box sem endereço inicial", "Defina um site inicial para abrir esta Box.")
                            } else {
                                when (val result = isolatedBoxLauncher.launch(
                                    context, box.id, url, box.providerKey, box.displayName,
                                    snapshot?.scrollX ?: 0, snapshot?.scrollY ?: 0,
                                    preferencesStore.preferences.value.thirdPartyCookiesEnabled
                                )) {
                                    is IsolatedLaunchResult.Launched -> Unit
                                    IsolatedLaunchResult.PoolExhausted -> errorController.report(
                                        "Limite de Boxes isoladas atingido",
                                        "O modo por processo suporta até 4 Boxes. Exclua uma Box ou atualize o Android System WebView."
                                    )
                                    is IsolatedLaunchResult.Rejected -> errorController.report(
                                        "Não foi possível abrir a Box isolada", result.reason
                                    )
                                }
                            }
                            }
                        },
                        onBoxDeleted = { boxId ->
                            if (!profileCapabilities.multiProfileSupported && !isolatedSlotCleaner.releaseSlot(boxId)) {
                                errorController.report(
                                    "Slot isolado não liberado",
                                    "Os dados do slot não puderam ser apagados; ele permanece reservado e não será reutilizado."
                                )
                            }
                        }
                    )
                }
                composable("gecko") {
                    GeckoTestScreen(onBack = { navController.popBackStack() })
                }
                composable("logs") {
                    LogScreen(onBack = { navController.popBackStack() })
                }
                composable("settings") {
                    SettingsScreen(
                        preferencesStore = preferencesStore,
                        summaryReader = remember(database) { RoomLocalDataSummaryReader(database) },
                        profileCapabilities = profileCapabilities,
                        onBack = { navController.popBackStack() },
                        onError = errorController::report,
                        onOpenEngineTest = { navController.navigate("gecko") }
                    )
                }
                composable(
                    route = "box/{boxId}",
                    arguments = listOf(navArgument("boxId") { type = NavType.StringType })
                ) { entry ->
                    val boxId = entry.arguments?.getString("boxId").orEmpty()
                    BoxBrowserScreen(
                        boxId = boxId,
                        repository = repository,
                        sessionManager = sessionManager,
                        lifecycleManager = lifecycleManager,
                        providerRegistry = providerRegistry,
                        contextVersionManager = contextVersionManager,
                        contextRepository = contextRepository,
                        projectMemoryManager = projectMemoryManager,
                        domFingerprintManager = domFingerprintManager,
                        identityManager = identityManager,
                        preferencesStore = preferencesStore,
                        onError = errorController::report,
                        onSwitchBox = { targetBoxId ->
                            navController.navigate("box/$targetBoxId") {
                                popUpTo("dashboard")
                                launchSingleTop = true
                            }
                        }
                    )
                }
            }

            is DatabaseHealthResult.Corrupted -> Column(
                modifier = Modifier.fillMaxSize().padding(contentPadding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Banco de dados precisa de recuperação", style = MaterialTheme.typography.titleLarge)
                Text("O Multbox detectou uma inconsistência no SQLite. Nenhum dado foi apagado. Preserve os dados do aplicativo e não limpe o armazenamento enquanto a recuperação não for definida.")
                Text(health.detail, color = MaterialTheme.colorScheme.error)
                Button(onClick = { recoveryExportLauncher.launch("multbox-recovery.zip") }) {
                    Text("Exportar diagnóstico do banco")
                }
                Button(onClick = {
                    recoveryImportLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                }) { Text("Restaurar backup .zip") }
                Button(onClick = ::recheckDatabase) { Text("Verificar novamente") }
            }

            is DatabaseHealthResult.Unavailable -> Column(
                modifier = Modifier.fillMaxSize().padding(contentPadding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Banco de dados indisponível", style = MaterialTheme.typography.titleLarge)
                Text("O Multbox não conseguiu abrir ou verificar o banco. Nenhum reset automático foi executado.")
                Text(health.reason, color = MaterialTheme.colorScheme.error)
                Button(onClick = { recoveryExportLauncher.launch("multbox-recovery.zip") }) {
                    Text("Exportar diagnóstico do banco")
                }
                Button(onClick = {
                    recoveryImportLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                }) { Text("Restaurar backup .zip") }
                Button(onClick = ::recheckDatabase) { Text("Verificar novamente") }
            }
        }
    }

    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text("Restaurar banco de dados?") },
            text = {
                Text("O arquivo será validado antes da troca. O banco atual será copiado para uma pasta de recuperação e preservado; se a validação falhar, o banco anterior será restaurado. Continue apenas com um backup confiável do Multbox.")
            },
            confirmButton = {
                Button(onClick = {
                    compositionScope.launch {
                        try {
                            val result = context.contentResolver.openInputStream(uri)?.use { input ->
                                DatabaseRestoreManager.restore(context, input)
                            } ?: DatabaseRestoreResult.Failed("Não foi possível abrir o arquivo selecionado.")

                            when (result) {
                                is DatabaseRestoreResult.Restored -> {
                                    pendingRestoreUri = null
                                    Toast.makeText(
                                        context,
                                        "Banco restaurado. Reiniciando o Multbox.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    (context as? Activity)?.recreate()
                                }
                                is DatabaseRestoreResult.Failed -> {
                                    pendingRestoreUri = null
                                    errorController.report("Restauração não concluída", result.reason)
                                }
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            pendingRestoreUri = null
                            errorController.report(
                                "Falha ao restaurar o banco",
                                error.message ?: "Erro desconhecido."
                            )
                        }
                    }
                }) { Text("Restaurar") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) { Text("Cancelar") }
            }
        )
    }
}
