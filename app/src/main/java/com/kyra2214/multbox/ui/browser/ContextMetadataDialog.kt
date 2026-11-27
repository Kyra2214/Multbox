package com.kyra2214.multbox.ui.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kyra2214.multbox.core.context.ContextMetadata

@Composable
fun ContextMetadataDialog(
    projectName: String,
    initialMetadata: ContextMetadata? = null,
    onDismiss: () -> Unit,
    onGenerate: (ContextMetadata) -> Unit
) {
    var projectNameValue by remember(projectName, initialMetadata) { mutableStateOf(initialMetadata?.projectName ?: projectName) }
    var objective by remember(projectName, initialMetadata) { mutableStateOf(initialMetadata?.objective.orEmpty()) }
    var instructions by remember(projectName, initialMetadata) { mutableStateOf(initialMetadata?.instructions?.joinToString("\n").orEmpty()) }
    var decisions by remember(projectName, initialMetadata) { mutableStateOf(initialMetadata?.decisions?.joinToString("\n").orEmpty()) }
    var progress by remember(projectName, initialMetadata) { mutableStateOf(initialMetadata?.progress?.joinToString("\n").orEmpty()) }
    var pendingTasks by remember(projectName, initialMetadata) { mutableStateOf(initialMetadata?.pendingTasks?.joinToString("\n").orEmpty()) }
    var problems by remember(projectName, initialMetadata) { mutableStateOf(initialMetadata?.problems?.joinToString("\n").orEmpty()) }
    var attempts by remember(projectName, initialMetadata) { mutableStateOf(initialMetadata?.attempts?.joinToString("\n").orEmpty()) }
    var nextTask by remember(projectName, initialMetadata) { mutableStateOf(initialMetadata?.nextTask.orEmpty()) }
    var uncertainties by remember(projectName, initialMetadata) { mutableStateOf(initialMetadata?.uncertainties?.joinToString("\n").orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dados para o contexto") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Preencha o que souber. Campos vazios não serão inventados.")
                OutlinedTextField(
                    value = projectNameValue,
                    onValueChange = { projectNameValue = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Nome do projeto") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = objective,
                    onValueChange = { objective = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Objetivo do projeto") },
                    minLines = 2
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Instruções (uma por linha)") },
                    minLines = 2
                )
                OutlinedTextField(
                    value = decisions,
                    onValueChange = { decisions = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Decisões (uma por linha)") },
                    minLines = 2
                )
                OutlinedTextField(
                    value = progress,
                    onValueChange = { progress = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Progresso (uma linha por item)") },
                    minLines = 2
                )
                OutlinedTextField(
                    value = pendingTasks,
                    onValueChange = { pendingTasks = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Pendências (uma por linha)") },
                    minLines = 2
                )
                OutlinedTextField(
                    value = problems,
                    onValueChange = { problems = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Problemas encontrados") },
                    minLines = 2
                )
                OutlinedTextField(
                    value = attempts,
                    onValueChange = { attempts = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Tentativas realizadas") },
                    minLines = 2
                )
                OutlinedTextField(
                    value = nextTask,
                    onValueChange = { nextTask = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Próxima tarefa") },
                    minLines = 2
                )
                OutlinedTextField(
                    value = uncertainties,
                    onValueChange = { uncertainties = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Lacunas e incertezas") },
                    minLines = 2
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onGenerate(
                        ContextMetadata(
                            projectName = projectNameValue.trim().ifBlank { projectName },
                            objective = objective.trim().takeIf(String::isNotEmpty),
                            instructions = instructions.toLines(),
                            decisions = decisions.toLines(),
                            progress = progress.toLines(),
                            pendingTasks = pendingTasks.toLines(),
                            problems = problems.toLines(),
                            attempts = attempts.toLines(),
                            nextTask = nextTask.trim().takeIf(String::isNotEmpty),
                            uncertainties = uncertainties.toLines()
                        )
                    )
                }
            ) {
                Text("Gerar contexto")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

private fun String.toLines(): List<String> =
    lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
