package com.example.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RichMessageMediaTest {

    @Test
    fun stickerDetection_acceptsOneOrTwoStandaloneEmojis() {
        assertEquals(1, RichMessageMedia.stickerEmojiCount("🔥"))
        assertEquals(1, RichMessageMedia.stickerEmojiCount("  ❤️  "))
        assertEquals(1, RichMessageMedia.stickerEmojiCount("👍🏽"))
        assertEquals(2, RichMessageMedia.stickerEmojiCount("😂🎉"))
        assertEquals(2, RichMessageMedia.stickerEmojiCount("🫧 ✨"))
        assertTrue(RichMessageMedia.isBigStickerText("🚀"))
    }

    @Test
    fun stickerDetection_rejectsPlainTextNumbersAndLongEmojiRuns() {
        assertFalse(RichMessageMedia.isBigStickerText(""))
        assertFalse(RichMessageMedia.isBigStickerText("hello"))
        assertFalse(RichMessageMedia.isBigStickerText("123"))
        assertFalse(RichMessageMedia.isBigStickerText("🔥 lit"))
        assertFalse(RichMessageMedia.isBigStickerText("😂😂😂"))
        assertFalse(RichMessageMedia.isBigStickerText("🔥\n🎉"))
    }

    @Test
    fun giphyIdExtraction_supportsCommonGiphyUrlFormats() {
        assertEquals(
            "abc123XYZ",
            RichMessageMedia.extractGiphyId("https://media.giphy.com/media/abc123XYZ/giphy.gif")
        )
        assertEquals(
            "def456",
            RichMessageMedia.extractGiphyId("https://media2.giphy.com/media/v1.Y2lkPTc/def456/200w.gif")
        )
        assertEquals(
            "ghi789",
            RichMessageMedia.extractGiphyId("https://i.giphy.com/ghi789.gif")
        )
        assertEquals(
            "jkl98765",
            RichMessageMedia.extractGiphyId("https://giphy.com/gifs/happy-dance-jkl98765")
        )
        assertNull(RichMessageMedia.extractGiphyId("https://example.com/photo.png"))
    }

    @Test
    fun resolveInlineGifInfo_handlesGifOnlyAndCaptionMessages() {
        val gifOnly = RichMessageMedia.resolveInlineGifInfo("https://giphy.com/gifs/cat-wave-AbCdEf12")
        assertNotNull(gifOnly)
        assertTrue(gifOnly!!.isGifOnlyMessage)
        assertEquals("https://media.giphy.com/media/AbCdEf12/giphy.gif", gifOnly.mediaUrl)
        assertEquals("https://giphy.com/gifs/cat-wave-AbCdEf12", gifOnly.clickableUrl)

        val directWithCaption = RichMessageMedia.resolveInlineGifInfo(
            "Mood today https://cdn.example.com/party.gif"
        )
        assertNotNull(directWithCaption)
        assertFalse(directWithCaption!!.isGifOnlyMessage)
        assertEquals("Mood today", directWithCaption.captionText)
        assertEquals("https://cdn.example.com/party.gif", directWithCaption.mediaUrl)
    }

    @Test
    fun formatCompactPreviewText_shortensGifUrlsCleanly() {
        assertEquals(
            RichMessageMedia.GIF_PREVIEW_LABEL,
            RichMessageMedia.formatCompactPreviewText("https://media.giphy.com/media/AbCdEf12/giphy.gif")
        )
        assertEquals(
            "${RichMessageMedia.GIF_PREVIEW_LABEL} · Friday!",
            RichMessageMedia.formatCompactPreviewText("Friday! https://cdn.example.com/yay.gif")
        )
        assertEquals("🔥", RichMessageMedia.formatCompactPreviewText("🔥"))
        assertEquals("Hey friend", RichMessageMedia.formatCompactPreviewText("Hey friend"))
    }
}
