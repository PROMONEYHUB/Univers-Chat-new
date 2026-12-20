package com.example.notifications

import android.content.Context
import android.util.Log
import com.example.crypto.SignalProtocolEngine
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Resolves the notification preview text for a conversation while keeping E2EE intact.
 *
 * Per-chat default is TRUE (show normal decrypted message text in notifications).
 * Users can turn this OFF for any individual chat to display "🔒 Encrypted message" instead.
 */
object NotificationPreviewResolver {

    const val PREFS_NAME = "univers_chat_prefs"
    const val KEY_GLOBAL_SHOW_PREVIEWS = "show_message_previews"
    const val KEY_CHAT_PREVIEW_PREFIX = "show_preview_chat_"
    const val KEY_HIDDEN_CHAT_IDS = "hidden_chat_ids"
    const val ENCRYPTED_PLACEHOLDER = "🔒 Encrypted message"
    const val HIDDEN_GLOBAL_PLACEHOLDER = "New message"

    private const val TAG = "NotifPreviewResolver"
    private const val MAX_PREVIEW_CHARS = 200
    private const val DECRYPT_FETCH_TIMEOUT_MS = 2_500L

    fun chatPreviewKey(conversationId: String): String = "$KEY_CHAT_PREVIEW_PREFIX$conversationId"

    fun isConversationHidden(context: Context, conversationId: String): Boolean {
        if (conversationId.isBlank()) return false
        return runCatching {
            val hidden = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getStringSet(KEY_HIDDEN_CHAT_IDS, emptySet())
                .orEmpty()
            conversationId in hidden
        }.getOrDefault(false)
    }

    fun isGlobalPreviewEnabled(context: Context): Boolean {
        return runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_GLOBAL_SHOW_PREVIEWS, true)
        }.getOrDefault(true)
    }

    /**
     * Defaults to true so notifications show normal message text unless the user
     * explicitly hides previews for this specific chat.
     */
    fun isChatPreviewEnabled(context: Context, conversationId: String): Boolean {
        if (conversationId.isBlank()) return true
        return runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(chatPreviewKey(conversationId), true)
        }.getOrDefault(true)
    }

    fun isEncryptedPlaceholder(text: String?): Boolean {
        val trimmed = text.orEmpty().trim()
        if (trimmed.isEmpty()) return false
        return trimmed == ENCRYPTED_PLACEHOLDER ||
            (trimmed.contains("encrypted message", ignoreCase = true) && trimmed.contains("🔒"))
    }

    /**
     * Pure decision helper for what preview string should be displayed before optional local decryption.
     */
    fun selectPreviewText(
        globalPreviewEnabled: Boolean,
        chatPreviewEnabled: Boolean,
        rawPreview: String,
        decryptedPlaintext: String?,
        isHiddenChat: Boolean = false
    ): String {
        if (isHiddenChat) return HIDDEN_GLOBAL_PLACEHOLDER
        if (!globalPreviewEnabled) return HIDDEN_GLOBAL_PLACEHOLDER
        if (!chatPreviewEnabled) return ENCRYPTED_PLACEHOLDER
        val decrypted = decryptedPlaintext?.trim()?.takeIf { it.isNotEmpty() }
        if (decrypted != null) return decrypted.take(MAX_PREVIEW_CHARS)
        return rawPreview.trim().ifBlank { HIDDEN_GLOBAL_PLACEHOLDER }.take(MAX_PREVIEW_CHARS)
    }

    /**
     * Resolves notification body text. When an incoming preview is the E2EE placeholder and
     * both global + per-chat preview settings are enabled (default), fetches the message doc
     * and decrypts it locally on this device so plaintext is never sent through the push server.
     * Hidden/locked chats always mask notification text.
     */
    suspend fun resolvePreviewForNotification(
        context: Context,
        db: FirebaseFirestore,
        currentUserId: String,
        conversationId: String,
        rawPreview: String,
        messageId: String? = null
    ): String {
        if (isConversationHidden(context, conversationId)) {
            return HIDDEN_GLOBAL_PLACEHOLDER
        }
        val globalEnabled = isGlobalPreviewEnabled(context)
        val chatEnabled = isChatPreviewEnabled(context, conversationId)
        if (!globalEnabled || !chatEnabled) {
            return selectPreviewText(globalEnabled, chatEnabled, rawPreview, null)
        }

        val needsLocalDecrypt = isEncryptedPlaceholder(rawPreview) || rawPreview.isBlank()
        val decrypted = if (needsLocalDecrypt && currentUserId.isNotBlank() && conversationId.isNotBlank()) {
            withTimeoutOrNull(DECRYPT_FETCH_TIMEOUT_MS) {
                fetchAndDecryptMessage(
                    context = context,
                    db = db,
                    currentUserId = currentUserId,
                    conversationId = conversationId,
                    messageId = messageId
                )
            }
        } else {
            null
        }

        return selectPreviewText(
            globalPreviewEnabled = true,
            chatPreviewEnabled = true,
            rawPreview = rawPreview,
            decryptedPlaintext = decrypted
        )
    }

    /**
     * Fetches and decrypts the latest message for a Chats-list row on-device.
     * Returns null when preview is disabled for this chat, hidden, or decryption fails.
     */
    suspend fun decryptLatestMessagePreview(
        context: Context,
        db: FirebaseFirestore,
        currentUserId: String,
        conversationId: String,
        peerPublicKeyB64: String? = null
    ): String? {
        if (conversationId.isBlank() || currentUserId.isBlank()) return null
        if (isConversationHidden(context, conversationId)) return null
        if (!isGlobalPreviewEnabled(context) || !isChatPreviewEnabled(context, conversationId)) {
            return null
        }
        return withTimeoutOrNull(DECRYPT_FETCH_TIMEOUT_MS) {
            fetchAndDecryptMessage(
                context = context,
                db = db,
                currentUserId = currentUserId,
                conversationId = conversationId,
                messageId = null,
                peerPublicKeyB64 = peerPublicKeyB64
            )
        }?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_PREVIEW_CHARS)
    }

    private suspend fun fetchAndDecryptMessage(
        context: Context,
        db: FirebaseFirestore,
        currentUserId: String,
        conversationId: String,
        messageId: String?,
        peerPublicKeyB64: String? = null
    ): String? {
        return runCatching {
            val messagesRef = db.collection("chats")
                .document(conversationId)
                .collection("messages")

            val doc = if (!messageId.isNullOrBlank()) {
                val direct = messagesRef.document(messageId).get().await()
                if (direct.exists()) direct else null
            } else {
                val latest = messagesRef
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(1)
                    .get()
                    .await()
                latest.documents.firstOrNull()
            } ?: return@runCatching null

            val isEncrypted = doc.getBoolean("isEncrypted") == true
            val rawText = doc.getString("text").orEmpty()
            if (!isEncrypted) {
                return@runCatching rawText.trim().takeIf { it.isNotEmpty() }
            }

            val senderId = doc.getString("senderId").orEmpty()
            val iv = doc.getString("encryptionIv")
            val ephemeralPub = doc.getString("ephemeralPublicKey")
            val senderIdentityKey = doc.getString("senderIdentityKey")

            // When currentUserId sent this message, peerPublicKeyB64 MUST be the recipient's key
            // (never our own senderIdentityKey), otherwise ECDH derives the wrong shared secret.
            val resolvedPeerKey = if (senderId == currentUserId) {
                peerPublicKeyB64?.takeIf { it.isNotBlank() }
            } else {
                senderIdentityKey?.takeIf { it.isNotBlank() } ?: peerPublicKeyB64?.takeIf { it.isNotBlank() }
            }

            SignalProtocolEngine.decryptMessage(
                context = context.applicationContext,
                conversationId = conversationId,
                currentUserId = currentUserId,
                senderId = senderId,
                ciphertextBase64 = rawText,
                ivBase64 = iv,
                ephemeralPublicKeyB64 = ephemeralPub,
                senderIdentityKeyB64 = senderIdentityKey,
                peerPublicKeyB64 = resolvedPeerKey
            )
        }.onFailure { err ->
            Log.w(TAG, "Local notification decrypt skipped for conv=$conversationId: ${err.message}")
        }.getOrNull()
    }
}
