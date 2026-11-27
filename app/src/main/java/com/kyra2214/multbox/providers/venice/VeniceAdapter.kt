package com.kyra2214.multbox.providers.venice

import com.kyra2214.multbox.core.provider.ProviderDefinition
import com.kyra2214.multbox.core.provider.WebProviderAdapter

class VeniceAdapter : WebProviderAdapter {
    override val definition = ProviderDefinition(
        key = "venice",
        displayName = "Venice AI",
        startUrl = "https://venice.ai",
        iconKey = "venice",
        domains = setOf("venice.ai", "www.venice.ai"),
        supportsGoogleSignIn = true
    )

    override fun matchesHost(host: String): Boolean =
        host.lowercase() in definition.domains

    override fun domProbeScript(): String = VeniceDomProbe.script
}
