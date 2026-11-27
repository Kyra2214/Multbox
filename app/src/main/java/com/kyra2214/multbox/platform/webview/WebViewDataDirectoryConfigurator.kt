package com.kyra2214.multbox.platform.webview

import android.app.Application
import android.webkit.WebView
import com.kyra2214.multbox.core.isolation.WorkerProcessSlot

sealed interface WebViewDataDirectoryResult {
    /** Main process: profiles are handled by AndroidX Multi-Profile; no suffix is applied. */
    data object MainProcessSkipped : WebViewDataDirectoryResult

    /** Worker process: the data directory suffix was applied before any WebView use. */
    data class Configured(val slot: WorkerProcessSlot, val suffix: String) : WebViewDataDirectoryResult

    /** The suffix could not be applied; the process must not create WebViews. */
    data class Failed(val slot: WorkerProcessSlot, val reason: String) : WebViewDataDirectoryResult
}

/**
 * Applies `WebView.setDataDirectorySuffix()` at the very start of an isolated worker process.
 *
 * Must run from `Application.onCreate()` before any `android.webkit` API is touched. The main
 * process is never configured: it does not receive a suffix, keeps the default directory and
 * relies on AndroidX Multi-Profile. This class does not create WebViews or call other
 * `android.webkit` methods.
 */
object WebViewDataDirectoryConfigurator {
    @Volatile
    private var lastResult: WebViewDataDirectoryResult? = null

    /** Result of the configuration run for the current process, or `null` if it has not run. */
    fun lastResult(): WebViewDataDirectoryResult? = lastResult

    /** `true` when the current process may create WebViews without sharing a data directory. */
    fun isSafeForWebView(): Boolean = when (lastResult) {
        is WebViewDataDirectoryResult.Failed, null -> false
        else -> true
    }

    @Synchronized
    fun configure(application: Application): WebViewDataDirectoryResult {
        lastResult?.let { return it }

        val slot = WorkerProcessSlot.fromProcessName(
            processName = Application.getProcessName(),
            packageName = application.packageName
        )

        val result = if (slot == null) {
            WebViewDataDirectoryResult.MainProcessSkipped
        } else {
            try {
                WebView.setDataDirectorySuffix(slot.dataDirectorySuffix)
                WebViewDataDirectoryResult.Configured(slot, slot.dataDirectorySuffix)
            } catch (error: IllegalStateException) {
                // WebView was already initialized in this process; the directory cannot change.
                WebViewDataDirectoryResult.Failed(slot, error.message ?: "WebView already initialized")
            } catch (error: IllegalArgumentException) {
                WebViewDataDirectoryResult.Failed(slot, error.message ?: "Invalid data directory suffix")
            }
        }
        lastResult = result
        return result
    }
}
