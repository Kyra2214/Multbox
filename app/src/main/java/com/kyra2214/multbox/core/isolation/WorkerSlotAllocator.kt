package com.kyra2214.multbox.core.isolation

/**
 * Persistent state of the worker pool.
 *
 * - [assignments]: Box id -> slot index. A Box keeps its slot for life, because the WebView
 *   data directory belongs to the slot, not to the Box.
 * - [dirtySlots]: slots whose Box was released but whose data directory was not confirmed
 *   wiped yet. A dirty slot is never handed to another Box, so data cannot leak between Boxes.
 */
data class WorkerSlotState(
    val assignments: Map<String, Int> = emptyMap(),
    val dirtySlots: Set<Int> = emptySet()
)

interface WorkerSlotStore {
    fun load(): WorkerSlotState
    fun save(state: WorkerSlotState)
}

sealed interface SlotAllocation {
    data class Assigned(val slot: WorkerProcessSlot, val newlyAssigned: Boolean) : SlotAllocation
    /** All slots are taken or awaiting data wipe; the Box cannot be isolated by fallback. */
    data object PoolExhausted : SlotAllocation
}

/**
 * Binds Boxes to worker slots. Runs only in the main process.
 */
class WorkerSlotAllocator(private val store: WorkerSlotStore) {
    private var state: WorkerSlotState = sanitize(store.load())

    @Synchronized
    fun slotOf(boxId: String): WorkerProcessSlot? =
        state.assignments[boxId]?.let(::WorkerProcessSlot)

    @Synchronized
    fun allocate(boxId: String): SlotAllocation {
        require(boxId.isNotBlank()) { "boxId must not be blank" }
        require(isStorableBoxId(boxId)) { "boxId contains unsupported characters" }

        state.assignments[boxId]?.let {
            return SlotAllocation.Assigned(WorkerProcessSlot(it), newlyAssigned = false)
        }

        val used = state.assignments.values.toSet() + state.dirtySlots
        val free = (0 until WorkerProcessSlot.MAX_SLOTS).firstOrNull { it !in used }
            ?: return SlotAllocation.PoolExhausted

        commit(state.copy(assignments = state.assignments + (boxId to free)))
        return SlotAllocation.Assigned(WorkerProcessSlot(free), newlyAssigned = true)
    }

    /**
     * Unbinds a Box. The slot becomes dirty: it stays unavailable until [confirmWiped].
     * Returns the slot whose data directory the caller must wipe, or `null` if the Box had none.
     */
    @Synchronized
    fun release(boxId: String): WorkerProcessSlot? {
        val index = state.assignments[boxId] ?: return null
        commit(
            WorkerSlotState(
                assignments = state.assignments - boxId,
                dirtySlots = state.dirtySlots + index
            )
        )
        return WorkerProcessSlot(index)
    }

    /** Declares that the slot's data directory was removed with its process stopped. */
    @Synchronized
    fun confirmWiped(slot: WorkerProcessSlot): Boolean {
        if (slot.index !in state.dirtySlots) return false
        commit(state.copy(dirtySlots = state.dirtySlots - slot.index))
        return true
    }

    @Synchronized
    fun snapshot(): WorkerSlotState = state

    private fun commit(next: WorkerSlotState) {
        store.save(next)
        state = next
    }

    private fun sanitize(raw: WorkerSlotState): WorkerSlotState {
        val seen = mutableSetOf<Int>()
        val valid = raw.assignments.filter { (id, index) ->
            id.isNotBlank() && isStorableBoxId(id) &&
                index in 0 until WorkerProcessSlot.MAX_SLOTS && seen.add(index)
        }
        val dirty = raw.dirtySlots.filter { it in 0 until WorkerProcessSlot.MAX_SLOTS && it !in seen }.toSet()
        return WorkerSlotState(valid, dirty)
    }

    private fun isStorableBoxId(id: String): Boolean = id.none { it == '=' || it == '\n' || it == ';' }
}
