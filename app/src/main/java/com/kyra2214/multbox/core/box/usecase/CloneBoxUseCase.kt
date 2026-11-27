package com.kyra2214.multbox.core.box.usecase

import com.kyra2214.multbox.core.box.model.BoxProfile
import com.kyra2214.multbox.core.box.repository.BoxRepository

class CloneBoxUseCase(
    private val repository: BoxRepository
) {
    suspend operator fun invoke(
        sourceId: String,
        newName: String? = null
    ): BoxProfile? {
        val source = repository.findById(sourceId) ?: return null
        val cloneName = newName?.trim()?.takeIf(String::isNotEmpty)
            ?: "${source.displayName} (cópia)"

        // A new profile ID is generated. Only explicit Box configuration is copied.
        // Cookies, login state, site storage and credentials are never cloned.
        val clone = BoxProfile.create(
            displayName = cloneName,
            startUrl = source.startUrl,
            iconKey = source.iconKey,
            providerKey = source.providerKey
        )
        repository.insert(clone)
        return clone
    }
}
