package com.kyra2214.multbox.ui.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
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

@Composable
fun ImportContextPreviewDialog(
    title: String,
    markdown: String,
    defaultProjectName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var projectName by remember(title, defaultProjectName) {
        mutableStateOf(defaultProjectName)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Prévia da importação · $title") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Projeto de destino") },
                    singleLine = true
                )
                SelectionContainer {
                    Text(markdown)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = projectName.isNotBlank() && markdown.isNotBlank(),
                onClick = { onConfirm(projectName.trim()) }
            ) { Text("Importar para esta Box") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
