package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MediaCodecHelper
import com.example.model.PrivateUser
import com.example.model.PublicProfile
import com.example.model.isValidUsernameFormat
import com.example.model.normalizeUsername
import com.example.ui.components.BerryAvatar
import com.example.ui.components.formatLastSeen
import com.example.ui.theme.BerryTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(
    profile: PublicProfile?,
    privateUser: PrivateUser?,
    isSelf: Boolean,
    isBlocked: Boolean,
    isBusy: Boolean,
    startInEdit: Boolean = false,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onMessageUser: () -> Unit,
    onToggleBlock: (Boolean) -> Unit,
    onOpenUserMenu: () -> Unit,
    onCheckUsername: suspend (String) -> Boolean,
    onSaveProfile: (
        fullName: String,
        username: String,
        bio: String,
        phone: String?,
        photoChanged: Boolean,
        photoData: String?,
        onDone: () -> Unit,
    ) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    val colors = MaterialTheme.colorScheme
    val berry = BerryTheme.colors
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showEditSheet by remember(startInEdit) { mutableStateOf(startInEdit && isSelf) }
    var editPhotoData by remember(profile?.photoData) { mutableStateOf(profile?.photoData) }
    var editPhotoChanged by remember { mutableStateOf(false) }
    var encodingPhoto by remember { mutableStateOf(false) }

    val quickPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null && profile != null) {
            scope.launch {
                encodingPhoto = true
                MediaCodecHelper.encodeImageUri(
                    context = context,
                    uri = uri,
                    maxDimension = 320,
                    maxBase64Chars = MediaCodecHelper.MAX_AVATAR_BASE64_CHARS,
                ).onSuccess { encoded ->
                    if (showEditSheet) {
                        editPhotoData = encoded.base64
                        editPhotoChanged = true
                    } else {
                        onSaveProfile(
                            profile.fullName,
                            profile.username,
                            profile.bio,
                            privateUser?.phone,
                            true,
                            encoded.base64,
                        ) {}
                    }
                }.onFailure { onToast(it.message ?: "Could not update photo.") }
                encodingPhoto = false
            }
        }
    }

    val name = profile?.fullName?.ifBlank { "Berry Member" } ?: "Berry Member"
    val handle = profile?.username.orEmpty()
    val statusText = if (profile != null) {
        formatLastSeen(profile.online, profile.showOnlineStatus, profile.lastSeen)
    } else {
        "Offline"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("user_profile_screen")
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Cover Banner + Overlapping Avatar
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .background(Brush.linearGradient(listOf(berry.heroStart, berry.heroEnd)))
                    .statusBarsPadding(),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = berry.neonCyan.copy(alpha = 0.16f),
                        radius = size.minDimension * 0.65f,
                        center = Offset(size.width * 0.85f, size.height * 0.25f),
                    )
                    drawCircle(
                        color = berry.neonGlow.copy(alpha = 0.2f),
                        radius = size.minDimension * 0.5f,
                        center = Offset(size.width * 0.15f, size.height * 0.9f),
                    )
                }
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .testTag("profile_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = Color.White)
                }
                IconButton(
                    onClick = if (isSelf) onOpenSettings else onOpenUserMenu,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .testTag("profile_top_action_button"),
                ) {
                    Icon(
                        imageVector = if (isSelf) Icons.Rounded.Settings else Icons.Rounded.MoreVert,
                        contentDescription = if (isSelf) stringResource(R.string.cd_settings) else stringResource(R.string.cd_more_options),
                        tint = Color.White,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 54.dp),
                contentAlignment = Alignment.BottomEnd,
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(CircleShape)
                        .background(colors.background)
                        .padding(4.dp),
                ) {
                    BerryAvatar(
                        photoData = profile?.photoData,
                        displayName = name,
                        size = 108.dp,
                        showOnline = profile?.online == true && profile.showOnlineStatus,
                        borderColor = colors.background,
                    )
                }
                if (encodingPhoto && !showEditSheet) {
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                    }
                }
                if (isSelf) {
                    IconButton(
                        onClick = {
                            quickPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier.testTag("profile_change_photo_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colors.primary)
                                .border(2.5.dp, colors.background, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = stringResource(R.string.cd_edit_photo),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(64.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
            )
            if (handle.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = colors.primaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            clipboard.setText(AnnotatedString("@$handle"))
                            onToast("Copied @$handle")
                        }
                        .testTag("profile_copy_username"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "@$handle",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.primary,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy),
                            tint = colors.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = if (profile?.online == true && profile.showOnlineStatus) berry.onlineDot else colors.onSurfaceVariant,
            )
            if (!profile?.bio.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = profile?.bio.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Primary Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (isSelf) {
                    Button(
                        onClick = {
                            editPhotoData = profile?.photoData
                            editPhotoChanged = false
                            showEditSheet = true
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("profile_edit_button"),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Edit Profile")
                    }
                    OutlinedButton(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("profile_settings_button"),
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Settings")
                    }
                } else {
                    Button(
                        onClick = onMessageUser,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("profile_message_button"),
                    ) {
                        Icon(Icons.Rounded.ChatBubble, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Message")
                    }
                    OutlinedButton(
                        onClick = { onToggleBlock(!isBlocked) },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, if (isBlocked) berry.onlineDot else colors.error),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (isBlocked) berry.onlineDot else colors.error,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("profile_block_button"),
                    ) {
                        Icon(
                            imageVector = if (isBlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isBlocked) "Unblock" else "Block")
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Public Info Card
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "About",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ProfileDetailRow(Icons.Rounded.AlternateEmail, "Username", if (handle.isNotEmpty()) "@$handle" else "—")
                    HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
                    ProfileDetailRow(Icons.Rounded.Info, "Bio", profile?.bio?.ifBlank { "No bio added yet." } ?: "No bio added yet.")
                    HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
                    ProfileDetailRow(Icons.Rounded.Schedule, "Status", statusText)
                }
            }

            if (isSelf && privateUser != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    color = colors.surface,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Private Info (Only visible to you)",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        ProfileDetailRow(Icons.Rounded.Email, "Email", privateUser.email.ifBlank { "—" })
                        HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
                        ProfileDetailRow(Icons.Rounded.Phone, "Phone", privateUser.phone?.ifBlank { "Not added" } ?: "Not added")
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }

    if (showEditSheet && isSelf && profile != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var editName by remember(profile.fullName) { mutableStateOf(profile.fullName) }
        var editUsername by remember(profile.username) { mutableStateOf(profile.username) }
        var editBio by remember(profile.bio) { mutableStateOf(profile.bio) }
        var editPhone by remember(privateUser?.phone) { mutableStateOf(privateUser?.phone.orEmpty()) }
        var usernameAvailable by remember { mutableStateOf<Boolean?>(true) }
        var checkingHandle by remember { mutableStateOf(false) }

        LaunchedEffect(editUsername) {
            val clean = normalizeUsername(editUsername)
            if (clean == profile.username) {
                usernameAvailable = true
                checkingHandle = false
                return@LaunchedEffect
            }
            if (!isValidUsernameFormat(clean)) {
                usernameAvailable = false
                checkingHandle = false
                return@LaunchedEffect
            }
            checkingHandle = true
            delay(320)
            usernameAvailable = runCatching { onCheckUsername(clean) }.getOrDefault(false)
            checkingHandle = false
        }

        ModalBottomSheet(
            onDismissRequest = { showEditSheet = false },
            sheetState = sheetState,
            containerColor = colors.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Edit Profile", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                Spacer(modifier = Modifier.height(14.dp))
                Box(contentAlignment = Alignment.BottomEnd) {
                    BerryAvatar(photoData = editPhotoData, displayName = editName.ifBlank { "B" }, size = 80.dp)
                    IconButton(
                        onClick = {
                            quickPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(colors.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = stringResource(R.string.cd_edit_photo), tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = editName,
                    onValueChange = { if (it.length <= 60) editName = it },
                    label = { Text("Full Name") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_name"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = editUsername,
                    onValueChange = { raw ->
                        val cleaned = raw.lowercase().filter { it.isLetterOrDigit() || it == '.' || it == '_' }
                        if (cleaned.length <= 24) editUsername = cleaned
                    },
                    label = { Text("Username") },
                    leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null) },
                    trailingIcon = {
                        when {
                            checkingHandle -> CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            usernameAvailable == true -> Icon(Icons.Rounded.CheckCircle, contentDescription = "Available", tint = berry.onlineDot)
                            usernameAvailable == false -> Icon(Icons.Rounded.ErrorOutline, contentDescription = "Unavailable", tint = colors.error)
                        }
                    },
                    isError = usernameAvailable == false,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_username"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = editBio,
                    onValueChange = { if (it.length <= 160) editBio = it },
                    label = { Text("Bio") },
                    leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_bio"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = editPhone,
                    onValueChange = { if (it.length <= 24) editPhone = it },
                    label = { Text("Phone (Optional)") },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_phone"),
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = {
                        onSaveProfile(
                            editName.trim(),
                            normalizeUsername(editUsername),
                            editBio.trim(),
                            editPhone.trim(),
                            editPhotoChanged,
                            editPhotoData,
                        ) { showEditSheet = false }
                    },
                    enabled = !isBusy && !encodingPhoto && !checkingHandle &&
                        editName.isNotBlank() && isValidUsernameFormat(editUsername) && usernameAvailable == true,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("edit_profile_save_button"),
                ) {
                    if (isBusy) CircularProgressIndicator(color = colors.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    else Text("Save Changes")
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ProfileDetailRow(icon: ImageVector, label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
        }
    }
}
