package com.example.ui.profile

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ProfileQrUtils {
    private val HANDLE_REGEX = Regex("^[a-z][a-z0-9_]{2,19}$")

    fun buildProfileLink(handle: String): String {
        val normalized = handle.trim().removePrefix("@").lowercase()
        return "universchat://user/$normalized"
    }

    fun parseHandleFromUriOrQr(rawValue: String?): String? {
        val trimmed = rawValue?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull()
        val candidate = when {
            uri != null && uri.scheme.equals("universchat", ignoreCase = true) &&
                uri.host.equals("user", ignoreCase = true) -> {
                uri.pathSegments.firstOrNull()?.trim()?.removePrefix("@")?.lowercase()
            }
            else -> null
        }
        return candidate?.takeIf { HANDLE_REGEX.matches(it) }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 2,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            bitmap.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            bitmap
        } catch (_: Throwable) {
            null
        }
    }

    fun generateQrImageBitmap(content: String, sizePx: Int = 512): ImageBitmap? {
        return generateQrBitmap(content, sizePx)?.asImageBitmap()
    }

    suspend fun saveQrToGallery(
        context: Context,
        handle: String,
        content: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = generateQrBitmap(content, sizePx = 1024)
                ?: error("Could not generate QR code.")
            val safeHandle = handle.replace(Regex("[^a-zA-Z0-9_]"), "_").ifBlank { "profile" }
            val fileName = "bubble_chat_qr_${safeHandle}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/Bubble Chat"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.applicationContext.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create image in Photos.")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        "Failed to write PNG image."
                    }
                } ?: error("Could not open output stream.")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
            } catch (t: Throwable) {
                resolver.delete(uri, null, null)
                throw t
            } finally {
                bitmap.recycle()
            }
            fileName
        }
    }
}
