package com.kyra2214.multbox.platform.browser

import android.net.Uri

object GoogleSignInCompatibility {
    fun isGoogleEmbeddedSignIn(uri: Uri): Boolean {
        val host = uri.host?.lowercase() ?: return false
        if (host != "accounts.google.com") return false
        val path = uri.path.orEmpty()
        return path.startsWith("/signin") ||
            path.startsWith("/o/oauth2") ||
            path.startsWith("/v3/signin")
    }

    const val USER_GUIDANCE =
        "O Google pode restringir autenticação em navegadores incorporados. O Multbox não contorna essa restrição. A abertura externa pode não transferir a sessão de volta para a Box."
}
