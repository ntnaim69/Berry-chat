package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.MediaCodecHelper
import com.example.data.VoicePlayerHelper
import com.example.data.VoiceRecorderHelper
import com.example.model.ChatMessage
import com.example.model.EncodedMedia
import com.example.model.GroupChat
import com.example.model.LoadState
import com.example.model.MessageType
import com.example.model.PublicProfile
import com.example.model.chatThemeById
import com.example.ui.components.BerryAvatar
import com.example.ui.components.ChatCustomizeSheet
import com.example.ui.components.ChatWallpaperBackground
import com.example.ui.components.EmojiPickerPanel
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.GroupInfoSheet
import com.example.ui.components.GroupMediaSheet
import com.example.ui.components.MessageActionsSheet
import com.example.ui.components.MessageBubbleRow
import com.example.ui.components.NicknameParticipant
import com.example.ui.components.OfflineBanner
import com.example.ui.components.dayBucketKey
import com.example.ui.components.formatDayHeader
import com.example.ui.components.formatDurationSec
import com.example.ui.theme.BerryTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun GroupChatScreen(
    myUid: String,
    myProfile: PublicProfile,
    group: GroupChat,
    messagesState: LoadState<List<ChatMessage>>,
    profileCache: Map<String, PublicProfile>,
    addCandidates: List<PublicProfile>,
    isOnline: Boolean,
    isUploadingVideo: Boolean,
    loadingVideoId: String?,
    onBack: () -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onSendText: (String, ChatMessage?, String?) -> Unit,
    onSendMedia: (String, EncodedMedia, String, Int?, ChatMessage?, String?) -> Unit,
    onSendVideoUri: (Uri, String, ChatMessage?, String?) -> Unit,
    onPlayVideo: (ChatMessage) -> Unit,
    onEditMessage: (ChatMessage, String, Boolean) -> Unit,
    onUnsendMessage: (ChatMessage, Boolean) -> Unit,
    onToggleReaction: (ChatMessage, String) -> Unit,
    onMarkRead: () -> Unit,
    onRename: (String) -> Unit,
    onUpdateDescription: (String) -> Unit = {},
    onChangePhoto: (String?) -> Unit,
    onAddMembers: (List<String>) -> Unit,
    onRemoveMember: (String) -> Unit,
    onToggleAdmin: (String, Boolean) -> Unit = { _, _ -> },
    onLeaveGroup: () -> Unit,
    onSaveCustomization: (String, String, String?, Boolean, Map<String, String>) -> Unit,
    onRetryPending: () -> Unit = {},
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val berry = BerryTheme.colors
    val listState = rememberLazyListState()
    val theme = remember(group.themeId) { chatThemeById(group.themeId) }

    val recorder = remember { VoiceRecorderHelper(context) }
    val player = remember { VoicePlayerHelper(context) }
    val playingMsgId by player.playingMessageId.collectAsStateWithLifecycle()

    var draft by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var editingTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showAttachTray by remember { mutableStateOf(false) }
    var showEmojiPanel by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showMediaSheet by remember { mutableStateOf(false) }
    var showCustomizeSheet by remember { mutableStateOf(false) }
    var previewImageBase64 by remember { mutableStateOf<String?>(null) }
    var pendingSaveFile by remember { mutableStateOf<ChatMessage?>(null) }
    var isEncoding by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        onDispose {
            recorder.cancel()
            player.stop()
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordSeconds = 0
            while (isRecording && recordSeconds < MediaCodecHelper.MAX_VOICE_SECONDS) {
                delay(1000L)
                recordSeconds++
            }
            if (isRecording) {
                isRecording = false
                recorder.stopAndEncode().onSuccess { (media, sec) ->
                    val r = replyTarget
                    val rName = r?.let { resolveGroupSenderName(it, myUid, group, profileCache) }
                    onSendMedia(MessageType.VOICE, media, "", sec, r, rName)
                    replyTarget = null
                }.onFailure { onToast(it.message ?: "Voice note failed.") }
            }
        }
    }

    val messages = (messagesState as? LoadState.Success)?.data.orEmpty()

    val showScrollToBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible < total - 2
        }
    }

    val unreadForMe = group.unreadCountFor(myUid)
    LaunchedEffect(group.id, messages.lastOrNull()?.id, messages.size, unreadForMe) {
        if (unreadForMe > 0L) {
            onMarkRead()
        }
        if (messages.isNotEmpty() && !showScrollToBottom) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        showAttachTray = false
        scope.launch {
            isEncoding = true
            MediaCodecHelper.encodeImageUri(
                context = context,
                uri = uri,
                maxDimension = 1080,
                maxBase64Chars = MediaCodecHelper.MAX_CHAT_IMAGE_BASE64_CHARS,
            ).onSuccess { encoded ->
                val r = replyTarget
                val rName = r?.let { resolveGroupSenderName(it, myUid, group, profileCache) }
                onSendMedia(MessageType.IMAGE, encoded, draft.trim(), null, r, rName)
                draft = ""
                replyTarget = null
            }.onFailure { onToast(it.message ?: "Could not load photo.") }
            isEncoding = false
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        showAttachTray = false
        val r = replyTarget
        val rName = r?.let { resolveGroupSenderName(it, myUid, group, profileCache) }
        onSendVideoUri(uri, draft.trim(), r, rName)
        draft = ""
        replyTarget = null
    }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        showAttachTray = false
        scope.launch {
            isEncoding = true
            MediaCodecHelper.encodeFileUri(context, uri).onSuccess { encoded ->
                val r = replyTarget
                val rName = r?.let { resolveGroupSenderName(it, myUid, group, profileCache) }
                onSendMedia(MessageType.FILE, encoded, "", null, r, rName)
                replyTarget = null
            }.onFailure { onToast(it.message ?: "Could not attach file.") }
            isEncoding = false
        }
    }

    val saveFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        val msg = pendingSaveFile
        pendingSaveFile = null
        if (uri != null && msg?.mediaData != null) {
            scope.launch {
                MediaCodecHelper.writeBase64ToUri(context, msg.mediaData, uri)
                    .onSuccess { onToast("File saved") }
                    .onFailure { onToast(it.message ?: "Could not save file.") }
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            recorder.start()
                .onSuccess { isRecording = true }
                .onFailure { onToast("Could not start voice recording.") }
        } else {
            onToast("Microphone permission is required for voice notes.")
        }
    }

    fun startOrStopRecording() {
        if (isRecording) {
            isRecording = false
            scope.launch {
                recorder.stopAndEncode().onSuccess { (media, sec) ->
                    val r = replyTarget
                    val rName = r?.let { resolveGroupSenderName(it, myUid, group, profileCache) }
                    onSendMedia(MessageType.VOICE, media, "", sec, r, rName)
                    replyTarget = null
                }.onFailure { onToast(it.message ?: "Voice note failed.") }
            }
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                recorder.start()
                    .onSuccess { isRecording = true }
                    .onFailure { onToast("Could not start voice recording.") }
            } else {
                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .imePadding()
            .testTag("group_chat_screen"),
    ) {
        // Top Bar
        Surface(color = colors.surface, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("group_chat_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = colors.onSurface,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showInfoSheet = true }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!group.photoData.isNullOrBlank()) {
                        BerryAvatar(photoData = group.photoData, displayName = group.name, size = 40.dp)
                    } else {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(theme.startColor, theme.endColor))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = group.name.ifBlank { "Group" },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${group.memberUids.size} members • Tap for info",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(
                    onClick = { showCustomizeSheet = true },
                    modifier = Modifier.testTag("group_customize_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = stringResource(R.string.cd_customize_chat),
                        tint = theme.accentColor,
                    )
                }
                IconButton(
                    onClick = { showInfoSheet = true },
                    modifier = Modifier.testTag("group_info_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = stringResource(R.string.cd_group_info),
                        tint = theme.accentColor,
                    )
                }
            }
        }

        OfflineBanner(visible = !isOnline)

        // Messages
        ChatWallpaperBackground(
            wallpaperId = group.wallpaperId,
            wallpaperData = group.wallpaperData,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when (messagesState) {
                is LoadState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = theme.accentColor)
                    }
                }
                is LoadState.Error -> {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = messagesState.message,
                            color = colors.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                is LoadState.Success -> {
                    if (messages.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Surface(
                                color = colors.surface.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(18.dp),
                            ) {
                                Text(
                                    text = "Say hello to ${group.name}!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 10.dp),
                        ) {
                            itemsIndexed(messages, key = { _, m -> m.id }) { index, msg ->
                                val prevBucket = messages.getOrNull(index - 1)?.let { dayBucketKey(it.createdAt) }
                                val currBucket = dayBucketKey(msg.createdAt)
                                if (prevBucket != currBucket) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Surface(
                                            color = colors.surface.copy(alpha = 0.82f),
                                            shape = RoundedCornerShape(50),
                                        ) {
                                            Text(
                                                text = formatDayHeader(msg.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }
                                val isMine = msg.senderUid == myUid
                                val senderLabel = if (isMine) null else resolveGroupSenderName(msg, myUid, group, profileCache)
                                MessageBubbleRow(
                                    message = msg,
                                    isMine = isMine,
                                    partnerUid = "",
                                    partnerProfile = profileCache[msg.senderUid],
                                    isPlayingVoice = playingMsgId == msg.id,
                                    onLongPress = { selectedMessage = msg },
                                    onImageClick = { previewImageBase64 = it },
                                    onVoiceToggle = {
                                        val data = msg.mediaData
                                        if (!data.isNullOrBlank()) {
                                            player.togglePlay(msg.id, data, onToast)
                                        }
                                    },
                                    onFileSave = {
                                        pendingSaveFile = msg
                                        saveFileLauncher.launch(msg.fileName ?: "attachment")
                                    },
                                    onReactionClick = { emoji -> onToggleReaction(msg, emoji) },
                                    senderName = senderLabel,
                                    outgoingStart = theme.startColor,
                                    outgoingEnd = theme.endColor,
                                    isLoadingVideo = loadingVideoId == msg.id,
                                    onVideoClick = { onPlayVideo(msg) },
                                    onPendingClick = onRetryPending,
                                )
                            }
                        }
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = showScrollToBottom && messages.isNotEmpty(),
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = if (isEncoding || isUploadingVideo) 56.dp else 14.dp),
            ) {
                Surface(
                    onClick = {
                        scope.launch {
                            listState.animateScrollToItem(messages.lastIndex.coerceAtLeast(0))
                        }
                    },
                    shape = CircleShape,
                    color = colors.surface.copy(alpha = 0.94f),
                    shadowElevation = 6.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("group_scroll_to_bottom"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Jump to latest message",
                            tint = theme.accentColor,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }

            if (isEncoding || isUploadingVideo) {
                Surface(
                    color = colors.surface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(50),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = theme.accentColor)
                        Text(
                            text = if (isUploadingVideo) "Sending video…" else "Preparing attachment…",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurface,
                        )
                    }
                }
            }
        }

        // Reply / Edit Strip
        val activeReply = replyTarget
        val activeEdit = editingTarget
        if (activeReply != null || activeEdit != null) {
            Surface(color = colors.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(30.dp)
                            .clip(RoundedCornerShape(50))
                            .background(theme.accentColor),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeEdit != null) "Editing message"
                            else "Replying to ${resolveGroupSenderName(activeReply!!, myUid, group, profileCache)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = theme.accentColor,
                        )
                        Text(
                            text = (activeEdit?.text ?: activeReply?.text).orEmpty().ifBlank { "Media" },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = {
                        replyTarget = null
                        editingTarget = null
                        if (activeEdit != null) draft = ""
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                    }
                }
            }
        }

        // Composer
        Surface(color = colors.surface, shadowElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.navigationBarsPadding()) {
                if (isRecording) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val pulseTransition = rememberInfiniteTransition(label = "groupRecPulse")
                        val pulseAlpha by pulseTransition.animateFloat(
                            initialValue = 1f,
                            targetValue = 0.25f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 600),
                                repeatMode = RepeatMode.Reverse,
                            ),
                            label = "groupRecDotAlpha",
                        )
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .alpha(pulseAlpha)
                                .clip(CircleShape)
                                .background(colors.error),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Recording voice… ${formatDurationSec(recordSeconds)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.error,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            isRecording = false
                            recorder.cancel()
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                        }
                        IconButton(onClick = { startOrStopRecording() }) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Send voice note", tint = theme.accentColor)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        IconButton(
                            onClick = {
                                showAttachTray = !showAttachTray
                                if (showAttachTray) showEmojiPanel = false
                            },
                            modifier = Modifier.testTag("group_attach_button"),
                        ) {
                            Icon(
                                imageVector = if (showAttachTray) Icons.Rounded.Close else Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_attachments),
                                tint = theme.accentColor,
                            )
                        }
                        Surface(
                            color = berry.searchBarBg,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp, max = 120.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 14.dp, end = 4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 10.dp),
                                ) {
                                    if (draft.isEmpty()) {
                                        Text(
                                            text = "Message ${group.name}…",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    BasicTextField(
                                        value = draft,
                                        onValueChange = { if (it.length <= 2000) draft = it },
                                        textStyle = TextStyle(
                                            color = colors.onSurface,
                                            fontSize = 15.sp,
                                            lineHeight = 20.sp,
                                        ),
                                        cursorBrush = SolidColor(theme.accentColor),
                                        maxLines = 4,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("group_message_input"),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        showEmojiPanel = !showEmojiPanel
                                        if (showEmojiPanel) showAttachTray = false
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mood,
                                        contentDescription = stringResource(R.string.cd_emoji),
                                        tint = colors.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        val hasText = draft.trim().isNotEmpty()
                        IconButton(
                            onClick = {
                                if (hasText) {
                                    val clean = draft.trim()
                                    val edit = editingTarget
                                    if (edit != null) {
                                        val isLatest = messages.lastOrNull()?.id == edit.id
                                        onEditMessage(edit, clean, isLatest)
                                        editingTarget = null
                                        draft = ""
                                    } else {
                                        val r = replyTarget
                                        val rName = r?.let { resolveGroupSenderName(it, myUid, group, profileCache) }
                                        onSendText(clean, r, rName)
                                        draft = ""
                                        replyTarget = null
                                    }
                                } else {
                                    startOrStopRecording()
                                }
                            },
                            modifier = Modifier.testTag("group_send_button"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (hasText) theme.accentColor else colors.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (hasText) Icons.AutoMirrored.Rounded.Send else Icons.Rounded.Mic,
                                    contentDescription = if (hasText) stringResource(R.string.cd_send) else stringResource(R.string.cd_record_voice),
                                    tint = if (hasText) Color.White else theme.accentColor,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                    if (draft.length > 1700) {
                        Text(
                            text = "${draft.length} / 2000",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = if (draft.length >= 1950) colors.error else colors.onSurfaceVariant,
                            modifier = Modifier
                                .align(Alignment.End)
                                .padding(end = 18.dp, bottom = 4.dp),
                        )
                    }
                }

                AnimatedVisibility(visible = showAttachTray) {
                    Column {
                        HorizontalDivider(color = colors.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            GroupAttachmentTile(Icons.Rounded.Image, "Gallery", Color(0xFF0EA5E9)) {
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                            GroupAttachmentTile(Icons.Rounded.Videocam, "Video", Color(0xFF8B5CF6)) {
                                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            }
                            GroupAttachmentTile(Icons.Rounded.Mic, "Voice", Color(0xFF10B981)) {
                                showAttachTray = false
                                startOrStopRecording()
                            }
                            GroupAttachmentTile(Icons.Rounded.AttachFile, "File", Color(0xFFF59E0B)) {
                                filePicker.launch(arrayOf("*/*"))
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = showEmojiPanel) {
                    EmojiPickerPanel(onEmojiSelected = { emoji -> draft += emoji })
                }
            }
        }
    }

    selectedMessage?.let { msg ->
        MessageActionsSheet(
            message = msg,
            isMine = msg.senderUid == myUid,
            onDismiss = { selectedMessage = null },
            onReact = { emoji -> onToggleReaction(msg, emoji) },
            onReply = {
                editingTarget = null
                replyTarget = msg
            },
            onForward = { onToast("Forwarding is available in 1-to-1 chats.") },
            onCopy = {
                clipboard.setText(AnnotatedString(msg.text))
                onToast("Copied")
            },
            onEdit = {
                replyTarget = null
                editingTarget = msg
                draft = msg.text
            },
            onUnsend = {
                val isLatest = messages.lastOrNull()?.id == msg.id
                onUnsendMessage(msg, isLatest)
            },
        )
    }

    previewImageBase64?.let { b64 ->
        FullScreenImageDialog(base64 = b64, onDismiss = { previewImageBase64 = null })
    }

    if (showCustomizeSheet) {
        val participants = remember(group.memberUids, profileCache, myProfile) {
            group.memberUids.map { uid ->
                val p = if (uid == myUid) myProfile else profileCache[uid]
                NicknameParticipant(
                    uid = uid,
                    realName = p?.fullName?.takeIf { it.isNotBlank() } ?: "Member",
                    photoData = p?.photoData,
                )
            }
        }
        ChatCustomizeSheet(
            currentThemeId = group.themeId,
            currentWallpaperId = group.wallpaperId,
            currentWallpaperData = group.wallpaperData,
            currentNicknames = group.nicknames,
            participants = participants,
            onSave = onSaveCustomization,
            onDismiss = { showCustomizeSheet = false },
        )
    }

    if (showInfoSheet) {
        GroupInfoSheet(
            group = group,
            myUid = myUid,
            myProfile = myProfile,
            profileCache = profileCache,
            addCandidates = addCandidates,
            onRename = onRename,
            onUpdateDescription = onUpdateDescription,
            onChangePhoto = onChangePhoto,
            onAddMembers = onAddMembers,
            onRemoveMember = onRemoveMember,
            onToggleAdmin = onToggleAdmin,
            onOpenMedia = { showMediaSheet = true },
            onLeaveGroup = onLeaveGroup,
            onOpenCustomize = { showCustomizeSheet = true },
            onOpenUserProfile = onOpenUserProfile,
            onDismiss = { showInfoSheet = false },
        )
    }

    if (showMediaSheet) {
        val currentMsgs = (messagesState as? LoadState.Success)?.data.orEmpty()
        GroupMediaSheet(
            groupName = group.name,
            messages = currentMsgs,
            onOpenVideo = { msg ->
                showMediaSheet = false
                onPlayVideo(msg)
            },
            onOpenImage = { msg ->
                showMediaSheet = false
                previewImageBase64 = msg.mediaData
            },
            onDismiss = { showMediaSheet = false },
        )
    }
}

private fun resolveGroupSenderName(
    message: ChatMessage,
    myUid: String,
    group: GroupChat,
    profileCache: Map<String, PublicProfile>,
): String {
    if (message.senderUid == myUid) return "You"
    val fallback = profileCache[message.senderUid]?.fullName?.takeIf { it.isNotBlank() }
        ?: message.senderName?.takeIf { it.isNotBlank() }
        ?: "Member"
    return group.displayNameFor(message.senderUid, fallback)
}

@Composable
private fun GroupAttachmentTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
