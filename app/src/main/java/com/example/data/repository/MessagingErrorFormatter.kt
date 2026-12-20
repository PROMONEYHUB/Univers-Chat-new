package com.example.data.repository

import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.UUID

/**
 * Shared message-ID and user-friendly error formatting helpers for Bubble Chat messaging.
 */
object MessagingErrorFormatter {

    private val VALID_FIRESTORE_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

    /**
     * Generates a compact, Firestore-rule-compliant client message ID (32 lowercase hex chars).
     * Used as both the optimistic UI key and the Firestore document ID for zero-flicker reconciliation
     * and idempotent retries.
     */
    fun generateClientMessageId(): String =
        UUID.randomUUID().toString().replace("-", "")

    fun isValidClientMessageId(id: String?): Boolean =
        !id.isNullOrBlank() && VALID_FIRESTORE_ID_REGEX.matches(id)

    /**
     * Converts Firestore/network/validation exceptions into clear, concise, actionable messages.
     */
    fun formatFriendlyError(
        error: Throwable?,
        fallback: String = "Something went wrong. Please try again.",
        isSendAction: Boolean = false
    ): String {
        if (error == null) return fallback

        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

        if (firestoreError != null) {
            return when (firestoreError.code) {
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    if (isSendAction) "You're offline. Check your connection and tap Retry."
                    else "You're offline. Check your connection and try again."
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    if (isSendAction) "Send timed out. Check your connection and tap Retry."
                    else "Request timed out. Please try again."
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    if (isSendAction) "You don't have permission to message this chat."
                    else "Permission denied for this action."
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    "Your session expired. Please sign in again."
                FirebaseFirestoreException.Code.NOT_FOUND ->
                    "This conversation is no longer available."
                FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
                    "Too many requests right now. Please wait a moment and retry."
                FirebaseFirestoreException.Code.INVALID_ARGUMENT ->
                    if (isSendAction) "This message couldn't be sent because its content is invalid."
                    else "Invalid request data."
                FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
                    "Couldn't complete this action right now. Please refresh and try again."
                FirebaseFirestoreException.Code.ABORTED ->
                    "Temporary sync conflict. Please tap Retry."
                else -> sanitizeMessage(firestoreError.localizedMessage) ?: fallback
            }
        }

        val networkError = generateSequence(error) { it.cause }
            .firstOrNull { it is UnknownHostException || it is SocketTimeoutException || it is IOException }
        if (networkError != null) {
            return when (networkError) {
                is SocketTimeoutException ->
                    if (isSendAction) "Connection timed out. Tap Retry to send."
                    else "Connection timed out. Please try again."
                else ->
                    if (isSendAction) "No internet connection. Tap Retry once back online."
                    else "Network error. Check your connection and try again."
            }
        }

        val validationError = generateSequence(error) { it.cause }
            .filterIsInstance<IllegalArgumentException>()
            .firstOrNull()
        if (validationError != null) {
            return sanitizeMessage(validationError.message) ?: fallback
        }

        return sanitizeMessage(error.localizedMessage) ?: fallback
    }

    private fun sanitizeMessage(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        // Avoid dumping raw Firestore gRPC prefixes or huge internal stack traces to users
        val cleaned = trimmed
            .removePrefix("PERMISSION_DENIED:")
            .removePrefix("UNAVAILABLE:")
            .removePrefix("DEADLINE_EXCEEDED:")
            .trim()
        if (cleaned.isEmpty() || cleaned.length > 160 || cleaned.contains('\n')) return null
        return cleaned
    }
}
