package com.kyra2214.multbox.core.box.lifecycle

/**
 * Tracks active browser workers. The initial MVP keeps one WebView active at a time;
 * saved Boxes remain available and are recreated from their persistent profiles.
 */
class BoxResourceManager(
    initialMaxActiveBoxes: Int = 1
) {
    private val lock = Any()
    private val activeBoxIds = LinkedHashSet<String>()
    @Volatile
    var maxActiveBoxes: Int = initialMaxActiveBoxes
        private set

    init {
        require(initialMaxActiveBoxes >= 1) { "At least one active Box slot is required." }
    }

    fun acquire(boxId: String): List<String> = synchronized(lock) {
        if (boxId in activeBoxIds) return@synchronized emptyList()

        val evicted = mutableListOf<String>()
        while (activeBoxIds.size >= maxActiveBoxes) {
            val oldest = activeBoxIds.first()
            activeBoxIds.remove(oldest)
            evicted += oldest
        }
        activeBoxIds += boxId
        evicted
    }

    fun updateLimit(newLimit: Int): List<String> = synchronized(lock) {
        require(newLimit >= 1) { "At least one active Box slot is required." }
        maxActiveBoxes = newLimit
        val evicted = mutableListOf<String>()
        while (activeBoxIds.size > maxActiveBoxes) {
            val oldest = activeBoxIds.first()
            activeBoxIds.remove(oldest)
            evicted += oldest
        }
        evicted
    }

    fun release(boxId: String) {
        synchronized(lock) {
            activeBoxIds.remove(boxId)
        }
    }

    fun activeIds(): Set<String> = synchronized(lock) {
        activeBoxIds.toSet()
    }
}
