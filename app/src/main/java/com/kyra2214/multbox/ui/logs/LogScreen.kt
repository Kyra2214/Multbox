package com.kyra2214.multbox.ui.logs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyra2214.multbox.platform.system.LogcatReader
import com.kyra2214.multbox.platform.system.BoxDiagnosticLogger
import kotlinx.coroutines.launch

private enum class LogLevel(val label: String, val tag: Char) {
    ALL("Tudo", 'V'),
    WARN("Avisos+", 'W'),
    ERROR("Erros", 'E');

    fun next(): LogLevel = entries[(ordinal + 1) % entries.size]
}

private val levelRegex = Regex("""^\S+\s+\S+\s+([VDIWEFA])/""")
private const val MAX_SHARE_CHARS = 150_000

@Composable
fun LogScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var lines by remember { mutableStateOf<List<String>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var level by remember { mutableStateOf(LogLevel.ALL) }
    var onlyMultbox by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var clearMarker by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    fun refresh() {
        scope.launch {
            loading = true
            val boxEvents = BoxDiagnosticLogger.readAll(context)
            LogcatReader.read(level.tag)
                .onSuccess { result ->
                    val combined = result + boxEvents
                    val marker = clearMarker
                    val cut = if (marker == null) -1 else combined.lastIndexOf(marker)
                    lines = if (cut >= 0) combined.drop(cut + 1) else combined
                    error = null
                }
                .onFailure {
                    lines = boxEvents
                    error = it.message ?: "Não foi possível ler o logcat; exibindo os eventos persistentes das Boxes."
                }
            loading = false
        }
    }

    LaunchedEffect(level) { refresh() }

    val visible = remember(lines, onlyMultbox, query) {
        lines.filter { line ->
            (!onlyMultbox || line.contains("Multbox") || line.contains("chromium") ||
                line.contains("cr_") || line.contains("WebView") || line.contains("BOX/")) &&
                (query.isBlank() || line.contains(query, ignoreCase = true))
        }
    }

    LaunchedEffect(visible) {
        if (visible.isNotEmpty()) listState.scrollToItem(visible.lastIndex)
    }

    fun visibleText(): String = visible.joinToString("\n").takeLast(MAX_SHARE_CHARS)

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onBack) { Text("Voltar") }
            TextButton(onClick = ::refresh) { Text(if (loading) "Lendo…" else "Atualizar") }
            TextButton(onClick = {
                clearMarker = lines.lastOrNull()
                lines = emptyList()
            }) { Text("Limpar") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { level = level.next() }) { Text("Nível: ${level.label}") }
            TextButton(onClick = { onlyMultbox = !onlyMultbox }) {
                Text(if (onlyMultbox) "Só Multbox: sim" else "Só Multbox: não")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Multbox logcat", visibleText()))
                Toast.makeText(context, "Logs copiados.", Toast.LENGTH_SHORT).show()
            }) { Text("Copiar") }
            TextButton(onClick = {
                val send = Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "Multbox logcat")
                    .putExtra(Intent.EXTRA_TEXT, visibleText())
                runCatching { context.startActivity(Intent.createChooser(send, "Compartilhar logs")) }
            }) { Text("Compartilhar") }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Buscar (ex.: Multbox, venice, error)") }
        )
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp))
        }
        Text(
            "${visible.size} linhas",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(vertical = 4.dp)
        )
        LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth()) {
            itemsIndexed(visible) { _, line ->
                val levelChar = levelRegex.find(line)?.groupValues?.get(1)
                val color = when (levelChar) {
                    "E", "F", "A" -> MaterialTheme.colorScheme.error
                    "W" -> Color(0xFFFFB74D)
                    else -> MaterialTheme.colorScheme.onSurface
                }
                Text(
                    text = line,
                    color = color,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    modifier = Modifier.padding(vertical = 1.dp)
                )
            }
        }
    }
}
