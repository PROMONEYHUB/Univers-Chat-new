package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.graphics.createBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val MEDIA_SAVE_ALBUM = "Bubble Chat"
private const val JPEG_QUALITY = 95

/**
 * Saves a [Bitmap] into the device gallery using scoped [MediaStore] APIs without
 * requiring broad storage permissions. On API 29+ the image is written under
 * `Pictures/Bubble Chat` with `IS_PENDING` until flushing completes.
 */
suspend fun saveBitmapToGallery(
    context: Context,
    bitmap: Bitmap,
    fileNamePrefix: String = "bubble_chat"
): Result<Uri> = withContext(Dispatchers.IO) {
    val resolver = context.applicationContext.contentResolver
    val safePrefix = fileNamePrefix
        .lowercase(Locale.US)
        .replace(Regex("[^a-z0-9_]+"), "_")
        .trim('_')
        .ifBlank { "bubble_chat" }
    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
    val displayName = "${safePrefix}_$timestamp.jpg"

    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        put(MediaStore.Images.Media.DATE_ADDED, System.currentTimeMillis() / 1000L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/$MEDIA_SAVE_ALBUM"
            )
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }

    var insertedUri: Uri? = null
    runCatching {
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Could not create MediaStore entry")
        insertedUri = uri

        resolver.openOutputStream(uri)?.use { stream ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)) {
                throw IOException("Failed to encode image as JPEG")
            }
            stream.flush()
        } ?: throw IOException("Could not open output stream for image")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val readyValues = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            resolver.update(uri, readyValues, null, null)
        }
        uri
    }.onFailure {
        insertedUri?.let { orphanUri ->
            runCatching { resolver.delete(orphanUri, null, null) }
        }
    }
}

/**
 * Loads a remote HTTP/HTTPS image through Coil at original resolution (reusing cache
 * whenever available) and saves it to the device gallery via [saveBitmapToGallery].
 */
suspend fun saveImageUrlToGallery(
    context: Context,
    imageUrl: String,
    fileNamePrefix: String = "bubble_chat"
): Result<Uri> = withContext(Dispatchers.IO) {
    val trimmed = imageUrl.trim()
    val lower = trimmed.lowercase(Locale.US)
    if (!lower.startsWith("https://") && !lower.startsWith("http://")) {
        return@withContext Result.failure(IllegalArgumentException("Unsupported image URL"))
    }

    runCatching {
        val appContext = context.applicationContext
        val request = ImageRequest.Builder(appContext)
            .data(trimmed)
            .size(Size.ORIGINAL)
            .allowHardware(false)
            .build()
        val result = appContext.imageLoader.execute(request)
        if (result !is SuccessResult) {
            throw IOException("Failed to download image")
        }
        val bitmap = result.drawable.toBitmapSafely()
            ?: throw IOException("Image format could not be decoded")
        saveBitmapToGallery(
            context = appContext,
            bitmap = bitmap,
            fileNamePrefix = fileNamePrefix
        ).getOrThrow()
    }
}

private fun Drawable.toBitmapSafely(): Bitmap? {
    if (this is BitmapDrawable && bitmap != null) {
        return bitmap
    }
    val width = intrinsicWidth.takeIf { it > 0 } ?: return null
    val height = intrinsicHeight.takeIf { it > 0 } ?: return null
    val target = createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(target)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    return target
}
