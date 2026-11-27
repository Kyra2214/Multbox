package com.kyra2214.multbox.platform.processes

import android.app.ActivityManager
import android.content.Context
import com.kyra2214.multbox.core.isolation.WorkerProcessSlot

object WorkerProcessInspector {
    /**
     * `true` if the worker process of [slot] is currently alive. Used to refuse destructive
     * actions while the slot's WebView data directory may still be in use.
     */
    fun isRunning(context: Context, slot: WorkerProcessSlot): Boolean {
        val manager = context.applicationContext
            .getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val name = slot.fullProcessName(context.packageName)
        return manager.runningAppProcesses.orEmpty().any { it.processName == name }
    }
}
