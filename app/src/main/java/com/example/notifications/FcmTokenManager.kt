package com.example.notifications

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.FirebaseBootstrap
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Manages device FCM registration tokens for high-reliability push notifications.
 * Automatically rotates and registers tokens to Firestore `private_users/{userId}`,
 * and revokes on user sign-out.
 */
object FcmTokenManager {

    private const val TAG = "FcmTokenManager"
    private const val PRIVATE_USERS_COLLECTION = "private_users"
    private const val PREFS_NAME = "univers_fcm_prefs"
    private const val KEY_LAST_SYNCED_TOKEN = "last_synced_token"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var isSigningOut: Boolean = false

    fun isSigningOut(): Boolean = isSigningOut

    fun setSigningOut(signingOut: Boolean) {
        isSigningOut = signingOut
    }

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getLastSyncedToken(context: Context): String? {
        return getPrefs(context).getString(KEY_LAST_SYNCED_TOKEN, null)
    }

    suspend fun fetchCurrentToken(): String? {
        return runCatching {
            FirebaseMessaging.getInstance().token.await()
        }.getOrNull()
    }

    /**
     * Synchronizes current FCM device token to Firestore `private_users/{userId}` document.
     */
    fun syncDeviceToken(context: Context, userId: String) {
        if (userId.isBlank()) return
        isSigningOut = false
        scope.launch {
            runCatching {
                if (isSigningOut) return@launch
                FirebaseBootstrap.ensureInitialized(context)
                val token = FirebaseMessaging.getInstance().token.await()
                if (token.isNotBlank() && !isSigningOut) {
                    val db = FirebaseBootstrap.firestore(context)
                    saveTokenToPrivateUsers(db, userId, token)
                    PushNotificationDispatcher.register(token)
                    getPrefs(context).edit().putString(KEY_LAST_SYNCED_TOKEN, token).apply()
                    Log.d(TAG, "Successfully registered FCM device token for user: $userId")
                }
            }.onFailure { err ->
                Log.w(TAG, "FCM registration not ready on this device (deferred): ${err.message}")
            }
        }
    }

    private suspend fun saveTokenToPrivateUsers(
        db: FirebaseFirestore,
        userId: String,
        token: String
    ) {
        val docRef = db.collection(PRIVATE_USERS_COLLECTION).document(userId)
        val result = runCatching {
            docRef.update(
                mapOf(
                    "fcmTokens" to FieldValue.arrayUnion(token),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        if (result.isSuccess) {
            Log.d(TAG, "Registered FCM token to private_users/$userId")
            return
        }
        val err = result.exceptionOrNull()
        // If private_users/{userId} is still being provisioned during initial sign-in, retry shortly
        kotlinx.coroutines.delay(1500L)
        if (isSigningOut) return
        runCatching {
            docRef.update(
                mapOf(
                    "fcmTokens" to FieldValue.arrayUnion(token),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Log.d(TAG, "Registered FCM token to private_users/$userId on retry")
        }.onFailure { retryErr ->
            Log.e(
                TAG,
                "Failed saving FCM token to private_users/$userId: ${(retryErr.message ?: err?.message)}",
                retryErr
            )
        }
    }

    /**
     * Removes the device's FCM token from `private_users/{userId}` on logout.
     * Uses arrayRemove in Firestore. Setting deleteToken=true also clears the local FCM instance.
     * Sets isSigningOut=true to block race conditions with onNewToken/onTokenRefreshed.
     */
    suspend fun removeDeviceToken(context: Context, userId: String, deleteToken: Boolean = false) {
        if (userId.isBlank()) return
        isSigningOut = true
        runCatching {
            FirebaseBootstrap.ensureInitialized(context)
            val lastToken = getLastSyncedToken(context)
                ?: runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull()

            if (!lastToken.isNullOrBlank()) {
                val db = FirebaseBootstrap.firestore(context)

                runCatching {
                    db.collection(PRIVATE_USERS_COLLECTION)
                        .document(userId)
                        .update(
                            mapOf(
                                "fcmTokens" to FieldValue.arrayRemove(lastToken),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        .await()
                    Log.d(TAG, "Removed FCM token from private_users/$userId")
                }.onFailure { err ->
                    Log.e(TAG, "Failed removing token from private_users/$userId: ${err.message}", err)
                }
            }

            // Unregister token with Push Worker on logout: POST /unregister
            runCatching {
                PushNotificationDispatcher.unregister()
            }

            // Optional deleteToken (defaults to false to preserve token instance while revoking server registration)
            if (deleteToken) {
                runCatching {
                    FirebaseMessaging.getInstance().deleteToken().await()
                    Log.d(TAG, "Deleted local FCM registration token via FirebaseMessaging.deleteToken()")
                }.onFailure { err ->
                    Log.w(TAG, "Failed to delete local FCM token: ${err.message}")
                }
            }

            getPrefs(context).edit().remove(KEY_LAST_SYNCED_TOKEN).apply()
            Log.d(TAG, "Successfully completed FCM token removal for user: $userId")
        }.onFailure { err ->
            Log.e(TAG, "Failed to unregister FCM token for user $userId", err)
        }
    }

    /**
     * Non-suspending fallback for background or fire-and-forget contexts.
     */
    fun removeDeviceTokenAsync(context: Context, userId: String, deleteToken: Boolean = false) {
        if (userId.isBlank()) return
        isSigningOut = true
        scope.launch {
            removeDeviceToken(context, userId, deleteToken)
        }
    }

    /**
     * Called when FirebaseMessagingService receives onNewToken.
     */
    fun onTokenRefreshed(context: Context, newToken: String) {
        if (isSigningOut || newToken.isBlank()) {
            Log.d(TAG, "Suppressed onTokenRefreshed: isSigningOut=$isSigningOut, blank=${newToken.isBlank()}")
            return
        }
        scope.launch {
            runCatching {
                if (isSigningOut) return@launch
                val currentUid = FirebaseBootstrap.auth(context).currentUser?.uid
                if (!currentUid.isNullOrBlank()) {
                    val db = FirebaseBootstrap.firestore(context)
                    saveTokenToPrivateUsers(db, currentUid, newToken)
                    PushNotificationDispatcher.register(newToken)
                    Log.d(TAG, "Updated refreshed FCM token in private_users/$currentUid")
                }
                getPrefs(context).edit().putString(KEY_LAST_SYNCED_TOKEN, newToken).apply()
            }.onFailure { err ->
                Log.e(TAG, "Failed to update refreshed token in Firestore", err)
            }
        }
    }
}
