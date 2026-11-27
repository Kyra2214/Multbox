package com.kyra2214.multbox.core.provider

import com.kyra2214.multbox.providers.generic.GenericWebAdapter
import com.kyra2214.multbox.providers.venice.VeniceAdapter
import java.net.URI

class ProviderRegistry(
    adapters: List<WebProviderAdapter> = listOf(
        VeniceAdapter(),
        GenericWebAdapter()
    )
) {
    private val adaptersByKey = adapters.associateBy { it.definition.key }

    fun all(): List<ProviderDefinition> =
        adaptersByKey.values.map { it.definition }

    fun get(providerKey: String): ProviderDefinition? =
        adaptersByKey[providerKey]?.definition

    fun adapter(providerKey: String): WebProviderAdapter? = adaptersByKey[providerKey]

    fun resolveByUrl(url: String): ProviderDefinition? {
        val host = runCatching { URI(url).host }.getOrNull() ?: return null
        return adaptersByKey.values.firstOrNull { it.matchesHost(host) }?.definition
    }

    fun providerForHost(host: String): ProviderDefinition? =
        adaptersByKey.values.firstOrNull { it.matchesHost(host) }?.definition

    companion object {
        const val DEFAULT_PROVIDER_KEY = "venice"
        const val GENERIC_PROVIDER_KEY = "generic"
    }
}
