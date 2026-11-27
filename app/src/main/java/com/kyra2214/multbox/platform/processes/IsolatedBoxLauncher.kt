package com.kyra2214.multbox.platform.processes

import android.content.Context
import android.content.Intent
import com.kyra2214.multbox.core.isolation.SlotAllocation
import com.kyra2214.multbox.core.isolation.WorkerProcessSlot
import com.kyra2214.multbox.core.isolation.WorkerSlotAllocator

sealed interface IsolatedLaunchResult {
    data class Launched(val slot: WorkerProcessSlot) : IsolatedLaunchResult
    data object PoolExhausted : IsolatedLaunchResult
    data class Rejected(val reason: String) : IsolatedLaunchResult
}

/**
 * Starts a Box in its dedicated worker process. Runs in the main process only.
 * The slot is bound to the Box permanently, so the Box always returns to the same data directory.
 */
class IsolatedBoxLauncher(private val allocator: WorkerSlotAllocator) {
    fun launch(
        context: Context,
        boxId: String,
        startUrl: String,
        providerKey: String = "",
        boxName: String = "",
        scrollX: Int = 0,
        scrollY: Int = 0,
        thirdPartyCookiesEnabled: Boolean = false
    ): IsolatedLaunchResult {
        if (!IsolatedBoxActivity.isSafeHttpsUrl(startUrl)) {
            return IsolatedLaunchResult.Rejected("A URL inicial deve ser HTTPS e sem credenciais.")
        }
        val allocation = try {
            allocator.allocate(boxId)
        } catch (error: IllegalArgumentException) {
            return IsolatedLaunchResult.Rejected(error.message ?: "Box inválida.")
        } catch (error: IllegalStateException) {
            return IsolatedLaunchResult.Rejected(error.message ?: "Falha ao registrar o slot.")
        }
        return when (allocation) {
            SlotAllocation.PoolExhausted -> IsolatedLaunchResult.PoolExhausted
            is SlotAllocation.Assigned -> {
                context.startActivity(
                    Intent(context, activityClass(allocation.slot))
                        .putExtra(IsolatedBoxActivity.EXTRA_BOX_ID, boxId)
                        .putExtra(IsolatedBoxActivity.EXTRA_URL, startUrl)
                        .putExtra(IsolatedBoxActivity.EXTRA_PROVIDER_KEY, providerKey)
                        .putExtra(IsolatedBoxActivity.EXTRA_BOX_NAME, boxName)
                        .putExtra(IsolatedBoxActivity.EXTRA_SCROLL_X, scrollX)
                        .putExtra(IsolatedBoxActivity.EXTRA_SCROLL_Y, scrollY)
                        .putExtra(IsolatedBoxActivity.EXTRA_THIRD_PARTY_COOKIES, thirdPartyCookiesEnabled)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                IsolatedLaunchResult.Launched(allocation.slot)
            }
        }
    }

    companion object {
        fun activityClass(slot: WorkerProcessSlot): Class<out IsolatedBoxActivity> = when (slot.index) {
            0 -> IsolatedBoxActivity0::class.java
            1 -> IsolatedBoxActivity1::class.java
            2 -> IsolatedBoxActivity2::class.java
            3 -> IsolatedBoxActivity3::class.java
            else -> error("No worker activity declared for slot ${slot.index}")
        }
    }
}
