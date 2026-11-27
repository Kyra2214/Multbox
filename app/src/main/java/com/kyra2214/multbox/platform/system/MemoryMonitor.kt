package com.kyra2214.multbox.platform.system

import android.app.ActivityManager
import android.content.Context

data class MemorySnapshot(
    val totalSystemBytes: Long,
    val availableSystemBytes: Long,
    val appHeapUsedBytes: Long,
    val appHeapMaxBytes: Long,
    val lowMemory: Boolean
) {
    val appHeapUsageRatio: Double
        get() = if (appHeapMaxBytes <= 0L) 1.0
        else appHeapUsedBytes.toDouble() / appHeapMaxBytes.toDouble()
}

class MemoryMonitor(context: Context) {
    private val activityManager =
        context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

    fun snapshot(): MemorySnapshot {
        val systemMemory = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(systemMemory)

        val runtime = Runtime.getRuntime()
        val heapUsed = runtime.totalMemory() - runtime.freeMemory()

        return MemorySnapshot(
            totalSystemBytes = systemMemory.totalMem,
            availableSystemBytes = systemMemory.availMem,
            appHeapUsedBytes = heapUsed,
            appHeapMaxBytes = runtime.maxMemory(),
            lowMemory = systemMemory.lowMemory
        )
    }
}
