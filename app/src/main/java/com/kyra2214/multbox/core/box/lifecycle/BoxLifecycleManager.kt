package com.kyra2214.multbox.core.box.lifecycle

import com.kyra2214.multbox.core.box.model.BoxLifecycleState
import com.kyra2214.multbox.core.box.repository.BoxRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BoxLifecycleManager(
    private val repository: BoxRepository,
    private val resources: BoxResourceManager,
    private val scope: CoroutineScope
) {
    suspend fun updateActiveLimit(limit: Int) {
        resources.updateLimit(limit).forEach(::suspendRecord)
    }

    fun activate(boxId: String) {
        scope.launch {
            val evicted = resources.acquire(boxId)
            evicted.forEach(::suspendRecord)

            val profile = repository.findById(boxId) ?: run {
                resources.release(boxId)
                return@launch
            }

            val ready = when (profile.lifecycleState) {
                BoxLifecycleState.ARCHIVED,
                BoxLifecycleState.ERROR -> profile.transitionTo(BoxLifecycleState.CREATED)
                else -> profile
            }
            repository.update(ready.transitionTo(BoxLifecycleState.ACTIVE))
        }
    }

    fun suspend(boxId: String) {
        scope.launch {
            resources.release(boxId)
            suspendRecord(boxId)
        }
    }

    fun markError(boxId: String, message: String) {
        scope.launch {
            resources.release(boxId)
            val profile = repository.findById(boxId) ?: return@launch
            if (profile.lifecycleState.canTransitionTo(BoxLifecycleState.ERROR)) {
                repository.update(profile.markError(message))
            }
        }
    }

    suspend fun recoverAfterProcessRestart() {
        repository.observeAll().first()
            .filter { it.lifecycleState == BoxLifecycleState.ACTIVE }
            .forEach { stale ->
                repository.update(stale.transitionTo(BoxLifecycleState.SUSPENDED))
            }
    }

    private suspend fun suspendRecord(boxId: String) {
        val profile = repository.findById(boxId) ?: return
        if (profile.lifecycleState == BoxLifecycleState.ACTIVE) {
            repository.update(profile.transitionTo(BoxLifecycleState.SUSPENDED))
        }
    }
}
