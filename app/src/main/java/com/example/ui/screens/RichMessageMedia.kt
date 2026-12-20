package com.example.ui.screens

import com.example.ui.components.LinkUtils
import java.text.BreakIterator
import java.util.Locale

data class InlineGifInfo(
    val mediaUrl: String,
    val clickableUrl: String,
    val isGifOnlyMessage: Boolean,
    val captionText: String
)

/**
 * Pure helpers for rich Bubble Chat media rendering:
 * - Big borderless sticker bubbles for 1–2 standalone emoji grapheme clusters
 * - Inline auto-playing GIF previews for direct .gif URLs and GIPHY links
 * - Clean compact labels inside reply quotes and chat-list previews
 */
object RichMessageMedia {

    private val URL_REGEX = Regex("""https?://[^\s<>]+""", RegexOption.IGNORE_CASE)
    private val GIPHY_MEDIA_ID_REGEX = Regex(
        """^https?://(?:media\d*\.)?giphy\.com/media/(?:v1\.[^/]+/)?([A-Za-z0-9]+)/""",
        RegexOption.IGNORE_CASE
    )
    private val I_GIPHY_ID_REGEX = Regex(
        """^https?://i\.giphy\.com/(?:media/)?([A-Za-z0-9]+)(?:\.[A-Za-z0-9]+|/|$)""",
        RegexOption.IGNORE_CASE
    )
    private val GIPHY_PAGE_ID_REGEX = Regex(
        """^https?://(?:www\.)?giphy\.com/(?:gifs|stickers|clips)/(?:[A-Za-z0-9_-]*-)?([A-Za-z0-9]{6,})(?:[/?#]|$)""",
        RegexOption.IGNORE_CASE
    )
    private val DIRECT_GIF_PATH_REGEX = Regex("""\.gif(?:[?#].*)?$""", RegexOption.IGNORE_CASE)

    const val GIF_PREVIEW_LABEL = "🎞 GIF"

    fun extractGiphyId(rawUrl: String): String? {
        val url = rawUrl.trim()
        if (url.isEmpty()) return null
        GIPHY_MEDIA_ID_REGEX.find(url)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { return it }
        I_GIPHY_ID_REGEX.find(url)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { return it }
        GIPHY_PAGE_ID_REGEX.find(url)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { return it }
        return null
    }

    fun toPlayableGifUrl(rawUrl: String): String? {
        val safeUrl = LinkUtils.sanitizeWebUrl(rawUrl) ?: return null
        val giphyId = extractGiphyId(safeUrl)
        if (giphyId != null) {
            return "https://media.giphy.com/media/$giphyId/giphy.gif"
        }
        return if (DIRECT_GIF_PATH_REGEX.containsMatchIn(safeUrl)) safeUrl else null
    }

    fun resolveInlineGifInfo(text: String?): InlineGifInfo? {
        val raw = text?.trim().orEmpty()
        if (raw.isEmpty() || !raw.contains("http", ignoreCase = true)) return null
        val matches = URL_REGEX.findAll(raw)
        for (match in matches) {
            val candidate = match.value.trimEnd('.', ',', ')', ']', ';')
            val safeClickable = LinkUtils.sanitizeWebUrl(candidate) ?: continue
            val mediaUrl = toPlayableGifUrl(safeClickable) ?: continue
            val withoutUrl = raw.removeRange(match.range).trim()
            return InlineGifInfo(
                mediaUrl = mediaUrl,
                clickableUrl = safeClickable,
                isGifOnlyMessage = withoutUrl.isEmpty(),
                captionText = withoutUrl
            )
        }
        return null
    }

    fun stickerEmojiCount(text: String?): Int {
        val trimmed = text?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.length > 32) return 0
        // Reject newlines or whitespace-separated text phrases cleanly.
        if (trimmed.any { it == '\n' || it == '\r' }) return 0
        val compact = trimmed.replace(" ", "")
        if (compact.isEmpty()) return 0

        val iterator = BreakIterator.getCharacterInstance(Locale.ROOT)
        iterator.setText(compact)
        var count = 0
        var start = iterator.first()
        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            val cluster = compact.substring(start, end)
            if (!isEmojiGraphemeCluster(cluster)) return 0
            count += 1
            if (count > 2) return 0
            start = end
            end = iterator.next()
        }
        return count
    }

    fun isBigStickerText(text: String?): Boolean = stickerEmojiCount(text) in 1..2

    private fun isEmojiGraphemeCluster(cluster: String): Boolean {
        if (cluster.isEmpty()) return false
        var hasEmojiCore = false
        var i = 0
        while (i < cluster.length) {
            val cp = cluster.codePointAt(i)
            val charCount = Character.charCount(cp)
            when {
                cp in 0x1F000..0x1FAFF ||
                    cp in 0x2600..0x27BF ||
                    cp in 0x2300..0x23FF ||
                    cp in 0x2B00..0x2BFF ||
                    cp in 0x1F1E6..0x1F1FF -> hasEmojiCore = true
                cp == 0x200D || cp == 0xFE0F || cp == 0xFE0E || cp == 0x20E3 ||
                    cp in 0x1F3FB..0x1F3FF -> {
                    // Joiner, variation selector, keycap, or skin-tone modifier
                }
                else -> return false
            }
            i += charCount
        }
        return hasEmojiCore
    }

    fun formatCompactPreviewText(rawText: String?): String {
        val text = rawText?.trim().orEmpty()
        if (text.isEmpty()) return ""
        val gifInfo = resolveInlineGifInfo(text)
        if (gifInfo != null) {
            return if (gifInfo.isGifOnlyMessage) GIF_PREVIEW_LABEL
            else "$GIF_PREVIEW_LABEL · ${gifInfo.captionText.take(80)}"
        }
        return text
    }
}
