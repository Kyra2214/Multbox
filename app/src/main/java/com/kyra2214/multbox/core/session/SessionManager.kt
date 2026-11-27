package com.kyra2214.multbox.core.session

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SessionManager(
    private val repository: SessionRepository,
    private val scope: CoroutineScope
) {
    private val pendingSaves = mutableMapOf<String, Job>()

    fun scheduleSnapshotSave(snapshot: BoxSessionSnapshot) {
        pendingSaves[snapshot.boxId]?.cancel()
        pendingSaves[snapshot.boxId] = scope.launch {
            delay(SAVE_DEBOUNCE_MILLIS)
            repository.saveSnapshot(snapshot)
            pendingSaves.remove(snapshot.boxId)
        }
    }

    suspend fun flushSnapshot(snapshot: BoxSessionSnapshot) {
        pendingSaves.remove(snapshot.boxId)?.cancel()
        repository.saveSnapshot(snapshot)
    }

    suspend fun restoreSnapshot(boxId: String): BoxSessionSnapshot? =
        repository.getSnapshot(boxId)

    suspend fun deleteSnapshot(boxId: String) {
        pendingSaves.remove(boxId)?.cancel()
        repository.deleteSnapshot(boxId)
    }

    fun cancelPendingSaves() {
        pendingSaves.values.forEach(Job::cancel)
        pendingSaves.clear()
    }

    private companion object {
        const val SAVE_DEBOUNCE_MILLIS = 450L
    }
}
