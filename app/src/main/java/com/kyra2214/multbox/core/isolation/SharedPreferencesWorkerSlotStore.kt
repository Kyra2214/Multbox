package com.kyra2214.multbox.core.isolation

import android.content.Context

/** Main-process-only persistence of the worker slot bindings. */
class SharedPreferencesWorkerSlotStore(context: Context) : WorkerSlotStore {
    private val prefs = context.applicationContext
        .getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override fun load(): WorkerSlotState {
        val assignments = prefs.getString(KEY_ASSIGNMENTS, "").orEmpty()
            .lineSequence()
            .mapNotNull { line ->
                val separator = line.lastIndexOf('=')
                if (separator <= 0) return@mapNotNull null
                val index = line.substring(separator + 1).toIntOrNull() ?: return@mapNotNull null
                line.substring(0, separator) to index
            }
            .toMap()
        val dirty = prefs.getString(KEY_DIRTY, "").orEmpty()
            .split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
        return WorkerSlotState(assignments, dirty)
    }

    override fun save(state: WorkerSlotState) {
        val saved = prefs.edit()
            .putString(KEY_ASSIGNMENTS, state.assignments.entries.joinToString("\n") { "${it.key}=${it.value}" })
            .putString(KEY_DIRTY, state.dirtySlots.sorted().joinToString(","))
            .commit()
        check(saved) { "Could not persist worker slot bindings." }
    }

    private companion object {
        const val FILE = "multbox_worker_slots"
        const val KEY_ASSIGNMENTS = "assignments"
        const val KEY_DIRTY = "dirty_slots"
    }
}
