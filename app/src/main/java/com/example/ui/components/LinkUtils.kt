package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import java.net.URI

data class DetectedLink(
    val start: Int,
    val end: Int,
    val displayText: String,
    val normalizedUrl: String
)

object LinkUtils {

    private val RAW_URL_REGEX = Regex(
        pattern = """(?:https?://|www\.)[^\s<>"{}|\\^`\[\]]+""",
        option = RegexOption.IGNORE_CASE
    )

    private val BLOCKED_PREFIX_SCHEMES = listOf(
        "intent:",
        "file:",
        "javascript:",
        "content:",
        "data:",
        "vbscript:",
        "blob:",
        "about:",
        "tel:",
        "mailto:",
        "sms:"
    )

    private val SIMPLE_TRAILING_PUNCTUATION = setOf('.', ',', ';', ':', '!', '?', '\'', '"', ']', '}')

    fun sanitizeWebUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (trimmed.any { it.isWhitespace() || it.isISOControl() }) return null

        val lower = trimmed.lowercase()
        if (BLOCKED_PREFIX_SCHEMES.any { lower.startsWith(it) }) return null

        val normalized = when {
            lower.startsWith("https://") -> "https://" + trimmed.substring(8)
            lower.startsWith("http://") -> "http://" + trimmed.substring(7)
            lower.startsWith("www.") -> "https://$trimmed"
            else -> return null
        }

        val parsed = runCatching { URI(normalized) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null

        val host = parsed.host?.trim()?.takeIf {
            it.isNotEmpty() &&
                it.contains('.') &&
                !it.startsWith('.') &&
                !it.endsWith('.') &&
                !it.any { ch -> ch.isWhitespace() }
        } ?: return null

        // Rebuild canonical ASCII URI while guaranteeing scheme is lowercase http/https.
        return runCatching {
            val ascii = parsed.toASCIIString()
            when {
                ascii.startsWith("https://", ignoreCase = true) -> "https://" + ascii.substring(8)
                ascii.startsWith("http://", ignoreCase = true) -> "http://" + ascii.substring(7)
                else -> "https://$host"
            }
        }.getOrNull()
    }

    fun extractHostLabel(rawUrl: String?): String? {
        val safe = sanitizeWebUrl(rawUrl) ?: return null
        val host = runCatching { URI(safe).host }.getOrNull()?.lowercase()?.trim().orEmpty()
        return host.removePrefix("www.").takeIf { it.isNotBlank() }
    }

    fun extractDetectedLinks(text: String): List<DetectedLink> {
        if (text.isBlank()) return emptyList()
        val results = mutableListOf<DetectedLink>()
        for (match in RAW_URL_REGEX.findAll(text)) {
            val start = match.range.first
            if (start > 0) {
                val prev = text[start - 1]
                // Disallow URLs attached directly to blocked schemes (e.g., javascript:https://..., intent:www...)
                if (prev.isLetterOrDigit() || prev == ':' || prev == '@' || prev == '_' || prev == '.' || prev == '/') {
                    continue
                }
            }

            var endExclusive = match.range.last + 1
            while (endExclusive > start) {
                val lastChar = text[endExclusive - 1]
                val shouldTrim = when {
                    lastChar in SIMPLE_TRAILING_PUNCTUATION -> true
                    lastChar == ')' -> {
                        val slice = text.substring(start, endExclusive)
                        slice.count { it == ')' } > slice.count { it == '(' }
                    }
                    else -> false
                }
                if (shouldTrim) endExclusive-- else break
            }

            if (endExclusive <= start) continue
            val display = text.substring(start, endExclusive)
            val safe = sanitizeWebUrl(display) ?: continue
            results.add(
                DetectedLink(
                    start = start,
                    end = endExclusive,
                    displayText = display,
                    normalizedUrl = safe
                )
            )
        }
        return results
    }

    fun extractFirstWebUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        return extractDetectedLinks(text).firstOrNull()?.normalizedUrl
    }

    fun buildLinkifiedAnnotatedString(
        text: String,
        linkColor: Color,
        onLinkClick: (String) -> Unit
    ): AnnotatedString {
        val links = extractDetectedLinks(text)
        if (links.isEmpty()) return AnnotatedString(text)
        return buildAnnotatedString {
            append(text)
            val styles = TextLinkStyles(
                style = SpanStyle(
                    color = linkColor,
                    textDecoration = TextDecoration.Underline,
                    fontWeight = FontWeight.Medium
                )
            )
            links.forEach { link ->
                addLink(
                    url = LinkAnnotation.Url(
                        url = link.normalizedUrl,
                        styles = styles,
                        linkInteractionListener = LinkInteractionListener {
                            onLinkClick(link.normalizedUrl)
                        }
                    ),
                    start = link.start,
                    end = link.end
                )
            }
        }
    }

    fun openUrlInCustomTab(
        context: Context,
        rawUrl: String,
        toolbarColor: Color? = null
    ): Boolean {
        val safeUrl = sanitizeWebUrl(rawUrl) ?: return false
        val uri = runCatching { Uri.parse(safeUrl) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "http" && scheme != "https") return false

        val builder = CustomTabsIntent.Builder()
            .setShowTitle(true)
        if (toolbarColor != null) {
            builder.setDefaultColorSchemeParams(
                CustomTabColorSchemeParams.Builder()
                    .setToolbarColor(toolbarColor.toArgb())
                    .build()
            )
        }
        val customTabsIntent = builder.build()
        customTabsIntent.intent.addCategory(Intent.CATEGORY_BROWSABLE)
        if (context !is Activity) {
            customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            customTabsIntent.launchUrl(context, uri)
            true
        } catch (_: Throwable) {
            try {
                val fallback = Intent(Intent.ACTION_VIEW, uri).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(fallback)
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    fun shareWebUrl(context: Context, rawUrl: String): Boolean {
        val safeUrl = sanitizeWebUrl(rawUrl) ?: return false
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, safeUrl)
        }
        val chooser = Intent.createChooser(sendIntent, "Share link").apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}
