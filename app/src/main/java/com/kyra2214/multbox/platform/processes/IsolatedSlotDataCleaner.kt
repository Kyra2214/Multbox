package com.kyra2214.multbox.platform.processes

import android.content.Context
import com.kyra2214.multbox.core.box.BoxProfileDataCleaner
import com.kyra2214.multbox.core.box.ProfileCleanupResult
import com.kyra2214.multbox.core.isolation.WorkerProcessSlot
import com.kyra2214.multbox.core.isolation.WorkerSlotAllocator
import java.io.File
import java.nio.file.Files

/**
 * Cleaner for Boxes running in isolated worker processes (fallback strategy).
 *
 * [deleteProfile] wipes the WebView data directories of the Box's slot while keeping the
 * Box bound to it (used by reset/disconnect). [releaseSlot] must be called after the Box
 * metadata was deleted: it frees the slot only after the data was wiped.
 *
 * Only directories whose name is exactly the slot suffix, or ends with `_<suffix>`, are removed
 * (the suffix is unique per slot). Directories are searched under the app data and cache roots
 * up to a small depth because the exact Chromium layout may vary by WebView version; symbolic
 * links are never followed. The slot's worker process must not be running.
 */
class IsolatedSlotDataCleaner(
    private val context: Context,
    private val allocator: WorkerSlotAllocator
) : BoxProfileDataCleaner {

    override fun deleteProfile(boxId: String, generation: Int): ProfileCleanupResult {
        val slot = allocator.slotOf(boxId) ?: return ProfileCleanupResult.RemovedOrAbsent
        if (WorkerProcessInspector.isRunning(context, slot)) {
            return ProfileCleanupResult.Failed(
                "Feche a Box isolada antes de apagar os dados dela."
            )
        }
        return try {
            wipe(slot)
            ProfileCleanupResult.RemovedOrAbsent
        } catch (error: Exception) {
            ProfileCleanupResult.Failed(error.message ?: "Não foi possível apagar os dados do slot isolado.")
        }
    }

    /** Unbinds the Box and returns its slot to the pool, but only after the data is gone. */
    fun releaseSlot(boxId: String): Boolean {
        val slot = allocator.slotOf(boxId) ?: return true
        if (WorkerProcessInspector.isRunning(context, slot)) return false
        return try {
            allocator.release(boxId)
            wipe(slot)
            allocator.confirmWiped(slot)
            true
        } catch (error: Exception) {
            // The slot stays dirty and unavailable; data cannot leak to another Box.
            false
        }
    }

    private fun wipe(slot: WorkerProcessSlot) {
        val roots = listOfNotNull(context.dataDir, context.cacheDir, context.codeCacheDir)
        val failures = mutableListOf<String>()
        roots.forEach { root -> collect(root, slot.dataDirectorySuffix, depth = 0, failures = failures) }
        check(failures.isEmpty()) { "Não foi possível remover: ${failures.joinToString()}" }
    }

    private fun collect(dir: File, suffix: String, depth: Int, failures: MutableList<String>) {
        if (depth > MAX_DEPTH || Files.isSymbolicLink(dir.toPath())) return
        dir.listFiles().orEmpty().forEach { child ->
            if (!child.isDirectory || Files.isSymbolicLink(child.toPath())) return@forEach
            if (child.name == suffix || child.name.endsWith("_$suffix")) {
                if (!child.deleteRecursively()) failures += child.name
            } else {
                collect(child, suffix, depth + 1, failures)
            }
        }
    }

    private companion object {
        const val MAX_DEPTH = 3
    }
}
