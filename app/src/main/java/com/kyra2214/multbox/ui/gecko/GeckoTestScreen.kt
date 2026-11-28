package com.kyra2214.multbox.ui.gecko

import android.content.Context
import android.util.Log
import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private const val TAG = "MultboxGecko"
private const val TEST_URL = "https://venice.ai"
private const val CONTEXT_ID = "multbox-engine-test"

/**
 * Experimental engine test: opens the Venice site in GeckoView (Firefox engine) so it can be
 * compared with the system WebView. GeckoView is only on the classpath when the project is built
 * with `-Pmultbox.geckoview=true`; everything here goes through reflection so the normal build
 * never depends on it. Uses its own isolated context id, separate from every Box.
 */
@Composable
fun GeckoTestScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val handle = remember { runCatching { GeckoHandle.create(context) } }
    var status by remember { mutableStateOf<String?>(null) }

    DisposableEffect(handle) {
        onDispose { handle.getOrNull()?.close() }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row { TextButton(onClick = onBack) { Text("Voltar") } }
        val failure = handle.exceptionOrNull()
        when {
            failure != null -> Text(
                text = if (failure is ClassNotFoundException)
                    "GeckoView não está neste build. Compile com -Pmultbox.geckoview=true (veja docs/ENGINE_TEST.md)."
                else "Falha ao iniciar o GeckoView: ${failure.message ?: failure.javaClass.simpleName}",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(16.dp)
            )
            else -> {
                val gecko = handle.getOrThrow()
                status?.let { Text(it, modifier = Modifier.padding(horizontal = 16.dp)) }
                AndroidView(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    factory = { gecko.view }
                )
            }
        }
    }
}

/** Reflection wrapper: GeckoRuntime + GeckoSession(contextId) attached to a GeckoView. */
private class GeckoHandle private constructor(
    val view: View,
    private val session: Any
) {
    fun close() {
        runCatching { session.javaClass.getMethod("close").invoke(session) }
            .onFailure { Log.w(TAG, "close failed: ${it.message}") }
    }

    companion object {
        private var runtime: Any? = null

        fun create(context: Context): GeckoHandle {
            val app = context.applicationContext
            val runtimeClass = Class.forName("org.mozilla.geckoview.GeckoRuntime")
            val settingsBuilderClass = Class.forName("org.mozilla.geckoview.GeckoSessionSettings\$Builder")
            val settingsClass = Class.forName("org.mozilla.geckoview.GeckoSessionSettings")
            val sessionClass = Class.forName("org.mozilla.geckoview.GeckoSession")
            val viewClass = Class.forName("org.mozilla.geckoview.GeckoView")

            // GeckoRuntime can only be created once per process.
            val rt = runtime ?: runtimeClass.getMethod("create", Context::class.java)
                .invoke(null, app).also { runtime = it }!!

            val builder = settingsBuilderClass.getConstructor().newInstance()
            settingsBuilderClass.getMethod("contextId", String::class.java).invoke(builder, CONTEXT_ID)
            val settings = settingsBuilderClass.getMethod("build").invoke(builder)

            val session = sessionClass.getConstructor(settingsClass).newInstance(settings)
            sessionClass.getMethod("open", runtimeClass).invoke(session, rt)

            val view = viewClass.getConstructor(Context::class.java).newInstance(context) as View
            viewClass.getMethod("setSession", sessionClass).invoke(view, session)
            sessionClass.getMethod("loadUri", String::class.java).invoke(session, TEST_URL)
            Log.i(TAG, "GeckoView session opened for $TEST_URL (contextId=$CONTEXT_ID)")
            return GeckoHandle(view, session)
        }
    }
}
