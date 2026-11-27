package com.kyra2214.multbox.core.session

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class SessionManager(
    private val repository: SessionRepository,
    private val scope: CoroutineScope
) {
    private val pendingSaves = ConcurrentHashMap<String, Job>()

    fun scheduleSnapshotSave(snapshot: BoxSessionSnapshot) {
        pendingSaves.remove(snapshot.boxId)?.cancel()
        val job = scope.launch {
            delay(SAVE_DEBOUNCE_MILLIS)
            repository.saveSnapshot(snapshot)
        }
        pendingSaves[snapshot.boxId] = job
        job.invokeOnCompletion {
            pendingSaves.remove(snapshot.boxId, job)
        }
    }

    fun saveSnapshotImmediately(snapshot: BoxSessionSnapshot) {
        pendingSaves.remove(snapshot.boxId)?.cancel()
        val job = scope.launch {
            repository.saveSnapshot(snapshot)
        }
        pendingSaves[snapshot.boxId] = job
        job.invokeOnCompletion {
            pendingSaves.remove(snapshot.boxId, job)
        }
    }

    suspend fun awaitPendingSave(boxId: String) {
        pendingSaves[boxId]?.join()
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
        pendingSaves.values.forEach { it.cancel() }
        pendingSaves.clear()
    }

    private companion object {
        const val SAVE_DEBOUNCE_MILLIS = 450L
    }
}
