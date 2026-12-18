package com.example.ui.profile

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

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

    fun generateQrImageBitmap(content: String, sizePx: Int = 512): ImageBitmap? {
        if (content.isBlank()) return null
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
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
            bitmap.asImageBitmap()
        } catch (_: Throwable) {
            null
        }
    }
}
