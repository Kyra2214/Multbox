package com.kyra2214.multbox

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kyra2214.multbox.core.error.AppErrorController
import com.kyra2214.multbox.core.box.usecase.SelectedBoxStore
import com.kyra2214.multbox.core.box.lifecycle.BoxLifecycleManager
import com.kyra2214.multbox.core.box.lifecycle.BoxResourceManager
import com.kyra2214.multbox.core.session.SessionManager
import com.kyra2214.multbox.data.database.DatabaseProvider
import com.kyra2214.multbox.data.database.DatabaseHealthMonitor
import com.kyra2214.multbox.data.database.DatabaseHealthResult
import com.kyra2214.multbox.data.repository.RoomBoxRepository
import com.kyra2214.multbox.data.repository.RoomSessionRepository
import com.kyra2214.multbox.data.repository.RoomAccountAssociationRepository
import com.kyra2214.multbox.data.repository.RoomContextRepository
import com.kyra2214.multbox.core.identity.IdentityManager
import com.kyra2214.multbox.core.context.ContextVersionManager
import com.kyra2214.multbox.core.provider.ProviderRegistry
import com.kyra2214.multbox.platform.webview.WebViewProfileDataCleaner
import com.kyra2214.multbox.ui.browser.BoxBrowserScreen
import com.kyra2214.multbox.ui.dashboard.BoxDashboardScreen
import com.kyra2214.multbox.ui.theme.MultboxTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MultboxTheme {
                MultboxNavigation()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MultboxNavigation() {
    val navController = rememberNavController()
    val errorController = remember { AppErrorController() }
    val currentError by errorController.currentError.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val repository = remember(context) {
        RoomBoxRepository(DatabaseProvider.get(context).boxDao())
    }
    val database = remember(context) { DatabaseProvider.get(context) }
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
    val identityManager = remember(accountRepository) {
        IdentityManager(accountRepository)
    }
    val providerRegistry = remember { ProviderRegistry() }
    val compositionScope = rememberCoroutineScope()
    val sessionManager = remember(sessionRepository, compositionScope) {
        SessionManager(sessionRepository, compositionScope)
    }
    val resourceManager = remember { BoxResourceManager(maxActiveBoxes = 1) }
    val lifecycleManager = remember(repository, resourceManager, compositionScope) {
        BoxLifecycleManager(repository, resourceManager, compositionScope)
    }
    val profileDataCleaner = remember { WebViewProfileDataCleaner() }
    val selectedBoxStore = remember(repository, sessionRepository) {
        SelectedBoxStore(repository, sessionRepository)
    }
    val databaseHealthMonitor = remember(database) { DatabaseHealthMonitor(database) }
    var databaseHealth by remember { mutableStateOf<DatabaseHealthResult?>(null) }

    LaunchedEffect(databaseHealthMonitor) {
        val health = databaseHealthMonitor.inspect()
        databaseHealth = health
        if (health == DatabaseHealthResult.Healthy) {
            lifecycleManager.recoverAfterProcessRestart()
            runCatching { selectedBoxStore.restore() }
                .onFailure { error ->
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
            TopAppBar(title = { Text("Multbox") })
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        }
    ) { contentPadding ->
        when (val health = databaseHealth) {
            null -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            DatabaseHealthResult.Healthy -> 
            is DatabaseHealthResult.Corrupted -> Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Banco de dados precisa de recuperação", style = MaterialTheme.typography.titleLarge)
                Text("O Multbox detectou uma inconsistência no SQLite. Nenhum dado foi apagado. Preserve os dados do aplicativo e não limpe o armazenamento enquanto a recuperação não for definida.")
                Text("Detalhe: ${health.detail}", color = MaterialTheme.colorScheme.error)
            }
            is DatabaseHealthResult.Unavailable -> Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Banco de dados indisponível", style = MaterialTheme.typography.titleLarge)
                Text("O Multbox não conseguiu abrir ou verificar o banco. Nenhum reset automático foi executado.")
                Text(health.reason, color = MaterialTheme.colorScheme.error)
            }
        }om.kyra2214.multbox

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kyra2214.multbox.core.error.AppErrorController
import com.kyra2214.multbox.core.box.usecase.SelectedBoxStore
import com.kyra2214.multbox.core.box.lifecycle.BoxLifecycleManager
import com.kyra2214.multbox.core.box.lifecycle.BoxResourceManager
import com.kyra2214.multbox.core.session.SessionManager
import com.kyra2214.multbox.data.database.DatabaseProvider
import com.kyra2214.multbox.data.database.DatabaseHealthMonitor
import com.kyra2214.multbox.data.database.DatabaseHealthResult
import com.kyra2214.multbox.data.repository.RoomBoxRepository
import com.kyra2214.multbox.data.repository.RoomSessionRepository
import com.kyra2214.multbox.data.repository.RoomAccountAssociationRepository
import com.kyra2214.multbox.data.repository.RoomContextRepository
import com.kyra2214.multbox.core.identity.IdentityManager
import com.kyra2214.multbox.core.context.ContextVersionManager
import com.kyra2214.multbox.core.provider.ProviderRegistry
import com.kyra2214.multbox.platform.webview.WebViewProfileDataCleaner
import com.kyra2214.multbox.ui.browser.BoxBrowserScreen
import com.kyra2214.multbox.ui.dashboard.BoxDashboardScreen
import com.kyra2214.multbox.ui.theme.MultboxTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MultboxTheme {
                MultboxNavigation()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MultboxNavigation() {
    val navController = rememberNavController()
    val errorController = remember { AppErrorController() }
    val currentError by errorController.currentError.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val repository = remember(context) {
        RoomBoxRepository(DatabaseProvider.get(context).boxDao())
    }
    val database = remember(context) { DatabaseProvider.get(context) }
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
    val identityManager = remember(accountRepository) {
        IdentityManager(accountRepository)
    }
    val providerRegistry = remember { ProviderRegistry() }
    val compositionScope = rememberCoroutineScope()
    val sessionManager = remember(sessionRepository, compositionScope) {
        SessionManager(sessionRepository, compositionScope)
    }
    val resourceManager = remember { BoxResourceManager(maxActiveBoxes = 1) }
    val lifecycleManager = remember(repository, resourceManager, compositionScope) {
        BoxLifecycleManager(repository, resourceManager, compositionScope)
    }
    val profileDataCleaner = remember { WebViewProfileDataCleaner() }
    val selectedBoxStore = remember(repository, sessionRepository) {
        SelectedBoxStore(repository, sessionRepository)
    }
    val databaseHealthMonitor = remember(database) { DatabaseHealthMonitor(database) }
    var databaseHealth by remember { mutableStateOf<DatabaseHealthResult?>(null) }

    LaunchedEffect(databaseHealthMonitor) {
        val health = databaseHealthMonitor.inspect()
        databaseHealth = health
        if (health == DatabaseHealthResult.Healthy) {
            lifecycleManager.recoverAfterProcessRestart()
            runCatching { selectedBoxStore.restore() }
                .onFailure { error ->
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
            TopAppBar(title = { Text("Multbox") })
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        }
    ) { contentPadding ->
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = androidx.compose.ui.Modifier.padding(contentPadding)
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
                    onError = errorController::report,
                    onOpen = { boxId -> navController.navigate("box/$boxId") }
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
                    onError = errorController::report
                )
            }
        }
    }
}
