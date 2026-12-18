package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.UserActionTarget
import com.example.ui.components.BerryAvatar
import com.example.ui.components.formatLastSeen
import com.example.ui.theme.BerryBlue
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldOnline

@Composable
fun UserActionMenuSheet(
    target: UserActionTarget,
    isBlocked: Boolean,
    onDismiss: () -> Unit,
    onSendMessage: () -> Unit,
    onViewProfile: () -> Unit,
    onCopyUsername: (String) -> Unit,
    onToggleBlock: (Boolean) -> Unit,
    onDeleteConversation: () -> Unit,
    onAudioCall: (() -> Unit)? = null,
    onVideoCall: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val profile = target.profile
    val name = profile?.fullName?.ifBlank { "Berry Member" } ?: "Berry Member"
    val handle = profile?.username.orEmpty()
    val isOnlineNow = profile?.online == true && profile.showOnlineStatus
    val statusText = when {
        isOnlineNow -> "Online"
        profile != null -> formatLastSeen(false, profile.showOnlineStatus, profile.lastSeen)
        else -> "Member"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF040B1A).copy(alpha = 0.62f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .testTag("user_action_menu_sheet"),
            ) {
                // Floating rounded menu card matching mockup
                Surface(
                    color = colors.surface,
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        // Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BerryAvatar(
                                photoData = profile?.photoData,
                                displayName = name,
                                size = 50.dp,
                                showOnline = isOnlineNow,
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.onSurface,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(if (isOnlineNow) EmeraldOnline else colors.onSurfaceVariant),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.7f))

                        FloatingMenuRow(
                            icon = Icons.Rounded.Person,
                            title = "View Profile",
                            tint = BerryBlue,
                            tag = "menu_action_profile",
                            onClick = {
                                onDismiss()
                                onViewProfile()
                            },
                        )
                        FloatingMenuRow(
                            icon = Icons.Rounded.ChatBubbleOutline,
                            title = "Send Message",
                            tint = BerryBlue,
                            tag = "menu_action_message",
                            onClick = {
                                onDismiss()
                                onSendMessage()
                            },
                        )
                        if (!isBlocked && onAudioCall != null) {
                            FloatingMenuRow(
                                icon = Icons.Rounded.Call,
                                title = "Call",
                                tint = BerryBlue,
                                tag = "menu_action_audio_call",
                                onClick = {
                                    onDismiss()
                                    onAudioCall()
                                },
                            )
                        }
                        if (!isBlocked && onVideoCall != null) {
                            FloatingMenuRow(
                                icon = Icons.Rounded.Videocam,
                                title = "Video Call",
                                tint = BerryBlue,
                                tag = "menu_action_video_call",
                                onClick = {
                                    onDismiss()
                                    onVideoCall()
                                },
                            )
                        }
                        if (handle.isNotEmpty()) {
                            FloatingMenuRow(
                                icon = Icons.Rounded.ContentCopy,
                                title = "Copy @$handle",
                                tint = BerryBlue,
                                tag = "menu_action_copy",
                                onClick = {
                                    clipboard.setText(AnnotatedString("@$handle"))
                                    onCopyUsername(handle)
                                    onDismiss()
                                },
                            )
                        }

                        HorizontalDivider(
                            color = colors.outlineVariant.copy(alpha = 0.7f),
                            modifier = Modifier.padding(vertical = 4.dp),
                        )

                        FloatingMenuRow(
                            icon = if (isBlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                            title = if (isBlocked) "Unblock User" else "Block User",
                            tint = if (isBlocked) EmeraldOnline else CrimsonError,
                            tag = "menu_action_block",
                            onClick = {
                                onToggleBlock(!isBlocked)
                                onDismiss()
                            },
                        )
                        if (target.hasConversation) {
                            FloatingMenuRow(
                                icon = Icons.Rounded.Delete,
                                title = "Delete Chat",
                                tint = CrimsonError,
                                tag = "menu_action_delete_chat",
                                onClick = { showDeleteConfirm = true },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Separate floating Cancel pill button matching mockup
                Surface(
                    color = colors.surface,
                    shape = RoundedCornerShape(50),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onDismiss)
                        .testTag("menu_action_cancel"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Cancel",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.onSurface,
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete chat?") },
            text = { Text("This removes the chat thread with $name and deletes the messages you sent.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDismiss()
                        onDeleteConversation()
                    },
                ) {
                    Text("Delete", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun FloatingMenuRow(
    icon: ImageVector,
    title: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 15.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = colors.onSurface,
        )
    }
}
