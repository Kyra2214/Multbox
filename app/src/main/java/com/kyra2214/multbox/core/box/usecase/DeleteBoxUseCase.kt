package com.kyra2214.multbox.core.box.usecase

import com.kyra2214.multbox.core.box.BoxProfileDataCleaner
import com.kyra2214.multbox.core.box.ProfileCleanupResult
import com.kyra2214.multbox.core.box.repository.BoxRepository

sealed interface DeleteBoxResult {
    data object Deleted : DeleteBoxResult
    data object Cancelled : DeleteBoxResult
    data object NotFound : DeleteBoxResult
    data class Failed(val reason: String) : DeleteBoxResult
}

class DeleteBoxUseCase(
    private val repository: BoxRepository,
    private val profileDataCleaner: BoxProfileDataCleaner
) {
    suspend operator fun invoke(
        id: String,
        confirmed: Boolean
    ): DeleteBoxResult {
        if (!confirmed) return DeleteBoxResult.Cancelled
        if (repository.findById(id) == null) return DeleteBoxResult.NotFound

        when (val cleanup = profileDataCleaner.deleteProfile(id, repository.findById(id)?.profileGeneration ?: 0)) {
            ProfileCleanupResult.RemovedOrAbsent -> Unit
            ProfileCleanupResult.Unsupported -> return DeleteBoxResult.Failed(
                "O provedor WebView não oferece suporte à limpeza segura deste perfil."
            )
            is ProfileCleanupResult.Failed -> return DeleteBoxResult.Failed(cleanup.reason)
        }

        return if (repository.deleteMetadata(id)) {
            DeleteBoxResult.Deleted
        } else {
            DeleteBoxResult.NotFound
        }
    }
}
