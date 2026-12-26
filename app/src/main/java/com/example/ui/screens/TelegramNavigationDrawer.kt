package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalIsTelegramDark
import com.example.ui.theme.PlusJakartaSansFontFamily

@Composable
fun UniversDrawerContent(
    currentUserProfile: UserProfile?,
    userEmailOrPhone: String?,
    onToggleNightMode: () -> Unit,
    onNewGroupClick: () -> Unit,
    onContactsClick: () -> Unit,
    onCallsClick: () -> Unit,
    onSavedMessagesClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onNotificationsClick: (() -> Unit)? = null,
    unreadNotificationsCount: Long = 0L,
    modifier: Modifier = Modifier
) {
    val haptics = rememberIosHaptics()
    val isDark = LocalIsTelegramDark.current
    val tokens = LocalGlassTokens.current

    val cardSurface = if (tokens.isOled) {
        Color(0xFF0A0A0A)
    } else if (tokens.isDark) {
        tokens.surfaceElevated
    } else {
        Color(0xFFFFFFFF)
    }
    val iconWellColor = if (tokens.isOled) {
        Color(0xFF161616)
    } else if (tokens.isDark) {
        Color(0xFF262626)
    } else {
        Color(0xFFF2F2F2)
    }

    ModalDrawerSheet(
        drawerContainerColor = tokens.canvasBase,
        drawerTonalElevation = 0.dp,
        modifier = modifier.width(312.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .background(tokens.canvasBase)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Profile Summary Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(cardSurface)
                    .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(20.dp))
                    .clickable {
                        haptics.lightTap()
                        onSettingsClick()
                    }
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                    ) {
                        UserAvatar(
                            name = currentUserProfile?.displayName ?: "You",
                            photoUrl = currentUserProfile?.photoUrl,
                            size = 56.dp,
                            showPresence = false,
                            showGlassRing = false
                        )
                    }

                    // Theme toggle pill with 48.dp touch target
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptics.selectionTick()
                                onToggleNightMode()
                            }
                            .testTag("drawer_night_mode_toggle")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(iconWellColor)
                                .border(1.dp, tokens.borderArchitectural, CircleShape)
                        ) {
                            Icon(
                                imageVector = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = if (isDark) "Switch to Light mode" else "Switch to Dark mode",
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = currentUserProfile?.displayName?.ifBlank { "Member" } ?: "Member",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        lineHeight = 26.sp,
                        letterSpacing = (-0.4).sp
                    ),
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                val secondaryLine = buildString {
                    val handle = currentUserProfile?.handle.orEmpty()
                    if (handle.isNotBlank()) {
                        append("@$handle")
                    }
                    if (!userEmailOrPhone.isNullOrBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(userEmailOrPhone)
                    }
                }.ifBlank { "Online" }
                Text(
                    text = secondaryLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Account & Alerts Card
            DrawerSectionLabel(title = "ACCOUNT")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardSurface)
                    .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(18.dp))
            ) {
                DrawerRowItem(
                    icon = Icons.Outlined.AccountCircle,
                    label = "My Profile",
                    iconWellColor = iconWellColor,
                    testTag = "drawer_my_profile",
                    onClick = {
                        haptics.lightTap()
                        onSettingsClick()
                    }
                )
                if (onNotificationsClick != null) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = tokens.borderArchitectural,
                        modifier = Modifier.padding(start = 62.dp, end = 14.dp)
                    )
                    DrawerRowItem(
                        icon = Icons.Outlined.Notifications,
                        label = "Notifications",
                        iconWellColor = iconWellColor,
                        trailingBadge = if (unreadNotificationsCount > 0L) {
                            if (unreadNotificationsCount > 99L) "99+" else unreadNotificationsCount.toString()
                        } else null,
                        testTag = "drawer_notifications",
                        onClick = {
                            haptics.lightTap()
                            onNotificationsClick()
                        }
                    )
                }
            }

            // Workspace Card
            DrawerSectionLabel(title = "MESSAGING")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardSurface)
                    .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(18.dp))
            ) {
                DrawerRowItem(
                    icon = Icons.Outlined.GroupAdd,
                    label = "New Group",
                    iconWellColor = iconWellColor,
                    testTag = "drawer_new_group",
                    onClick = {
                        haptics.lightTap()
                        onNewGroupClick()
                    }
                )
                HorizontalDivider(
                    thickness = 1.dp,
                    color = tokens.borderArchitectural,
                    modifier = Modifier.padding(start = 62.dp, end = 14.dp)
                )
                DrawerRowItem(
                    icon = Icons.Outlined.Person,
                    label = "Contacts",
                    iconWellColor = iconWellColor,
                    testTag = "drawer_contacts",
                    onClick = {
                        haptics.lightTap()
                        onContactsClick()
                    }
                )
                HorizontalDivider(
                    thickness = 1.dp,
                    color = tokens.borderArchitectural,
                    modifier = Modifier.padding(start = 62.dp, end = 14.dp)
                )
                DrawerRowItem(
                    icon = Icons.Outlined.Call,
                    label = "Calls",
                    iconWellColor = iconWellColor,
                    testTag = "drawer_calls",
                    onClick = {
                        haptics.lightTap()
                        onCallsClick()
                    }
                )
                HorizontalDivider(
                    thickness = 1.dp,
                    color = tokens.borderArchitectural,
                    modifier = Modifier.padding(start = 62.dp, end = 14.dp)
                )
                DrawerRowItem(
                    icon = Icons.Outlined.BookmarkBorder,
                    label = "Saved Messages",
                    iconWellColor = iconWellColor,
                    testTag = "drawer_saved_messages",
                    onClick = {
                        haptics.lightTap()
                        onSavedMessagesClick()
                    }
                )
            }

            // Preferences & Session Card
            DrawerSectionLabel(title = "PREFERENCES")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardSurface)
                    .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(18.dp))
            ) {
                DrawerRowItem(
                    icon = Icons.Outlined.Settings,
                    label = "Settings",
                    iconWellColor = iconWellColor,
                    testTag = "drawer_settings",
                    onClick = {
                        haptics.lightTap()
                        onSettingsClick()
                    }
                )
                HorizontalDivider(
                    thickness = 1.dp,
                    color = tokens.borderArchitectural,
                    modifier = Modifier.padding(start = 62.dp, end = 14.dp)
                )
                DrawerRowItem(
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    label = "Log out",
                    iconWellColor = iconWellColor,
                    showChevron = false,
                    iconTint = tokens.textPrimary,
                    labelTint = tokens.textPrimary,
                    testTag = "drawer_sign_out",
                    onClick = {
                        haptics.impactMedium()
                        onSignOutClick()
                    }
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "Bubble Chat",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp
                ),
                color = tokens.textSecondary.copy(alpha = 0.72f),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun TelegramDrawerContent(
    currentUserProfile: UserProfile?,
    userEmailOrPhone: String?,
    onToggleNightMode: () -> Unit,
    onNewGroupClick: () -> Unit,
    onContactsClick: () -> Unit,
    onCallsClick: () -> Unit,
    onSavedMessagesClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onNotificationsClick: (() -> Unit)? = null,
    unreadNotificationsCount: Long = 0L,
    modifier: Modifier = Modifier
) = UniversDrawerContent(
    currentUserProfile = currentUserProfile,
    userEmailOrPhone = userEmailOrPhone,
    onToggleNightMode = onToggleNightMode,
    onNewGroupClick = onNewGroupClick,
    onContactsClick = onContactsClick,
    onCallsClick = onCallsClick,
    onSavedMessagesClick = onSavedMessagesClick,
    onSettingsClick = onSettingsClick,
    onSignOutClick = onSignOutClick,
    onNotificationsClick = onNotificationsClick,
    unreadNotificationsCount = unreadNotificationsCount,
    modifier = modifier
)

@Composable
private fun DrawerSectionLabel(title: String) {
    val tokens = LocalGlassTokens.current
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp
        ),
        color = tokens.textSecondary,
        modifier = Modifier.padding(start = 6.dp, top = 2.dp)
    )
}

@Composable
private fun DrawerRowItem(
    icon: ImageVector,
    label: String,
    iconWellColor: Color,
    trailingBadge: String? = null,
    showChevron: Boolean = true,
    iconTint: Color = LocalGlassTokens.current.textPrimary,
    labelTint: Color = LocalGlassTokens.current.textPrimary,
    testTag: String,
    onClick: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconWellColor)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Medium
            ),
            color = labelTint,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!trailingBadge.isNullOrBlank()) {
            Surface(
                shape = CircleShape,
                color = tokens.accentBlue
            ) {
                Text(
                    text = trailingBadge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold,
                    color = tokens.onAccent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = tokens.textSecondary.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
