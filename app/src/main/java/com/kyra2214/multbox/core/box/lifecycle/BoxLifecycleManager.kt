package com.kyra2214.multbox.core.box.lifecycle

import com.kyra2214.multbox.core.box.model.BoxLifecycleState
import com.kyra2214.multbox.core.box.repository.BoxRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BoxLifecycleManager(
    private val repository: BoxRepository,
    private val resources: BoxResourceManager,
    private val scope: CoroutineScope
) {
    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    suspend fun updateActiveLimit(limit: Int) {
        safely {
            resources.updateLimit(limit).forEach { suspendRecord(it) }
        }
    }

    fun activate(boxId: String) {
        scope.launch {
            safely {
                val evicted = resources.acquire(boxId)
                evicted.forEach { suspendRecord(it) }

                val profile = repository.findById(boxId) ?: run {
                    resources.release(boxId)
                    return@safely
                }

                val ready = when (profile.lifecycleState) {
                    BoxLifecycleState.ARCHIVED,
                    BoxLifecycleState.ERROR -> profile.transitionTo(BoxLifecycleState.CREATED)
                    else -> profile
                }
                repository.update(ready.transitionTo(BoxLifecycleState.ACTIVE))
            }
        }
    }

    fun suspend(boxId: String) {
        scope.launch {
            safely {
                resources.release(boxId)
                suspendRecord(boxId)
            }
        }
    }

    fun markError(boxId: String, message: String) {
        scope.launch {
            safely {
                resources.release(boxId)
                val profile = repository.findById(boxId) ?: return@safely
                if (profile.lifecycleState.canTransitionTo(BoxLifecycleState.ERROR)) {
                    repository.update(profile.markError(message))
                }
            }
        }
    }

    suspend fun recoverAfterProcessRestart() {
        safely {
            repository.observeAll().first()
                .filter { it.lifecycleState == BoxLifecycleState.ACTIVE }
                .forEach { stale ->
                    repository.update(stale.transitionTo(BoxLifecycleState.SUSPENDED))
                }
        }
    }

    fun clearLastError() {
        _lastError.value = null
    }

    private suspend fun suspendRecord(boxId: String) {
        val profile = repository.findById(boxId) ?: return
        if (profile.lifecycleState == BoxLifecycleState.ACTIVE) {
            repository.update(profile.transitionTo(BoxLifecycleState.SUSPENDED))
        }
    }

    private suspend fun safely(action: suspend () -> Unit) {
        try {
            action()
            _lastError.value = null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _lastError.value = error.message ?: "Falha ao atualizar o estado da Box."
        }
    }
}
