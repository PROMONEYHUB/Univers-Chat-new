package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalGlassTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

enum class ChatWallpaperPreset(
    val id: String,
    val label: String,
    val darkColors: List<Long>,
    val lightColors: List<Long>
) {
    DEFAULT(
        id = "default",
        label = "Default",
        darkColors = listOf(0xFF0A0A0A, 0xFF121212, 0xFF0A0A0A),
        lightColors = listOf(0xFFF7F7F7, 0xFFF0F0F0)
    ),
    MIDNIGHT_AURORA(
        id = "midnight_aurora",
        label = "Carbon",
        darkColors = listOf(0xFF0D0D0D, 0xFF1A1A1A, 0xFF080808),
        lightColors = listOf(0xFFEBEBEB, 0xFFDFDFDF, 0xFFE6E6E6)
    ),
    DEEP_OCEAN(
        id = "deep_ocean",
        label = "Obsidian",
        darkColors = listOf(0xFF000000, 0xFF0F0F0F, 0xFF050505),
        lightColors = listOf(0xFFE2E2E2, 0xFFD6D6D6, 0xFFDCDCDC)
    ),
    FOREST_MIST(
        id = "forest_mist",
        label = "Mist",
        darkColors = listOf(0xFF161616, 0xFF242424, 0xFF121212),
        lightColors = listOf(0xFFFAFAFA, 0xFFEDEDED, 0xFFF4F4F4)
    ),
    WARM_DUSK(
        id = "warm_dusk",
        label = "Smoke",
        darkColors = listOf(0xFF1C1C1C, 0xFF2B2B2B, 0xFF141414),
        lightColors = listOf(0xFFF2F2F2, 0xFFE4E4E4, 0xFFEDEDED)
    ),
    GRAPHITE(
        id = "graphite",
        label = "Graphite",
        darkColors = listOf(0xFF0E0E0E, 0xFF1E1E1E, 0xFF101010),
        lightColors = listOf(0xFFE8E8E8, 0xFFF2F2F2, 0xFFDFDFDF)
    );

    companion object {
        const val PRESET_PREFIX = "preset:"
        const val FILE_PREFIX = "file:"

        fun fromWallpaperValue(value: String?): ChatWallpaperPreset? {
            if (value.isNullOrBlank()) return DEFAULT
            if (!value.startsWith(PRESET_PREFIX)) return null
            val id = value.removePrefix(PRESET_PREFIX)
            return entries.firstOrNull { it.id == id } ?: DEFAULT
        }
    }
}

object ChatWallpaperStorage {
    private const val DIR_NAME = "chat_wallpapers"
    private const val MAX_DIM_PX = 1080
    private const val JPEG_QUALITY = 82

    private fun safeFileName(conversationId: String): String {
        val cleaned = conversationId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(80)
        return "wp_${cleaned}.jpg"
    }

    suspend fun saveCustomPhoto(
        context: Context,
        conversationId: String,
        sourceUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }
            val dest = File(dir, safeFileName(conversationId))
            val resolver = context.applicationContext.contentResolver

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val longest = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sampleSize = 1
            while (longest / sampleSize > MAX_DIM_PX * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(sourceUri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: error("Could not read selected image.")

            val finalBitmap = if (max(decoded.width, decoded.height) > MAX_DIM_PX) {
                val scale = MAX_DIM_PX.toFloat() / max(decoded.width, decoded.height).toFloat()
                val w = (decoded.width * scale).toInt().coerceAtLeast(1)
                val h = (decoded.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, w, h, true).also {
                    if (it != decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            FileOutputStream(dest).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            finalBitmap.recycle()
            "${ChatWallpaperPreset.FILE_PREFIX}${dest.absolutePath}"
        }
    }

    fun deleteCustomPhotoIfPresent(value: String?) {
        if (value == null || !value.startsWith(ChatWallpaperPreset.FILE_PREFIX)) return
        val path = value.removePrefix(ChatWallpaperPreset.FILE_PREFIX)
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }
}

@Composable
fun CustomChatWallpaperBackground(
    wallpaperValue: String?,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val context = LocalContext.current

    when {
        wallpaperValue.isNullOrBlank() || wallpaperValue == "${ChatWallpaperPreset.PRESET_PREFIX}default" -> {
            UniversChatWallpaper(modifier = modifier)
        }
        wallpaperValue.startsWith(ChatWallpaperPreset.PRESET_PREFIX) -> {
            val preset = remember(wallpaperValue) {
                ChatWallpaperPreset.fromWallpaperValue(wallpaperValue) ?: ChatWallpaperPreset.DEFAULT
            }
            val colors = remember(preset, tokens.isDark, tokens.isOled) {
                when {
                    tokens.isOled -> listOf(Color(0xFF000000), Color(0xFF000000))
                    tokens.isDark -> preset.darkColors.map { Color(it) }
                    else -> preset.lightColors.map { Color(it) }
                }
            }
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(colors))
            ) {
                if (!tokens.isOled) {
                    TelegramDoodlePattern(
                        color = if (tokens.isDark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.055f),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        wallpaperValue.startsWith(ChatWallpaperPreset.FILE_PREFIX) -> {
            val filePath = remember(wallpaperValue) {
                wallpaperValue.removePrefix(ChatWallpaperPreset.FILE_PREFIX)
            }
            val bitmapState = produceState<Bitmap?>(initialValue = null, key1 = filePath) {
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        val file = File(filePath)
                        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
                    }.getOrNull()
                }
            }
            val bmp = bitmapState.value
            if (bmp != null) {
                Box(modifier = modifier.fillMaxSize()) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Subtle readability scrim so chat bubbles stay crisp over any photo.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (tokens.isDark) Color.Black.copy(alpha = 0.34f)
                                else Color.White.copy(alpha = 0.24f)
                            )
                    )
                }
            } else {
                UniversChatWallpaper(modifier = modifier)
            }
        }
        else -> {
            UniversChatWallpaper(modifier = modifier)
        }
    }
}

/**
 * Lightweight tiled vector doodle overlay evoking Telegram's signature chat wallpaper.
 * Drawn once per layout pass with crisp low-alpha strokes and zero bitmap allocation.
 */
@Composable
fun TelegramDoodlePattern(
    color: Color,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.layout.Spacer(
        modifier = modifier.drawWithCache {
            val tile = 148.dp.toPx()
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
                width = 1.35.dp.toPx(),
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round
            )
            val cols = (size.width / tile).toInt() + 2
            val rows = (size.height / tile).toInt() + 2
            val batchedPath = androidx.compose.ui.graphics.Path()
            val dotCenters = ArrayList<androidx.compose.ui.geometry.Offset>(cols * rows)
            val rCorner = 6f

            for (row in 0 until rows) {
                for (col in 0 until cols) {
                    val ox = col * tile + if (row % 2 == 1) tile * 0.45f else 0f
                    val oy = row * tile

                    // Paper plane motif
                    val px = ox + tile * 0.18f
                    val py = oy + tile * 0.22f
                    batchedPath.moveTo(px - 10f, py + 2f)
                    batchedPath.lineTo(px + 12f, py - 8f)
                    batchedPath.lineTo(px + 4f, py + 12f)
                    batchedPath.lineTo(px, py + 4f)
                    batchedPath.close()

                    // Soft chat bubble motif
                    val bx = ox + tile * 0.68f
                    val by = oy + tile * 0.18f
                    batchedPath.addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            left = bx - 12f,
                            top = by - 9f,
                            right = bx + 12f,
                            bottom = by + 7f,
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(rCorner, rCorner)
                        )
                    )

                    // Four-point sparkle motif
                    val sx = ox + tile * 0.46f
                    val sy = oy + tile * 0.56f
                    batchedPath.moveTo(sx, sy - 9f)
                    batchedPath.quadraticTo(sx + 2f, sy - 2f, sx + 9f, sy)
                    batchedPath.quadraticTo(sx + 2f, sy + 2f, sx, sy + 9f)
                    batchedPath.quadraticTo(sx - 2f, sy + 2f, sx - 9f, sy)
                    batchedPath.quadraticTo(sx - 2f, sy - 2f, sx, sy - 9f)
                    batchedPath.close()

                    // Crescent ring motif
                    val rx = ox + tile * 0.16f
                    val ry = oy + tile * 0.78f
                    batchedPath.addOval(
                        androidx.compose.ui.geometry.Rect(
                            left = rx - 7f,
                            top = ry - 7f,
                            right = rx + 7f,
                            bottom = ry + 7f
                        )
                    )

                    // Wave curve motif
                    val wx = ox + tile * 0.62f
                    val wy = oy + tile * 0.84f
                    batchedPath.moveTo(wx - 10f, wy)
                    batchedPath.quadraticTo(wx - 4f, wy - 7f, wx, wy)
                    batchedPath.quadraticTo(wx + 4f, wy + 7f, wx + 10f, wy)

                    dotCenters.add(androidx.compose.ui.geometry.Offset(ox + tile * 0.84f, oy + tile * 0.74f))
                }
            }

            onDrawBehind {
                drawPath(batchedPath, color, style = stroke)
                for (i in 0 until dotCenters.size) {
                    drawCircle(color = color, radius = 2.1f, center = dotCenters[i])
                }
            }
        }
    )
}

