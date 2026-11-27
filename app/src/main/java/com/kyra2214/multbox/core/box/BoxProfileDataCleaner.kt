package com.kyra2214.multbox.core.box

sealed interface ProfileCleanupResult {
    data object RemovedOrAbsent : ProfileCleanupResult
    data object Unsupported : ProfileCleanupResult
    data class Failed(val reason: String) : ProfileCleanupResult
}

fun interface BoxProfileDataCleaner {
    fun deleteProfile(boxId: String, generation: Int = 0): ProfileCleanupResult
}
