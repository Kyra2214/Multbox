package com.kyra2214.multbox.core.session

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

class SessionManager(
    private val repository: SessionRepository,
    private val scope: CoroutineScope
) {
    private val pendingSaves = ConcurrentHashMap<String, Job>()
    private val writeLocks = ConcurrentHashMap<String, Mutex>()
    private val _lastSaveError = MutableStateFlow<String?>(null)
    val lastSaveError: StateFlow<String?> = _lastSaveError.asStateFlow()

    fun scheduleSnapshotSave(snapshot: BoxSessionSnapshot) {
        pendingSaves.remove(snapshot.boxId)?.cancel()
        val job = scope.launch {
            delay(SAVE_DEBOUNCE_MILLIS)
            persistSafely(snapshot)
        }
        pendingSaves[snapshot.boxId] = job
        job.invokeOnCompletion {
            pendingSaves.remove(snapshot.boxId, job)
        }
    }

    fun saveSnapshotImmediately(snapshot: BoxSessionSnapshot) {
        pendingSaves.remove(snapshot.boxId)?.cancel()
        val job = scope.launch {
            persistSafely(snapshot)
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
        persistSafely(snapshot)
    }

    suspend fun restoreSnapshot(boxId: String): BoxSessionSnapshot? =
        repository.getSnapshot(boxId)

    suspend fun deleteSnapshot(boxId: String) {
        pendingSaves.remove(boxId)?.cancel()
        lockFor(boxId).withLock {
            repository.deleteSnapshot(boxId)
        }
    }

    fun clearLastSaveError() {
        _lastSaveError.value = null
    }

    fun cancelPendingSaves() {
        pendingSaves.values.forEach { it.cancel() }
        pendingSaves.clear()
    }

    private suspend fun persistSafely(snapshot: BoxSessionSnapshot) {
        try {
            lockFor(snapshot.boxId).withLock {
                repository.saveSnapshot(snapshot)
            }
            _lastSaveError.value = null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _lastSaveError.value = error.message ?: "Não foi possível salvar o estado da navegação."
        }
    }

    private fun lockFor(boxId: String): Mutex =
        writeLocks.getOrPut(boxId) { Mutex() }

    private companion object {
        const val SAVE_DEBOUNCE_MILLIS = 450L
    }
}
