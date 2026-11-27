package com.kyra2214.multbox.providers.venice

import com.kyra2214.multbox.core.context.ConversationSnapshot
import com.kyra2214.multbox.core.context.MessageRole
import com.kyra2214.multbox.core.context.NormalizedMessage
import org.json.JSONObject
import org.json.JSONTokener

object VeniceConversationExtractionParser {
    fun parse(
        result: String,
        boxId: String,
        providerKey: String
    ): ConversationSnapshot {
        val decoded = runCatching {
            JSONTokener(result).nextValue() as? String
        }.getOrNull() ?: result
        val json = JSONObject(decoded)
        val array = json.optJSONArray("messages")
        val messages = buildList {
            if (array != null) {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val role = runCatching {
                        MessageRole.valueOf(item.optString("role", "UNKNOWN"))
                    }.getOrDefault(MessageRole.UNKNOWN)
                    add(
                        NormalizedMessage(
                            id = item.optString("id").ifBlank { "message-$index" },
                            role = role,
                            contentMarkdown = item.optString("contentMarkdown"),
                            order = item.optInt("order", index),
                            timestampEpochMillis = item.takeIf { it.has("timestampEpochMillis") && !it.isNull("timestampEpochMillis") }
                                ?.optLong("timestampEpochMillis"),
                            sourceMarker = item.optString("sourceMarker").takeIf(String::isNotBlank)
                        )
                    )
                }
            }
        }
        val warnings = buildList {
            json.optJSONArray("warnings")?.let { arrayWarnings ->
                for (index in 0 until arrayWarnings.length()) {
                    arrayWarnings.optString(index).takeIf(String::isNotBlank)?.let(::add)
                }
            }
        }
        return ConversationSnapshot(
            boxId = boxId,
            providerKey = providerKey,
            conversationTitle = json.optString("title").takeIf(String::isNotBlank),
            sourceUrl = json.optString("url"),
            capturedAtEpochMillis = json.optLong("capturedAt", System.currentTimeMillis()),
            messages = messages,
            extractionWarnings = warnings
        )
    }
}
