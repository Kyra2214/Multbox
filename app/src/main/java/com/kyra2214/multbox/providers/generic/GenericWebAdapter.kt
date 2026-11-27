package com.kyra2214.multbox.providers.generic

import com.kyra2214.multbox.core.provider.ProviderDefinition
import com.kyra2214.multbox.core.provider.WebProviderAdapter

class GenericWebAdapter : WebProviderAdapter {
    override val definition = ProviderDefinition(
        key = "generic",
        displayName = "Navegador genérico",
        startUrl = null,
        iconKey = "globe",
        domains = emptySet(),
        supportsGoogleSignIn = false
    )

    override fun matchesHost(host: String): Boolean = false
}
