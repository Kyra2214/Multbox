package com.kyra2214.multbox.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kyra2214.multbox.core.identity.AccountSessionStatus
import com.kyra2214.multbox.core.identity.AuthMethod
import com.kyra2214.multbox.core.identity.IdentityManager
import kotlinx.coroutines.launch

@Composable
fun BoxAccountDialog(
    boxId: String,
    boxName: String,
    providerKey: String,
    providerName: String,
    identityManager: IdentityManager,
    onDismiss: () -> Unit,
    onDisconnect: () -> Unit,
    onError: (String, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var accountLabel by remember(boxId) { mutableStateOf("") }
    var authMethod by remember(boxId) { mutableStateOf(AuthMethod.GOOGLE) }
    var markedConnected by remember(boxId) { mutableStateOf(false) }
    var hasAssociation by remember(boxId) { mutableStateOf(false) }
    var loading by remember(boxId) { mutableStateOf(true) }

    LaunchedEffect(boxId) {
        val existing = identityManager.getAssociation(boxId, providerKey)
        if (existing != null) {
            accountLabel = existing.displayLabel.orEmpty()
            authMethod = existing.authMethod
            markedConnected = existing.sessionStatus == AccountSessionStatus.CONNECTED
            hasAssociation = true
        }
        loading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Conta de $providerName · $boxName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = accountLabel,
                    onValueChange = { accountLabel = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("E-mail ou identificação") },
                    singleLine = true,
                    enabled = !loading
                )
                Text("Método de autenticação", style = MaterialTheme.typography.labelLarge)
                AuthMethodOption("Google", AuthMethod.GOOGLE, authMethod) { authMethod = it }
                AuthMethodOption("E-mail e senha", AuthMethod.EMAIL_PASSWORD, authMethod) { authMethod = it }
                AuthMethodOption("Outro", AuthMethod.OTHER, authMethod) { authMethod = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = markedConnected,
                        onCheckedChange = { markedConnected = it },
                        enabled = !loading
                    )
                    Text("Já entrei nesta conta nesta Box")
                }
                Text(
                    "O login é feito diretamente no site. O Multbox não armazena senhas nem tokens; a sessão fica nos dados isolados da Box.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !loading && accountLabel.isNotBlank(),
                onClick = {
                    scope.launch {
                        runCatching {
                            identityManager.associate(
                                boxId = boxId,
                                providerKey = providerKey,
                                displayLabel = accountLabel,
                                authMethod = authMethod
                            )
                            identityManager.setSessionStatus(
                                boxId,
                                providerKey,
                                if (markedConnected) AccountSessionStatus.CONNECTED
                                else AccountSessionStatus.UNKNOWN
                            )
                        }.onSuccess { onDismiss() }
                            .onFailure { error ->
                                onError("Não foi possível salvar a conta", error.message ?: "Erro desconhecido.")
                            }
                    }
                }
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            Row {
                if (hasAssociation) {
                    TextButton(onClick = onDisconnect) { Text("Desconectar") }
                }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        }
    )
}

@Composable
private fun AuthMethodOption(
    label: String,
    value: AuthMethod,
    selected: AuthMethod,
    onSelected: (AuthMethod) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected == value,
            onClick = { onSelected(value) }
        )
        Text(label, modifier = Modifier.padding(start = 4.dp))
    }
}

