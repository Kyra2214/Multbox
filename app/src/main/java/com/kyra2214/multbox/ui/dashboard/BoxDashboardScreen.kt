package com.kyra2214.multbox.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kyra2214.multbox.core.box.BoxProfileDataCleaner
import com.kyra2214.multbox.core.box.model.BoxProfile
import com.kyra2214.multbox.core.box.repository.BoxRepository
import com.kyra2214.multbox.core.session.SessionRepository
import com.kyra2214.multbox.core.identity.IdentityManager
import com.kyra2214.multbox.core.identity.AccountSessionStatus
import com.kyra2214.multbox.core.identity.AccountAssociationRepository
import com.kyra2214.multbox.core.identity.DisconnectAccountResult
import com.kyra2214.multbox.core.identity.DisconnectAccountUseCase
import com.kyra2214.multbox.core.provider.ProviderRegistry
import com.kyra2214.multbox.platform.webview.WebViewProfileCapabilities
import com.kyra2214.multbox.core.box.usecase.CreateBoxUseCase
import com.kyra2214.multbox.core.box.usecase.CloneBoxUseCase
import com.kyra2214.multbox.core.box.usecase.DeleteBoxResult
import com.kyra2214.multbox.core.box.usecase.DeleteBoxUseCase
import com.kyra2214.multbox.core.box.usecase.RenameBoxUseCase
import com.kyra2214.multbox.core.box.usecase.ResetBoxStorageResult
import com.kyra2214.multbox.core.box.usecase.ResetBoxStorageUseCase
import com.kyra2214.multbox.core.box.usecase.SelectBoxUseCase
import com.kyra2214.multbox.core.box.usecase.SelectedBoxStore
import kotlinx.coroutines.launch

@Composable
fun BoxDashboardScreen(
    repository: BoxRepository,
    profileDataCleaner: BoxProfileDataCleaner,
    selectedBoxStore: SelectedBoxStore,
    sessionRepository: SessionRepository,
    accountRepository: AccountAssociationRepository,
    identityManager: IdentityManager,
    providerRegistry: ProviderRegistry,
    profileCapabilities: WebViewProfileCapabilities,
    onError: (String, String) -> Unit,
    onOpen: (String) -> Unit,
    onOpenIsolated: (BoxProfile) -> Unit,
    onBoxDeleted: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val profilesFlow = remember(repository) { repository.observeAll() }
    val profiles by profilesFlow.collectAsState(initial = emptyList())
    val selectedBoxId by selectedBoxStore.selectedBoxId.collectAsState()
    val scope = rememberCoroutineScope()

    val createBox = remember(repository, providerRegistry) { CreateBoxUseCase(repository, providerRegistry) }
    val renameBox = remember(repository) { RenameBoxUseCase(repository) }
    val cloneBox = remember(repository) { CloneBoxUseCase(repository) }
    val resetBoxStorage = remember(repository, profileDataCleaner, sessionRepository, accountRepository) {
        ResetBoxStorageUseCase(repository, profileDataCleaner, sessionRepository, accountRepository)
    }
    val selectBox = remember(repository, selectedBoxStore) {
        SelectBoxUseCase(selectedBoxStore)
    }
    val deleteBox = remember(repository, profileDataCleaner, sessionRepository, accountRepository, onBoxDeleted) {
        DeleteBoxUseCase(repository, profileDataCleaner, sessionRepository, accountRepository, onBoxDeleted)
    }
    val disconnectAccount = remember(repository, accountRepository, sessionRepository, profileDataCleaner) {
        DisconnectAccountUseCase(repository, accountRepository, sessionRepository, profileDataCleaner)
    }

    var showCreateDialog by remember { mutableStateOf(false) }
    var createName by remember { mutableStateOf("") }
    var createProviderKey by remember { mutableStateOf(ProviderRegistry.DEFAULT_PROVIDER_KEY) }
    var providerMenuExpanded by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<BoxProfile?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<BoxProfile?>(null) }
    var resetTarget by remember { mutableStateOf<BoxProfile?>(null) }
    var accountTarget by remember { mutableStateOf<BoxProfile?>(null) }
    var disconnectTarget by remember { mutableStateOf<BoxProfile?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
        if (!profileCapabilities.multiProfileSupported) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Modo isolado por processo", style = MaterialTheme.typography.titleMedium)
                    Text("O provedor Android System WebView instalado não oferece perfis múltiplos. As Boxes abrem em processos dedicados (até 4 Boxes), sem compartilhar cookies. Downloads, permissões e captura de contexto funcionam dentro de cada Box; regras e decisões do projeto só podem ser editadas no modo completo.", style = MaterialTheme.typography.bodySmall)
                    Text("Provedor: ${profileCapabilities.providerPackage ?: "desconhecido"} · versão: ${profileCapabilities.providerVersion ?: "desconhecida"}", style = MaterialTheme.typography.bodySmall)
                    Text("Atualizar o Android System WebView habilita o modo completo.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (profiles.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Suas Boxes", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Nenhuma Box cadastrada ainda. Crie uma sessão para começar.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(profiles, key = BoxProfile::id) { profile ->
                    BoxProfileCard(
                        profile = profile,
                        identityManager = identityManager,
                        providerRegistry = providerRegistry,
                        selected = profile.id == selectedBoxId,
                        isolationAvailable = true,
                        onSelect = {
                            scope.launch {
                                if (!selectBox(profile.id)) {
                                    onError("Box indisponível", "A Box selecionada não foi encontrada.")
                                }
                            }
                        },
                        onOpen = {
                            scope.launch {
                                if (selectBox(profile.id)) {
                                    if (profileCapabilities.multiProfileSupported) onOpen(profile.id)
                                    else onOpenIsolated(profile)
                                }
                                else onError("Box indisponível", "A Box selecionada não foi encontrada.")
                            }
                        },
                        onRename = {
                            renameTarget = profile
                            renameValue = profile.displayName
                        },
                        onClone = {
                            scope.launch {
                                runCatching { cloneBox(profile.id) }
                                    .onSuccess { clone ->
                                        if (clone != null) selectedBoxStore.select(clone.id)
                                        else onError("Box não encontrada", "Não foi possível clonar a Box de origem.")
                                    }
                                    .onFailure { error ->
                                        onError("Não foi possível clonar", error.message ?: "Erro desconhecido.")
                                    }
                            }
                        },
                        onResetStorage = { resetTarget = profile },
                        onAccount = { accountTarget = profile },
                        onDelete = { deleteTarget = profile }
                    )
                }
            }
        }

        }

        FloatingActionButton(
            onClick = {
                createName = ""
                createProviderKey = ProviderRegistry.DEFAULT_PROVIDER_KEY
                showCreateDialog = true
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
        ) {
            Text("+")
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Criar Box") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = createName,
                        onValueChange = { createName = it },
                        label = { Text("Nome da Box") },
                        singleLine = true
                    )
                    Text("Provedor inicial", style = MaterialTheme.typography.labelLarge)
                    Box {
                        OutlinedButton(onClick = { providerMenuExpanded = true }) {
                            Text(providerRegistry.get(createProviderKey)?.displayName ?: createProviderKey)
                        }
                        DropdownMenu(
                            expanded = providerMenuExpanded,
                            onDismissRequest = { providerMenuExpanded = false }
                        ) {
                            providerRegistry.all().forEach { provider ->
                                DropdownMenuItem(
                                    text = { Text(provider.displayName) },
                                    onClick = {
                                        createProviderKey = provider.key
                                        providerMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = createName.isNotBlank(),
                    onClick = {
                        scope.launch {
                            runCatching { createBox(createName, createProviderKey) }
                                .onSuccess { created ->
                                    selectedBoxStore.select(created.id)
                                    showCreateDialog = false
                                }
                                .onFailure { error ->
                                    onError("Não foi possível criar a Box", error.message ?: "Erro desconhecido.")
                                }
                        }
                    }
                ) {
                    Text("Criar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Renomear Box") },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    label = { Text("Novo nome") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    enabled = renameValue.isNotBlank(),
                    onClick = {
                        scope.launch {
                            runCatching { renameBox(target.id, renameValue) }
                                .onSuccess { renamed ->
                                    if (renamed == null) {
                                        onError("Box não encontrada", "A Box não existe mais.")
                                    }
                                    renameTarget = null
                                }
                                .onFailure { error ->
                                    onError("Não foi possível renomear", error.message ?: "Erro desconhecido.")
                                }
                        }
                    }
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    accountTarget?.let { target ->
        BoxAccountDialog(
            boxId = target.id,
            boxName = target.displayName,
            providerKey = target.providerKey,
            providerName = providerRegistry.get(target.providerKey)?.displayName ?: target.providerKey,
            identityManager = identityManager,
            onDismiss = { accountTarget = null },
            onDisconnect = {
                disconnectTarget = target
                accountTarget = null
            },
            onError = onError
        )
    }

    disconnectTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { disconnectTarget = null },
            title = { Text("Desconectar conta de ${providerRegistry.get(target.providerKey)?.displayName ?: target.providerKey}?") },
            text = {
                Text("O Multbox apagará os cookies, logins e dados web desta Box e removerá a associação da conta. O nome e as configurações da Box serão mantidos.")
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        when (val result = disconnectAccount(
                            boxId = target.id,
                            providerKey = target.providerKey,
                            confirmed = true
                        )) {
                            DisconnectAccountResult.Disconnected -> disconnectTarget = null
                            DisconnectAccountResult.Cancelled -> disconnectTarget = null
                            DisconnectAccountResult.NotFound -> {
                                onError("Conta não encontrada", "Não existe uma associação para esta Box.")
                                disconnectTarget = null
                            }
                            is DisconnectAccountResult.Failed -> {
                                onError("Não foi possível desconectar", result.reason)
                                disconnectTarget = null
                            }
                        }
                    }
                }) { Text("Desconectar") }
            },
            dismissButton = {
                TextButton(onClick = { disconnectTarget = null }) { Text("Cancelar") }
            }
        )
    }

    resetTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { resetTarget = null },
            title = { Text("Limpar dados de ${target.displayName}?") },
            text = {
                Text("Cookies, logins, armazenamento de sites, cache e dados de Service Workers deste perfil serão apagados. O nome e as configurações da Box serão mantidos.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            when (val result = resetBoxStorage(target.id, confirmed = true)) {
                                ResetBoxStorageResult.Reset -> resetTarget = null
                                ResetBoxStorageResult.Cancelled -> resetTarget = null
                                ResetBoxStorageResult.NotFound -> {
                                    onError("Box não encontrada", "A Box já foi removida.")
                                    resetTarget = null
                                }
                                is ResetBoxStorageResult.Failed -> {
                                    onError("Não foi possível limpar os dados", result.reason)
                                    resetTarget = null
                                }
                            }
                        }
                    }
                ) {
                    Text("Limpar dados")
                }
            },
            dismissButton = {
                TextButton(onClick = { resetTarget = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Excluir ${target.displayName}?") },
            text = {
                Text("A exclusão remove os dados locais do perfil desta Box. Essa ação não pode ser desfeita.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            when (val result = deleteBox(target.id, confirmed = true)) {
                                DeleteBoxResult.Deleted -> {
                                    selectedBoxStore.clearIfSelected(target.id)
                                    deleteTarget = null
                                }
                                DeleteBoxResult.Cancelled -> deleteTarget = null
                                DeleteBoxResult.NotFound -> {
                                    onError("Box não encontrada", "A Box já foi removida.")
                                    deleteTarget = null
                                }
                                is DeleteBoxResult.Failed -> {
                                    onError("Não foi possível excluir a Box", result.reason)
                                    deleteTarget = null
                                }
                            }
                        }
                    }
                ) {
                    Text("Excluir")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Manter Box")
                }
            }
        )
    }
}

@Composable
private fun BoxProfileCard(
    profile: BoxProfile,
    identityManager: IdentityManager,
    providerRegistry: ProviderRegistry,
    selected: Boolean,
    isolationAvailable: Boolean,
    onSelect: () -> Unit,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onClone: () -> Unit,
    onResetStorage: () -> Unit,
    onAccount: () -> Unit,
    onDelete: () -> Unit
) {
    val accounts by identityManager.observeForBox(profile.id).collectAsState(initial = emptyList())
    val provider = providerRegistry.get(profile.providerKey)
    val providerAccount = accounts.firstOrNull { it.providerKey == profile.providerKey }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(profile.displayName, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (selected) "Selecionada" else profile.lifecycleState.name.lowercase()
                        .replaceFirstChar(Char::uppercase),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                profile.startUrl ?: "Nenhum site inicial definido",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = providerAccount?.let { account ->
                    val status = when (account.sessionStatus) {
                        AccountSessionStatus.CONNECTED -> "conectada"
                        AccountSessionStatus.EXPIRED -> "expirada"
                        AccountSessionStatus.DISCONNECTED -> "desconectada"
                        AccountSessionStatus.UNKNOWN -> "não verificada"
                    }
                    "${provider?.displayName ?: profile.providerKey}: ${account.displayLabel ?: "conta vinculada"} · $status"
                } ?: "${provider?.displayName ?: profile.providerKey}: nenhuma conta associada",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onOpen, enabled = isolationAvailable) {
                    Text("Abrir")
                }
                OutlinedButton(onClick = onSelect, enabled = !selected) {
                    Text("Selecionar")
                }
                OutlinedButton(onClick = onRename) {
                    Text("Renomear")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onAccount) {
                    Text("Conta")
                }
                OutlinedButton(onClick = onClone) {
                    Text("Clonar")
                }
                OutlinedButton(onClick = onResetStorage) {
                    Text("Limpar dados")
                }
                TextButton(onClick = onDelete) {
                    Text("Excluir")
                }
            }
        }
    }
}
