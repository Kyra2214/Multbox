package com.kyra2214.multbox.platform.files

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

object ContextFileShareManager {
    fun share(context: Context, markdown: String, requestedName: String) {
        val safeName = requestedName
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "multbox-context" }
            .let { if (it.endsWith(".md", ignoreCase = true)) it else "$it.md" }

        val exportDirectory = File(context.cacheDir, "context_exports")
        check(exportDirectory.exists() || exportDirectory.mkdirs()) {
            "Não foi possível preparar o arquivo temporário."
        }
        val file = File(exportDirectory, safeName)
        file.writeText(markdown, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/markdown"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, safeName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Compartilhar contexto Markdown"))
    }
}
