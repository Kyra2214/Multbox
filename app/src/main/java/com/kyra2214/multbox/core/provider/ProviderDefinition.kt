package com.kyra2214.multbox.core.provider

data class ProviderDefinition(
    val key: String,
    val displayName: String,
    val startUrl: String?,
    val iconKey: String,
    val domains: Set<String>,
    val supportsGoogleSignIn: Boolean
)
