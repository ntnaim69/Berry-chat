package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MediaCodecHelper
import com.example.model.GroupChat
import com.example.model.PublicProfile
import com.example.model.UserNote
import kotlinx.coroutines.launch

@Composable
fun NoteComposerDialog(
    currentText: String,
    onSave: (String) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var draft by remember(currentText) { mutableStateOf(currentText) }
    val trimmed = draft.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (currentText.isBlank()) "Share a Note" else "Edit Your Note",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Visible to friends for 24 hours.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= UserNote.MAX_NOTE_LENGTH) draft = it },
                    placeholder = { Text("What's on your mind?") },
                    supportingText = { Text("${draft.length}/${UserNote.MAX_NOTE_LENGTH}") },
                    maxLines = 3,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_input_field"),
                )
                if (trimmed.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Text(
                            text = trimmed,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (trimmed.isNotEmpty()) {
                        onSave(trimmed)
                        onDismiss()
                    }
                },
                enabled = trimmed.isNotEmpty(),
                modifier = Modifier.testTag("save_note_button"),
            ) {
                Text("Share")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onDelete != null && currentText.isNotBlank()) {
                    TextButton(
                        onClick = {
                            onDelete()
                            onDismiss()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("delete_note_button"),
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteViewerSheet(
    author: PublicProfile?,
    note: UserNote,
    onSendReply: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var reply by remember { mutableStateOf("") }
    val name = author?.fullName?.takeIf { it.isNotBlank() } ?: "Friend"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(22.dp),
            ) {
                Text(
                    text = note.text,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                )
            }
            BerryAvatar(
                photoData = author?.photoData,
                displayName = name,
                size = 64.dp,
                showOnline = author?.online == true && author.showOnlineStatus,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "Shared ${formatChatListTime(note.updatedAt ?: note.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = reply,
                    onValueChange = { if (it.length <= 500) reply = it },
                    placeholder = { Text("Reply to $name's note…") },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("note_reply_input"),
                )
                IconButton(
                    onClick = {
                        val clean = reply.trim()
                        if (clean.isNotEmpty()) {
                            onSendReply(clean)
                            onDismiss()
                        }
                    },
                    enabled = reply.trim().isNotEmpty(),
                    modifier = Modifier.testTag("note_reply_send_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.cd_send),
                        tint = if (reply.trim().isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGroupSheet(
    candidates: List<PublicProfile>,
    isBusy: Boolean,
    onCreate: (name: String, photoData: String?, memberUids: List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var groupName by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var photoData by remember { mutableStateOf<String?>(null) }
    var encodingPhoto by remember { mutableStateOf(false) }
    val selectedUids = remember { mutableStateListOf<String>() }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            encodingPhoto = true
            MediaCodecHelper.encodeImageUri(
                context = context,
                uri = uri,
                maxDimension = 320,
                maxBase64Chars = MediaCodecHelper.MAX_AVATAR_BASE64_CHARS,
            ).onSuccess { photoData = it.base64 }
            encodingPhoto = false
        }
    }

    val filtered = remember(candidates, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) candidates
        else candidates.filter { it.fullNameLower.contains(q) || it.username.contains(q) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Create Group",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        .testTag("group_photo_picker"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (encodingPhoto) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    } else if (!photoData.isNullOrBlank()) {
                        BerryAvatar(photoData = photoData, displayName = groupName.ifBlank { "G" }, size = 58.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = stringResource(R.string.cd_edit_photo),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { if (it.length <= 60) groupName = it },
                    label = { Text("Group name") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("group_name_input"),
                )
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search people to add…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = "Selected: ${selectedUids.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )

            if (filtered.isEmpty()) {
                Text(
                    text = "No people available to add right now.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(filtered, key = { it.uid }) { user ->
                        val checked = selectedUids.contains(user.uid)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (checked) selectedUids.remove(user.uid)
                                    else if (selectedUids.size < 29) selectedUids.add(user.uid)
                                }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BerryAvatar(photoData = user.photoData, displayName = user.fullName, size = 40.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.fullName.ifBlank { user.username },
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "@${user.username}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    if (isChecked && selectedUids.size < 29) {
                                        if (!selectedUids.contains(user.uid)) selectedUids.add(user.uid)
                                    } else {
                                        selectedUids.remove(user.uid)
                                    }
                                },
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onCreate(groupName.trim(), photoData, selectedUids.toList())
                },
                enabled = !isBusy && !encodingPhoto && groupName.trim().isNotEmpty() && selectedUids.isNotEmpty(),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_create_group_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text("Create Group (${selectedUids.size + 1} members)")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupInfoSheet(
    group: GroupChat,
    myUid: String,
    myProfile: PublicProfile,
    profileCache: Map<String, PublicProfile>,
    addCandidates: List<PublicProfile>,
    onRename: (String) -> Unit,
    onUpdateDescription: (String) -> Unit = {},
    onChangePhoto: (String?) -> Unit,
    onAddMembers: (List<String>) -> Unit,
    onRemoveMember: (String) -> Unit,
    onToggleAdmin: (uid: String, makeAdmin: Boolean) -> Unit = { _, _ -> },
    onOpenMedia: () -> Unit = {},
    onLeaveGroup: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isCreator = group.creatorUid == myUid
    val amAdmin = group.isAdmin(myUid)

    var showRenameDialog by remember { mutableStateOf(false) }
    var showDescDialog by remember { mutableStateOf(false) }
    var renameDraft by remember(group.name) { mutableStateOf(group.name) }
    var descDraft by remember(group.description) { mutableStateOf(group.description) }
    var showAddMembersDialog by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    val pendingAdd = remember { mutableStateListOf<String>() }

    val availableToAdd = remember(addCandidates, group.memberUids) {
        addCandidates.filter { it.uid !in group.memberUids }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            MediaCodecHelper.encodeImageUri(
                context = context,
                uri = uri,
                maxDimension = 320,
                maxBase64Chars = MediaCodecHelper.MAX_AVATAR_BASE64_CHARS,
            ).onSuccess { onChangePhoto(it.base64) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .clickable {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                ) {
                    if (!group.photoData.isNullOrBlank()) {
                        BerryAvatar(photoData = group.photoData, displayName = group.name, size = 62.dp)
                    } else {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${group.memberUids.size} members",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { showRenameDialog = true }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Rename group")
                }
            }

            if (group.description.isNotBlank() || amAdmin) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = amAdmin) { showDescDialog = true }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = group.description.ifBlank { "Tap to add a group description…" },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (group.description.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (amAdmin) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Edit description",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        pendingAdd.clear()
                        showAddMembersDialog = true
                    },
                    enabled = availableToAdd.isNotEmpty() && group.memberUids.size < 30,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("group_add_member_button"),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenMedia()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("group_media_button"),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Icon(Icons.Rounded.PermMedia, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Media", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenCustomize()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Theme", maxLines = 1)
                }
            }

            HorizontalDivider()

            Text(
                text = "Members",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(group.memberUids, key = { it }) { uid ->
                    val profile = if (uid == myUid) myProfile else profileCache[uid]
                    val realName = profile?.fullName?.takeIf { it.isNotBlank() } ?: "Member"
                    val display = group.displayNameFor(uid, realName)
                    val memberIsAdmin = group.isAdmin(uid)
                    val roleLabel = when {
                        uid == group.creatorUid && uid == myUid -> "Creator • You"
                        uid == group.creatorUid -> "Creator"
                        memberIsAdmin && uid == myUid -> "Admin • You"
                        memberIsAdmin -> "Admin"
                        uid == myUid -> "You"
                        else -> profile?.username?.let { "@$it" }.orEmpty()
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onDismiss()
                                onOpenUserProfile(uid)
                            }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BerryAvatar(
                            photoData = profile?.photoData,
                            displayName = display,
                            size = 42.dp,
                            showOnline = profile?.online == true && profile.showOnlineStatus,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = display,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (roleLabel.isNotEmpty()) {
                                Text(
                                    text = roleLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (memberIsAdmin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (amAdmin && uid != myUid && uid != group.creatorUid) {
                            IconButton(
                                onClick = { onToggleAdmin(uid, !memberIsAdmin) },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = if (memberIsAdmin) "Remove admin" else "Make admin",
                                    tint = if (memberIsAdmin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onRemoveMember(uid) }) {
                                Icon(
                                    imageVector = Icons.Rounded.PersonRemove,
                                    contentDescription = "Remove member",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { confirmLeave = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("leave_group_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (group.memberUids.size == 1) "Delete Group" else "Leave Group")
            }
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Group") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { if (it.length <= 60) renameDraft = it },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = renameDraft.trim()
                        if (clean.isNotEmpty()) {
                            onRename(clean)
                            showRenameDialog = false
                        }
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showDescDialog) {
        AlertDialog(
            onDismissRequest = { showDescDialog = false },
            title = { Text("Group Description") },
            text = {
                OutlinedTextField(
                    value = descDraft,
                    onValueChange = { if (it.length <= 300) descDraft = it },
                    placeholder = { Text("Describe what this group is about") },
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateDescription(descDraft.trim())
                        showDescDialog = false
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showDescDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showAddMembersDialog) {
        AlertDialog(
            onDismissRequest = { showAddMembersDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Add Members", modifier = Modifier.weight(1f))
                    IconButton(onClick = { showAddMembersDialog = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                    }
                }
            },
            text = {
                val maxAdd = (30 - group.memberUids.size).coerceAtLeast(0)
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    items(availableToAdd, key = { it.uid }) { user ->
                        val checked = pendingAdd.contains(user.uid)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) pendingAdd.remove(user.uid)
                                    else if (pendingAdd.size < maxAdd) pendingAdd.add(user.uid)
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BerryAvatar(photoData = user.photoData, displayName = user.fullName, size = 36.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = user.fullName.ifBlank { user.username },
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { c ->
                                    if (c && pendingAdd.size < maxAdd) {
                                        if (!pendingAdd.contains(user.uid)) pendingAdd.add(user.uid)
                                    } else {
                                        pendingAdd.remove(user.uid)
                                    }
                                },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddMembers(pendingAdd.toList())
                        showAddMembersDialog = false
                    },
                    enabled = pendingAdd.isNotEmpty(),
                ) { Text("Add (${pendingAdd.size})") }
            },
            dismissButton = {
                TextButton(onClick = { showAddMembersDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(if (group.memberUids.size == 1) "Delete this group?" else "Leave ${group.name}?") },
            text = { Text("You won't receive new messages from this group unless someone adds you back.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmLeave = false
                        onDismiss()
                        onLeaveGroup()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Leave") }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }) { Text("Cancel") }
            },
        )
    }
}
