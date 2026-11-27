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
            "http", "https" -> {
                if (uri.host.isNullOrBlank()) {
                    return ExternalNavigationResult.Blocked("Endereço HTTP/HTTPS sem host válido.")
                }
                Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)
            }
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

        if (parsed.action != Intent.ACTION_VIEW) {
            return ExternalNavigationResult.Blocked("Ação de Intent não permitida.")
        }

        val fallbackUrl = parsed.getStringExtra("browser_fallback_url")
        val target = parsed.data
        val scheme = target?.scheme?.lowercase()
        if (target != null && scheme != null && scheme in ALLOWED_INTENT_SCHEMES) {
            val safeIntent = Intent(Intent.ACTION_VIEW, target)
                .addCategory(Intent.CATEGORY_BROWSABLE)
            return launch(safeIntent)
        }

        val fallback = fallbackUrl?.let(Uri::parse)
        if (fallback != null &&
            fallback.scheme?.lowercase()?.let { it == "http" || it == "https" } == true &&
            !fallback.host.isNullOrBlank()
        ) {
            return launch(
                Intent(Intent.ACTION_VIEW, fallback).addCategory(Intent.CATEGORY_BROWSABLE)
            )
        }

        return ExternalNavigationResult.Blocked(
            "O link intent não contém um destino permitido."
        )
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

    private companion object {
        val ALLOWED_INTENT_SCHEMES = setOf(
            "http", "https", "mailto", "tel", "sms", "smsto", "geo", "market"
        )
    }
}
