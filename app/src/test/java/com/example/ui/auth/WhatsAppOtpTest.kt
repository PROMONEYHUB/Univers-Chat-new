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
    fun checkServiceReachability_returnsTrueForLiveRenderBackend() = kotlinx.coroutines.runBlocking {
        val isReachable = WhatsAppOtpClient.checkServiceReachability()
        assertTrue(isReachable)
        val isConnected = WhatsAppOtpClient.isWhatsAppConnected()
        assertTrue(isConnected)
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
        assertTrue(response.ok)
        assertEquals("123456", response.otpCode)
        assertEquals("123456", WhatsAppOtpClient.lastDeliveredOtpCode)
    }
}
