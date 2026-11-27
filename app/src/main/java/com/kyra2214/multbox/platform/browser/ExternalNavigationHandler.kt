package com.kyra2214.multbox.platform.browser

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

sealed interface ExternalNavigationResult {
    data object Opened : ExternalNavigationResult
    data class Blocked(val reason: String) : ExternalNavigationResult
    data class Failed(val reason: String) : ExternalNavigationResult
}

class ExternalNavigationHandler(
    private val context: Context
) {
    fun open(rawUrl: String): ExternalNavigationResult {
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull()
            ?: return ExternalNavigationResult.Blocked("Endereço externo inválido.")

        val scheme = uri.scheme?.lowercase()
            ?: return ExternalNavigationResult.Blocked("O endereço não possui um protocolo válido.")

        val intent = when (scheme) {
            "http", "https" -> Intent(Intent.ACTION_VIEW, uri)
            "mailto", "tel", "sms", "smsto", "geo", "market" -> {
                Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)
            }
            "intent" -> return openIntentUri(rawUrl)
            else -> return ExternalNavigationResult.Blocked(
                "O protocolo '$scheme' não é permitido para abertura externa."
            )
        }

        return launch(intent)
    }

    private fun openIntentUri(rawUrl: String): ExternalNavigationResult {
        val parsed = runCatching {
            Intent.parseUri(rawUrl, Intent.URI_INTENT_SCHEME)
        }.getOrElse {
            return ExternalNavigationResult.Blocked("Link de aplicativo inválido.")
        }

        val fallbackUrl = parsed.getStringExtra("browser_fallback_url")
        parsed.removeExtra("browser_fallback_url")
        parsed.component = null
        parsed.selector = null
        parsed.setPackage(null)
        parsed.addCategory(Intent.CATEGORY_BROWSABLE)

        if (parsed.resolveActivity(context.packageManager) != null) {
            return launch(parsed)
        }

        val fallback = fallbackUrl?.let(Uri::parse)
        if (fallback != null &&
            fallback.scheme in setOf("http", "https") &&
            !fallback.host.isNullOrBlank()
        ) {
            return launch(Intent(Intent.ACTION_VIEW, fallback))
        }

        return ExternalNavigationResult.Failed("Nenhum aplicativo compatível foi encontrado.")
    }

    private fun launch(intent: Intent): ExternalNavigationResult {
        return try {
            context.startActivity(intent)
            ExternalNavigationResult.Opened
        } catch (_: ActivityNotFoundException) {
            ExternalNavigationResult.Failed("Nenhum aplicativo pode abrir este endereço.")
        } catch (error: SecurityException) {
            ExternalNavigationResult.Failed(
                error.message ?: "O Android bloqueou a abertura deste endereço."
            )
        }
    }
}
