package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.PlusJakartaSansFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

enum class StickerCategory(val label: String) {
    RECENT("Recent"),
    ALL("All"),
    REACTIONS("Reactions"),
    VIBES("Vibes"),
    PARTY("Party"),
    GREETINGS("Greetings")
}

data class CuratedSticker(
    val id: String,
    val emoji: String,
    val label: String,
    val category: StickerCategory,
    val keywords: String
)

data class GiphyGifItem(
    val id: String,
    val title: String,
    val previewUrl: String,
    val shareUrl: String
)

private val CURATED_STICKERS = listOf(
    // Reactions
    CuratedSticker("s_love", "❤️", "Love", StickerCategory.REACTIONS, "heart love like cute"),
    CuratedSticker("s_lol", "😂", "LOL", StickerCategory.REACTIONS, "laugh funny haha cry"),
    CuratedSticker("s_rofl", "🤣", "Dead", StickerCategory.REACTIONS, "rofl lmao laugh floor"),
    CuratedSticker("s_fire", "🔥", "Fire", StickerCategory.REACTIONS, "fire lit hot amazing"),
    CuratedSticker("s_clap", "👏", "Bravo", StickerCategory.REACTIONS, "clap applause bravo nice"),
    CuratedSticker("s_100", "💯", "Facts", StickerCategory.REACTIONS, "100 facts real true"),
    CuratedSticker("s_mind", "🤯", "Whoa", StickerCategory.REACTIONS, "mind blown shock omg"),
    CuratedSticker("s_eyes", "👀", "Spill", StickerCategory.REACTIONS, "eyes look tea gossip"),
    CuratedSticker("s_thumb", "👍", "Got it", StickerCategory.REACTIONS, "yes ok agree thumbs up"),
    CuratedSticker("s_cry", "🥹", "Soft", StickerCategory.REACTIONS, "happy tears touched sweet"),

    // Vibes
    CuratedSticker("s_cool", "😎", "Chill", StickerCategory.VIBES, "cool sunglasses chill vibe"),
    CuratedSticker("s_star", "🤩", "Starstruck", StickerCategory.VIBES, "star wow amazed hype"),
    CuratedSticker("s_spark", "✨", "Magic", StickerCategory.VIBES, "sparkles shine aesthetic magic"),
    CuratedSticker("s_sleep", "😴", "Sleepy", StickerCategory.VIBES, "sleep tired night zzz"),
    CuratedSticker("s_coffee", "☕", "Brew", StickerCategory.VIBES, "coffee morning tea chill"),
    CuratedSticker("s_music", "🎧", "Vibing", StickerCategory.VIBES, "music headphones listen beat"),
    CuratedSticker("s_cloud", "🫧", "Bubble", StickerCategory.VIBES, "bubble chat float pop"),
    CuratedSticker("s_moon", "🌙", "Late", StickerCategory.VIBES, "moon night goodnight stars"),
    CuratedSticker("s_think", "🤔", "Hmm", StickerCategory.VIBES, "think wonder question maybe"),
    CuratedSticker("s_zen", "🫶", "Heart hands", StickerCategory.VIBES, "heart hands support thanks"),

    // Party
    CuratedSticker("s_party", "🎉", "Hype!", StickerCategory.PARTY, "party confetti yay celebrate"),
    CuratedSticker("s_popper", "🥳", "Congrats", StickerCategory.PARTY, "celebrate birthday congrats"),
    CuratedSticker("s_rocket", "🚀", "Send it", StickerCategory.PARTY, "rocket launch moon fast"),
    CuratedSticker("s_trophy", "🏆", "Win", StickerCategory.PARTY, "trophy winner champion best"),
    CuratedSticker("s_crown", "👑", "King/Queen", StickerCategory.PARTY, "crown royalty boss goat"),
    CuratedSticker("s_cake", "🎂", "B-Day", StickerCategory.PARTY, "cake birthday party wish"),
    CuratedSticker("s_pizza", "🍕", "Pizza!", StickerCategory.PARTY, "pizza food hungry eat"),
    CuratedSticker("s_cheers", "🥂", "Cheers", StickerCategory.PARTY, "cheers toast drinks celebrate"),
    CuratedSticker("s_dance", "🪩", "Disco", StickerCategory.PARTY, "dance disco ball weekend"),
    CuratedSticker("s_bolt", "⚡", "Energy", StickerCategory.PARTY, "lightning fast boost energy"),

    // Greetings
    CuratedSticker("s_wave", "👋", "Hey!", StickerCategory.GREETINGS, "hi hello hey wave"),
    CuratedSticker("s_hug", "🤗", "Hug", StickerCategory.GREETINGS, "hug warm welcome miss"),
    CuratedSticker("s_peace", "✌️", "Peace", StickerCategory.GREETINGS, "peace bye see you later"),
    CuratedSticker("s_salute", "🫡", "On it", StickerCategory.GREETINGS, "salute aye copy ok"),
    CuratedSticker("s_sun", "☀️", "Morning", StickerCategory.GREETINGS, "morning sun bright gm"),
    CuratedSticker("s_pray", "🙏", "Thanks", StickerCategory.GREETINGS, "thanks please grateful"),
    CuratedSticker("s_call", "📞", "Call me", StickerCategory.GREETINGS, "phone call talk ring"),
    CuratedSticker("s_omw", "🏃", "OMW", StickerCategory.GREETINGS, "running coming omw soon"),
    CuratedSticker("s_kiss", "😘", "XOXO", StickerCategory.GREETINGS, "kiss love bye mwauh"),
    CuratedSticker("s_ghost", "👻", "Boo!", StickerCategory.GREETINGS, "ghost boo peek hi")
)

private const val RECENT_PREFS_NAME = "bubble_chat_stickers"
private const val RECENT_PREFS_KEY = "recent_sticker_ids"
private const val MAX_RECENT_STICKERS = 8

private fun loadRecentStickerIds(context: Context): List<String> {
    val raw = context.getSharedPreferences(RECENT_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(RECENT_PREFS_KEY, "")
        .orEmpty()
    if (raw.isBlank()) return emptyList()
    return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_RECENT_STICKERS)
}

private fun saveRecentStickerId(context: Context, stickerId: String) {
    val updated = (listOf(stickerId) + loadRecentStickerIds(context).filterNot { it == stickerId })
        .take(MAX_RECENT_STICKERS)
    context.getSharedPreferences(RECENT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(RECENT_PREFS_KEY, updated.joinToString(","))
        .apply()
}

private fun resolveConfiguredGiphyApiKey(): String? {
    val raw = runCatching { BuildConfig.GIPHY_API_KEY }.getOrDefault("").trim()
    return raw.takeUnless { it.isBlank() || it.equals("YOUR_GIPHY_API_KEY", ignoreCase = true) }
}

private suspend fun fetchGiphyGifs(apiKey: String, query: String): Result<List<GiphyGifItem>> =
    withContext(Dispatchers.IO) {
        runCatching {
            val endpoint = if (query.isBlank()) {
                "https://api.giphy.com/v1/gifs/trending?api_key=${Uri.encode(apiKey)}&limit=24&rating=pg"
            } else {
                "https://api.giphy.com/v1/gifs/search?api_key=${Uri.encode(apiKey)}&q=${Uri.encode(query)}&limit=24&rating=pg"
            }
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("GIPHY returned HTTP $code")
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val root = JSONObject(body)
                val data = root.optJSONArray("data") ?: return@runCatching emptyList()
                buildList(data.length()) {
                    for (i in 0 until data.length()) {
                        val obj = data.optJSONObject(i) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val title = obj.optString("title").ifBlank { "GIF" }
                        val images = obj.optJSONObject("images")
                        val preview = images?.optJSONObject("fixed_width_small")?.optString("url")
                            ?.takeIf { it.isNotBlank() }
                            ?: images?.optJSONObject("fixed_width")?.optString("url")
                                ?.takeIf { it.isNotBlank() }
                            ?: continue
                        val share = RichMessageMedia.toPlayableGifUrl(
                            images?.optJSONObject("original")?.optString("url").orEmpty()
                        )
                            ?: "https://media.giphy.com/media/$id/giphy.gif"
                        add(GiphyGifItem(id = id, title = title, previewUrl = preview, shareUrl = share))
                    }
                }
            } finally {
                conn.disconnect()
            }
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerGifPickerSheet(
    onDismiss: () -> Unit,
    onSendSticker: (emoji: String) -> Unit,
    onSendGifUrl: (url: String, title: String) -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalGlassTokens.current
    val haptics = rememberIosHaptics()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Stickers, 1 = GIFs
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(StickerCategory.ALL) }
    var recentIds by remember { mutableStateOf(loadRecentStickerIds(context)) }

    val giphyApiKey = remember { resolveConfiguredGiphyApiKey() }
    var gifResults by remember { mutableStateOf<List<GiphyGifItem>>(emptyList()) }
    var isLoadingGifs by remember { mutableStateOf(false) }
    var gifError by remember { mutableStateOf<String?>(null) }
    var gifRetryTrigger by remember { mutableIntStateOf(0) }

    val sheetBg = if (tokens.isOled) Color(0xFF000000)
    else if (tokens.isDark) Color(0xFF0A0A0A)
    else Color(0xFFFFFFFF)
    val tileBg = if (tokens.isOled) Color(0xFF0D0D0D)
    else if (tokens.isDark) tokens.surfaceElevated
    else Color(0xFFFFFFFF)
    val elevatedBg = if (tokens.isOled) Color(0xFF161616)
    else if (tokens.isDark) Color(0xFF262626)
    else Color(0xFFF2F2F2)
    val tileBorder = tokens.borderArchitectural
    val activeAccent = tokens.accentBlue

    val recentStickers = remember(recentIds) {
        val byId = CURATED_STICKERS.associateBy { it.id }
        recentIds.mapNotNull { byId[it] }
    }
    val filteredStickers = remember(searchQuery, selectedCategory, recentStickers) {
        val q = searchQuery.trim().lowercase()
        val source = if (selectedCategory == StickerCategory.RECENT) recentStickers else CURATED_STICKERS
        source.filter { item ->
            val catMatch = selectedCategory == StickerCategory.ALL ||
                selectedCategory == StickerCategory.RECENT ||
                item.category == selectedCategory
            val qMatch = q.isEmpty() ||
                item.label.lowercase().contains(q) ||
                item.keywords.contains(q) ||
                item.emoji.contains(q)
            catMatch && qMatch
        }
    }

    LaunchedEffect(activeTab, searchQuery, giphyApiKey, gifRetryTrigger) {
        if (activeTab != 1 || giphyApiKey == null) return@LaunchedEffect
        isLoadingGifs = true
        gifError = null
        if (searchQuery.isNotBlank()) delay(320L)
        val result = fetchGiphyGifs(giphyApiKey, searchQuery.trim())
        result.onSuccess { items ->
            gifResults = items
            gifError = null
        }.onFailure { err ->
            gifError = err.message ?: "Unable to load GIFs right now."
        }
        isLoadingGifs = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        contentColor = tokens.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("sticker_gif_picker_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(480.dp)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp)
        ) {
            // Segmented Tabs: Stickers | GIFs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(elevatedBg)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    Triple(0, "Stickers", Icons.Rounded.SentimentSatisfiedAlt),
                    Triple(1, "GIFs", Icons.Rounded.GifBox)
                ).forEach { (idx, label, icon) ->
                    val selected = activeTab == idx
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) activeAccent else Color.Transparent)
                            .clickable {
                                haptics.selectionTick()
                                activeTab = idx
                            }
                            .padding(vertical = 8.dp)
                            .testTag("picker_tab_${label.lowercase()}")
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) tokens.onAccent else tokens.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (selected) tokens.onAccent else tokens.textSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search input
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(tileBg)
                    .border(0.75.dp, tileBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = if (activeTab == 0) "Search stickers..." else "Search GIFs via GIPHY...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it.take(60) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                        cursorBrush = SolidColor(activeAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sticker_gif_search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { searchQuery = "" },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (activeTab == 0) {
                // Recent row when available and not actively searching
                if (recentStickers.isNotEmpty() && searchQuery.isBlank() && selectedCategory == StickerCategory.ALL) {
                    Text(
                        text = "Recent",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary,
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        items(recentStickers, key = { "recent_${it.id}" }) { sticker ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(tileBg)
                                    .border(0.75.dp, tileBorder, RoundedCornerShape(14.dp))
                                    .clickable {
                                        haptics.lightTap()
                                        saveRecentStickerId(context, sticker.id)
                                        recentIds = loadRecentStickerIds(context)
                                        onSendSticker(sticker.emoji)
                                        onDismiss()
                                    }
                            ) {
                                Text(text = sticker.emoji, fontSize = 26.sp)
                            }
                        }
                    }
                }

                // Category chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    items(StickerCategory.entries, key = { it.name }) { category ->
                        val selected = selectedCategory == category
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) activeAccent else tileBg)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) activeAccent else tileBorder,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .clickable {
                                    haptics.selectionTick()
                                    selectedCategory = category
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) tokens.onAccent else tokens.textSecondary
                            )
                        }
                    }
                }

                if (filteredStickers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (selectedCategory == StickerCategory.RECENT && recentStickers.isEmpty()) {
                                "Stickers you send will appear here"
                            } else {
                                "No matching stickers"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        items(filteredStickers, key = { it.id }) { sticker ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .aspectRatio(0.95f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(tileBg)
                                    .border(0.75.dp, tileBorder, RoundedCornerShape(18.dp))
                                    .clickable {
                                        haptics.lightTap()
                                        saveRecentStickerId(context, sticker.id)
                                        recentIds = loadRecentStickerIds(context)
                                        onSendSticker(sticker.emoji)
                                        onDismiss()
                                    }
                                    .padding(6.dp)
                                    .testTag("sticker_tile_${sticker.id}")
                            ) {
                                Text(text = sticker.emoji, fontSize = 30.sp)
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = sticker.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                // GIFs tab (real GIPHY API via BuildConfig.GIPHY_API_KEY — zero mock GIFs)
                when {
                    giphyApiKey == null -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(tileBg)
                                    .border(0.75.dp, tileBorder, RoundedCornerShape(22.dp))
                                    .padding(22.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(activeAccent.copy(alpha = 0.14f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VpnKey,
                                        contentDescription = null,
                                        tint = activeAccent,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Text(
                                    text = "Connect GIPHY for live GIF search",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Add GIPHY_API_KEY in the Secrets panel to enable trending and searchable GIFs. Stickers work offline anytime.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                                TextButton(
                                    onClick = { activeTab = 0 },
                                    modifier = Modifier.testTag("switch_to_stickers_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = activeAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Browse Stickers", color = activeAccent)
                                }
                            }
                        }
                    }

                    isLoadingGifs -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = activeAccent, modifier = Modifier.size(30.dp))
                        }
                    }

                    gifError != null -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = gifError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                                TextButton(onClick = { gifRetryTrigger += 1 }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = activeAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry", color = activeAccent)
                                }
                            }
                        }
                    }

                    gifResults.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No GIFs found for \"${searchQuery.trim()}\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textSecondary
                            )
                        }
                    }

                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            items(gifResults, key = { it.id }) { gif ->
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1.1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(tileBg)
                                        .border(0.75.dp, tileBorder, RoundedCornerShape(14.dp))
                                        .clickable {
                                            haptics.lightTap()
                                            onSendGifUrl(gif.shareUrl, gif.title)
                                            onDismiss()
                                        }
                                        .testTag("gif_tile_${gif.id}")
                                ) {
                                    AsyncImage(
                                        model = gif.previewUrl,
                                        contentDescription = gif.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
