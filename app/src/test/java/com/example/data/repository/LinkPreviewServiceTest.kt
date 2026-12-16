package com.example.data.repository

import com.example.data.local.CachedLinkPreviewEntity
import com.example.data.local.LinkPreviewDao
import com.example.data.model.LinkPreview
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LinkPreviewServiceTest {

    @Before
    fun setUp() {
        LinkPreviewService.clearMemoryCacheForTests()
    }

    @After
    fun tearDown() {
        LinkPreviewService.clearMemoryCacheForTests()
    }

    @Test
    fun parsePreviewResponse_sanitizesAndPopulatesFields() {
        val json = """
            {
              "url": "https://news.example.com/story",
              "title": "  Breaking News  ",
              "description": "Concise description for card.",
              "imageUrl": "https://cdn.example.com/thumb.jpg",
              "siteName": "Example News"
            }
        """.trimIndent()

        val parsed = LinkPreviewService.parsePreviewResponse(json, fallbackUrl = "https://news.example.com/story")
        assertNotNull(parsed)
        assertEquals("https://news.example.com/story", parsed?.url)
        assertEquals("Breaking News", parsed?.title)
        assertEquals("Concise description for card.", parsed?.description)
        assertEquals("https://cdn.example.com/thumb.jpg", parsed?.imageUrl)
        assertEquals("Example News", parsed?.siteName)
    }

    @Test
    fun parsePreviewResponse_stripsUnsafeImageSchemesAndRejectsEmpty() {
        val jsonWithBadImage = """
            {
              "url": "https://example.com/post",
              "title": "Post Title",
              "imageUrl": "javascript:alert(1)"
            }
        """.trimIndent()
        val parsed = LinkPreviewService.parsePreviewResponse(jsonWithBadImage, fallbackUrl = "https://example.com/post")
        assertNotNull(parsed)
        assertEquals("", parsed?.imageUrl)
        assertEquals("Post Title", parsed?.title)

        assertNull(LinkPreviewService.parsePreviewResponse("{}", fallbackUrl = "javascript:alert(1)"))
    }

    @Test
    fun configuredServiceUrl_ignoresPlaceholderAndBlankValues() {
        assertFalse(LinkPreviewService.isConfiguredServiceUrl(null))
        assertFalse(LinkPreviewService.isConfiguredServiceUrl(""))
        assertFalse(LinkPreviewService.isConfiguredServiceUrl("https://preview.example.com/preview"))
        assertFalse(LinkPreviewService.isConfiguredServiceUrl("ftp://preview.example.org"))
        assertTrue(LinkPreviewService.isConfiguredServiceUrl("https://api.myapp.example.org/link-preview"))
    }

    @Test
    fun localCache_hitsWithinSevenDaysAndExpiresAfterSevenDays() = runBlocking {
        val fakeDao = InMemoryLinkPreviewDao()
        val baseTime = 1_700_000_000_000L
        val targetUrl = "https://www.example.com/article"
        val preview = LinkPreview(
            url = targetUrl,
            title = "Cached Title",
            description = "Cached description",
            imageUrl = "https://www.example.com/img.png",
            siteName = "example.com"
        )

        LinkPreviewService.cachePreview(
            normalizedUrl = targetUrl,
            preview = preview,
            dao = fakeDao,
            nowMillis = baseTime
        )

        val withinTtl = LinkPreviewService.getCachedPreview(
            rawUrl = targetUrl,
            dao = fakeDao,
            nowMillis = baseTime + LinkPreviewService.CACHE_TTL_MILLIS - 1_000L
        )
        assertEquals("Cached Title", withinTtl?.title)

        LinkPreviewService.clearMemoryCacheForTests()
        val fromDaoWithinTtl = LinkPreviewService.getCachedPreview(
            rawUrl = targetUrl,
            dao = fakeDao,
            nowMillis = baseTime + LinkPreviewService.CACHE_TTL_MILLIS - 1_000L
        )
        assertEquals("Cached Title", fromDaoWithinTtl?.title)

        LinkPreviewService.clearMemoryCacheForTests()
        val afterExpiry = LinkPreviewService.getCachedPreview(
            rawUrl = targetUrl,
            dao = fakeDao,
            nowMillis = baseTime + LinkPreviewService.CACHE_TTL_MILLIS + 1_000L
        )
        assertNull(afterExpiry)
    }

    @Test
    fun fetchOrGetPreview_returnsNullSilentlyWhenEndpointUnconfigured() = runBlocking {
        val result = LinkPreviewService.fetchOrGetPreview(
            rawUrl = "https://example.org/page",
            dao = InMemoryLinkPreviewDao(),
            auth = null,
            serviceUrlOverride = ""
        )
        assertNull(result)
    }

    private class InMemoryLinkPreviewDao : LinkPreviewDao {
        private val store = mutableMapOf<String, CachedLinkPreviewEntity>()

        override suspend fun getByUrl(normalizedUrl: String): CachedLinkPreviewEntity? = store[normalizedUrl]

        override suspend fun upsert(entity: CachedLinkPreviewEntity) {
            store[entity.normalizedUrl] = entity
        }

        override suspend fun pruneExpired(minValidMillis: Long) {
            val expiredKeys = store.values.filter { it.cachedAtMillis < minValidMillis }.map { it.normalizedUrl }
            expiredKeys.forEach { store.remove(it) }
        }
    }
}
