package com.kyra2214.multbox.core.box.usecase

import com.kyra2214.multbox.core.box.model.BoxProfile
import com.kyra2214.multbox.core.box.repository.BoxRepository
import com.kyra2214.multbox.core.provider.ProviderRegistry

class CreateBoxUseCase(
    private val repository: BoxRepository,
    private val providerRegistry: ProviderRegistry
) {
    suspend operator fun invoke(
        name: String,
        providerKey: String = ProviderRegistry.DEFAULT_PROVIDER_KEY,
        startUrlOverride: String? = null
    ): BoxProfile {
        val provider = requireNotNull(providerRegistry.get(providerKey)) {
            "Unknown provider: $providerKey"
        }
        val profile = BoxProfile.create(
            displayName = name,
            startUrl = startUrlOverride ?: provider.startUrl,
            iconKey = provider.iconKey,
            providerKey = provider.key
        )
        repository.insert(profile)
        return profile
    }
}
