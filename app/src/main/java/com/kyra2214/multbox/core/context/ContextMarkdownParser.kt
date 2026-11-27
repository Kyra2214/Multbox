package com.kyra2214.multbox.core.context

object ContextMarkdownParser {
    fun parse(markdown: String, defaultProjectName: String): ContextMetadata {
        val sections = linkedMapOf<String, MutableList<String>>()
        var currentSection: String? = null

        markdown.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.startsWith("## ")) {
                currentSection = line.removePrefix("## ").trim()
                sections.getOrPut(currentSection!!) { mutableListOf() }
            } else if (currentSection != null && line.isNotBlank()) {
                sections.getOrPut(currentSection!!) { mutableListOf() }.add(line)
            }
        }

        fun lines(section: String): List<String> =
            sections[section].orEmpty()
                .map { it.removePrefix("- ").trim() }
                .filter(String::isNotBlank)

        fun paragraph(section: String): String? =
            lines(section).joinToString("\n").trim().takeIf(String::isNotEmpty)

        val projectName = paragraph("Projeto") ?: defaultProjectName
        return ContextMetadata(
            projectName = projectName,
            objective = paragraph("Objetivo"),
            instructions = lines("Instruções"),
            decisions = lines("Decisões"),
            progress = lines("Progresso"),
            pendingTasks = lines("Pendências"),
            problems = lines("Problemas"),
            attempts = lines("Tentativas realizadas"),
            nextTask = paragraph("Próxima tarefa"),
            uncertainties = lines("Lacunas e incertezas")
        )
    }
}
