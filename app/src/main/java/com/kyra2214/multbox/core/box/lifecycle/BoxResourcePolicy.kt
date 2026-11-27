package com.kyra2214.multbox.core.box.lifecycle

import com.kyra2214.multbox.platform.system.MemorySnapshot

class BoxResourcePolicy {
    fun recommendedActiveBoxLimit(memory: MemorySnapshot): Int {
        if (memory.lowMemory) return 1
        if (memory.availableSystemBytes < MIN_AVAILABLE_FOR_TWO_BOXES) return 1
        if (memory.appHeapUsageRatio >= MAX_HEAP_RATIO_FOR_TWO_BOXES) return 1

        return if (
            memory.totalSystemBytes >= MIN_TOTAL_FOR_TWO_BOXES &&
            memory.availableSystemBytes >= MIN_AVAILABLE_FOR_TWO_BOXES &&
            memory.appHeapMaxBytes >= MIN_APP_HEAP_FOR_TWO_BOXES
        ) {
            2
        } else {
            1
        }
    }

    private companion object {
        const val MIN_TOTAL_FOR_TWO_BOXES = 6L * 1024L * 1024L * 1024L
        const val MIN_AVAILABLE_FOR_TWO_BOXES = 2L * 1024L * 1024L * 1024L
        const val MIN_APP_HEAP_FOR_TWO_BOXES = 512L * 1024L * 1024L
        const val MAX_HEAP_RATIO_FOR_TWO_BOXES = 0.65
    }
}
