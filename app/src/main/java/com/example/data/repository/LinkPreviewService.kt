package com.example.data.repository

import android.util.Log
import com.example.BuildConfig
import com.example.data.local.CachedLinkPreviewEntity
import com.example.data.local.LinkPreviewDao
import com.example.data.model.LinkPreview
import com.example.ui.components.LinkUtils
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Fetches URL metadata from PREVIEW_API_URL when a message is sent, authenticating with the
 * sender's Firebase ID token and caching results locally for 7 days. Receivers never call this
 * service on incoming messages, keeping their IP addresses hidden from linked sites.
 */
object LinkPreviewService {

    private const val TAG = "LinkPreviewService"
    const val CACHE_TTL_MILLIS = 7L * 24L * 60L * 60L * 1000L
    private const val MAX_TITLE_CHARS = 240
    private const val MAX_DESCRIPTION_CHARS = 500
    private const val MAX_SITE_NAME_CHARS = 120
    private const val MAX_URL_CHARS = 2048

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private data class MemoryCacheEntry(
        val preview: LinkPreview,
        val cachedAtMillis: Long
    )

    private val memoryCache = ConcurrentHashMap<String, MemoryCacheEntry>()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .writeTimeout(3, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    fun resolvePreviewApiUrl(): String? {
        val raw = runCatching {
            BuildConfig::class.java.getField("PREVIEW_API_URL").get(null) as? String
        }.getOrNull()?.trim()?.trimEnd('/').orEmpty()
        return raw.takeIf { isConfiguredServiceUrl(it) }
    }

    internal fun isConfiguredServiceUrl(url: String?): Boolean {
        val clean = url?.trim().orEmpty()
        if (clean.isBlank()) return false
        val lower = clean.lowercase()
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) return false
        if (lower.contains("preview.example.com") || lower.contains("your-backend.example.com")) return false
        return true
    }

    suspend fun getCachedPreview(
        rawUrl: String,
        dao: LinkPreviewDao? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): LinkPreview? = withContext(Dispatchers.IO) {
        val normalized = LinkUtils.sanitizeWebUrl(rawUrl) ?: return@withContext null

        val mem = memoryCache[normalized]
        if (mem != null) {
            if ((nowMillis - mem.cachedAtMillis) <= CACHE_TTL_MILLIS) {
                return@withContext mem.preview
            } else {
                memoryCache.remove(normalized)
            }
        }

        if (dao != null) {
            val dbEntry = runCatching { dao.getByUrl(normalized) }.getOrNull()
            if (dbEntry != null) {
                if ((nowMillis - dbEntry.cachedAtMillis) <= CACHE_TTL_MILLIS) {
                    val domain = dbEntry.toDomainModel()
                    if (domain.hasDisplayableContent()) {
                        memoryCache[normalized] = MemoryCacheEntry(domain, dbEntry.cachedAtMillis)
                        return@withContext domain
                    }
                } else {
                    runCatching { dao.pruneExpired(nowMillis - CACHE_TTL_MILLIS) }
                }
            }
        }
        null
    }

    suspend fun fetchOrGetPreview(
        rawUrl: String,
        dao: LinkPreviewDao? = null,
        auth: FirebaseAuth? = runCatching { FirebaseAuth.getInstance() }.getOrNull(),
        serviceUrlOverride: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): LinkPreview? = withContext(Dispatchers.IO) {
        val safeUrl = LinkUtils.sanitizeWebUrl(rawUrl) ?: return@withContext null

        val cached = getCachedPreview(safeUrl, dao = dao, nowMillis = nowMillis)
        if (cached != null) return@withContext cached

        val endpoint = serviceUrlOverride?.takeIf { isConfiguredServiceUrl(it) }
            ?: resolvePreviewApiUrl()
            ?: return@withContext null

        try {
            val preview = fetchRemotePreview(
                endpoint = endpoint,
                targetUrl = safeUrl,
                auth = auth
            ) ?: return@withContext null

            cachePreview(
                normalizedUrl = safeUrl,
                preview = preview,
                dao = dao,
                nowMillis = nowMillis
            )
            preview
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.d(TAG, "Silent link preview failure for $safeUrl: ${t.message}")
            null
        }
    }

    private suspend fun fetchRemotePreview(
        endpoint: String,
        targetUrl: String,
        auth: FirebaseAuth?
    ): LinkPreview? {
        suspend fun idToken(forceRefresh: Boolean): String? {
            return runCatching {
                auth?.currentUser?.getIdToken(forceRefresh)?.await()?.token
            }.getOrNull()
        }

        val initialToken = idToken(forceRefresh = false)
        if (initialToken.isNullOrBlank()) return null

        val bodyJson = JSONObject().put("url", targetUrl).toString()

        fun buildPostRequest(token: String): Request {
            return Request.Builder()
                .url(endpoint)
                .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .build()
        }

        fun buildGetRequest(token: String): Request? {
            val httpUrl = endpoint.toHttpUrlOrNull()
                ?.newBuilder()
                ?.addQueryParameter("url", targetUrl)
                ?.build() ?: return null
            return Request.Builder()
                .url(httpUrl)
                .get()
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .build()
        }

        var response = runCatching { httpClient.newCall(buildPostRequest(initialToken)).execute() }.getOrNull()
        var activeToken = initialToken

        if (response != null && response.code == 401) {
            response.close()
            val refreshed = idToken(forceRefresh = true) ?: return null
            activeToken = refreshed
            response = runCatching { httpClient.newCall(buildPostRequest(refreshed)).execute() }.getOrNull()
        }

        if (response != null && response.code == 405) {
            response.close()
            val getReq = buildGetRequest(activeToken) ?: return null
            response = runCatching { httpClient.newCall(getReq).execute() }.getOrNull()
        }

        if (response == null) return null
        response.use { res ->
            if (!res.isSuccessful) return null
            val rawBody = res.body?.string().orEmpty()
            return parsePreviewResponse(rawBody, fallbackUrl = targetUrl)
        }
    }

    internal fun parsePreviewResponse(rawJson: String, fallbackUrl: String): LinkPreview? {
        if (rawJson.isBlank()) return null
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        val obj = root.optJSONObject("data") ?: root

        fun cleanStr(key: String, maxLen: Int): String {
            if (!obj.has(key) || obj.isNull(key)) return ""
            return obj.optString(key, "").trim().take(maxLen)
        }

        val returnedUrl = LinkUtils.sanitizeWebUrl(cleanStr("url", MAX_URL_CHARS))
            ?: LinkUtils.sanitizeWebUrl(fallbackUrl)
            ?: return null
        val title = cleanStr("title", MAX_TITLE_CHARS)
        val description = cleanStr("description", MAX_DESCRIPTION_CHARS)
        val rawImage = cleanStr("imageUrl", MAX_URL_CHARS)
        val safeImageUrl = LinkUtils.sanitizeWebUrl(rawImage).orEmpty()
        val siteName = cleanStr("siteName", MAX_SITE_NAME_CHARS)
            .ifBlank { LinkUtils.extractHostLabel(returnedUrl).orEmpty() }

        val preview = LinkPreview(
            url = returnedUrl,
            title = title,
            description = description,
            imageUrl = safeImageUrl,
            siteName = siteName
        )
        return if (
            title.isNotBlank() ||
            description.isNotBlank() ||
            safeImageUrl.isNotBlank() ||
            siteName.isNotBlank()
        ) {
            preview
        } else {
            null
        }
    }

    internal suspend fun cachePreview(
        normalizedUrl: String,
        preview: LinkPreview,
        dao: LinkPreviewDao? = null,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val safeKey = LinkUtils.sanitizeWebUrl(normalizedUrl) ?: return
        memoryCache[safeKey] = MemoryCacheEntry(preview, nowMillis)
        if (dao != null) {
            runCatching {
                dao.upsert(
                    CachedLinkPreviewEntity(
                        normalizedUrl = safeKey,
                        resolvedUrl = preview.url ?: safeKey,
                        title = preview.title.orEmpty(),
                        description = preview.description.orEmpty(),
                        imageUrl = preview.imageUrl.orEmpty(),
                        siteName = preview.siteName.orEmpty(),
                        cachedAtMillis = nowMillis
                    )
                )
                dao.pruneExpired(nowMillis - CACHE_TTL_MILLIS)
            }
        }
    }

    internal fun clearMemoryCacheForTests() {
        memoryCache.clear()
    }

    private fun CachedLinkPreviewEntity.toDomainModel(): LinkPreview {
        return LinkPreview(
            url = LinkUtils.sanitizeWebUrl(resolvedUrl) ?: normalizedUrl,
            title = title,
            description = description,
            imageUrl = LinkUtils.sanitizeWebUrl(imageUrl).orEmpty(),
            siteName = siteName
        )
    }
}
