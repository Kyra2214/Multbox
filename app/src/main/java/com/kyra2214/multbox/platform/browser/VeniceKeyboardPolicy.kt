package com.kyra2214.multbox.platform.browser

import android.net.Uri
import android.webkit.WebView

/**
 * Keeps Enter from submitting Venice prompts. Multiline editors still receive the native
 * newline; the provider's own key handler is stopped so only its visible Send button submits.
 */
object VeniceKeyboardPolicy {
    fun install(view: WebView, pageUrl: String?) {
        val host = runCatching { Uri.parse(pageUrl).host?.lowercase().orEmpty() }.getOrDefault("")
        if (host != "venice.ai" && !host.endsWith(".venice.ai")) return

        view.evaluateJavascript(
            """
            (function () {
              if (window.__multboxEnterButtonOnlyInstalled) return;
              window.__multboxEnterButtonOnlyInstalled = true;
              window.addEventListener('keydown', function (event) {
                if (event.key !== 'Enter' || event.shiftKey || event.isComposing) return;
                var target = event.target;
                if (!target || !target.matches) return;
                var multiline = target.matches('textarea,[contenteditable="true"],[role="textbox"][contenteditable="true"]');
                var singleLine = target.matches('input');
                if (!multiline && !singleLine) return;
                event.stopImmediatePropagation();
                if (singleLine) event.preventDefault();
              }, true);
            })();
            """.trimIndent(),
            null
        )
    }
}
