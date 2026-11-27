package com.kyra2214.multbox.core.isolation

import com.kyra2214.multbox.core.session.BoxSessionSnapshot
import java.net.URI

/** Context document sent by a worker, already validated. */
data class IsolatedContextPayload(
    val boxId: String,
    val providerKey: String,
    val projectName: String,
    val title: String,
    val sourceUrl: String,
    val markdown: String
)

/**
 * Validates session snapshots sent by worker processes before they reach the database.
 * Workers are separate processes of the same app, but their input is still treated as untrusted.
 */
object IsolatedSnapshotValidator {
    const val MAX_URL_LENGTH = 4096
    const val MAX_TITLE_LENGTH = 512
    const val MAX_SCROLL = 10_000_000

    fun isSafeHttpsUrl(url: String?): Boolean {
        if (url.isNullOrBlank() || url.length > MAX_URL_LENGTH) return false
        val uri = try { URI(url) } catch (_: Exception) { return false }
        return uri.scheme.equals("https", ignoreCase = true) &&
            !uri.host.isNullOrBlank() &&
            uri.userInfo == null
    }

    /** Binder transactions share a ~1 MB buffer; strings use 2 bytes per char, so stay well below it. */
    const val MAX_CONTEXT_CHARS = 250_000
    const val MAX_PROJECT_NAME = 200

    fun validateContext(
        senderSlot: WorkerProcessSlot?,
        boundSlot: WorkerProcessSlot?,
        boxId: String?,
        providerKey: String?,
        projectName: String?,
        title: String?,
        sourceUrl: String?,
        markdown: String?
    ): IsolatedContextPayload? {
        if (senderSlot == null || boundSlot == null || senderSlot != boundSlot) return null
        if (boxId.isNullOrBlank() || providerKey.isNullOrBlank()) return null
        if (!isSafeHttpsUrl(sourceUrl)) return null
        if (markdown.isNullOrBlank() || markdown.length > MAX_CONTEXT_CHARS) return null
        return IsolatedContextPayload(
            boxId = boxId,
            providerKey = providerKey.take(64),
            projectName = (projectName ?: "").trim().take(MAX_PROJECT_NAME),
            title = (title ?: "").take(MAX_TITLE_LENGTH),
            sourceUrl = sourceUrl!!,
            markdown = markdown
        )
    }

    /**
     * Returns the snapshot to persist, or `null` when the payload must be rejected:
     * the sender's slot must be the one bound to [boxId] and the URL must be safe HTTPS.
     */
    fun validate(
        senderSlot: WorkerProcessSlot?,
        boundSlot: WorkerProcessSlot?,
        boxId: String?,
        url: String?,
        title: String?,
        scrollX: Int,
        scrollY: Int,
        nowEpochMillis: Long
    ): BoxSessionSnapshot? {
        if (senderSlot == null || boundSlot == null || senderSlot != boundSlot) return null
        if (boxId.isNullOrBlank() || !isSafeHttpsUrl(url)) return null
        if (scrollX !in 0..MAX_SCROLL || scrollY !in 0..MAX_SCROLL) return null
        return BoxSessionSnapshot(
            boxId = boxId,
            lastUrl = url!!,
            pageTitle = (title ?: "").take(MAX_TITLE_LENGTH),
            scrollX = scrollX,
            scrollY = scrollY,
            updatedAtEpochMillis = nowEpochMillis
        )
    }
}
