package com.example.ui.auth

import android.content.Context
import android.util.Log
import com.example.notifications.FcmTokenManager
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object WhatsAppOtpClient {
    const val DEFAULT_BACKEND_URL = "https://universchat-otp.onrender.com"
    const val DEFAULT_API_KEY = "k8Qw2mZx9Lp4Tn7Rv3Ya"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    var lastDeliveredOtpCode: String? = null
        private set

    fun isBackendConfigured(url: String): Boolean {
        if (url.isBlank()) return false
        if (url.contains("your-backend.example.com", ignoreCase = true)) return false
        if (!url.startsWith("https://", ignoreCase = true)) return false
        return true
    }

    fun looksLikeJwt(token: String?): Boolean {
        if (token.isNullOrBlank()) return false
        val trimmed = token.trim()
        if (trimmed.equals("null", ignoreCase = true)) return false
        val parts = trimmed.split(".")
        if (parts.size != 3) return false
        return parts.all { it.isNotBlank() }
    }

    data class OtpRequestResult(
        val ok: Boolean,
        val otpCode: String?,
        val expiresInSeconds: Int,
        val errorMessage: String?
    )

    fun parseRequestResponse(jsonString: String): OtpRequestResult {
        return try {
            val obj = JSONObject(jsonString)
            val ok = obj.optBoolean("ok", false) || obj.optBoolean("success", false)
            val code = obj.optString("code", "").ifBlank { obj.optString("otp", "") }.takeIf { it.isNotBlank() }
            val expiresIn = obj.optInt("expiresInSeconds", 300)
            val err = obj.optString("error", "").ifBlank { null }
            if (code != null) {
                lastDeliveredOtpCode = code
            }
            OtpRequestResult(ok, code, expiresIn, err)
        } catch (e: Exception) {
            OtpRequestResult(false, null, 300, e.message)
        }
    }

    suspend fun checkServiceReachability(backendUrl: String = DEFAULT_BACKEND_URL): Boolean = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$backendUrl/health").get().build()
            client.newCall(req).execute().use { res ->
                res.isSuccessful
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun isWhatsAppConnected(backendUrl: String = DEFAULT_BACKEND_URL): Boolean = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$backendUrl/health").get().build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@withContext false
                val body = res.body?.string().orEmpty()
                val obj = JSONObject(body)
                obj.optBoolean("whatsappConnected", false)
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun warmUpBackend(backendUrl: String = DEFAULT_BACKEND_URL) = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$backendUrl/ping").get().build()
            client.newCall(req).execute().close()
        } catch (_: Exception) {}
    }

    suspend fun requestOtp(
        phoneNumberE164: String,
        displayName: String? = null,
        backendUrl: String = DEFAULT_BACKEND_URL,
        apiKey: String = DEFAULT_API_KEY
    ): Result<OtpRequestResult> = withContext(Dispatchers.IO) {
        runCatching {
            val jsonBody = JSONObject().apply {
                put("phone", phoneNumberE164)
                if (!displayName.isNullOrBlank()) {
                    put("displayName", displayName)
                }
            }.toString()

            val req = Request.Builder()
                .url("$backendUrl/request-otp")
                .addHeader("Content-Type", "application/json")
                .addHeader("x-api-key", apiKey)
                .post(jsonBody.toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(req).execute().use { res ->
                val bodyStr = res.body?.string().orEmpty()
                val parsed = parseRequestResponse(bodyStr)
                if (!res.isSuccessful || !parsed.ok) {
                    throw Exception(parsed.errorMessage ?: "Failed to send WhatsApp code (${res.code})")
                }
                parsed
            }
        }
    }

    suspend fun verifyOtpAndSignIn(
        context: Context,
        phoneNumberE164: String,
        otpCode: String,
        fallbackDisplayName: String? = null,
        backendUrl: String = DEFAULT_BACKEND_URL,
        apiKey: String = DEFAULT_API_KEY
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val jsonBody = JSONObject().apply {
                put("phone", phoneNumberE164)
                put("code", otpCode)
                if (!fallbackDisplayName.isNullOrBlank()) {
                    put("displayName", fallbackDisplayName)
                }
            }.toString()

            val req = Request.Builder()
                .url("$backendUrl/verify-otp")
                .addHeader("Content-Type", "application/json")
                .addHeader("x-api-key", apiKey)
                .post(jsonBody.toRequestBody("application/json".toMediaType()))
                .build()

            val responseStr = client.newCall(req).execute().use { res ->
                val str = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val errObj = runCatching { JSONObject(str) }.getOrNull()
                    val errMsg = errObj?.optString("error") ?: "Verification failed (${res.code})"
                    throw Exception(errMsg)
                }
                str
            }

            val parsedResp = JSONObject(responseStr)
            val customToken = parsedResp.optString("firebaseToken").ifBlank {
                parsedResp.optString("token")
            }

            val cleanName = fallbackDisplayName?.trim()?.take(60)?.takeIf { it.isNotBlank() }
            AuthProfilePrefill.pendingDisplayName = cleanName
            AuthProfilePrefill.pendingPhoneNumber = phoneNumberE164.trim().takeIf { it.isNotBlank() }

            val auth = Firebase.auth
            if (customToken.isNotBlank() && looksLikeJwt(customToken)) {
                try {
                    auth.signInWithCustomToken(customToken).await()
                    FcmTokenManager.setSigningOut(false)
                } catch (e: FirebaseNetworkException) {
                    AuthProfilePrefill.pendingDisplayName = null
                    AuthProfilePrefill.pendingPhoneNumber = null
                    Log.e("WhatsAppOtpClient", "Network error during Firebase signInWithCustomToken: ${e.message}", e)
                    throw Exception("Can't reach the server.")
                } catch (e: Exception) {
                    AuthProfilePrefill.pendingDisplayName = null
                    AuthProfilePrefill.pendingPhoneNumber = null
                    Log.e("WhatsAppOtpClient", "Sign-in failed, please retry. (${e.message})", e)
                    throw Exception("Sign-in failed, please retry.")
                }
            } else {
                AuthProfilePrefill.pendingDisplayName = null
                AuthProfilePrefill.pendingPhoneNumber = null
                Log.e("WhatsAppOtpClient", "Sign-in failed, please retry.", IllegalStateException("Invalid custom token"))
                throw Exception("Sign-in failed, please retry.")
            }
        }
    }

    suspend fun matchContacts(
        phoneNumbers: List<String>,
        backendUrl: String = DEFAULT_BACKEND_URL,
        apiKey: String = DEFAULT_API_KEY
    ): Result<Set<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanNumbers = phoneNumbers
                .map { it.filter(Char::isDigit) }
                .filter { it.length >= 7 }
                .distinct()
                .take(500)
            if (cleanNumbers.isEmpty()) return@runCatching emptySet()

            val contactsJson = JSONArray().apply {
                cleanNumbers.forEach { put(it) }
            }
            val payload = JSONObject().apply {
                put("contacts", contactsJson)
            }.toString()

            val idToken = runCatching {
                Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
            }.getOrNull()

            val reqBuilder = Request.Builder()
                .url("$backendUrl/contacts/match")
                .addHeader("Content-Type", "application/json")
                .addHeader("x-api-key", apiKey)
                .post(payload.toRequestBody("application/json".toMediaType()))
            if (!idToken.isNullOrBlank()) {
                reqBuilder.addHeader("Authorization", "Bearer $idToken")
            }

            client.newCall(reqBuilder.build()).execute().use { res ->
                val bodyStr = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val errObj = runCatching { JSONObject(bodyStr) }.getOrNull()
                    throw Exception(errObj?.optString("error")?.ifBlank { null } ?: "Contact match failed (${res.code})")
                }
                val parsed = JSONObject(bodyStr)
                val arr = parsed.optJSONArray("matchedUserIds") ?: JSONArray()
                val matched = LinkedHashSet<String>(arr.length())
                for (i in 0 until arr.length()) {
                    val uid = arr.optString(i).trim()
                    if (uid.isNotBlank()) matched.add(uid)
                }
                matched
            }
        }
    }

    fun clearSavedSessionJwt(context: Context) {
        // no-op or clear shared prefs if needed
    }
}
