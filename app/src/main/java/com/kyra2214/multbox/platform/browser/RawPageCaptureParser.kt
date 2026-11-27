package com.kyra2214.multbox.platform.browser

import com.kyra2214.multbox.core.context.RawPageCapture
import org.json.JSONObject
import org.json.JSONTokener

object RawPageCaptureParser {
    fun parse(
        evaluateJavascriptResult: String,
        boxId: String,
        providerKey: String
    ): RawPageCapture {
        val decoded = runCatching {
            JSONTokener(evaluateJavascriptResult).nextValue() as? String
        }.getOrNull() ?: evaluateJavascriptResult

        val json = JSONObject(decoded)
        require(json.optBoolean("rootFound", false)) {
            "A página não possui uma área principal para captura."
        }

        return RawPageCapture(
            boxId = boxId,
            providerKey = providerKey,
            pageTitle = json.optString("title").orEmpty(),
            pageUrl = json.optString("url").orEmpty(),
            capturedAtEpochMillis = json.optLong("capturedAt", System.currentTimeMillis()),
            rawMarkdown = json.optString("markdown").orEmpty()
        )
    }
}
