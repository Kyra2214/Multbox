package com.kyra2214.multbox.core.box.usecase

import com.kyra2214.multbox.core.box.BoxProfileDataCleaner
import com.kyra2214.multbox.core.box.ProfileCleanupResult
import com.kyra2214.multbox.core.box.repository.BoxRepository
import com.kyra2214.multbox.core.box.model.BoxLifecycleState
import com.kyra2214.multbox.core.session.SessionRepository
import com.kyra2214.multbox.core.identity.AccountAssociationRepository
import kotlinx.coroutines.CancellationException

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
    private val accountRepository: AccountAssociationRepository,
    private val onMetadataDeleted: ((String) -> Unit)? = null
) {
    suspend operator fun invoke(
        id: String,
        confirmed: Boolean
    ): DeleteBoxResult {
        if (!confirmed) return DeleteBoxResult.Cancelled
        val profile = repository.findById(id) ?: return DeleteBoxResult.NotFound
        if (profile.lifecycleState == BoxLifecycleState.ACTIVE) {
            return DeleteBoxResult.Failed(
                "Feche a Box antes de excluí-la para liberar o perfil de navegação."
            )
        }

        when (val cleanup = profileDataCleaner.deleteProfile(id, profile.profileGeneration)) {
            ProfileCleanupResult.RemovedOrAbsent -> Unit
            ProfileCleanupResult.Unsupported -> return DeleteBoxResult.Failed(
                "O provedor WebView não oferece suporte à limpeza segura deste perfil."
            )
            is ProfileCleanupResult.Failed -> return DeleteBoxResult.Failed(cleanup.reason)
        }

        return try {
            if (!repository.deleteMetadata(id)) {
                DeleteBoxResult.NotFound
            } else {
                sessionRepository.deleteSnapshot(id)
                accountRepository.deleteForBox(id)
                // Frees an isolated worker slot (fallback strategy) only after its data was wiped.
                onMetadataDeleted?.invoke(id)
                DeleteBoxResult.Deleted
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            DeleteBoxResult.Failed(error.message ?: "Não foi possível concluir a exclusão da Box.")
        }
    }
}
