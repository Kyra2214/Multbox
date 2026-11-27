package com.kyra2214.multbox.core.box.usecase

import com.kyra2214.multbox.core.box.model.BoxProfile
import com.kyra2214.multbox.core.box.repository.BoxRepository

class CreateBoxUseCase(
    private val repository: BoxRepository
) {
    suspend operator fun invoke(
        name: String,
        startUrl: String? = null
    ): BoxProfile {
        val profile = BoxProfile.create(
            displayName = name,
            startUrl = startUrl
        )
        repository.insert(profile)
        return profile
    }
}
