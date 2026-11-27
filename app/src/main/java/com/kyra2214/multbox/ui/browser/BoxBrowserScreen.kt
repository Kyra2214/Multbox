package com.kyra2214.multbox.ui.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kyra2214.multbox.core.box.model.BoxProfile
import com.kyra2214.multbox.core.box.repository.BoxRepository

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
        else -> BoxWebViewHost(
            boxId = profile!!.id,
            initialUrl = profile!!.startUrl,
            onError = onError,
            modifier = modifier.fillMaxSize()
        )
    }
}
