package com.kyra2214.multbox.core.box.usecase

import com.kyra2214.multbox.core.box.BoxProfileDataCleaner
import com.kyra2214.multbox.core.box.ProfileCleanupResult
import com.kyra2214.multbox.core.box.model.BoxLifecycleState
import com.kyra2214.multbox.core.box.repository.BoxRepository
import com.kyra2214.multbox.core.session.SessionRepository
import com.kyra2214.multbox.core.identity.AccountAssociationRepository
import com.kyra2214.multbox.core.identity.AccountSessionStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CancellationException

sealed interface ResetBoxStorageResult {
    data object Reset : ResetBoxStorageResult
    data object Cancelled : ResetBoxStorageResult
    data object NotFound : ResetBoxStorageResult
    data class Failed(val reason: String) : ResetBoxStorageResult
}

class ResetBoxStorageUseCase(
    private val repository: BoxRepository,
    private val profileDataCleaner: BoxProfileDataCleaner,
    private val sessionRepository: SessionRepository,
    private val accountRepository: AccountAssociationRepository
) {
    suspend operator fun invoke(
        id: String,
        confirmed: Boolean
    ): ResetBoxStorageResult {
        if (!confirmed) return ResetBoxStorageResult.Cancelled
        val current = repository.findById(id) ?: return ResetBoxStorageResult.NotFound
        val reset = try {
            current.resetProfile()
        } catch (error: IllegalArgumentException) {
            return ResetBoxStorageResult.Failed(
                error.message ?: "Feche a Box antes de limpar os dados do perfil."
            )
        }
        if (current.lifecycleState == BoxLifecycleState.ACTIVE) {
            return ResetBoxStorageResult.Failed(
                "Feche a Box antes de limpar os dados do perfil."
            )
        }

        when (val cleanup = profileDataCleaner.deleteProfile(id, current.profileGeneration)) {
            ProfileCleanupResult.RemovedOrAbsent -> Unit
            ProfileCleanupResult.Unsupported -> return ResetBoxStorageResult.Failed(
                "O provedor WebView não oferece suporte à limpeza segura deste perfil."
            )
            is ProfileCleanupResult.Failed -> return ResetBoxStorageResult.Failed(cleanup.reason)
        }

        return try {
            repository.update(reset)
            sessionRepository.deleteSnapshot(id)
            accountRepository.observeForBox(id).first().forEach { association ->
                accountRepository.save(
                    association.copy(
                        sessionStatus = AccountSessionStatus.DISCONNECTED,
                        updatedAtEpochMillis = System.currentTimeMillis()
                    )
                )
            }
            ResetBoxStorageResult.Reset
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            ResetBoxStorageResult.Failed(error.message ?: "Não foi possível redefinir o perfil.")
        }
    }
}
