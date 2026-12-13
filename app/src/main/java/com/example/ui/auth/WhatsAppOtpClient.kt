        // Authenticate with Firebase using minted custom token
        val customToken = parsed.firebaseCustomToken
        val firebaseUser = if (!customToken.isNullOrBlank() && looksLikeJwt(customToken)) {
            try {
                auth.signInWithCustomToken(customToken).await().user
            } catch (e: FirebaseNetworkException) {
                android.util.Log.e("WhatsAppOtpClient", "Network error during Firebase signInWithCustomToken: ${e.message}", e)
                throw WhatsAppOtpException("Can't reach the server.", cause = e, isRetryable = true)
            } catch (e: Exception) {
                android.util.Log.e("WhatsAppOtpClient", "Sign-in failed, please retry. (${e.message})", e)
                throw WhatsAppOtpException("Sign-in failed, please retry.", cause = e, isRetryable = false)
            }
        } else {
            val err = IllegalStateException("Missing or invalid custom token")
            android.util.Log.e("WhatsAppOtpClient", "Sign-in failed, please retry.", err)
            throw WhatsAppOtpException("Sign-in failed, please retry.", cause = err, isRetryable = false)
        } ?: run {
            verifiedOtpCache.remove(cacheKey)
            val err = IllegalStateException("Sign-in returned null user")
            android.util.Log.e("WhatsAppOtpClient", "Sign-in failed, please retry.", err)
            throw WhatsAppOtpException("Sign-in failed, please retry.", cause = err, isRetryable = false)
        }