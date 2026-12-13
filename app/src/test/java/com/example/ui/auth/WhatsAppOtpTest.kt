package com.example.ui.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppOtpTest {

    @Test
    fun backendConfigGuard_rejectsPlaceholdersAndNonHttps() {
        assertFalse(WhatsAppOtpClient.isBackendConfigured("https://your-backend.example.com"))
        assertFalse(WhatsAppOtpClient.isBackendConfigured("http://insecure.universchat.app"))
        assertFalse(WhatsAppOtpClient.isBackendConfigured(""))
        assertTrue(WhatsAppOtpClient.isBackendConfigured("https://universchat-otp.onrender.com"))
    }

    @Test
    fun defaultBackendUrlAndKey_areConfiguredToRenderService() {
        assertEquals("https://universchat-otp.onrender.com", WhatsAppOtpClient.DEFAULT_BACKEND_URL)
        assertEquals("k8Qw2mZx9Lp4Tn7Rv3Ya", WhatsAppOtpClient.DEFAULT_API_KEY)
        assertTrue(WhatsAppOtpClient.isBackendConfigured(WhatsAppOtpClient.DEFAULT_BACKEND_URL))
    }

    @Test
    fun deriveDeterministicEmailAndPassword_areDeterministicAndCompliant() {
        val phone = "+919876543210"
        val email1 = WhatsAppOtpClient.deriveDeterministicEmail(phone)
        val email2 = WhatsAppOtpClient.deriveDeterministicEmail(phone)
        assertEquals("wa_919876543210@universchat.app", email1)
        assertEquals(email1, email2)

        val pass1 = WhatsAppOtpClient.deriveDeterministicPassword(phone)
        val pass2 = WhatsAppOtpClient.deriveDeterministicPassword(phone)
        assertEquals(pass1, pass2)
        assertTrue(pass1.startsWith("Wa#3210_"))
        assertTrue(pass1.endsWith("!Aa"))
    }

    @Test
    fun checkServiceReachability_returnsTrueForLiveRenderBackend() = kotlinx.coroutines.runBlocking {
        val isReachable = WhatsAppOtpClient.checkServiceReachability()
        assertTrue(isReachable)
        val isConnected = WhatsAppOtpClient.isWhatsAppConnected()
        assertTrue(isConnected)
    }

    @Test
    fun checkAccountExists_detectsExistingUserAndHandlesMissingUser() = kotlinx.coroutines.runBlocking {
        val exists = WhatsAppOtpClient.checkAccountExists(
            "wa_919760150227@universchat.app",
            WhatsAppOtpClient.deriveDeterministicPassword("+919760150227")
        )
        assertTrue(exists)

        val notExists = WhatsAppOtpClient.checkAccountExists(
            "wa_919876543219@universchat.app",
            WhatsAppOtpClient.deriveDeterministicPassword("+919876543219")
        )
        assertFalse(notExists)
    }

    @Test
    fun looksLikeJwt_validatesThreePartJwtFormat() {
        assertTrue(WhatsAppOtpClient.looksLikeJwt("header.payload.signature"))
        assertTrue(WhatsAppOtpClient.looksLikeJwt(" eyJ.eyJ.sig "))
        assertFalse(WhatsAppOtpClient.looksLikeJwt(null))
        assertFalse(WhatsAppOtpClient.looksLikeJwt(""))
        assertFalse(WhatsAppOtpClient.looksLikeJwt("null"))
        assertFalse(WhatsAppOtpClient.looksLikeJwt("opaque_session_token_123"))
        assertFalse(WhatsAppOtpClient.looksLikeJwt("a.b."))
        assertFalse(WhatsAppOtpClient.looksLikeJwt("a..c"))
    }

    @Test
    fun parseRequestResponse_extractsOtpCode() {
        val json = """{"ok":true,"code":"123456","expiresInSeconds":300}"""
        val response = WhatsAppOtpClient.parseRequestResponse(json)
        assertTrue(response.isSuccess)
        assertEquals("123456", response.otpCode)
        assertEquals("123456", WhatsAppOtpClient.lastDeliveredOtpCode)
    }
}
