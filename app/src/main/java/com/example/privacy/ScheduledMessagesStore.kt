package com.example.privacy

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Immutable
data class ScheduledMessageRecord(
    val id: String = UUID.randomUUID().toString(),
    val conversationId: String,
    val conversationTitle: String,
    val text: String,
    val scheduledForMs: Long,
    val createdAtMs: Long = System.currentTimeMillis(),
    val replyToMessageId: String? = null,
    val replyToPreview: String? = null
)

@Immutable
data class MessageReminderRecord(
    val id: String = UUID.randomUUID().toString(),
    val conversationId: String,
    val messageId: String,
    val senderName: String,
    val previewText: String,
    val remindAtMs: Long,
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * Local durable store for scheduled messages and message reminders per conversation.
 * Keeps data safely on-device with zero backend schema changes.
 */
object ScheduledMessagesStore {
    private const val PREFS_NAME = "univers_scheduled_and_reminders"
    private const val KEY_SCHEDULED = "scheduled_messages_json"
    private const val KEY_REMINDERS = "message_reminders_json"
    private const val MAX_ITEMS = 200

    private val _scheduled = MutableStateFlow<List<ScheduledMessageRecord>>(emptyList())
    val scheduled: StateFlow<List<ScheduledMessageRecord>> = _scheduled.asStateFlow()

    private val _reminders = MutableStateFlow<List<MessageReminderRecord>>(emptyList())
    val reminders: StateFlow<List<MessageReminderRecord>> = _reminders.asStateFlow()

    @Volatile
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _scheduled.value = parseScheduledJson(prefs.getString(KEY_SCHEDULED, null))
            _reminders.value = parseRemindersJson(prefs.getString(KEY_REMINDERS, null))
            loaded = true
        }
    }

    fun scheduleMessage(context: Context, record: ScheduledMessageRecord) {
        ensureLoaded(context)
        val next = (_scheduled.value + record.copy(text = record.text.take(2000)))
            .sortedBy { it.scheduledForMs }
            .take(MAX_ITEMS)
        _scheduled.value = next
        persistScheduled(context, next)
    }

    fun removeScheduled(context: Context, id: String) {
        ensureLoaded(context)
        val next = _scheduled.value.filterNot { it.id == id }
        _scheduled.value = next
        persistScheduled(context, next)
    }

    fun rescheduleMessage(context: Context, id: String, newTimeMs: Long) {
        ensureLoaded(context)
        val next = _scheduled.value
            .map { if (it.id == id) it.copy(scheduledForMs = newTimeMs) else it }
            .sortedBy { it.scheduledForMs }
        _scheduled.value = next
        persistScheduled(context, next)
    }

    fun popDueMessages(context: Context, conversationId: String, nowMs: Long = System.currentTimeMillis()): List<ScheduledMessageRecord> {
        ensureLoaded(context)
        val due = _scheduled.value.filter { it.conversationId == conversationId && it.scheduledForMs <= nowMs }
        if (due.isEmpty()) return emptyList()
        val dueIds = due.map { it.id }.toSet()
        val remaining = _scheduled.value.filterNot { it.id in dueIds }
        _scheduled.value = remaining
        persistScheduled(context, remaining)
        return due
    }

    fun setReminder(context: Context, record: MessageReminderRecord) {
        ensureLoaded(context)
        val filtered = _reminders.value.filterNot {
            it.conversationId == record.conversationId && it.messageId == record.messageId
        }
        val next = (filtered + record.copy(previewText = record.previewText.take(200)))
            .sortedBy { it.remindAtMs }
            .take(MAX_ITEMS)
        _reminders.value = next
        persistReminders(context, next)
    }

    fun removeReminder(context: Context, conversationId: String, messageId: String) {
        ensureLoaded(context)
        val next = _reminders.value.filterNot {
            it.conversationId == conversationId && it.messageId == messageId
        }
        _reminders.value = next
        persistReminders(context, next)
    }

    fun removeReminderById(context: Context, reminderId: String) {
        ensureLoaded(context)
        val next = _reminders.value.filterNot { it.id == reminderId }
        _reminders.value = next
        persistReminders(context, next)
    }

    private fun persistScheduled(context: Context, list: List<ScheduledMessageRecord>) {
        val arr = JSONArray()
        for (item in list) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("conversationId", item.conversationId)
                    put("conversationTitle", item.conversationTitle)
                    put("text", item.text)
                    put("scheduledForMs", item.scheduledForMs)
                    put("createdAtMs", item.createdAtMs)
                    item.replyToMessageId?.let { put("replyToMessageId", it) }
                    item.replyToPreview?.let { put("replyToPreview", it) }
                }
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SCHEDULED, arr.toString())
            .apply()
    }

    private fun persistReminders(context: Context, list: List<MessageReminderRecord>) {
        val arr = JSONArray()
        for (item in list) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("conversationId", item.conversationId)
                    put("messageId", item.messageId)
                    put("senderName", item.senderName)
                    put("previewText", item.previewText)
                    put("remindAtMs", item.remindAtMs)
                    put("createdAtMs", item.createdAtMs)
                }
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_REMINDERS, arr.toString())
            .apply()
    }

    private fun parseScheduledJson(raw: String?): List<ScheduledMessageRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val convId = obj.optString("conversationId")
                    val text = obj.optString("text")
                    if (id.isBlank() || convId.isBlank() || text.isBlank()) continue
                    add(
                        ScheduledMessageRecord(
                            id = id,
                            conversationId = convId,
                            conversationTitle = obj.optString("conversationTitle").ifBlank { "Chat" },
                            text = text,
                            scheduledForMs = obj.optLong("scheduledForMs", 0L),
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                            replyToMessageId = obj.optString("replyToMessageId").takeIf { it.isNotBlank() },
                            replyToPreview = obj.optString("replyToPreview").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }.sortedBy { it.scheduledForMs }
        }.getOrDefault(emptyList())
    }

    private fun parseRemindersJson(raw: String?): List<MessageReminderRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val convId = obj.optString("conversationId")
                    val msgId = obj.optString("messageId")
                    if (id.isBlank() || convId.isBlank() || msgId.isBlank()) continue
                    add(
                        MessageReminderRecord(
                            id = id,
                            conversationId = convId,
                            messageId = msgId,
                            senderName = obj.optString("senderName").ifBlank { "Member" },
                            previewText = obj.optString("previewText"),
                            remindAtMs = obj.optLong("remindAtMs", 0L),
                            createdAtMs = obj.optLong("createdAtMs", 0L)
                        )
                    )
                }
            }.sortedBy { it.remindAtMs }
        }.getOrDefault(emptyList())
    }
}
