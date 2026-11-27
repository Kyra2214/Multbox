package com.kyra2214.multbox.core.context

import java.time.Instant

enum class MessageRole {
    USER,
    ASSISTANT,
    SYSTEM,
    TOOL,
    UNKNOWN
}

data class NormalizedMessage(
    val id: String,
    val role: MessageRole,
    val contentMarkdown: String,
    val order: Int,
    val timestampEpochMillis: Long? = null,
    val sourceMarker: String? = null
)

data class ConversationSnapshot(
    val boxId: String,
    val providerKey: String,
    val conversationTitle: String?,
    val sourceUrl: String,
    val capturedAtEpochMillis: Long,
    val messages: List<NormalizedMessage>,
    val extractionWarnings: List<String> = emptyList()
)

data class RawPageCapture(
    val boxId: String,
    val providerKey: String,
    val pageTitle: String,
    val pageUrl: String,
    val capturedAtEpochMillis: Long,
    val rawMarkdown: String
)

data class ContextMetadata(
    val projectName: String,
    val objective: String? = null,
    val instructions: List<String> = emptyList(),
    val decisions: List<String> = emptyList(),
    val progress: List<String> = emptyList(),
    val pendingTasks: List<String> = emptyList(),
    val problems: List<String> = emptyList(),
    val attempts: List<String> = emptyList(),
    val nextTask: String? = null,
    val uncertainties: List<String> = emptyList()
)

data class ContextDocument(
    val markdown: String,
    val warnings: List<String>,
    val messageCount: Int
)

class ContextEngine {
    fun normalize(snapshot: ConversationSnapshot): ConversationSnapshot {
        val warnings = snapshot.extractionWarnings.toMutableList()
        val seenIds = mutableSetOf<String>()
        val messages = snapshot.messages
            .filter { message ->
                val hasContent = message.contentMarkdown.isNotBlank()
                if (!hasContent) warnings += "Uma mensagem vazia foi descartada."
                hasContent
            }
            .sortedBy(NormalizedMessage::order)
            .filter { message ->
                val unique = seenIds.add(message.id)
                if (!unique) warnings += "Uma mensagem duplicada foi descartada (id: ${message.id})."
                unique
            }

        if (messages.any { it.role == MessageRole.UNKNOWN }) {
            warnings += "Há mensagens sem papel identificado."
        }

        return snapshot.copy(
            messages = messages,
            extractionWarnings = warnings.distinct()
        )
    }

    fun compose(
        snapshot: ConversationSnapshot,
        metadata: ContextMetadata
    ): ContextDocument {
        val normalized = normalize(snapshot)
        val markdown = buildString {
            appendHeader(metadata, normalized.providerKey, normalized.conversationTitle)
            appendLine("- Box ID: ${normalized.boxId}")
            appendSource(normalized.sourceUrl, normalized.capturedAtEpochMillis)
            appendMetadata(metadata)
            appendLine("## Histórico da conversa")
            if (normalized.messages.isEmpty()) {
                appendLine("_Nenhuma mensagem válida foi extraída._")
            } else {
                normalized.messages.forEach { message ->
                    appendLine()
                    appendLine("### ${message.role.name}")
                    message.timestampEpochMillis?.let {
                        appendLine("_${Instant.ofEpochMilli(it)}_")
                    }
                    appendLine()
                    appendLine(message.contentMarkdown.trim())
                }
            }
            appendWarnings(normalized.extractionWarnings)
        }
        return ContextDocument(markdown.trim() + "\n", normalized.extractionWarnings, normalized.messages.size)
    }

    fun composeRawCapture(
        capture: RawPageCapture,
        metadata: ContextMetadata,
        extraWarnings: List<String> = emptyList()
    ): ContextDocument {
        val warnings = listOf(
            "Captura bruta do conteúdo principal da página; papéis de usuário/assistente ainda não foram confirmados.",
            "Elementos de interface podem estar misturados ao histórico. Revise o conteúdo antes de compartilhar."
        ) + extraWarnings
        val markdown = buildString {
            appendHeader(metadata, capture.providerKey, capture.pageTitle)
            appendLine("- Box ID: ${capture.boxId}")
            appendSource(capture.pageUrl, capture.capturedAtEpochMillis)
            appendMetadata(metadata)
            appendLine("## Captura da página")
            appendLine()
            if (capture.rawMarkdown.isBlank()) {
                appendLine("_A página não apresentou conteúdo principal legível._")
            } else {
                appendLine(capture.rawMarkdown.trim())
            }
            appendWarnings(warnings)
        }
        return ContextDocument(markdown.trim() + "\n", warnings, 0)
    }

    private fun StringBuilder.appendHeader(
        metadata: ContextMetadata,
        providerKey: String,
        conversationTitle: String?
    ) {
        appendLine("# Contexto de continuidade")
        appendLine()
        appendLine("## Projeto")
        appendLine(metadata.projectName.ifBlank { "Não informado" })
        appendLine()
        appendLine("## Origem")
        appendLine("- Provedor: $providerKey")
        conversationTitle?.takeIf(String::isNotBlank)?.let {
            appendLine("- Página/conversa: $it")
        }
    }

    private fun StringBuilder.appendSource(url: String, capturedAt: Long) {
        appendLine("- URL: $url")
        appendLine("- Capturado em: ${Instant.ofEpochMilli(capturedAt)}")
        appendLine()
    }

    private fun StringBuilder.appendMetadata(metadata: ContextMetadata) {
        metadata.objective?.takeIf(String::isNotBlank)?.let {
            appendLine("## Objetivo")
            appendLine(it.trim())
            appendLine()
        }
        appendBullets("Instruções", metadata.instructions)
        appendBullets("Decisões", metadata.decisions)
        appendBullets("Progresso", metadata.progress)
        appendBullets("Pendências", metadata.pendingTasks)
        appendBullets("Problemas", metadata.problems)
        appendBullets("Tentativas realizadas", metadata.attempts)
        metadata.nextTask?.takeIf(String::isNotBlank)?.let {
            appendLine("## Próxima tarefa")
            appendLine(it.trim())
            appendLine()
        }
        appendBullets("Lacunas e incertezas", metadata.uncertainties)
    }

    private fun StringBuilder.appendBullets(title: String, items: List<String>) {
        val cleanItems = items.map(String::trim).filter(String::isNotEmpty)
        if (cleanItems.isEmpty()) return
        appendLine("## $title")
        cleanItems.forEach { appendLine("- $it") }
        appendLine()
    }

    private fun StringBuilder.appendWarnings(warnings: List<String>) {
        if (warnings.isEmpty()) return
        appendLine()
        appendLine("## Avisos e limitações")
        warnings.distinct().forEach { appendLine("- $it") }
    }
}
