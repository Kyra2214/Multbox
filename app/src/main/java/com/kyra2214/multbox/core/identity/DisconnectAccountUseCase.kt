package com.kyra2214.multbox.core.identity

import com.kyra2214.multbox.core.box.BoxProfileDataCleaner
import com.kyra2214.multbox.core.box.ProfileCleanupResult
import com.kyra2214.multbox.core.box.repository.BoxRepository
import com.kyra2214.multbox.core.box.model.BoxLifecycleState
import com.kyra2214.multbox.core.session.SessionRepository
import kotlinx.coroutines.CancellationException

sealed interface DisconnectAccountResult {
    data object Disconnected : DisconnectAccountResult
    data object Cancelled : DisconnectAccountResult
    data object NotFound : DisconnectAccountResult
    data class Failed(val reason: String) : DisconnectAccountResult
}

class DisconnectAccountUseCase(
    private val boxRepository: BoxRepository,
    private val accountRepository: AccountAssociationRepository,
    private val sessionRepository: SessionRepository,
    private val profileDataCleaner: BoxProfileDataCleaner
) {
    suspend operator fun invoke(
        boxId: String,
        providerKey: String,
        confirmed: Boolean
    ): DisconnectAccountResult {
        if (!confirmed) return DisconnectAccountResult.Cancelled
        val box = boxRepository.findById(boxId) ?: return DisconnectAccountResult.NotFound
        if (accountRepository.find(boxId, providerKey) == null) {
            return DisconnectAccountResult.NotFound
        }
        val reset = try {
            box.resetProfile()
        } catch (error: IllegalArgumentException) {
            return DisconnectAccountResult.Failed(
                error.message ?: "Feche a Box antes de desconectar a conta."
            )
        }
        if (box.lifecycleState == BoxLifecycleState.ACTIVE) {
            return DisconnectAccountResult.Failed(
                "Feche a Box antes de desconectar a conta."
            )
        }

        when (val cleanup = profileDataCleaner.deleteProfile(boxId, box.profileGeneration)) {
            ProfileCleanupResult.RemovedOrAbsent -> Unit
            ProfileCleanupResult.Unsupported -> return DisconnectAccountResult.Failed(
                "O provedor WebView não oferece suporte à limpeza segura deste perfil."
            )
            is ProfileCleanupResult.Failed -> return DisconnectAccountResult.Failed(cleanup.reason)
        }

        return try {
            boxRepository.update(reset)
            accountRepository.delete(boxId, providerKey)
            sessionRepository.deleteSnapshot(boxId)
            DisconnectAccountResult.Disconnected
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            DisconnectAccountResult.Failed(
                error.message ?: "Não foi possível desconectar a conta desta Box."
            )
        }
    }
}
