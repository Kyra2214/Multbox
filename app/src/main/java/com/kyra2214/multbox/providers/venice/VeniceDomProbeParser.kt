package com.kyra2214.multbox.providers.venice

import com.kyra2214.multbox.core.provider.DomCandidateNode
import com.kyra2214.multbox.core.provider.DomStructureSnapshot
import org.json.JSONObject
import org.json.JSONTokener

object VeniceDomProbeParser {
    fun parse(result: String, providerKey: String): DomStructureSnapshot {
        val decoded = runCatching {
            JSONTokener(result).nextValue() as? String
        }.getOrNull() ?: result
        val json = JSONObject(decoded)
        val testIds = buildList {
            val array = json.optJSONArray("testIds")
            if (array != null) {
                for (index in 0 until array.length()) {
                    array.optString(index).takeIf(String::isNotBlank)?.let(::add)
                }
            }
        }.distinct().sorted()

        val candidates = buildList {
            val array = json.optJSONArray("candidates")
            if (array != null) {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(
                        DomCandidateNode(
                            tag = item.optString("tag"),
                            testId = item.optString("testId").takeIf(String::isNotBlank),
                            role = item.optString("role").takeIf(String::isNotBlank)
                        )
                    )
                }
            }
        }

        return DomStructureSnapshot(
            providerKey = providerKey,
            testIds = testIds,
            candidates = candidates,
            observedAtEpochMillis = json.optLong("capturedAt", System.currentTimeMillis())
        )
    }
}
