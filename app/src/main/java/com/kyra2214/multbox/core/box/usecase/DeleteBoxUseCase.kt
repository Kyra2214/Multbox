package com.kyra2214.multbox.core.box.usecase

import com.kyra2214.multbox.core.box.BoxProfileDataCleaner
import com.kyra2214.multbox.core.box.ProfileCleanupResult
import com.kyra2214.multbox.core.box.repository.BoxRepository
import com.kyra2214.multbox.core.session.SessionRepository
import com.kyra2214.multbox.core.identity.AccountAssociationRepository

sealed interface DeleteBoxResult {
    data object Deleted : DeleteBoxResult
    data object Cancelled : DeleteBoxResult
    data object NotFound : DeleteBoxResult
    data class Failed(val reason: String) : DeleteBoxResult
}

class DeleteBoxUseCase(
    private val repository: BoxRepository,
    private val profileDataCleaner: BoxProfileDataCleaner,
    private val sessionRepository: SessionRepository,
    private val accountRepository: AccountAssociationRepository
) {
    suspend operator fun invoke(
        id: String,
        confirmed: Boolean
    ): DeleteBoxResult {
        if (!confirmed) return DeleteBoxResult.Cancelled
        val profile = repository.findById(id) ?: return DeleteBoxResult.NotFound

        when (val cleanup = profileDataCleaner.deleteProfile(id, profile.profileGeneration)) {
            ProfileCleanupResult.RemovedOrAbsent -> Unit
            ProfileCleanupResult.Unsupported -> return DeleteBoxResult.Failed(
                "O provedor WebView não oferece suporte à limpeza segura deste perfil."
            )
            is ProfileCleanupResult.Failed -> return DeleteBoxResult.Failed(cleanup.reason)
        }

        return if (repository.deleteMetadata(id)) {
            sessionRepository.deleteSnapshot(id)
            accountRepository.deleteForBox(id)
            DeleteBoxResult.Deleted
        } else {
            DeleteBoxResult.NotFound
        }
    }
}
