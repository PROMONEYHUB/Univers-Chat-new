package com.example.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkUtilsTest {

    @Test
    fun sanitizeWebUrl_allowsHttpHttpsAndWwwOnly() {
        assertEquals("https://example.com/path?a=1", LinkUtils.sanitizeWebUrl("https://example.com/path?a=1"))
        assertEquals("http://example.org", LinkUtils.sanitizeWebUrl("HTTP://example.org"))
        assertEquals("https://www.example.com/docs", LinkUtils.sanitizeWebUrl("www.example.com/docs"))
        assertEquals("https://WWW.example.com", LinkUtils.sanitizeWebUrl("WWW.example.com"))
    }

    @Test
    fun sanitizeWebUrl_blocksUnsafeAndNonHttpSchemes() {
        assertNull(LinkUtils.sanitizeWebUrl("intent://scan/#Intent;scheme=zxing;end"))
        assertNull(LinkUtils.sanitizeWebUrl("file:///etc/passwd"))
        assertNull(LinkUtils.sanitizeWebUrl("javascript:alert(1)"))
        assertNull(LinkUtils.sanitizeWebUrl("content://media/external/images/media/1"))
        assertNull(LinkUtils.sanitizeWebUrl("data:text/html,<script>alert(1)</script>"))
        assertNull(LinkUtils.sanitizeWebUrl("tel:+123456789"))
        assertNull(LinkUtils.sanitizeWebUrl("mailto:test@example.com"))
        assertNull(LinkUtils.sanitizeWebUrl("https://localhost"))
        assertNull(LinkUtils.sanitizeWebUrl("https://example.com/a b"))
    }

    @Test
    fun extractDetectedLinks_detectsMultipleAndNormalizesWww() {
        val text = "Visit https://developer.android.com/compose, or check (www.example.com/guide)!"
        val links = LinkUtils.extractDetectedLinks(text)
        assertEquals(2, links.size)
        assertEquals("https://developer.android.com/compose", links[0].normalizedUrl)
        assertEquals("https://www.example.com/guide", links[1].normalizedUrl)
        assertEquals("https://developer.android.com/compose", LinkUtils.extractFirstWebUrl(text))
    }

    @Test
    fun extractDetectedLinks_ignoresUrlsInsideBlockedSchemes() {
        val text = "Do not click javascript:https://evil.example.com or intent://www.evil.com"
        val links = LinkUtils.extractDetectedLinks(text)
        assertEquals(0, links.size)
        assertNull(LinkUtils.extractFirstWebUrl(text))
    }
}
