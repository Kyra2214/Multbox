package com.kyra2214.multbox.core.identity

import java.net.URI

/**
 * Conservative, URL-only heuristic for "this session may have expired".
 *
 * It only inspects the address of the page the user is already viewing; it never reads page
 * content, cookies or tokens. A positive result is a hint: the app must ask the user before
 * changing the stored session status (README: the connected state is confirmed manually).
 */
object SessionExpiryDetector {
    private val LOGIN_SEGMENTS = setOf("login", "log-in", "signin", "sign-in", "sign_in")

    fun looksLikeLoginPage(url: String, providerDomains: Set<String>): Boolean {
        if (providerDomains.isEmpty()) return false
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
        if (host !in providerDomains.map { it.lowercase() }) return false
        return uri.path.orEmpty().lowercase().split('/')
            .any { it in LOGIN_SEGMENTS }
    }

    /** Only a session the user marked as connected can be hinted as expired. */
    fun shouldPrompt(status: AccountSessionStatus?, url: String, providerDomains: Set<String>): Boolean =
        status == AccountSessionStatus.CONNECTED && looksLikeLoginPage(url, providerDomains)
}
