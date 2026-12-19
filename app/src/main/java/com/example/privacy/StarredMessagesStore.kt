package com.example.privacy

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

@Immutable
data class StarredMessageRecord(
    val conversationId: String,
    val conversationTitle: String,
    val messageId: String,
    val senderName: String,
    val text: String,
    val messageType: String,
    val starredAtMs: Long
) {
    val uniqueKey: String get() = "${conversationId}::${messageId}"
}

fun filterStarredMessages(
    items: List<StarredMessageRecord>,
    query: String
): List<StarredMessageRecord> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return items
    return items.filter { item ->
        item.text.contains(trimmed, ignoreCase = true) ||
            item.senderName.contains(trimmed, ignoreCase = true) ||
            item.conversationTitle.contains(trimmed, ignoreCase = true)
    }
}

/**
 * Local durable store for starred/bookmarked messages across all conversations.
 */
object StarredMessagesStore {
    private const val PREFS_NAME = "univers_starred_messages"
    private const val KEY_ITEMS = "starred_items_json"
    private const val MAX_ITEMS = 500

    private val _items = MutableStateFlow<List<StarredMessageRecord>>(emptyList())
    val items: StateFlow<List<StarredMessageRecord>> = _items.asStateFlow()

    @Volatile
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_ITEMS, null)
            _items.value = parseJson(raw)
            loaded = true
        }
    }

    fun isStarred(conversationId: String, messageId: String): Boolean {
        if (conversationId.isBlank() || messageId.isBlank()) return false
        return _items.value.any { it.conversationId == conversationId && it.messageId == messageId }
    }

    fun toggleStar(context: Context, record: StarredMessageRecord): Boolean {
        ensureLoaded(context)
        val current = _items.value
        val existingIdx = current.indexOfFirst {
            it.conversationId == record.conversationId && it.messageId == record.messageId
        }
        val (next, nowStarred) = if (existingIdx >= 0) {
            current.toMutableList().apply { removeAt(existingIdx) } to false
        } else {
            (listOf(record.copy(text = record.text.take(600))) + current).take(MAX_ITEMS) to true
        }
        _items.value = next
        persist(context, next)
        return nowStarred
    }

    fun remove(context: Context, conversationId: String, messageId: String) {
        ensureLoaded(context)
        val next = _items.value.filterNot {
            it.conversationId == conversationId && it.messageId == messageId
        }
        _items.value = next
        persist(context, next)
    }

    private fun persist(context: Context, list: List<StarredMessageRecord>) {
        val arr = JSONArray()
        for (item in list) {
            val obj = JSONObject().apply {
                put("conversationId", item.conversationId)
                put("conversationTitle", item.conversationTitle)
                put("messageId", item.messageId)
                put("senderName", item.senderName)
                put("text", item.text)
                put("messageType", item.messageType)
                put("starredAtMs", item.starredAtMs)
            }
            arr.put(obj)
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
    }

    private fun parseJson(raw: String?): List<StarredMessageRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val result = ArrayList<StarredMessageRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val convId = obj.optString("conversationId")
                val msgId = obj.optString("messageId")
                if (convId.isBlank() || msgId.isBlank()) continue
                result.add(
                    StarredMessageRecord(
                        conversationId = convId,
                        conversationTitle = obj.optString("conversationTitle").ifBlank { "Chat" },
                        messageId = msgId,
                        senderName = obj.optString("senderName").ifBlank { "Member" },
                        text = obj.optString("text"),
                        messageType = obj.optString("messageType").ifBlank { "text" },
                        starredAtMs = obj.optLong("starredAtMs", 0L)
                    )
                )
            }
            result.sortedByDescending { it.starredAtMs }
        }.getOrDefault(emptyList())
    }
}
