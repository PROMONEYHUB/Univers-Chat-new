package com.example.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Device contacts reader for server-side HMAC contact matching.
 *
 * Raw phone numbers are read on-device (capped at 500 entries) and sent over HTTPS
 * to the backend `/contacts/match` endpoint, which matches against HMAC-SHA256
 * indices using a server-side secret and returns only matching user IDs.
 */
object DeviceContactsManager {

    private const val TAG = "DeviceContactsManager"
    private const val PREFS_NAME = "univers_contacts_sync_prefs"
    private const val MAX_SYNCED_CONTACTS = 500

    fun hasContactsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasSeenContactsPrompt(context: Context, userId: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean("prompted_$userId", false)
    }

    fun markContactsPromptSeen(context: Context, userId: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean("prompted_$userId", true).apply()
    }

    fun getKnownJoinedContactIds(context: Context, userId: String): Set<String>? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "known_joined_$userId"
        if (!prefs.contains(key)) return null
        return prefs.getStringSet(key, emptySet())?.toSet().orEmpty()
    }

    fun saveKnownJoinedContactIds(context: Context, userId: String, userIds: Set<String>) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putStringSet("known_joined_$userId", userIds.toSet()).apply()
    }

    fun normalizePhoneDigits(rawPhone: String?): String? {
        if (rawPhone.isNullOrBlank()) return null
        val digitsOnly = rawPhone.filter { it.isDigit() }
        return digitsOnly.takeIf { it.length >= 7 }
    }

    suspend fun readDeviceContactNumbers(context: Context): List<String> =
        withContext(Dispatchers.IO) {
            if (!hasContactsPermission(context)) return@withContext emptyList()
            val numbers = LinkedHashSet<String>()
            val projection = arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER)
            runCatching {
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    projection,
                    null,
                    null,
                    "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
                )?.use { cursor ->
                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    while (cursor.moveToNext() && numbers.size < MAX_SYNCED_CONTACTS) {
                        val rawNumber = if (numIdx >= 0) cursor.getString(numIdx) else null
                        val digits = normalizePhoneDigits(rawNumber) ?: continue
                        numbers.add(digits)
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "Failed to read device contacts", err)
            }
            numbers.toList()
        }
}
