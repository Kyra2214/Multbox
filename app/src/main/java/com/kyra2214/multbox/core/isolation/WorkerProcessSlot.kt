package com.kyra2214.multbox.core.isolation

/**
 * Pure model of the finite pool of isolated worker processes used by the fallback
 * isolation strategy (used only when the installed WebView provider lacks MULTI_PROFILE).
 *
 * A slot maps one-to-one to an `android:process` name declared in the manifest and to one
 * WebView data directory suffix. `WebView.setDataDirectorySuffix()` is per process, so the
 * mapping must be deterministic and must never be shared between slots.
 *
 * This class contains no Android dependencies so the naming rules stay deterministic.
 */
data class WorkerProcessSlot(val index: Int) {
    init {
        require(index in 0 until MAX_SLOTS) { "Worker slot index out of range: $index" }
    }

    /** Process name suffix as written in the manifest, e.g. `:multbox_worker_0`. */
    val manifestProcessName: String
        get() = ":$NAME_PREFIX$index"

    /** Value passed to `WebView.setDataDirectorySuffix()` for this slot. */
    val dataDirectorySuffix: String
        get() = "$NAME_PREFIX$index"

    /** Full process name reported by the system for the given application package. */
    fun fullProcessName(packageName: String): String {
        require(packageName.isNotBlank()) { "packageName must not be blank" }
        return packageName + manifestProcessName
    }

    companion object {
        /** Upper bound of declared worker processes. Must match IsolatedBoxActivity0..N in the manifest. */
        const val MAX_SLOTS = 4
        const val NAME_PREFIX = "multbox_worker_"

        fun all(): List<WorkerProcessSlot> = (0 until MAX_SLOTS).map(::WorkerProcessSlot)

        /**
         * Resolves the slot for the current process name, or `null` for the main process
         * and for any process that is not a declared Multbox worker.
         */
        fun fromProcessName(processName: String?, packageName: String): WorkerProcessSlot? {
            if (processName.isNullOrBlank() || packageName.isBlank()) return null
            val prefix = "$packageName:$NAME_PREFIX"
            if (!processName.startsWith(prefix)) return null
            val index = processName.removePrefix(prefix).toIntOrNull() ?: return null
            if (index !in 0 until MAX_SLOTS) return null
            // Reject non-canonical forms such as "01" or "+1" so each slot has one name.
            if (index.toString() != processName.removePrefix(prefix)) return null
            return WorkerProcessSlot(index)
        }
    }
}
