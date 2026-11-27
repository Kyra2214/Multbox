package com.kyra2214.multbox.core.provider

interface WebProviderAdapter {
    val definition: ProviderDefinition
    fun matchesHost(host: String): Boolean
}
