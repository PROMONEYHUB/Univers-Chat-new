package com.example.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.UserAvatarDoc
import com.example.data.model.UserProfile

/**
 * "How others see my profile" screen.
 * Intentionally reads ONLY the public `users/{uid}` and `users/{uid}/avatars` data
 * (never `users/{uid}/private/settings`), guaranteeing hidden fields do not appear.
 */
@Composable
fun ProfilePreviewScreen(
    currentUserId: String,
    fallbackPublicProfile: UserProfile?,
    fallbackPublicAvatars: List<UserAvatarDoc>,
    onFetchPublicSnapshot: (
        userId: String,
        onResult: (UserProfile?, List<UserAvatarDoc>, String?) -> Unit
    ) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var loadedProfile by remember(fallbackPublicProfile) { mutableStateOf(fallbackPublicProfile) }
    var loadedAvatars by remember(fallbackPublicAvatars) { mutableStateOf(fallbackPublicAvatars) }
    var isLoading by remember { mutableStateOf(fallbackPublicProfile == null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val refresh: () -> Unit = {
        isLoading = true
        errorMessage = null
        onFetchPublicSnapshot(currentUserId) { profile, avatars, err ->
            isLoading = false
            if (profile != null) {
                loadedProfile = profile
                loadedAvatars = avatars
            } else if (err != null) {
                errorMessage = err
            }
        }
    }

    LaunchedEffect(currentUserId) {
        refresh()
    }

    PublicProfileScaffold(
        topBarTitle = "How others see my profile",
        profile = loadedProfile,
        avatars = loadedAvatars,
        isLoading = isLoading,
        errorMessage = errorMessage,
        onRetry = refresh,
        onBack = onBack,
        subtitleOverride = "Public view · Hidden fields excluded",
        middleActions = {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_preview_notice")
            ) {
                Text(
                    text = "Only fields set to Everyone and active non-expired statuses appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        },
        modifier = modifier
    )
}
