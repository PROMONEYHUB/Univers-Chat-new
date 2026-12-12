package com.example.ui.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import com.example.FirebaseBootstrap
import com.example.data.repository.MessagingRepository
import com.example.notifications.FcmTokenManager
import com.example.notifications.PushNotificationDispatcher
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class WhatsAppOtpRequestResponse(
    val ok: Boolean,
    val expiresInSeconds: Int = 300,
    val message: String? = null
)

data class WhatsAppOtpUser(
    val uid: String,
    val phoneNumber: String,
    val displayName: String,
    val photoUrl: String,
    val isNewUser: Boolean
)

data class WhatsAppOtpVerifyResponse(
    val ok: Boolean,
    val sessionToken: String = "",
    val firebaseCustomToken: String? = null,
    val user: WhatsAppOtpUser? = null
)

class WhatsAppOtpException(
    message: String,
    val httpStatus: Int? = null,
    val isRetryable: Boolean = true,
    cause: Throwable? = null
) : Exception(message, cause)

/**
 * Handles WhatsApp OTP verification against the Node.js / Baileys backend on Render:
 *  - POST {baseUrl}/send-otp (with x-api-key)
 *  - POST {baseUrl}/verify-otp (with x-api-key)
 *  - GET {baseUrl}/status?key={apiKey}
 */
object WhatsAppOtpClient {
    const val DEFAULT_BACKEND_URL = "https://universchat-otp.onrender.com"
    const val DEFAULT_API_KEY = "k8Qw2mZx9Lp4Tn7Rv3Ya"
    private const val PLACEHOLDER_BACKEND = "your-backend.example.com"
    private const val PREFS_NAME = "univers_whatsapp_otp_session"
    private const val KEY_SESSION_JWT = "session_jwt"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private val verifiedOtpCache = ConcurrentHashMap<String, WhatsAppOtpVerifyResponse>()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(100, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    /**
     * Resolves the active HTTPS OTP backend URL.
     */
    fun resolveBackendUrl(rawUrl: String? = null): String {
        val configured = rawUrl
            ?: runCatching { BuildConfig::class.java.getField("WHATSAPP_OTP_BACKEND_URL").get(null) as? String }.getOrNull()
            ?: DEFAULT_BACKEND_URL
        val trimmed = configured.trim().trimEnd('/')
        if (trimmed.isEmpty() || trimmed.contains(PLACEHOLDER_BACKEND, ignoreCase = true)) {
            return DEFAULT_BACKEND_URL
        }
        return trimmed
    }

    /**
     * Resolves the active API key for the Render WhatsApp service.
     */
    fun resolveApiKey(rawKey: String? = null): String {
        val configured = rawKey
            ?: runCatching { BuildConfig::class.java.getField("WHATSAPP_OTP_API_KEY").get(null) as? String }.getOrNull()
            ?: DEFAULT_API_KEY
        val trimmed = configured.trim()
        if (trimmed.isEmpty()) return DEFAULT_API_KEY
        return trimmed
    }

    fun isBackendConfigured(baseUrl: String = resolveBackendUrl()): Boolean {
        val trimmed = baseUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return false
        if (trimmed.contains(PLACEHOLDER_BACKEND, ignoreCase = true)) return false
        return trimmed.startsWith("https://", ignoreCase = true)
    }

    /**
     * Checks if the Render service is awake and WhatsApp is connected.
     */
    suspend fun checkServiceReachability(
        baseUrl: String = resolveBackendUrl(),
        apiKey: String = resolveApiKey()
    ): Boolean = withContext(Dispatchers.IO) {
        val resolved = resolveBackendUrl(baseUrl)
        val key = resolveApiKey(apiKey)
        if (!isBackendConfigured(resolved)) return@withContext false

        // 1. Try /ping (Live Render Baileys service returns {"status":"awake","whatsappConnected":true})
        try {
            val pingRequest = Request.Builder()
                .url("$resolved/ping")
                .get()
                .header("Accept", "application/json")
                .build()
            val isSuccess = httpClient.newCall(pingRequest).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string().orEmpty()
                    body.contains("awake") || body.contains("whatsappConnected") || response.code == 200
                } else false
            }
            if (isSuccess) return@withContext true
        } catch (_: Throwable) {
            // continue
        }

        // 2. Try /qr?key=$key (Returns 200 when paired or showing QR)
        try {
            val qrRequest = Request.Builder()
                .url("$resolved/qr?key=$key")
                .get()
                .header("Accept", "text/html, application/json, */*")
                .header("x-api-key", key)
                .build()
            val isSuccess = httpClient.newCall(qrRequest).execute().use { it.isSuccessful }
            if (isSuccess) return@withContext true
        } catch (_: Throwable) {
            // continue
        }

        // 3. Fallback to base root URL
        try {
            val reqBase = Request.Builder().url(resolved).get().build()
            httpClient.newCall(reqBase).execute().use { it.isSuccessful }
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Checks if WhatsApp is paired and active on the Baileys server.
     */
    suspend fun isWhatsAppConnected(
        baseUrl: String = resolveBackendUrl(),
        apiKey: String = resolveApiKey()
    ): Boolean = withContext(Dispatchers.IO) {
        val resolved = resolveBackendUrl(baseUrl)
        val key = resolveApiKey(apiKey)
        if (!isBackendConfigured(resolved)) return@withContext false
        try {
            val pingRequest = Request.Builder()
                .url("$resolved/ping")
                .get()
                .header("Accept", "application/json")
                .build()
            val isConnected = httpClient.newCall(pingRequest).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string().orEmpty()
                    body.contains("\"whatsappConnected\":true")
                } else false
            }
            if (isConnected) return@withContext true
        } catch (_: Throwable) {}

        try {
            val qrRequest = Request.Builder()
                .url("$resolved/qr?key=$key")
                .get()
                .build()
            val isConnected = httpClient.newCall(qrRequest).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string().orEmpty()
                    body.contains("connected", ignoreCase = true)
                } else false
            }
            if (isConnected) return@withContext true
        } catch (_: Throwable) {}

        false
    }

    suspend fun warmUpBackend(baseUrl: String = resolveBackendUrl()) {
        checkServiceReachability(baseUrl)
    }

    suspend fun requestOtp(
        phoneNumberE164: String,
        displayName: String? = null,
        baseUrl: String = resolveBackendUrl(),
        apiKey: String = resolveApiKey()
    ): Result<WhatsAppOtpRequestResponse> = runCatching {
        val resolvedBase = resolveBackendUrl(baseUrl)
        val resolvedKey = resolveApiKey(apiKey)
        if (!isBackendConfigured(resolvedBase)) {
            throw WhatsAppOtpException(
                message = "WhatsApp OTP server URL must be a valid HTTPS endpoint.",
                isRetryable = false
            )
        }

        val normalizedPhone = phoneNumberE164.filter { it == '+' || it.isDigit() }
        val endpoint = "$resolvedBase/request-otp"
        val payload = JSONObject().apply {
            put("phone", normalizedPhone)
            put("phoneNumber", normalizedPhone)
            if (!displayName.isNullOrBlank()) {
                put("displayName", displayName.trim().take(60))
            }
        }

        val responseText = try {
            executeJsonPostWithRetry(endpoint, payload, resolvedKey)
        } catch (e: WhatsAppOtpException) {
            if (e.httpStatus == 404) {
                executeJsonPostWithRetry("$resolvedBase/send-otp", payload, resolvedKey)
            } else {
                throw e
            }
        }
        parseRequestResponse(responseText)
    }

    suspend fun verifyOtpAndSignIn(
        context: Context,
        phoneNumberE164: String,
        otpCode: String,
        fallbackDisplayName: String? = null,
        baseUrl: String = resolveBackendUrl(),
        apiKey: String = resolveApiKey()
    ): Result<WhatsAppOtpVerifyResponse> = runCatching {
        val resolvedBase = resolveBackendUrl(baseUrl)
        val resolvedKey = resolveApiKey(apiKey)
        if (!isBackendConfigured(resolvedBase)) {
            throw WhatsAppOtpException(
                message = "WhatsApp OTP server URL must be a valid HTTPS endpoint.",
                isRetryable = false
            )
        }

        val normalizedPhone = phoneNumberE164.filter { it == '+' || it.isDigit() }
        val cleanCode = otpCode.filter { it.isDigit() }.take(6)
        val cacheKey = "$normalizedPhone|$cleanCode"

        val parsed = verifiedOtpCache[cacheKey] ?: run {
            val endpoint = "$resolvedBase/verify-otp"
            val payload = JSONObject().apply {
                put("phone", normalizedPhone)
                put("code", cleanCode)
                put("otp", cleanCode)
                if (!fallbackDisplayName.isNullOrBlank()) {
                    put("displayName", fallbackDisplayName.trim().take(60))
                }
            }

            val responseText = executeJsonPostWithRetry(endpoint, payload, resolvedKey)
            parseVerifyResponse(responseText, normalizedPhone, fallbackDisplayName).also { verified ->
                // Preserve verified OTP result in case the subsequent Firebase sign-in fails transiently
                verifiedOtpCache[cacheKey] = verified
            }
        }

        if (parsed.sessionToken.isNotBlank()) {
            saveSessionJwt(context, parsed.sessionToken)
        }

        val resolvedName = parsed.user?.displayName
            ?.ifBlank { fallbackDisplayName?.trim().orEmpty() }
            ?.take(60)
            ?.takeIf { it.isNotBlank() }
            ?: fallbackDisplayName?.trim()?.take(60)

        AuthProfilePrefill.pendingDisplayName = resolvedName
        AuthProfilePrefill.pendingPhoneNumber = normalizedPhone

        // Guarantee FirebaseApp is initialized before accessing FirebaseAuth / Firestore
        val firebaseApp = FirebaseBootstrap.ensureInitialized(context)
        val auth = FirebaseAuth.getInstance(firebaseApp)

        // Authenticate with Firebase strictly using the minted custom token
        val customToken = parsed.firebaseCustomToken
        if (customToken.isNullOrBlank()) {
            val err = IllegalStateException("verify-otp response did not contain a valid firebaseToken")
            android.util.Log.e("WhatsAppOtpClient", "Sign-in failed: missing firebaseToken", err)
            throw WhatsAppOtpException("Sign-in failed, please retry.", cause = err, isRetryable = false)
        }

        val firebaseUser = try {
            auth.signInWithCustomToken(customToken).await().user
        } catch (e: Exception) {
            android.util.Log.e("WhatsAppOtpClient", "Sign-in failed with custom token: ${e.message}", e)
            throw WhatsAppOtpException("Sign-in failed, please retry.", cause = e, isRetryable = false)
        } ?: run {
            val err = IllegalStateException("signInWithCustomToken returned null user")
            android.util.Log.e("WhatsAppOtpClient", "Sign-in failed: null user returned", err)
            throw WhatsAppOtpException("Sign-in failed, please retry.", cause = err, isRetryable = false)
        }

        verifiedOtpCache.remove(cacheKey)

        if (firebaseUser != null) {
            if (resolvedName != null && firebaseUser.displayName.isNullOrBlank()) {
                runCatching {
                    firebaseUser.updateProfile(
                        userProfileChangeRequest {
                            this.displayName = resolvedName
                        }
                    ).await()
                }
            }

            // Provision Firestore profile immediately to eliminate race condition with presence
            runCatching {
                val db = FirebaseBootstrap.firestore(context)
                val repo = MessagingRepository(db, auth)
                repo.syncCurrentUserProfile(
                    firebaseUser = firebaseUser,
                    pendingName = resolvedName,
                    pendingPhone = normalizedPhone
                ).getOrThrow()
            }
        }

        FcmTokenManager.setSigningOut(false)
        val currentToken = FcmTokenManager.fetchCurrentToken()
        if (!currentToken.isNullOrBlank()) {
            try {
                PushNotificationDispatcher.register(currentToken)
            } catch (e: Exception) {
                android.util.Log.w("WhatsAppOtpClient", "Push worker register warning: ${e.message}")
            }
        }
        parsed
    }.onFailure {
        AuthProfilePrefill.pendingDisplayName = null
        AuthProfilePrefill.pendingPhotoUrl = null
        AuthProfilePrefill.pendingPhoneNumber = null
    }

    /**
     * Derives a deterministic virtual email address for a verified WhatsApp phone number.
     */
    fun deriveDeterministicEmail(phoneNumberE164: String): String {
        val digits = phoneNumberE164.filter { it.isDigit() }
        return "wa_$digits@universchat.app"
    }

    /**
     * Derives a high-entropy password for Firebase Auth linked to the verified phone number.
     */
    fun deriveDeterministicPassword(phoneNumberE164: String): String {
        val digits = phoneNumberE164.filter { it.isDigit() }
        val salt = "UniversChat_WhatsApp_Auth_2026_Salt_$digits"
        val digest = MessageDigest.getInstance("SHA-256").digest(salt.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "Wa#${digits.takeLast(4)}_${hex.take(16)}!Aa"
    }

    /**
     * Checks if a Firebase Auth email+password credential already exists.
     * Uses Identity Platform REST API with returnSecureToken: false so that it never executes
     * client-side Recaptcha verification or logs error traces when querying account status.
     */
    internal suspend fun checkAccountExists(
        email: String,
        pass: String,
        explicitApiKey: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val apiKey = explicitApiKey?.trim()?.ifBlank { null }
            ?: runCatching { FirebaseApp.getInstance().options.apiKey }.getOrNull()?.ifBlank { null }
            ?: "AIzaSyD__jg8KYC0XuLmgAb_s__sM1nPVZ4G3GI"

        val endpoint = "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=$apiKey"
        val payload = """{"email":"$email","password":"$pass","returnSecureToken":false}"""
        try {
            val request = Request.Builder()
                .url(endpoint)
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun openWhatsApp(context: Context, phoneNumber: String? = null): Boolean {
        // Try native WhatsApp app intent first
        val pkg = "com.whatsapp"
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(launchIntent) }.isSuccess) {
                return true
            }
        }

        // Fallback to WhatsApp web / deep link
        val url = if (!phoneNumber.isNullOrBlank()) {
            val digits = phoneNumber.filter { it.isDigit() }
            "https://wa.me/$digits"
        } else {
            "https://wa.me/"
        }
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(webIntent) }.isSuccess
    }

    fun clearSavedSessionJwt(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SESSION_JWT)
            .apply()
    }

    private fun saveSessionJwt(context: Context, jwt: String) {
        if (jwt.isBlank()) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SESSION_JWT, jwt)
            .apply()
    }

    private suspend fun executeJsonPostWithRetry(
        endpoint: String,
        payload: JSONObject,
        apiKey: String,
        maxAttempts: Int = 3
    ): String {
        var lastError: WhatsAppOtpException? = null
        repeat(maxAttempts) { attempt ->
            try {
                return executeJsonPost(endpoint, payload, apiKey)
            } catch (e: WhatsAppOtpException) {
                lastError = e
                if (!e.isRetryable || attempt >= maxAttempts - 1) {
                    throw e
                }
                delay(2500L)
            }
        }
        throw lastError ?: WhatsAppOtpException("Unable to reach WhatsApp OTP server.")
    }

    private suspend fun executeJsonPost(
        endpoint: String,
        payload: JSONObject,
        apiKey: String
    ): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(endpoint)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .header("x-api-key", apiKey)
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val serverError = extractErrorMessage(rawBody)
                    val friendlyMessage = when (response.code) {
                        400 -> when {
                            serverError?.contains("phone", ignoreCase = true) == true ->
                                serverError
                            else -> "Incorrect code. Try again."
                        }
                        401 -> "Unauthorized request to WhatsApp OTP server. Check API key."
                        410 -> "Incorrect code. Try again."
                        429 -> "Too many attempts. Please wait a minute before requesting another WhatsApp code."
                        in 500..599 -> {
                            if (serverError?.contains("mint", ignoreCase = true) == true) {
                                "Sign-in failed, please retry."
                            } else {
                                "Can't reach the server."
                            }
                        }
                        else -> serverError ?: "Incorrect code. Try again."
                    }
                    throw WhatsAppOtpException(
                        message = friendlyMessage,
                        httpStatus = response.code,
                        isRetryable = response.code >= 500 || response.code == 408
                    )
                }
                rawBody
            }
        } catch (e: WhatsAppOtpException) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw WhatsAppOtpException(
                message = "Can't reach the server.",
                isRetryable = true,
                cause = e
            )
        } catch (e: IOException) {
            throw WhatsAppOtpException(
                message = "Can't reach the server.",
                isRetryable = true,
                cause = e
            )
        } catch (e: Exception) {
            throw WhatsAppOtpException(
                message = "Can't reach the server.",
                isRetryable = true,
                cause = e
            )
        }
    }

    internal fun parseRequestResponse(rawJson: String): WhatsAppOtpRequestResponse {
        val json = runCatching { JSONObject(rawJson) }.getOrElse { err ->
            throw WhatsAppOtpException("Can't reach the server.", cause = err)
        }
        val isSuccess = json.optBoolean("success", json.optBoolean("ok", true))
        val errorMsg = json.optString("error").ifBlank { null }
        if (!isSuccess || errorMsg != null) {
            val userFriendly = when {
                errorMsg?.contains("phone", ignoreCase = true) == true ->
                    errorMsg
                else -> errorMsg ?: "Can't reach the server."
            }
            throw WhatsAppOtpException(userFriendly, isRetryable = false)
        }

        val expiresIn = json.optInt("expiresInSeconds", json.optInt("expiresIn", 300)).coerceIn(30, 1800)
        val msg = json.optString("message").ifBlank { null }

        return WhatsAppOtpRequestResponse(
            ok = true,
            expiresInSeconds = expiresIn,
            message = msg
        )
    }

    internal fun parseVerifyResponse(
        rawJson: String,
        fallbackPhone: String,
        fallbackDisplayName: String?
    ): WhatsAppOtpVerifyResponse {
        val json = runCatching { JSONObject(rawJson) }.getOrElse { err ->
            throw WhatsAppOtpException("Can't reach the server.", cause = err)
        }

        val isSuccess = json.optBoolean("success", json.optBoolean("ok", true))
        val errorMsg = json.optString("error").ifBlank { null }
        if (!isSuccess || errorMsg != null) {
            val userFriendly = when {
                errorMsg?.contains("mint", ignoreCase = true) == true ->
                    "Sign-in failed, please retry."
                errorMsg?.contains("phone", ignoreCase = true) == true ->
                    errorMsg
                else -> "Incorrect code. Try again."
            }
            throw WhatsAppOtpException(userFriendly, isRetryable = false)
        }

        val sessionToken = json.optString("sessionToken")
            .ifBlank { json.optString("token") }
            .ifBlank { json.optString("sessionId") }
            .trim()
        val firebaseCustomToken = json.optString("firebaseToken")
            .ifBlank { json.optString("firebaseCustomToken") }
            .ifBlank { json.optString("token") }
            .trim().ifBlank { null }
        val uid = json.optString("uid").trim()
        val userObj = json.optJSONObject("user")
        val resolvedUid = uid.ifBlank { userObj?.optString("uid")?.trim().orEmpty() }

        val user = if (userObj != null) {
            val displayName = userObj.optString("displayName").trim()
                .ifBlank { fallbackDisplayName.orEmpty() }
            WhatsAppOtpUser(
                uid = resolvedUid,
                phoneNumber = userObj.optString("phoneNumber").trim().ifBlank { fallbackPhone },
                displayName = displayName,
                photoUrl = userObj.optString("photoUrl").trim(),
                isNewUser = userObj.optBoolean("isNewUser", false)
            )
        } else {
            WhatsAppOtpUser(
                uid = resolvedUid,
                phoneNumber = fallbackPhone,
                displayName = fallbackDisplayName.orEmpty(),
                photoUrl = "",
                isNewUser = false
            )
        }

        return WhatsAppOtpVerifyResponse(
            ok = true,
            sessionToken = sessionToken,
            firebaseCustomToken = firebaseCustomToken,
            user = user
        )
    }

    private fun extractErrorMessage(rawBody: String): String? {
        if (rawBody.isBlank()) return null
        return runCatching {
            val obj = JSONObject(rawBody)
            obj.optString("message").ifBlank { obj.optString("error") }.trim().ifBlank { null }
        }.getOrNull()
    }
}
