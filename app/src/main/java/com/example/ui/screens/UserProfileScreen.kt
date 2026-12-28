package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Wallpaper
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MediaCodecHelper
import com.example.model.FriendRelation
import com.example.model.PrivateUser
import com.example.model.ProfileVisibility
import com.example.model.PublicProfile
import com.example.model.isValidUsernameFormat
import com.example.model.normalizeUsername
import com.example.ui.components.BerryAvatar
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.ProfileCoverBanner
import com.example.ui.components.ProfileCoverSheet
import com.example.ui.components.ReportUserDialog
import com.example.ui.components.formatLastSeen
import com.example.ui.theme.BerryMessengerEnd
import com.example.ui.theme.BerryMessengerStart
import com.example.ui.theme.BerryTheme
import com.example.ui.theme.EmeraldOnline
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
    chatCount: Int = 0,
    activeCount: Int = 0,
    blockedCount: Int = 0,
    friendCount: Int = 0,
    friendRelation: FriendRelation = FriendRelation.NONE,
    startInEdit: Boolean = false,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onMessageUser: () -> Unit,
    onFriendAction: () -> Unit = {},
    onAudioCall: () -> Unit = {},
    onVideoCall: () -> Unit = {},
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
    onSaveCoverBackground: (
        preset: String,
        coverData: String?,
        offsetX: Float,
        offsetY: Float,
        scale: Float,
        onDone: () -> Unit,
    ) -> Unit = { _, _, _, _, _, _ -> },
    onReportUser: (reason: String, details: String) -> Unit = { _, _ -> },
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
    var showCoverSheet by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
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

    val name = profile?.fullName?.ifBlank { "My Chat Member" } ?: "My Chat Member"
    val handle = profile?.username.orEmpty()
    val statusText = if (profile != null) {
        formatLastSeen(profile.online, profile.showOnlineStatus, profile.lastSeen, profile.showLastSeen)
    } else {
        "Offline"
    }
    val canViewFullProfile = isSelf || profile == null || when (profile.profileVisibility) {
        ProfileVisibility.NOBODY -> false
        ProfileVisibility.FRIENDS -> friendRelation == FriendRelation.FRIENDS
        else -> true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("user_profile_screen")
            .background(colors.surface)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Customizable Cover Banner + Liquid Glass controls + Left-Aligned Overlapping Avatar
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
            ) {
                ProfileCoverBanner(
                    coverPreset = profile?.coverPreset,
                    coverData = profile?.coverData,
                    offsetX = profile?.coverOffsetX ?: 0f,
                    offsetY = profile?.coverOffsetY ?: 0f,
                    scale = profile?.coverScale ?: 1f,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.42f),
                                0.40f to Color.Transparent,
                                0.80f to Color.Transparent,
                                1.0f to colors.surface.copy(alpha = 0.65f),
                            ),
                        ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidGlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.cd_back),
                        iconSize = 26.dp,
                        onClick = onBack,
                        modifier = Modifier.testTag("profile_back_button"),
                    )
                    LiquidGlassIconButton(
                        icon = if (isSelf) Icons.Rounded.Settings else Icons.Rounded.MoreVert,
                        contentDescription = if (isSelf) stringResource(R.string.cd_settings) else stringResource(R.string.cd_more_options),
                        iconSize = 21.dp,
                        onClick = if (isSelf) onOpenSettings else onOpenUserMenu,
                        modifier = Modifier.testTag("profile_top_action_button"),
                    )
                }

                if (isSelf) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(50),
                        tintColor = Color(0xFF0A1A3A),
                        tintAlpha = 0.62f,
                        borderAlpha = 0.50f,
                        elevation = 8.dp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 14.dp)
                            .clickable { showCoverSheet = true }
                            .testTag("profile_edit_cover_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Wallpaper,
                                contentDescription = stringResource(R.string.cd_edit_cover),
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Background",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            // Left-aligned overlapping avatar matching mockup
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 18.dp)
                    .offset(y = 48.dp),
                contentAlignment = Alignment.BottomEnd,
            ) {
                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .clip(CircleShape)
                        .background(colors.surface)
                        .padding(4.dp),
                ) {
                    BerryAvatar(
                        photoData = profile?.photoData,
                        displayName = name,
                        size = 104.dp,
                        showOnline = !isSelf && profile?.online == true && profile.showOnlineStatus,
                        borderColor = colors.surface,
                    )
                }
                if (encodingPhoto && !showEditSheet) {
                    Box(
                        modifier = Modifier
                            .size(112.dp)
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
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(EmeraldOnline)
                                .border(2.5.dp, colors.surface, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = stringResource(R.string.cd_edit_photo),
                                tint = Color.White,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(54.dp))

        // Left-aligned profile details & actions matching mockup
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = colors.onSurface,
            )
            if (handle.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            clipboard.setText(AnnotatedString("@$handle"))
                            onToast("Copied @$handle")
                        }
                        .padding(vertical = 2.dp)
                        .testTag("profile_copy_username"),
                ) {
                    Text(
                        text = "@$handle",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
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
            if (canViewFullProfile && !profile?.bio.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = profile?.bio.orEmpty(),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = colors.onSurface,
                )
            } else if (!canViewFullProfile) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (profile?.profileVisibility == ProfileVisibility.FRIENDS) {
                        "This profile is visible to friends only."
                    } else {
                        "This profile is private."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Clean 3-column real stats card
            Surface(
                color = colors.surfaceContainerLow,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.outlineVariant.copy(alpha = 0.8f), RoundedCornerShape(20.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    if (isSelf) {
                        ProfileStatColumn(value = chatCount.toString(), label = "Chats")
                        ProfileStatColumn(value = activeCount.toString(), label = "Active")
                        ProfileStatColumn(value = friendCount.toString(), label = "Friends")
                    } else {
                        ProfileStatColumn(
                            value = if (profile?.online == true && profile.showOnlineStatus) "Online" else "Offline",
                            label = "Status",
                        )
                        ProfileStatColumn(
                            value = if (profile?.discoverable == true) "Public" else "Hidden",
                            label = "Directory",
                        )
                        ProfileStatColumn(value = "1:1", label = "Private")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Primary full-width royal-blue gradient pill button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(BerryMessengerStart, BerryMessengerEnd)))
                    .clickable {
                        if (isSelf) {
                            editPhotoData = profile?.photoData
                            editPhotoChanged = false
                            showEditSheet = true
                        } else {
                            onMessageUser()
                        }
                    }
                    .testTag(if (isSelf) "profile_edit_button" else "profile_message_button"),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isSelf) Icons.Rounded.Edit else Icons.Rounded.ChatBubble,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isSelf) "Edit Profile" else "Send Message",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                }
            }

            if (!isSelf) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val (friendIcon, friendLabel) = when (friendRelation) {
                        FriendRelation.NONE -> Icons.Rounded.PersonAdd to "Add Friend"
                        FriendRelation.INCOMING -> Icons.Rounded.Check to "Accept"
                        FriendRelation.OUTGOING -> Icons.Rounded.HourglassTop to "Requested"
                        FriendRelation.FRIENDS -> Icons.Rounded.CheckCircle to "Friends"
                    }
                    OutlinedButton(
                        onClick = onFriendAction,
                        enabled = !isBlocked,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("profile_friend_action_button"),
                    ) {
                        Icon(friendIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(friendLabel, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onAudioCall,
                        enabled = !isBlocked,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(0.85f)
                            .height(48.dp)
                            .testTag("profile_audio_call_button"),
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = stringResource(R.string.cd_audio_call), modifier = Modifier.size(18.dp))
                    }
                    OutlinedButton(
                        onClick = onVideoCall,
                        enabled = !isBlocked,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(0.85f)
                            .height(48.dp)
                            .testTag("profile_video_call_button"),
                    ) {
                        Icon(Icons.Rounded.Videocam, contentDescription = stringResource(R.string.cd_video_call), modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Grouped modern menu card
            if (isSelf) {
                Surface(
                    color = colors.surfaceContainerLow,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colors.outlineVariant.copy(alpha = 0.8f), RoundedCornerShape(20.dp)),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        ProfileMenuRow(Icons.Rounded.Wallpaper, "Change Cover Background", onClick = { showCoverSheet = true }, tag = "profile_cover_menu_row")
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
                        ProfileMenuRow(Icons.Rounded.Settings, "Account Settings", onClick = onOpenSettings, tag = "profile_settings_button")
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
                        ProfileMenuRow(Icons.Rounded.Lock, "Privacy Settings", onClick = onOpenSettings)
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
                        ProfileMenuRow(Icons.Rounded.Notifications, "Notification Settings", onClick = onOpenSettings)
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
                        ProfileMenuRow(Icons.Rounded.Block, "Blocked Users", onClick = onOpenSettings)
                    }
                }

                if (privateUser != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = colors.surfaceContainerLow,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Private Info",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            ProfileDetailRow(Icons.Rounded.Email, "Gmail", privateUser.email.ifBlank { "—" })
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
                            ProfileDetailRow(Icons.Rounded.Phone, "Phone", privateUser.phone?.ifBlank { "Not added" } ?: "Not added")
                        }
                    }
                }
            } else {
                ProfileMenuRow(
                    icon = if (isBlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                    title = if (isBlocked) "Unblock User" else "Block User",
                    tint = if (isBlocked) berry.onlineDot else colors.error,
                    onClick = { onToggleBlock(!isBlocked) },
                    tag = "profile_block_button",
                )
                ProfileMenuRow(
                    icon = Icons.Rounded.Flag,
                    title = "Report User",
                    tint = colors.error,
                    onClick = { showReportDialog = true },
                    tag = "profile_report_button",
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (canViewFullProfile) {
                    Surface(
                        color = colors.surfaceContainerLow,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            ProfileDetailRow(Icons.Rounded.AlternateEmail, "Username", if (handle.isNotEmpty()) "@$handle" else "—")
                            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
                            ProfileDetailRow(Icons.Rounded.Info, "Status", statusText)
                        }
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
                    shape = RoundedCornerShape(16.dp),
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
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_username"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = editBio,
                    onValueChange = { if (it.length <= 160) editBio = it },
                    label = { Text("Bio") },
                    leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                    maxLines = 3,
                    shape = RoundedCornerShape(16.dp),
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
                    shape = RoundedCornerShape(16.dp),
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
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("edit_profile_save_button"),
                ) {
                    if (isBusy) CircularProgressIndicator(color = colors.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    else Text("Save Changes")
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showCoverSheet && isSelf && profile != null) {
        ProfileCoverSheet(
            currentPreset = profile.coverPreset,
            currentCoverData = profile.coverData,
            currentOffsetX = profile.coverOffsetX,
            currentOffsetY = profile.coverOffsetY,
            currentScale = profile.coverScale,
            isBusy = isBusy,
            onSave = onSaveCoverBackground,
            onError = onToast,
            onDismiss = { showCoverSheet = false },
        )
    }

    if (showReportDialog && !isSelf) {
        ReportUserDialog(
            targetName = name,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details ->
                showReportDialog = false
                onReportUser(reason, details)
            },
        )
    }
}

@Composable
private fun ProfileStatColumn(value: String, label: String) {
    val colors = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum",
            ),
            color = colors.onSurface,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    tag: String? = null,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 4.dp)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = tint,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ProfileDetailRow(icon: ImageVector, label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(19.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
        }
    }
}
