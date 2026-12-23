package com.example.ui.profile

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.UserProfile
import com.example.ui.components.GlassSurface
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalIsTelegramDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ProfileQrScreen(
    userProfile: UserProfile?,
    onOpenScanner: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    val isDark = LocalIsTelegramDark.current

    val handle = userProfile?.handle?.trim()?.lowercase().orEmpty()
    val profileLink = if (handle.isNotEmpty()) ProfileQrUtils.buildProfileLink(handle) else ""
    val headerTint = ProfileColorPalette.headerColor(userProfile?.profileColor, isDark)

    val qrBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = profileLink) {
        value = if (profileLink.isNotEmpty()) {
            withContext(Dispatchers.Default) {
                ProfileQrUtils.generateQrImageBitmap(profileLink, sizePx = 512)
            }
        } else {
            null
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = tokens.canvasBase,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tokens.canvasBase)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            haptics.lightTap()
                            onBack()
                        },
                        modifier = Modifier.testTag("qr_screen_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = tokens.textPrimary
                        )
                    }
                    Text(
                        text = "My QR and link",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = androidx.compose.ui.unit.TextUnit(28f, androidx.compose.ui.unit.TextUnitType.Sp)
                        ),
                        color = tokens.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
                androidx.compose.material3.HorizontalDivider(thickness = 0.5.dp, color = tokens.borderMid)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                GlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        UserAvatar(
                            name = userProfile?.displayName.orEmpty().ifBlank { "You" },
                            photoUrl = userProfile?.photoUrl,
                            size = 64.dp
                        )

                        Text(
                            text = userProfile?.displayName.orEmpty().ifBlank { "Member" },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = tokens.textPrimary
                        )

                        if (handle.isNotEmpty()) {
                            Text(
                                text = "@$handle",
                                style = MaterialTheme.typography.bodyMedium,
                                color = headerTint,
                                fontWeight = FontWeight.SemiBold
                            )

                            Box(
                                modifier = Modifier
                                    .size(224.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White)
                                    .padding(14.dp)
                                    .testTag("profile_qr_bitmap"),
                                contentAlignment = Alignment.Center
                            ) {
                                qrBitmap?.let { bmp ->
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = "QR code for $profileLink",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }

                            Text(
                                text = profileLink,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Text(
                                text = "Set a unique username in Edit Profile to generate your personal QR code and link.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                if (handle.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                haptics.lightTap()
                                clipboard.setText(AnnotatedString(profileLink))
                                Toast.makeText(context, "Copied $profileLink", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("qr_copy_link_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy link")
                        }

                        Button(
                            onClick = {
                                haptics.lightTap()
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, profileLink)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share profile link"))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = headerTint),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("qr_share_link_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share", color = Color.White)
                        }
                    }
                }

                Button(
                    onClick = {
                        haptics.lightTap()
                        onOpenScanner()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = headerTint),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 50.dp)
                        .testTag("qr_open_scanner_button")
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(20.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scan QR code", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
