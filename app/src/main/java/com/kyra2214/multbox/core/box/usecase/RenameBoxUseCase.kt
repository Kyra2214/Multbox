package com.kyra2214.multbox.core.box.usecase

import com.kyra2214.multbox.core.box.model.BoxProfile
import com.kyra2214.multbox.core.box.repository.BoxRepository

class RenameBoxUseCase(
    private val repository: BoxRepository
) {
    suspend operator fun invoke(id: String, newName: String): BoxProfile? {
        val current = repository.findById(id) ?: return null
        val renamed = current.rename(newName)
        repository.update(renamed)
        return renamed
    }
}
