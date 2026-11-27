package com.kyra2214.multbox.ui.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardActions
import androidx.compose.ui.text.input.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kyra2214.multbox.core.box.model.BoxProfile
import com.kyra2214.multbox.core.box.repository.BoxRepository
import com.kyra2214.multbox.ui.components.MultboxErrorPanel
import com.kyra2214.multbox.ui.components.MultboxUiError

@Composable
fun BoxBrowserScreen(
    boxId: String,
    repository: BoxRepository,
    onError: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var profile by remember(boxId) { mutableStateOf<BoxProfile?>(null) }
    var loading by remember(boxId) { mutableStateOf(true) }

    LaunchedEffect(boxId) {
        loading = true
        profile = repository.findById(boxId)
        loading = false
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
        else -> BrowserWorkspace(
            profile = profile!!,
            onError = onError,
            modifier = modifier
        )
    }
}

@Composable
private fun BrowserWorkspace(
    profile: BoxProfile,
    onError: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val controller = remember(profile.id) { BrowserController() }
    val browserState by controller.state.collectAsState()
    var address by remember(profile.id) {
        mutableStateOf(profile.startUrl.orEmpty())
    }

    LaunchedEffect(browserState.currentUrl) {
        if (browserState.currentUrl.isNotBlank()) {
            address = browserState.currentUrl
        }
    }

    fun navigate() {
        if (!controller.navigate(address)) {
            onError(
                "Endereço inválido",
                "Informe um endereço HTTP ou HTTPS válido."
            )
        }
    }

    Column(
        modifier = modifier.fillMaxSize()
    ) {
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
            Button(onClick = { navigate() }) {
                Text("Ir")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = controller::goBack,
                enabled = browserState.canGoBack
            ) { Text("Voltar") }
            TextButton(
                onClick = controller::goForward,
                enabled = browserState.canGoForward
            ) { Text("Avançar") }
            TextButton(onClick = controller::reload) { Text("Atualizar") }
            TextButton(
                onClick = controller::stop,
                enabled = browserState.isLoading
            ) { Text("Parar") }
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

        if (browserState.pageTitle.isNotBlank()) {
            Text(
                text = browserState.pageTitle,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }

        BoxWebViewHost(
            boxId = profile.id,
            initialUrl = profile.startUrl,
            controller = controller,
            onError = onError,
            modifier = Modifier.weight(1f)
        )
    }
}
