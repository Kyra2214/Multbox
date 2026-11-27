package com.kyra2214.multbox.core.identity

enum class AuthMethod {
    GOOGLE,
    EMAIL_PASSWORD,
    OTHER,
    UNKNOWN
}

enum class AccountSessionStatus {
    CONNECTED,
    EXPIRED,
    DISCONNECTED,
    UNKNOWN
}

data class AccountAssociation(
    val id: String,
    val boxId: String,
    val providerKey: String,
    val displayLabel: String?,
    val authMethod: AuthMethod,
    val sessionStatus: AccountSessionStatus,
    val updatedAtEpochMillis: Long
)
