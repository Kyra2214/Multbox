package com.kyra2214.multbox

import android.app.Application
import com.kyra2214.multbox.platform.webview.WebViewDataDirectoryConfigurator

/**
 * Runs once per process. Its only responsibility is to fix the WebView data directory suffix
 * of isolated worker processes before any component can initialize `android.webkit`.
 * The main process is left untouched.
 */
class MultboxApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        WebViewDataDirectoryConfigurator.configure(this)
    }
}
