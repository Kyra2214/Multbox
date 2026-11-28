package com.kyra2214.multbox.ui.settings

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kyra2214.multbox.core.privacy.LocalDataSummary
import com.kyra2214.multbox.core.privacy.LocalDataSummaryReader
import com.kyra2214.multbox.core.settings.PreferencesStore
import com.kyra2214.multbox.core.settings.ThemeMode
import com.kyra2214.multbox.platform.system.ShareExportCache
import com.kyra2214.multbox.platform.system.StorageUsage
import com.kyra2214.multbox.platform.system.StorageUsageReader
import com.kyra2214.multbox.platform.webview.WebViewProfileCapabilities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    preferencesStore: PreferencesStore,
    summaryReader: LocalDataSummaryReader,
    profileCapabilities: WebViewProfileCapabilities,
    onBack: () -> Unit,
    onError: (String, String) -> Unit,
    onOpenEngineTest: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val preferences by preferencesStore.preferences.collectAsState()
    var summary by remember { mutableStateOf<LocalDataSummary?>(null) }
    var usage by remember { mutableStateOf<StorageUsage?>(null) }
    var refreshTick by remember { mutableStateOf(0) }
    var confirmClearCache by remember { mutableStateOf(false) }

    LaunchedEffect(refreshTick) {
        try {
            summary = summaryReader.read()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            onError("Resumo de dados indisponível", error.message ?: "Não foi possível contar os registros locais.")
        }
        usage = withContext(Dispatchers.IO) { StorageUsageReader.read(context) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Voltar") }
            Text("Configurações", style = MaterialTheme.typography.titleLarge)
        }

        SettingsSection("Aparência") {
            ThemeMode.entries.forEach { mode ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = preferences.themeMode == mode,
                        onClick = { preferencesStore.setThemeMode(mode) }
                    )
                    Text(themeLabel(mode))
                }
            }
        }

        if (onOpenEngineTest != null) {
            SettingsSection("Experimental") {
                Text("Abre a Venice no GeckoView (motor do Firefox) para comparar com o WebView do sistema. Só funciona se o app foi compilado com -Pmultbox.geckoview=true.")
                TextButton(onClick = onOpenEngineTest) { Text("Testar no GeckoView") }
            }
        }

        SettingsSection("Cookies") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Permitir cookies de terceiros", modifier = Modifier.weight(1f))
                Switch(
                    checked = preferences.thirdPartyCookiesEnabled,
                    onCheckedChange = preferencesStore::setThirdPartyCookiesEnabled
                )
            }
            Text("Desativado por padrão. Alguns logins e serviços incorporados podem exigir cookies de terceiros. A mudança vale na próxima vez que você abrir uma Box; cada Box continua com seus próprios cookies.")
        }

        SettingsSection("Privacidade") {
            Text("O Multbox não captura senhas nem tokens, não monitora conversas continuamente e não envia dados a servidores próprios. O contexto só é coletado quando você toca em Gerar contexto.")
            Text("Nenhum dado é apagado sem uma ação explícita sua.")
            val data = summary
            if (data == null) {
                Text("Contando registros locais…")
            } else {
                Text("Registros locais (somente contagem):", style = MaterialTheme.typography.titleSmall)
                Text("• Boxes: ${data.boxes}")
                Text("• Snapshots de navegação: ${data.navigationSnapshots}")
                Text("• Associações de conta: ${data.accountAssociations}")
                Text("• Contextos salvos: ${data.contextDocuments}")
                Text("• Memórias de projeto: ${data.projectMemories}")
                Text("• Referências de projeto: ${data.projectReferences}")
                Text("• Marcas de estrutura de provedor: ${data.domFingerprints}")
            }
            Text("Cookies, Local Storage, IndexedDB e dados de Service Workers ficam no perfil WebView de cada Box e são apagados apenas por Redefinir, Desconectar ou Excluir a Box.")
        }

        SettingsSection("Armazenamento") {
            val current = usage
            if (current == null) {
                Text("Calculando…")
            } else {
                Text("Banco de dados: ${StorageUsageReader.format(current.databaseBytes)}")
                Text("Cache do aplicativo: ${StorageUsageReader.format(current.cacheBytes)}")
                Text("Arquivos temporários de compartilhamento: ${StorageUsageReader.format(current.shareExportBytes)}")
            }
            Text("O tamanho dos dados de sites de cada Box é gerenciado pelo Android System WebView e não é medido aqui.")
            OutlinedButton(
                onClick = { confirmClearCache = true },
                enabled = (usage?.shareExportBytes ?: 0L) > 0L
            ) { Text("Limpar arquivos temporários de compartilhamento") }
        }

        SettingsSection("Sobre") {
            Text("Multbox ${appVersion(context)}")
            Text("Provedor WebView: ${profileCapabilities.providerPackage ?: "desconhecido"} ${profileCapabilities.providerVersion.orEmpty()}".trim())
            Text(
                if (profileCapabilities.multiProfileSupported) {
                    "Isolamento: perfis nomeados por Box (Multi-Profile)."
                } else {
                    "Isolamento: processos separados por Box (até 4 Boxes)."
                }
            )
            Text("Isolamento de perfil não garante novas cotas de serviços; o Multbox não automatiza troca de contas, IPs ou identidades.")
        }
    }

    if (confirmClearCache) {
        AlertDialog(
            onDismissRequest = { confirmClearCache = false },
            title = { Text("Limpar arquivos temporários?") },
            text = { Text("Remove apenas as cópias temporárias criadas para compartilhar contextos. Contextos salvos no histórico e arquivos que você exportou não são afetados.") },
            confirmButton = {
                Button(onClick = {
                    confirmClearCache = false
                    try {
                        ShareExportCache.clear(context)
                    } catch (error: Exception) {
                        onError("Falha ao limpar temporários", error.message ?: "Erro desconhecido.")
                    }
                    refreshTick++
                }) { Text("Limpar") }
            },
            dismissButton = { TextButton(onClick = { confirmClearCache = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

private fun themeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> "Seguir o sistema"
    ThemeMode.LIGHT -> "Claro"
    ThemeMode.DARK -> "Escuro"
}

private fun appVersion(context: Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
}.getOrNull().orEmpty()
