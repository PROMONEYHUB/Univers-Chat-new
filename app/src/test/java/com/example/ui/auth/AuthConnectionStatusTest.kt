package com.example.ui.auth

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AuthConnectionStatusTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun banner_displaysReadyStatus_whenConnectedAndReachable() {
        var retryClicked = false
        val state = AuthConnectionState(
            networkState = NetworkConnectivityState.CONNECTED,
            otpServiceState = OtpServiceReachability.REACHABLE
        )

        composeTestRule.setContent {
            AuthConnectionStatusBanner(
                connectionState = state,
                onRetry = { retryClicked = true }
            )
        }

        composeTestRule.onNodeWithTag("connection_status_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Service Ready").assertIsDisplayed()
        composeTestRule.onNodeWithText("Internet connected · OTP service reachable").assertIsDisplayed()

        composeTestRule.onNodeWithTag("connection_status_retry_button").performClick()
        assertTrue(retryClicked)
    }

    @Test
    fun banner_displaysNoInternet_whenDisconnected() {
        val state = AuthConnectionState(
            networkState = NetworkConnectivityState.DISCONNECTED,
            otpServiceState = OtpServiceReachability.UNREACHABLE
        )

        composeTestRule.setContent {
            AuthConnectionStatusBanner(
                connectionState = state,
                onRetry = {}
            )
        }

        composeTestRule.onNodeWithTag("connection_status_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("No Internet Connection").assertIsDisplayed()
        composeTestRule.onNodeWithText("Please check your Wi-Fi or mobile data to receive login codes.").assertIsDisplayed()
    }

    @Test
    fun banner_displaysConnectingStatus_whenUnreachable() {
        val state = AuthConnectionState(
            networkState = NetworkConnectivityState.CONNECTED,
            otpServiceState = OtpServiceReachability.UNREACHABLE
        )

        composeTestRule.setContent {
            AuthConnectionStatusBanner(
                connectionState = state,
                onRetry = {}
            )
        }

        composeTestRule.onNodeWithTag("connection_status_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("OTP Service Connecting").assertIsDisplayed()
        composeTestRule.onNodeWithText("The verification service is waking up or temporarily unreachable.").assertIsDisplayed()
    }

    @Test
    fun banner_displaysCheckingStatus_whenChecking() {
        val state = AuthConnectionState(
            networkState = NetworkConnectivityState.CONNECTED,
            otpServiceState = OtpServiceReachability.CHECKING
        )

        composeTestRule.setContent {
            AuthConnectionStatusBanner(
                connectionState = state,
                onRetry = {}
            )
        }

        composeTestRule.onNodeWithTag("connection_status_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Checking Connection").assertIsDisplayed()
    }
}
