package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.dp
import com.example.model.UserActionTarget
import com.example.ui.components.BerryAvatar
import com.example.ui.components.formatLastSeen
import com.example.ui.theme.BerryTheme

@OptIn(ExperimentalMaterial3Api::class)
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
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    val berry = BerryTheme.colors
    val clipboard = LocalClipboardManager.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val profile = target.profile
    val name = profile?.fullName?.ifBlank { "Berry Member" } ?: "Berry Member"
    val handle = profile?.username.orEmpty()
    val statusText = if (profile != null) {
        formatLastSeen(profile.online, profile.showOnlineStatus, profile.lastSeen)
    } else {
        "Member"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("user_action_menu_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BerryAvatar(
                photoData = profile?.photoData,
                displayName = name,
                size = 68.dp,
                showOnline = profile?.online == true && profile.showOnlineStatus,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
            )
            if (handle.isNotEmpty()) {
                Text(
                    text = "@$handle",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.primary,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = if (profile?.online == true && profile.showOnlineStatus) berry.onlineDot else colors.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = colors.outlineVariant)
            Spacer(modifier = Modifier.height(6.dp))

            ActionMenuRow(
                icon = Icons.Rounded.ChatBubble,
                title = "Send Message",
                subtitle = "Open private 1-to-1 conversation",
                tint = colors.primary,
                container = colors.primaryContainer.copy(alpha = 0.6f),
                tag = "menu_action_message",
                onClick = {
                    onDismiss()
                    onSendMessage()
                },
            )
            ActionMenuRow(
                icon = Icons.Rounded.Person,
                title = "View Profile",
                subtitle = "See bio, status, and account details",
                tint = colors.primary,
                container = colors.primaryContainer.copy(alpha = 0.6f),
                tag = "menu_action_profile",
                onClick = {
                    onDismiss()
                    onViewProfile()
                },
            )
            if (handle.isNotEmpty()) {
                ActionMenuRow(
                    icon = Icons.Rounded.ContentCopy,
                    title = "Copy @$handle",
                    subtitle = "Copy username to clipboard",
                    tint = colors.onSurface,
                    container = colors.surfaceVariant,
                    tag = "menu_action_copy",
                    onClick = {
                        clipboard.setText(AnnotatedString("@$handle"))
                        onCopyUsername(handle)
                        onDismiss()
                    },
                )
            }
            ActionMenuRow(
                icon = if (isBlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                title = if (isBlocked) "Unblock User" else "Block User",
                subtitle = if (isBlocked) "Allow messaging again" else "Stop receiving messages from this user",
                tint = if (isBlocked) berry.onlineDot else berry.warning,
                container = if (isBlocked) berry.onlineDot.copy(alpha = 0.14f) else berry.warningContainer,
                tag = "menu_action_block",
                onClick = {
                    onToggleBlock(!isBlocked)
                    onDismiss()
                },
            )
            if (target.hasConversation) {
                ActionMenuRow(
                    icon = Icons.Rounded.DeleteOutline,
                    title = "Delete Conversation",
                    subtitle = "Remove chat thread and your sent messages",
                    tint = colors.error,
                    container = colors.errorContainer,
                    tag = "menu_action_delete_chat",
                    onClick = { showDeleteConfirm = true },
                )
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete conversation?") },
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
private fun ActionMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    container: Color,
    tag: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(container),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}
