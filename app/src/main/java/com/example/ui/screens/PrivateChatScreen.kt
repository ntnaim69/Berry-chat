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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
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
import com.example.model.Conversation
import com.example.model.EncodedMedia
import com.example.model.LoadState
import com.example.model.MessageType
import com.example.model.PublicProfile
import com.example.model.chatThemeById
import com.example.ui.components.BerryAvatar
import com.example.ui.components.ChatCustomizeSheet
import com.example.ui.components.ChatWallpaperBackground
import com.example.ui.components.EmojiPickerPanel
import com.example.ui.components.ForwardMessageSheet
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.MessageActionsSheet
import com.example.ui.components.MessageBubbleRow
import com.example.ui.components.NicknameParticipant
import com.example.ui.components.OfflineBanner
import com.example.ui.components.TypingDotsBubble
import com.example.ui.components.dayBucketKey
import com.example.ui.components.formatDayHeader
import com.example.ui.components.formatDurationSec
import com.example.ui.components.formatLastSeen
import com.example.ui.theme.BerryTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PrivateChatScreen(
    myUid: String,
    myProfile: PublicProfile,
    partnerUid: String,
    partner: PublicProfile?,
    conversation: Conversation?,
    messagesState: LoadState<List<ChatMessage>>,
    forwardCandidates: List<PublicProfile>,
    isBlockedByMe: Boolean,
    isOnline: Boolean,
    isUploadingVideo: Boolean = false,
    loadingVideoId: String? = null,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onOpenPartnerProfile: () -> Unit,
    onOpenUserMenu: () -> Unit,
    onAudioCall: () -> Unit = {},
    onVideoCall: () -> Unit = {},
    onUnblockPartner: () -> Unit,
    onSendText: (text: String, replyTo: ChatMessage?) -> Unit,
    onSendMedia: (type: String, media: EncodedMedia, caption: String, voiceSec: Int?, replyTo: ChatMessage?) -> Unit,
    onSendVideoUri: (uri: Uri, caption: String, replyTo: ChatMessage?) -> Unit = { _, _, _ -> },
    onPlayVideo: (ChatMessage) -> Unit = {},
    onSaveCustomization: (
        themeId: String,
        wallpaperId: String,
        wallpaperData: String?,
        clearWallpaperData: Boolean,
        nicknames: Map<String, String>,
    ) -> Unit = { _, _, _, _, _ -> },
    onEditMessage: (message: ChatMessage, newText: String, isLatest: Boolean) -> Unit,
    onUnsendMessage: (message: ChatMessage, isLatest: Boolean) -> Unit,
    onToggleReaction: (message: ChatMessage, emoji: String) -> Unit,
    onForwardMessage: (targetUid: String, message: ChatMessage, onDone: () -> Unit) -> Unit,
    onTypingChanged: (Boolean) -> Unit,
    onMarkRead: (List<ChatMessage>) -> Unit,
    onRetryPending: () -> Unit = {},
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (showBackButton) {
        BackHandler { onBack() }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val colors = MaterialTheme.colorScheme
    val berry = BerryTheme.colors
    val listState = rememberLazyListState()

    val recorder = remember { VoiceRecorderHelper(context.applicationContext) }
    val player = remember { VoicePlayerHelper(context.applicationContext) }
    val playingMessageId by player.playingMessageId.collectAsStateWithLifecycle()

    var draft by remember(partnerUid) { mutableStateOf("") }
    var showEmoji by remember { mutableStateOf(false) }
    var showAttachTray by remember { mutableStateOf(false) }
    var replyTarget by remember(partnerUid) { mutableStateOf<ChatMessage?>(null) }
    var editTarget by remember(partnerUid) { mutableStateOf<ChatMessage?>(null) }
    var menuMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var forwardMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var previewImageBase64 by remember { mutableStateOf<String?>(null) }
    var pendingSaveFile by remember { mutableStateOf<Pair<String, String>?>(null) } // base64 to name

    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var isEncoding by remember { mutableStateOf(false) }
    var showCustomizeSheet by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            recorder.cancel()
            player.stop()
            onTypingChanged(false)
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordSeconds = 0
            while (isRecording && recordSeconds < MediaCodecHelper.MAX_VOICE_SECONDS) {
                delay(1_000)
                recordSeconds++
            }
            if (isRecording) {
                isRecording = false
                recorder.stopAndEncode().onSuccess { (media, sec) ->
                    onSendMedia(MessageType.VOICE, media, "", sec, replyTarget)
                    replyTarget = null
                }.onFailure { onToast(it.message ?: "Voice recording failed.") }
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isEncoding = true
                MediaCodecHelper.encodeImageUri(
                    context = context,
                    uri = uri,
                    maxDimension = 1024,
                    maxBase64Chars = MediaCodecHelper.MAX_CHAT_IMAGE_BASE64_CHARS,
                ).onSuccess { media ->
                    onSendMedia(MessageType.IMAGE, media, draft.trim(), null, replyTarget)
                    draft = ""
                    replyTarget = null
                }.onFailure { onToast(it.message ?: "Could not prepare image.") }
                isEncoding = false
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onSendVideoUri(uri, draft.trim(), replyTarget)
            draft = ""
            replyTarget = null
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isEncoding = true
                MediaCodecHelper.encodeFileUri(context, uri)
                    .onSuccess { media ->
                        onSendMedia(MessageType.FILE, media, "", null, replyTarget)
                        replyTarget = null
                    }.onFailure { onToast(it.message ?: "Could not attach file.") }
                isEncoding = false
            }
        }
    }

    val saveFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        val pending = pendingSaveFile
        pendingSaveFile = null
        if (uri != null && pending != null) {
            scope.launch {
                MediaCodecHelper.writeBase64ToUri(context, pending.first, uri)
                    .onSuccess { onToast("Saved ${pending.second}") }
                    .onFailure { onToast(it.message ?: "Could not save file.") }
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            recorder.start()
                .onSuccess {
                    showEmoji = false
                    showAttachTray = false
                    isRecording = true
                }
                .onFailure { onToast(it.message ?: "Unable to start microphone.") }
        } else {
            onToast("Microphone permission is needed to record voice messages.")
        }
    }

    val messages = (messagesState as? LoadState.Success)?.data.orEmpty()
    val partnerTyping = conversation?.partnerTyping(myUid) == true
    val blockedByPartner = conversation?.blockedByUid(partnerUid) == true
    val blockedEither = isBlockedByMe || blockedByPartner || (conversation?.blockedByUid(myUid) == true)

    val unreadForMe = conversation?.unreadCountFor(myUid) ?: 0L
    LaunchedEffect(messages.lastOrNull()?.id, messages.size, partnerUid, unreadForMe) {
        if (messages.isNotEmpty()) {
            onMarkRead(messages)
        } else if (unreadForMe > 0L) {
            onMarkRead(emptyList())
        }
    }
    val showScrollToBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible < total - 2
        }
    }

    LaunchedEffect(messages.lastOrNull()?.id, messages.size, partnerTyping) {
        if (messages.isNotEmpty() && !showScrollToBottom) {
            val targetIdx = messages.lastIndex + (if (partnerTyping) 1 else 0)
            listState.animateScrollToItem(targetIdx.coerceAtLeast(0))
        }
    }

    val chatTheme = remember(conversation?.themeId) { chatThemeById(conversation?.themeId) }
    val rawPartnerName = partner?.fullName?.ifBlank { "My Chat Member" } ?: "My Chat Member"
    val partnerName = conversation?.displayNameFor(partnerUid, rawPartnerName) ?: rawPartnerName
    val subtitle = when {
        partnerTyping -> "typing…"
        partner != null -> formatLastSeen(partner.online, partner.showOnlineStatus, partner.lastSeen)
        else -> "Private chat"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("private_chat_screen")
            .background(colors.background)
            .statusBarsPadding()
            .imePadding(),
    ) {
        OfflineBanner(visible = !isOnline)

        // Chat Top Bar
        Surface(color = colors.surface, shadowElevation = 1.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = colors.onSurface,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(12.dp))
                }
                val isPartnerOnline = partner?.online == true && partner.showOnlineStatus
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenPartnerProfile)
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                        .testTag("chat_header_profile"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BerryAvatar(
                        photoData = partner?.photoData,
                        displayName = partnerName,
                        size = 42.dp,
                        showOnline = isPartnerOnline,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = partnerName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isPartnerOnline && !partnerTyping) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(berry.onlineDot),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text(
                                text = if (isPartnerOnline && !partnerTyping) "Online" else subtitle,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontStyle = if (partnerTyping) FontStyle.Italic else FontStyle.Normal,
                                    fontWeight = if (partnerTyping || isPartnerOnline) FontWeight.Medium else FontWeight.Normal,
                                ),
                                color = when {
                                    partnerTyping -> colors.primary
                                    isPartnerOnline -> colors.onSurfaceVariant
                                    else -> colors.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (!blockedEither) {
                    IconButton(
                        onClick = onAudioCall,
                        modifier = Modifier.testTag("chat_audio_call_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = stringResource(R.string.cd_audio_call),
                            tint = chatTheme.accentColor,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(
                        onClick = onVideoCall,
                        modifier = Modifier.testTag("chat_video_call_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = stringResource(R.string.cd_video_call),
                            tint = chatTheme.accentColor,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    IconButton(
                        onClick = { showCustomizeSheet = true },
                        modifier = Modifier.testTag("chat_customize_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = stringResource(R.string.cd_customize_chat),
                            tint = chatTheme.accentColor,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onOpenUserMenu,
                    modifier = Modifier.testTag("chat_more_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        tint = colors.onSurfaceVariant,
                    )
                }
            }
        }

        // Messages Area
        ChatWallpaperBackground(
            wallpaperId = conversation?.wallpaperId,
            wallpaperData = conversation?.wallpaperData,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            when (messagesState) {
                is LoadState.Loading -> {
                    CircularProgressIndicator(
                        color = colors.primary,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                is LoadState.Error -> {
                    Text(
                        text = messagesState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.error,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                    )
                }

                is LoadState.Success -> {
                    if (messages.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            BerryAvatar(
                                photoData = partner?.photoData,
                                displayName = partnerName,
                                size = 76.dp,
                                showOnline = partner?.online == true && partner.showOnlineStatus,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(partnerName, style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                            if (!partner?.username.isNullOrBlank()) {
                                Text("@${partner?.username}", style = MaterialTheme.typography.bodySmall, color = colors.primary)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Say hello to start your private conversation.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(vertical = 12.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(messages, key = { _, m -> m.id }) { index, msg ->
                                val showDate = index == 0 ||
                                    dayBucketKey(messages[index - 1].createdAt) != dayBucketKey(msg.createdAt)
                                if (showDate) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Surface(
                                            color = colors.surfaceVariant.copy(alpha = 0.75f),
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
                                MessageBubbleRow(
                                    message = msg,
                                    isMine = msg.senderUid == myUid,
                                    partnerUid = partnerUid,
                                    partnerProfile = partner,
                                    isPlayingVoice = playingMessageId == msg.id,
                                    outgoingStart = chatTheme.startColor,
                                    outgoingEnd = chatTheme.endColor,
                                    isLoadingVideo = loadingVideoId == msg.id,
                                    onVideoClick = { onPlayVideo(msg) },
                                    onLongPress = { if (!msg.deleted) menuMessage = msg },
                                    onImageClick = { previewImageBase64 = it },
                                    onVoiceToggle = {
                                        msg.mediaData?.let { b64 ->
                                            player.togglePlay(msg.id, b64, onToast)
                                        }
                                    },
                                    onFileSave = {
                                        val b64 = msg.mediaData ?: return@MessageBubbleRow
                                        val name = msg.fileName ?: "attachment"
                                        pendingSaveFile = b64 to name
                                        saveFileLauncher.launch(name)
                                    },
                                    onReactionClick = { emoji -> onToggleReaction(msg, emoji) },
                                    onPendingClick = onRetryPending,
                                )
                            }
                            if (partnerTyping) {
                                item(key = "typing_indicator") {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, top = 6.dp),
                                        verticalAlignment = Alignment.Bottom,
                                    ) {
                                        BerryAvatar(
                                            photoData = partner?.photoData,
                                            displayName = partnerName,
                                            size = 28.dp,
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        TypingDotsBubble()
                                    }
                                }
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
                            val target = (messages.lastIndex + (if (partnerTyping) 1 else 0)).coerceAtLeast(0)
                            listState.animateScrollToItem(target)
                        }
                    },
                    shape = CircleShape,
                    color = colors.surface.copy(alpha = 0.94f),
                    shadowElevation = 6.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_scroll_to_bottom"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Jump to latest message",
                            tint = chatTheme.accentColor,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }

            if (isEncoding || isUploadingVideo) {
                Surface(
                    color = colors.surface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(50),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = chatTheme.accentColor, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isUploadingVideo) "Sending video…" else "Preparing attachment…",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }

        // Bottom Composer / Blocked Banner
        Surface(color = colors.surface, shadowElevation = 4.dp) {
            Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
                HorizontalDivider(color = colors.outlineVariant)
                if (blockedEither) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Block, contentDescription = null, tint = colors.error, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isBlockedByMe || conversation?.blockedByUid(myUid) == true) {
                                    "You blocked $partnerName."
                                } else {
                                    "You can't reply to this conversation."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurface,
                            )
                        }
                        if (isBlockedByMe || conversation?.blockedByUid(myUid) == true) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(onClick = onUnblockPartner, shape = RoundedCornerShape(50)) {
                                Text("Unblock")
                            }
                        }
                    }
                } else {
                    // Reply / Edit Strip
                    val activeStripTitle = when {
                        editTarget != null -> "Editing message"
                        replyTarget != null -> "Replying to ${if (replyTarget?.senderUid == myUid) "yourself" else partnerName}"
                        else -> null
                    }
                    val activeStripBody = editTarget?.text ?: replyTarget?.let {
                        when {
                            it.text.isNotBlank() -> it.text
                            it.messageType == MessageType.IMAGE -> "Photo"
                            it.messageType == MessageType.VIDEO -> "Video"
                            it.messageType == MessageType.VOICE -> "Voice message"
                            it.messageType == MessageType.FILE -> it.fileName ?: "File"
                            else -> ""
                        }
                    }
                    AnimatedVisibility(visible = activeStripTitle != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.surfaceContainerLow)
                                .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(colors.primary),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeStripTitle.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.primary,
                                )
                                Text(
                                    text = activeStripBody.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (editTarget != null) draft = ""
                                    editTarget = null
                                    replyTarget = null
                                },
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_cancel), modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (isRecording) {
                        // Voice Recording Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {
                                    isRecording = false
                                    recorder.cancel()
                                },
                                modifier = Modifier.testTag("voice_cancel_button"),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_cancel), tint = colors.error)
                            }
                            val pulseTransition = rememberInfiniteTransition(label = "recPulse")
                            val pulseAlpha by pulseTransition.animateFloat(
                                initialValue = 1f,
                                targetValue = 0.25f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(durationMillis = 600),
                                    repeatMode = RepeatMode.Reverse,
                                ),
                                label = "recDotAlpha",
                            )
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .alpha(pulseAlpha)
                                    .clip(CircleShape)
                                    .background(colors.error),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Recording ${formatDurationSec(recordSeconds)} / ${formatDurationSec(MediaCodecHelper.MAX_VOICE_SECONDS)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = {
                                    isRecording = false
                                    scope.launch {
                                        isEncoding = true
                                        recorder.stopAndEncode()
                                            .onSuccess { (media, sec) ->
                                                onSendMedia(MessageType.VOICE, media, "", sec, replyTarget)
                                                replyTarget = null
                                            }.onFailure { onToast(it.message ?: "Voice clip too short.") }
                                        isEncoding = false
                                    }
                                },
                                modifier = Modifier.testTag("voice_send_button"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Stop, contentDescription = stringResource(R.string.cd_stop_voice), tint = Color.White)
                                }
                            }
                        }
                    } else {
                        fun triggerVoiceRecording() {
                            showAttachTray = false
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                recorder.start()
                                    .onSuccess {
                                        showEmoji = false
                                        showAttachTray = false
                                        isRecording = true
                                    }
                                    .onFailure { onToast(it.message ?: "Unable to start recording.") }
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }

                        // Standard Composer Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            IconButton(
                                onClick = {
                                    val next = !showAttachTray
                                    showAttachTray = next
                                    if (next) showEmoji = false
                                },
                                enabled = !isEncoding && editTarget == null,
                                modifier = Modifier.testTag("chat_attach_toggle"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (showAttachTray) colors.primary else colors.onSurface),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (showAttachTray) Icons.Rounded.Close else Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.cd_attachments),
                                        tint = if (showAttachTray) Color.White else colors.surface,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Surface(
                                color = berry.searchBarBg,
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 2.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 14.dp, end = 2.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(vertical = 11.dp),
                                    ) {
                                        if (draft.isEmpty()) {
                                            Text(
                                                text = "Type a message…",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = colors.onSurfaceVariant,
                                            )
                                        }
                                        BasicTextField(
                                            value = draft,
                                            onValueChange = { value ->
                                                if (value.length <= 2000) {
                                                    draft = value
                                                    onTypingChanged(value.isNotBlank())
                                                }
                                            },
                                            maxLines = 4,
                                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                                            cursorBrush = SolidColor(colors.primary),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("chat_message_input"),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val next = !showEmoji
                                            showEmoji = next
                                            if (next) showAttachTray = false
                                        },
                                        modifier = Modifier.testTag("chat_emoji_button"),
                                    ) {
                                        Icon(
                                            imageVector = if (showEmoji) Icons.Rounded.Keyboard else Icons.Rounded.EmojiEmotions,
                                            contentDescription = stringResource(R.string.cd_emoji),
                                            tint = if (showEmoji) colors.primary else colors.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            }
                            val canSend = draft.isNotBlank()
                            IconButton(
                                onClick = {
                                    val editing = editTarget
                                    if (canSend) {
                                        val payload = draft.trim()
                                        draft = ""
                                        showAttachTray = false
                                        if (editing != null) {
                                            onTypingChanged(false)
                                            val isLatest = messages.lastOrNull()?.id == editing.id
                                            onEditMessage(editing, payload, isLatest)
                                            editTarget = null
                                        } else {
                                            onSendText(payload, replyTarget)
                                            replyTarget = null
                                        }
                                    } else if (editing == null) {
                                        triggerVoiceRecording()
                                    }
                                },
                                enabled = !isEncoding && (canSend || editTarget == null),
                                modifier = Modifier.testTag("chat_send_or_mic_button"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(chatTheme.accentColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (canSend) Icons.AutoMirrored.Rounded.Send else Icons.Rounded.Mic,
                                        contentDescription = if (canSend) stringResource(R.string.cd_send) else stringResource(R.string.cd_record_voice),
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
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

                        AnimatedVisibility(visible = showAttachTray && !isRecording && editTarget == null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AttachmentTile(
                                    icon = Icons.Rounded.Image,
                                    label = "Gallery",
                                    contentDescription = stringResource(R.string.cd_attach_image),
                                    tag = "chat_attach_image",
                                    onClick = {
                                        showAttachTray = false
                                        imagePicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                AttachmentTile(
                                    icon = Icons.Rounded.Videocam,
                                    label = "Video",
                                    contentDescription = stringResource(R.string.cd_attach_video),
                                    tag = "chat_attach_video",
                                    onClick = {
                                        showAttachTray = false
                                        videoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                AttachmentTile(
                                    icon = Icons.Rounded.Mic,
                                    label = "Voice",
                                    contentDescription = stringResource(R.string.cd_record_voice),
                                    tag = "chat_attach_voice",
                                    onClick = { triggerVoiceRecording() },
                                    modifier = Modifier.weight(1f),
                                )
                                AttachmentTile(
                                    icon = Icons.Rounded.AttachFile,
                                    label = "File",
                                    contentDescription = stringResource(R.string.cd_attach_file),
                                    tag = "chat_attach_file",
                                    onClick = {
                                        showAttachTray = false
                                        filePicker.launch(arrayOf("*/*"))
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = showEmoji && !isRecording) {
                        EmojiPickerPanel(
                            onEmojiSelected = { emoji ->
                                if (draft.length + emoji.length <= 2000) {
                                    draft += emoji
                                    onTypingChanged(true)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    // Message Actions Sheet
    menuMessage?.let { msg ->
        MessageActionsSheet(
            message = msg,
            isMine = msg.senderUid == myUid,
            onDismiss = { menuMessage = null },
            onReact = { emoji -> onToggleReaction(msg, emoji) },
            onReply = {
                editTarget = null
                replyTarget = msg
            },
            onForward = { forwardMessage = msg },
            onCopy = {
                clipboard.setText(AnnotatedString(msg.text))
                onToast("Message copied")
            },
            onEdit = {
                replyTarget = null
                editTarget = msg
                draft = msg.text
            },
            onUnsend = {
                val isLatest = messages.lastOrNull()?.id == msg.id
                onUnsendMessage(msg, isLatest)
            },
        )
    }

    // Forward Sheet
    forwardMessage?.let { msg ->
        ForwardMessageSheet(
            recipients = forwardCandidates.filter { it.uid != partnerUid },
            onDismiss = { forwardMessage = null },
            onSelectRecipient = { target ->
                onForwardMessage(target.uid, msg) { forwardMessage = null }
            },
        )
    }

    // Full-screen Image Preview
    previewImageBase64?.let { b64 ->
        FullScreenImageDialog(base64 = b64, onDismiss = { previewImageBase64 = null })
    }

    // Chat Theme, Wallpaper & Nicknames Sheet
    if (showCustomizeSheet) {
        val participants = remember(myProfile, partner, partnerUid, rawPartnerName) {
            listOf(
                NicknameParticipant(
                    uid = myProfile.uid,
                    realName = myProfile.fullName.ifBlank { "You" },
                    photoData = myProfile.photoData,
                ),
                NicknameParticipant(
                    uid = partnerUid,
                    realName = rawPartnerName,
                    photoData = partner?.photoData,
                ),
            )
        }
        ChatCustomizeSheet(
            currentThemeId = conversation?.themeId.orEmpty(),
            currentWallpaperId = conversation?.wallpaperId.orEmpty(),
            currentWallpaperData = conversation?.wallpaperData,
            currentNicknames = conversation?.nicknames.orEmpty(),
            participants = participants,
            onSave = { themeId, wpId, wpData, clearWp, nicks ->
                showCustomizeSheet = false
                onSaveCustomization(themeId, wpId, wpData, clearWp, nicks)
            },
            onDismiss = { showCustomizeSheet = false },
        )
    }
}

@Composable
private fun AttachmentTile(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val berry = BerryTheme.colors
    Surface(
        onClick = onClick,
        color = berry.searchBarBg,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 68.dp)
            .testTag(tag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = colors.onSurface,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
