package com.kyra2214.multbox.core.context

data class ConversationExtractionAssessment(
    val isComplete: Boolean,
    val warnings: List<String>
)

class ConversationExtractionValidator {
    fun assess(snapshot: ConversationSnapshot): ConversationExtractionAssessment {
        val warnings = snapshot.extractionWarnings.toMutableList()
        val messages = snapshot.messages.filter { it.contentMarkdown.isNotBlank() }
        val hasUser = messages.any { it.role == MessageRole.USER }
        val hasAssistant = messages.any { it.role == MessageRole.ASSISTANT }
        val hasUnknown = messages.any { it.role == MessageRole.UNKNOWN }

        if (messages.size < 2) {
            warnings += "A extração encontrou menos de duas mensagens; o histórico pode estar incompleto."
        }
        if (!hasUser) warnings += "Nenhuma mensagem do usuário foi identificada."
        if (!hasAssistant) warnings += "Nenhuma resposta do assistente foi identificada."
        if (hasUnknown) warnings += "Existem mensagens sem autor identificado."

        return ConversationExtractionAssessment(
            isComplete = messages.size >= 2 && hasUser && hasAssistant && !hasUnknown,
            warnings = warnings.distinct()
        )
    }
}
