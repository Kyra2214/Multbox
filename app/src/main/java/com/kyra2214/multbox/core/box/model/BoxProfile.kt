package com.kyra2214.multbox.core.box.model

import java.util.UUID

/**
 * Persistent metadata for one isolated browser session.
 *
 * The immutable id is also the source for the AndroidX WebKit profile identity.
 * Display names may change without changing the underlying browser profile.
 */
data class BoxProfile(
    val id: String,
    val displayName: String,
    val iconKey: String? = null,
    val providerKey: String = "venice",
    val profileGeneration: Int = 0,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val lastUsedAtEpochMillis: Long? = null,
    val startUrl: String? = null,
    val lifecycleState: BoxLifecycleState = BoxLifecycleState.CREATED,
    val lastError: String? = null
) {
    init {
        require(id.isNotBlank()) { "Box id must not be blank." }
        require(displayName.isNotBlank()) { "Box name must not be blank." }
        require(displayName == displayName.trim()) { "Box name must not contain leading or trailing whitespace." }
        require(providerKey.isNotBlank()) { "Provider key must not be blank." }
        require(profileGeneration >= 0) { "Profile generation must be non-negative." }
        require(createdAtEpochMillis >= 0L) { "Creation time must be non-negative." }
        require(updatedAtEpochMillis >= createdAtEpochMillis) {
            "Update time cannot precede creation time."
        }
        require(lastUsedAtEpochMillis == null || lastUsedAtEpochMillis >= createdAtEpochMillis) {
            "Last-used time cannot precede creation time."
        }
    }

    fun rename(newName: String, atEpochMillis: Long = System.currentTimeMillis()): BoxProfile {
        val normalized = newName.trim()
        require(normalized.isNotEmpty()) { "Box name must not be blank." }
        require(atEpochMillis >= updatedAtEpochMillis) { "Update time cannot move backwards." }
        return copy(
            displayName = normalized,
            updatedAtEpochMillis = atEpochMillis
        )
    }

    fun transitionTo(
        next: BoxLifecycleState,
        atEpochMillis: Long = System.currentTimeMillis()
    ): BoxProfile {
        require(lifecycleState.canTransitionTo(next)) {
            "Invalid Box state transition: $lifecycleState -> $next."
        }
        require(atEpochMillis >= updatedAtEpochMillis) { "Update time cannot move backwards." }
        return copy(
            lifecycleState = next,
            updatedAtEpochMillis = atEpochMillis,
            lastError = if (next == BoxLifecycleState.ERROR) lastError else null
        )
    }

    fun markError(
        message: String,
        atEpochMillis: Long = System.currentTimeMillis()
    ): BoxProfile {
        require(message.isNotBlank()) { "Error message must not be blank." }
        require(lifecycleState.canTransitionTo(BoxLifecycleState.ERROR)) {
            "Invalid Box state transition: $lifecycleState -> ERROR."
        }
        require(atEpochMillis >= updatedAtEpochMillis) { "Update time cannot move backwards." }
        return copy(
            lifecycleState = BoxLifecycleState.ERROR,
            updatedAtEpochMillis = atEpochMillis,
            lastError = message.trim()
        )
    }

    fun resetProfile(atEpochMillis: Long = System.currentTimeMillis()): BoxProfile {
        require(lifecycleState != BoxLifecycleState.ACTIVE) { "Close the Box before clearing its profile data." }
        require(profileGeneration < Int.MAX_VALUE) { "Profile generation limit reached." }
        require(atEpochMillis >= updatedAtEpochMillis) { "Update time cannot move backwards." }
        return copy(
            profileGeneration = profileGeneration + 1,
            lifecycleState = BoxLifecycleState.CREATED,
            updatedAtEpochMillis = atEpochMillis,
            lastError = null
        )
    }

    fun markUsed(atEpochMillis: Long = System.currentTimeMillis()): BoxProfile {
        require(atEpochMillis >= updatedAtEpochMillis) { "Update time cannot move backwards." }
        return copy(
            lastUsedAtEpochMillis = atEpochMillis,
            updatedAtEpochMillis = atEpochMillis
        )
    }

    companion object {
        fun create(
            displayName: String,
            startUrl: String? = null,
            iconKey: String? = null,
            providerKey: String = "venice",
            atEpochMillis: Long = System.currentTimeMillis()
        ): BoxProfile {
            val normalized = displayName.trim()
            require(normalized.isNotEmpty()) { "Box name must not be blank." }
            require(atEpochMillis >= 0L) { "Creation time must be non-negative." }
            return BoxProfile(
                id = UUID.randomUUID().toString(),
                displayName = normalized,
                iconKey = iconKey,
                providerKey = providerKey,
                createdAtEpochMillis = atEpochMillis,
                updatedAtEpochMillis = atEpochMillis,
                startUrl = startUrl
            )
        }
    }
}
