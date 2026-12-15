package com.example.ui.auth

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WhatsAppOtpTokenExtractionTest {

    @Test
    fun extractCustomToken_handlesJsonNullAndFallsBackToAlias() {
        val json = JSONObject("""{"ok":true,"firebaseToken":null,"customToken":"hdr.payload.sig"}""")
        assertEquals("hdr.payload.sig", WhatsAppOtpClient.extractCustomToken(json))
    }

    @Test
    fun extractCustomToken_prefersJwtOverOpaqueSessionToken() {
        val json = JSONObject(
            """{"ok":true,"token":"opaque_session_123","data":{"firebaseToken":"eyJhbGci.eyJ1aWQ.sig123"}}"""
        )
        val extracted = WhatsAppOtpClient.extractCustomToken(json)
        assertEquals("eyJhbGci.eyJ1aWQ.sig123", extracted)
        assertTrue(WhatsAppOtpClient.looksLikeJwt(extracted))
    }

    @Test
    fun extractCustomToken_supportsSnakeCaseAndNestedContainers() {
        val json = JSONObject("""{"ok":true,"result":{"firebase_token":"a.b.c"}}""")
        assertEquals("a.b.c", WhatsAppOtpClient.extractCustomToken(json))
    }

    @Test
    fun extractCustomToken_returnsNullWhenAbsent() {
        val json = JSONObject("""{"ok":true,"verified":true,"sessionId":"sess-1"}""")
        assertNull(WhatsAppOtpClient.extractCustomToken(json))

        val validPhoneOnly = JSONObject("""{"valid":true,"phone":"+918445553065"}""")
        assertNull(WhatsAppOtpClient.extractCustomToken(validPhoneOnly))
    }

    @Test
    fun parseRequestResponse_handlesJsonNullFieldsSafely() {
        val res = WhatsAppOtpClient.parseRequestResponse(
            """{"ok":true,"sessionId":"sess-42","code":null,"error":null,"expiresInSeconds":300}"""
        )
        assertTrue(res.ok)
        assertEquals("sess-42", res.sessionId)
        assertNull(res.otpCode)
        assertNull(res.errorMessage)
    }
}
