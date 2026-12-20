package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.model.Message
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date

/**
 * Persisted unsent message waiting for automatic retry when connectivity returns
 * or when the user re-opens Bubble Chat after a restart.
 */
data class PendingOutboxEntry(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val senderPhotoUrl: String,
    val members: List<String>,
    val text: String,
    val replyToMessageId: String? = null,
    val replyToSenderName: String? = null,
    val replyToPreview: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val attemptCount: Int = 1,
    val lastError: String? = null,
    val retryable: Boolean = true
) {
    fun toOptimisticMessage(syncStatus: String = Message.SYNC_FAILED): Message = Message(
        id = id,
        conversationId = conversationId,
        senderId = senderId,
        senderName = senderName,
        senderPhotoUrl = senderPhotoUrl,
        members = members,
        type = Message.TYPE_TEXT,
        text = text,
        replyToMessageId = replyToMessageId,
        replyToSenderName = replyToSenderName,
        replyToPreview = replyToPreview,
        isLinkPreviewLoading = false,
        createdAt = Timestamp(Date(createdAtMillis)),
        syncStatus = syncStatus
    )
}

/**
 * Lightweight, atomic JSON-file outbox scoped per user inside app internal storage.
 * Survives process death and app restarts without requiring Room schema migrations.
 */
class PendingMessageOutbox(
    private val file: File
) {
    constructor(context: Context, userId: String) : this(
        File(context.applicationContext.filesDir, "pending_outbox_${sanitizeFileSegment(userId)}.json")
    )

    private val lock = Any()

    fun getAll(): List<PendingOutboxEntry> = synchronized(lock) {
        readEntriesLocked()
    }

    fun getForConversation(conversationId: String): List<PendingOutboxEntry> = synchronized(lock) {
        if (conversationId.isBlank()) return@synchronized emptyList()
        readEntriesLocked()
            .filter { it.conversationId == conversationId }
            .sortedBy { it.createdAtMillis }
    }

    fun enqueue(entry: PendingOutboxEntry) = synchronized(lock) {
        if (entry.id.isBlank() || entry.conversationId.isBlank()) return@synchronized
        val current = readEntriesLocked().filterNot { it.id == entry.id }.toMutableList()
        current.add(entry)
        // Guardrail: cap total outbox entries so storage stays bounded.
        val trimmed = if (current.size > MAX_OUTBOX_ENTRIES) {
            current.sortedByDescending { it.createdAtMillis }.take(MAX_OUTBOX_ENTRIES)
        } else {
            current
        }
        writeEntriesLocked(trimmed)
    }

    fun remove(messageId: String) = synchronized(lock) {
        if (messageId.isBlank()) return@synchronized
        val current = readEntriesLocked()
        val next = current.filterNot { it.id == messageId }
        if (next.size != current.size) {
            writeEntriesLocked(next)
        }
    }

    fun markAttemptFailed(
        messageId: String,
        errorMessage: String?,
        retryable: Boolean
    ) = synchronized(lock) {
        if (messageId.isBlank()) return@synchronized
        val current = readEntriesLocked()
        var changed = false
        val next = current.map { entry ->
            if (entry.id == messageId) {
                changed = true
                entry.copy(
                    attemptCount = entry.attemptCount + 1,
                    lastError = errorMessage,
                    retryable = retryable
                )
            } else {
                entry
            }
        }
        if (changed) {
            writeEntriesLocked(next)
        }
    }

    private fun readEntriesLocked(): List<PendingOutboxEntry> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val raw = file.readText(Charsets.UTF_8)
            decodeEntriesJson(raw)
        }.onFailure { err ->
            Log.w(TAG, "Failed reading pending outbox file", err)
        }.getOrDefault(emptyList())
    }

    private fun writeEntriesLocked(entries: List<PendingOutboxEntry>) {
        runCatching {
            file.parentFile?.mkdirs()
            val encoded = encodeEntriesJson(entries)
            val tmpFile = File(file.parentFile, "${file.name}.tmp")
            tmpFile.writeText(encoded, Charsets.UTF_8)
            if (!tmpFile.renameTo(file)) {
                file.writeText(encoded, Charsets.UTF_8)
                tmpFile.delete()
            }
        }.onFailure { err ->
            Log.w(TAG, "Failed writing pending outbox file", err)
        }
    }

    companion object {
        private const val TAG = "PendingMessageOutbox"
        private const val MAX_OUTBOX_ENTRIES = 100

        private fun sanitizeFileSegment(raw: String): String {
            val cleaned = raw.replace(Regex("[^A-Za-z0-9_-]"), "_")
            return cleaned.ifBlank { "default" }.take(64)
        }

        /**
         * Returns true when a send failure is transient (offline, timeout, unavailable, etc.)
         * and safe to auto-retry when connectivity returns. Permanent errors like permission
         * denied or invalid arguments require user action instead of background loops.
         */
        fun isRetryableSendError(error: Throwable?): Boolean {
            if (error == null) return true
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            return when (fsError?.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
                FirebaseFirestoreException.Code.UNAUTHENTICATED,
                FirebaseFirestoreException.Code.INVALID_ARGUMENT,
                FirebaseFirestoreException.Code.NOT_FOUND,
                FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                FirebaseFirestoreException.Code.ALREADY_EXISTS -> false
                else -> true
            }
        }

        fun encodeEntriesJson(entries: List<PendingOutboxEntry>): String {
            val array = JSONArray()
            entries.forEach { entry ->
                val membersArray = JSONArray()
                entry.members.forEach { membersArray.put(it) }
                val obj = JSONObject().apply {
                    put("id", entry.id)
                    put("conversationId", entry.conversationId)
                    put("senderId", entry.senderId)
                    put("senderName", entry.senderName)
                    put("senderPhotoUrl", entry.senderPhotoUrl)
                    put("members", membersArray)
                    put("text", entry.text)
                    if (!entry.replyToMessageId.isNullOrBlank()) {
                        put("replyToMessageId", entry.replyToMessageId)
                    }
                    if (!entry.replyToSenderName.isNullOrBlank()) {
                        put("replyToSenderName", entry.replyToSenderName)
                    }
                    if (!entry.replyToPreview.isNullOrBlank()) {
                        put("replyToPreview", entry.replyToPreview)
                    }
                    put("createdAtMillis", entry.createdAtMillis)
                    put("attemptCount", entry.attemptCount)
                    if (!entry.lastError.isNullOrBlank()) {
                        put("lastError", entry.lastError)
                    }
                    put("retryable", entry.retryable)
                }
                array.put(obj)
            }
            return array.toString()
        }

        fun decodeEntriesJson(raw: String): List<PendingOutboxEntry> {
            if (raw.isBlank()) return emptyList()
            val array = JSONArray(raw)
            val result = ArrayList<PendingOutboxEntry>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val conversationId = obj.optString("conversationId").trim()
                if (id.isEmpty() || conversationId.isEmpty()) continue
                val membersArr = obj.optJSONArray("members")
                val members = if (membersArr != null) {
                    buildList(membersArr.length()) {
                        for (j in 0 until membersArr.length()) {
                            membersArr.optString(j).takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                } else {
                    emptyList()
                }
                result.add(
                    PendingOutboxEntry(
                        id = id,
                        conversationId = conversationId,
                        senderId = obj.optString("senderId"),
                        senderName = obj.optString("senderName"),
                        senderPhotoUrl = obj.optString("senderPhotoUrl"),
                        members = members,
                        text = obj.optString("text"),
                        replyToMessageId = obj.optString("replyToMessageId").takeIf { it.isNotBlank() },
                        replyToSenderName = obj.optString("replyToSenderName").takeIf { it.isNotBlank() },
                        replyToPreview = obj.optString("replyToPreview").takeIf { it.isNotBlank() },
                        createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                        attemptCount = obj.optInt("attemptCount", 1).coerceAtLeast(1),
                        lastError = obj.optString("lastError").takeIf { it.isNotBlank() },
                        retryable = obj.optBoolean("retryable", true)
                    )
                )
            }
            return result
        }
    }
}
