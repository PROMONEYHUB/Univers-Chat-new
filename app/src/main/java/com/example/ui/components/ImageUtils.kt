package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ImageUtils {
    const val AVATAR_DATA_URI_PREFIX = "data:image/jpeg;base64,"
    private const val MAX_DIMENSION_PX = 960
    private const val MAX_RAW_BYTES = 54_000
    private const val AVATAR_MAX_DIMENSION_PX = 256
    private const val AVATAR_MAX_RAW_BYTES = 32_000

    private val bitmapCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(8 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private val imageBitmapCache: LruCache<String, ImageBitmap> = object : LruCache<String, ImageBitmap>(10 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            val kb = (value.width.toLong() * value.height.toLong() * 4L) / 1024L
            return kb.coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()
        }
    }

    private fun cacheKey(payload: String, maxTargetPx: Int? = null): String {
        val len = payload.length
        val prefix = if (len > 24) payload.substring(0, 24) else payload
        val middle = if (len > 72) payload.substring(len / 2 - 12, len / 2 + 12) else ""
        val suffix = if (len > 24) payload.substring(len - 24) else ""
        return "${maxTargetPx ?: 0}:$len:$prefix:$middle:$suffix"
    }

    fun clearCachesOnMemoryPressure() {
        bitmapCache.evictAll()
        imageBitmapCache.evictAll()
    }

    fun encodeUriToCompressedBase64(context: Context, uri: Uri): String? {
        return try {
            val original = decodeUriToBitmap(context, uri, MAX_DIMENSION_PX) ?: return null

            val maxSide = max(original.width, original.height)
            val scaled = if (maxSide > MAX_DIMENSION_PX) {
                val scale = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
                val w = (original.width * scale).roundToInt().coerceAtLeast(1)
                val h = (original.height * scale).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(original, w, h, true)
            } else {
                original
            }
            if (scaled != original) original.recycle()

            val bytes = compressJpegToBudget(scaled, MAX_RAW_BYTES)
            scaled.recycle()
            if (bytes == null) return null

            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Scales a captured [Bitmap] to fit within [MAX_DIMENSION_PX], compresses it to JPEG
     * within [MAX_RAW_BYTES], and returns a Firestore-safe Base64 string.
     */
    fun encodeBitmapToCompressedBase64(bitmap: Bitmap): String? {
        return try {
            val maxSide = max(bitmap.width, bitmap.height)
            val scaled = if (maxSide > MAX_DIMENSION_PX) {
                val scale = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
                val w = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
                val h = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(bitmap, w, h, true)
            } else {
                bitmap
            }
            val bytes = compressJpegToBudget(scaled, MAX_RAW_BYTES)
            if (scaled != bitmap && !scaled.isRecycled) {
                scaled.recycle()
            }
            bytes?.let { Base64.encodeToString(it, Base64.NO_WRAP) }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Center-crops the picked image into a 1:1 square avatar, scales to at most 256x256,
     * and encodes it as a compact JPEG data URI suitable for Firestore persistence.
     */
    fun encodeAvatarToDataUri(context: Context, uri: Uri): String? {
        return try {
            val original = decodeUriToBitmap(context, uri, AVATAR_MAX_DIMENSION_PX * 2) ?: return null
            val side = min(original.width, original.height).coerceAtLeast(1)
            val cropX = ((original.width - side) / 2).coerceAtLeast(0)
            val cropY = ((original.height - side) / 2).coerceAtLeast(0)
            val squared = Bitmap.createBitmap(original, cropX, cropY, side, side)
            if (squared != original) original.recycle()

            val targetSize = min(side, AVATAR_MAX_DIMENSION_PX)
            val scaled = if (side > targetSize) {
                Bitmap.createScaledBitmap(squared, targetSize, targetSize, true)
            } else {
                squared
            }
            if (scaled != squared) squared.recycle()

            val bytes = compressJpegToBudget(scaled, AVATAR_MAX_RAW_BYTES)
            scaled.recycle()
            if (bytes == null) return null

            AVATAR_DATA_URI_PREFIX + Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Throwable) {
            null
        }
    }

    fun decodeAvatarCropPreview(context: Context, uri: Uri): Bitmap? {
        return try {
            decodeUriToBitmap(context, uri, 1024)
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Applies interactive pan/zoom crop inside a 1:1 square, resizes to exact 256x256,
     * and encodes JPEG at quality 75 (guaranteeing total dataUri <= 40,000 chars).
     */
    fun encodeCircleAvatar256Jpeg75(
        context: Context,
        uri: Uri,
        zoom: Float = 1f,
        normalizedPanX: Float = 0f,
        normalizedPanY: Float = 0f
    ): String? {
        return try {
            val original = decodeUriToBitmap(context, uri, 1024) ?: return null
            val minSide = min(original.width, original.height).coerceAtLeast(1)
            val safeZoom = zoom.coerceIn(1f, 3f)
            val cropSide = (minSide / safeZoom).roundToInt().coerceIn(1, minSide)

            val maxOffsetX = ((original.width - cropSide) / 2f).coerceAtLeast(0f)
            val maxOffsetY = ((original.height - cropSide) / 2f).coerceAtLeast(0f)
            val centerX = original.width / 2f - normalizedPanX.coerceIn(-1f, 1f) * maxOffsetX
            val centerY = original.height / 2f - normalizedPanY.coerceIn(-1f, 1f) * maxOffsetY

            val cropLeft = (centerX - cropSide / 2f).roundToInt().coerceIn(0, original.width - cropSide)
            val cropTop = (centerY - cropSide / 2f).roundToInt().coerceIn(0, original.height - cropSide)

            val cropped = Bitmap.createBitmap(original, cropLeft, cropTop, cropSide, cropSide)
            if (cropped != original) original.recycle()

            val scaled = if (cropped.width != AVATAR_MAX_DIMENSION_PX || cropped.height != AVATAR_MAX_DIMENSION_PX) {
                Bitmap.createScaledBitmap(cropped, AVATAR_MAX_DIMENSION_PX, AVATAR_MAX_DIMENSION_PX, true)
            } else {
                cropped
            }
            if (scaled != cropped) cropped.recycle()

            var quality = 75
            var dataUri: String? = null
            while (quality >= 40) {
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                val encoded = AVATAR_DATA_URI_PREFIX + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                if (encoded.length <= 39_500) {
                    dataUri = encoded
                    break
                }
                quality -= 10
            }
            if (!scaled.isRecycled) scaled.recycle()
            dataUri
        } catch (_: Throwable) {
            null
        }
    }

    fun isDataUri(value: String?): Boolean {
        return !value.isNullOrBlank() && value.startsWith("data:image/")
    }

    fun decodeDataUriToBitmap(dataUri: String, maxTargetPx: Int? = null): Bitmap? {
        val commaIndex = dataUri.indexOf(',')
        if (commaIndex < 0 || commaIndex >= dataUri.lastIndex) return null
        val payload = dataUri.substring(commaIndex + 1)
        return decodeBase64ToBitmap(payload, maxTargetPx)
    }

    fun getCachedDataUriImageBitmap(dataUri: String?, maxTargetPx: Int? = null): ImageBitmap? {
        if (dataUri.isNullOrBlank()) return null
        val commaIndex = dataUri.indexOf(',')
        if (commaIndex < 0 || commaIndex >= dataUri.lastIndex) return null
        return getCachedBase64ImageBitmap(dataUri.substring(commaIndex + 1), maxTargetPx)
    }

    fun getCachedBase64ImageBitmap(base64: String?, maxTargetPx: Int? = null): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        return imageBitmapCache.get(cacheKey(base64, maxTargetPx))
    }

    fun decodeDataUriToImageBitmap(dataUri: String, maxTargetPx: Int? = null): ImageBitmap? {
        val commaIndex = dataUri.indexOf(',')
        if (commaIndex < 0 || commaIndex >= dataUri.lastIndex) return null
        val payload = dataUri.substring(commaIndex + 1)
        return decodeBase64ToImageBitmap(payload, maxTargetPx)
    }

    fun decodeBase64ToImageBitmap(base64: String, maxTargetPx: Int? = null): ImageBitmap? {
        return try {
            val key = cacheKey(base64, maxTargetPx)
            imageBitmapCache.get(key)?.let { return it }
            val bitmap = decodeBase64ToBitmap(base64, maxTargetPx) ?: return null
            val imageBitmap = bitmap.asImageBitmap()
            imageBitmapCache.put(key, imageBitmap)
            imageBitmap
        } catch (_: OutOfMemoryError) {
            clearCachesOnMemoryPressure()
            null
        } catch (_: Throwable) {
            null
        }
    }

    fun decodeBase64ToBitmap(base64: String, maxTargetPx: Int? = null): Bitmap? {
        val key = cacheKey(base64, maxTargetPx)
        bitmapCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val decoded = if (maxTargetPx != null && maxTargetPx > 0) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sampleSize = 1
                val maxSide = max(bounds.outWidth, bounds.outHeight)
                while (maxSide > 0 && (maxSide / (sampleSize * 2)) >= maxTargetPx && sampleSize < 32) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            } else {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            }
            decoded?.also { bmp ->
                bitmapCache.put(key, bmp)
            }
        } catch (_: OutOfMemoryError) {
            clearCachesOnMemoryPressure()
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeUriToBitmap(context: Context, uri: Uri, maxTargetPx: Int): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxSide = max(info.size.width, info.size.height)
                if (maxSide > maxTargetPx && maxSide > 0) {
                    val scale = maxTargetPx.toFloat() / maxSide.toFloat()
                    val targetW = (info.size.width * scale).roundToInt().coerceAtLeast(1)
                    val targetH = (info.size.height * scale).roundToInt().coerceAtLeast(1)
                    decoder.setTargetSize(targetW, targetH)
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            val maxSide = max(bounds.outWidth, bounds.outHeight)
            while (maxSide / (sampleSize * 2) >= maxTargetPx && sampleSize < 32) {
                sampleSize *= 2
            }
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
        }
    }

    private fun compressJpegToBudget(bitmap: Bitmap, maxBytes: Int): ByteArray? {
        var current = bitmap
        var ownsCurrent = false
        try {
            repeat(3) { attempt ->
                var quality = if (attempt == 0) 82 else 68
                var bytes: ByteArray
                do {
                    val baos = ByteArrayOutputStream()
                    current.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    bytes = baos.toByteArray()
                    quality -= 10
                } while (bytes.size > maxBytes && quality >= 22)

                if (bytes.size <= maxBytes) return bytes

                val nextW = (current.width * 0.72f).roundToInt().coerceAtLeast(64)
                val nextH = (current.height * 0.72f).roundToInt().coerceAtLeast(64)
                if (nextW == current.width && nextH == current.height) return null
                val nextBitmap = Bitmap.createScaledBitmap(current, nextW, nextH, true)
                if (ownsCurrent) current.recycle()
                current = nextBitmap
                ownsCurrent = true
            }
            return null
        } finally {
            if (ownsCurrent && !current.isRecycled) {
                current.recycle()
            }
        }
    }
}
