package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.ChatMessage
import com.example.model.MessageType
import com.example.model.PublicProfile
import com.example.ui.theme.BerryTheme

val QuickReactions = listOf("❤️", "😂", "😮", "😢", "😡", "👍")

val BerryEmojiCatalog = listOf(
    "😀", "😃", "😄", "😁", "😆", "😅", "😂", "🤣",
    "😊", "😇", "🙂", "😉", "😌", "😍", "🥰", "😘",
    "😋", "😛", "😜", "🤪", "🤨", "🧐", "🤓", "😎",
    "🥳", "😏", "😒", "😞", "😔", "😟", "😢", "😭",
    "😤", "😠", "😡", "🤯", "😳", "🥵", "🥶", "😱",
    "🤗", "🤔", "🤭", "🤫", "🤐", "😴", "🤤", "🙏",
    "👍", "👎", "👏", "🙌", "🤝", "✌️", "👌", "💪",
    "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🔥",
    "✨", "🎉", "🎊", "💯", "🚀", "🌟", "💐", "☕",
)

private val WaveformHeights = listOf(6, 12, 18, 10, 20, 15, 8, 22, 14, 10, 19, 13, 7, 16, 21, 11, 9, 15)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageBubbleRow(
    message: ChatMessage,
    isMine: Boolean,
    partnerUid: String,
    partnerProfile: PublicProfile?,
    isPlayingVoice: Boolean,
    onLongPress: () -> Unit,
    onImageClick: (String) -> Unit,
    onVoiceToggle: () -> Unit,
    onFileSave: () -> Unit,
    onReactionClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    senderName: String? = null,
    outgoingStart: Color? = null,
    outgoingEnd: Color? = null,
    isLoadingVideo: Boolean = false,
    onVideoClick: (() -> Unit)? = null,
    onPendingClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val berry = BerryTheme.colors
    val hasReactions = message.reactions.isNotEmpty() && !message.deleted

    val receipt = remember(message.isPending, message.deliveredTo, message.seenBy, partnerUid) {
        when {
            message.isPending -> DeliveryReceipt.PENDING
            message.seenBy.contains(partnerUid) -> DeliveryReceipt.SEEN
            message.deliveredTo.contains(partnerUid) -> DeliveryReceipt.DELIVERED
            else -> DeliveryReceipt.SENT
        }
    }

    var showPendingRetry by remember(message.id, message.isPending) { mutableStateOf(false) }
    LaunchedEffect(message.id, message.isPending) {
        if (isMine && message.isPending) {
            delay(10_000L)
            showPendingRetry = true
        } else {
            showPendingRetry = false
        }
    }

    val bubbleShape = if (isMine) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp)
    } else {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = if (isMine) 56.dp else 12.dp,
                end = if (isMine) 12.dp else 56.dp,
                top = 3.dp,
                bottom = if (hasReactions) 14.dp else 3.dp,
            ),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!isMine) {
            BerryAvatar(
                photoData = partnerProfile?.photoData,
                displayName = partnerProfile?.fullName ?: "M",
                size = 28.dp,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 290.dp),
        ) {
            if (!isMine && !senderName.isNullOrBlank()) {
                Text(
                    text = senderName,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 6.dp, bottom = 2.dp),
                )
            }
            if (message.forwarded && !message.deleted) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Forward,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "Forwarded",
                        style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            if (message.deleted) {
                Box(
                    modifier = Modifier
                        .clip(bubbleShape)
                        .border(1.dp, colors.outline, bubbleShape)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = "This message was unsent",
                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                        color = colors.onSurfaceVariant,
                    )
                }
            } else {
                Box {
                    val contentColor = if (isMine) berry.onBubbleOutgoing else berry.onBubbleIncoming
                    val secondaryInk = contentColor.copy(alpha = 0.78f)
                    val isMediaTile = message.messageType == MessageType.IMAGE || message.messageType == MessageType.VIDEO
                    val bubbleModifier = Modifier
                        .clip(bubbleShape)
                        .then(
                            if (isMine) {
                                Modifier.background(
                                    Brush.linearGradient(
                                        listOf(
                                            outgoingStart ?: berry.bubbleOutgoingStart,
                                            outgoingEnd ?: berry.bubbleOutgoingEnd,
                                        ),
                                    ),
                                )
                            } else {
                                Modifier.background(berry.bubbleIncoming)
                            },
                        )
                        .combinedClickable(
                            onClick = {
                                if (isMine && message.isPending) {
                                    onPendingClick?.invoke()
                                }
                            },
                            onLongClick = onLongPress,
                        )

                    Column(
                        modifier = bubbleModifier.padding(
                            horizontal = if (isMediaTile) 6.dp else 13.dp,
                            vertical = if (isMediaTile) 6.dp else 9.dp,
                        ),
                    ) {
                        // Reply-to quote preview
                        if (!message.replyToText.isNullOrBlank()) {
                            Surface(
                                color = if (isMine) Color.White.copy(alpha = 0.16f) else colors.surface.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp),
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(28.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(if (isMine) berry.neonCyan else colors.primary),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text(
                                            text = message.replyToSender ?: "Reply",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (isMine) Color.White else colors.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = message.replyToText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = secondaryInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        // Payload by type
                        when (message.messageType) {
                            MessageType.IMAGE -> {
                                val bmp = remember(message.mediaData) { decodeBase64ImageBitmap(message.mediaData) }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = "Shared photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .widthIn(min = 160.dp, max = 250.dp)
                                            .heightIn(min = 120.dp, max = 260.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { message.mediaData?.let(onImageClick) },
                                    )
                                } else {
                                    Text("Photo unavailable", color = secondaryInk, style = MaterialTheme.typography.bodySmall)
                                }
                                if (message.text.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = message.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = contentColor,
                                        modifier = Modifier.padding(horizontal = 6.dp),
                                    )
                                }
                            }

                            MessageType.VIDEO -> {
                                val thumb = remember(message.thumbData) { decodeBase64ImageBitmap(message.thumbData) }
                                Box(
                                    modifier = Modifier
                                        .size(width = 240.dp, height = 170.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF0A1428))
                                        .clickable(enabled = onVideoClick != null && !isLoadingVideo) {
                                            onVideoClick?.invoke()
                                        }
                                        .testTag("video_play_${message.id}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (thumb != null) {
                                        Image(
                                            bitmap = thumb,
                                            contentDescription = "Shared video thumbnail",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.22f)),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Videocam,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.4f),
                                            modifier = Modifier.size(44.dp),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.58f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (isLoadingVideo) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(24.dp),
                                                strokeWidth = 2.5.dp,
                                                color = Color.White,
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = stringResource(R.string.cd_play_video),
                                                tint = Color.White,
                                                modifier = Modifier.size(30.dp),
                                            )
                                        }
                                    }
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp),
                                    ) {
                                        Text(
                                            text = formatDurationSec(message.videoDurationSec ?: 1),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                if (message.text.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = message.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = contentColor,
                                        modifier = Modifier.padding(horizontal = 6.dp),
                                    )
                                }
                            }

                            MessageType.VOICE -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.widthIn(min = 190.dp),
                                ) {
                                    IconButton(
                                        onClick = onVoiceToggle,
                                        modifier = Modifier.testTag("voice_play_${message.id}"),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(if (isMine) Color.White.copy(alpha = 0.24f) else colors.primary),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = if (isPlayingVoice) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = stringResource(R.string.cd_play_audio),
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        WaveformHeights.forEachIndexed { idx, h ->
                                            val active = isPlayingVoice && idx % 2 == 0
                                            Box(
                                                modifier = Modifier
                                                    .width(3.dp)
                                                    .height(h.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(
                                                        if (active) berry.neonCyan
                                                        else contentColor.copy(alpha = if (isMine) 0.78f else 0.55f),
                                                    ),
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = formatDurationSec(message.voiceDurationSec ?: 1),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = secondaryInk,
                                    )
                                }
                            }

                            MessageType.FILE -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(onClick = onFileSave)
                                        .padding(vertical = 2.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isMine) Color.White.copy(alpha = 0.2f) else colors.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Description,
                                            contentDescription = null,
                                            tint = if (isMine) Color.White else colors.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f, fill = false)) {
                                        Text(
                                            text = message.fileName ?: "Attachment",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = contentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = formatFileSize(message.fileSizeBytes),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = secondaryInk,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = stringResource(R.string.cd_download_file),
                                        tint = contentColor,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            else -> {
                                Text(
                                    text = message.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = contentColor,
                                )
                            }
                        }

                        // Timestamp + Edited + Receipt
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier
                                .align(Alignment.End)
                                .padding(horizontal = if (isMediaTile) 4.dp else 0.dp),
                        ) {
                            if (message.edited) {
                                Text(
                                    text = "Edited • ",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = secondaryInk,
                                )
                            }
                            Text(
                                text = formatMessageTime(message.createdAt),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = secondaryInk,
                            )
                            if (isMine) {
                                Spacer(modifier = Modifier.width(4.dp))
                                MessageStatusTicks(
                                    receipt = receipt,
                                    tintDefault = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }

                    // Reaction Pill
                    if (hasReactions) {
                        val grouped = message.reactions.values.groupingBy { it }.eachCount()
                        Surface(
                            color = berry.reactionChipBg,
                            shape = RoundedCornerShape(50),
                            shadowElevation = 2.dp,
                            border = androidx.compose.foundation.BorderStroke(1.dp, berry.subtleBorder),
                            modifier = Modifier
                                .align(if (isMine) Alignment.BottomStart else Alignment.BottomEnd)
                                .offset(y = 12.dp, x = if (isMine) (-4).dp else 4.dp)
                                .clickable {
                                    grouped.keys.firstOrNull()?.let(onReactionClick)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                grouped.forEach { (emoji, _) ->
                                    Text(text = emoji, fontSize = 13.sp)
                                }
                                if (message.reactions.size > 1) {
                                    Text(
                                        text = message.reactions.size.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                if (isMine && message.isPending && showPendingRetry && onPendingClick != null) {
                    Text(
                        text = "Waiting for connection • Tap to retry",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = berry.warning,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onPendingClick)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("retry_pending_${message.id}"),
                    )
                }
            }
        }
    }
}

@Composable
fun EmojiPickerPanel(
    onEmojiSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainerLow,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp),
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 48.dp),
            contentPadding = PaddingValues(8.dp),
        ) {
            items(BerryEmojiCatalog) { emoji ->
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onEmojiSelected(emoji) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = emoji, fontSize = 24.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageActionsSheet(
    message: ChatMessage,
    isMine: Boolean,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onForward: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onUnsend: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
        ) {
            if (!message.deleted) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    QuickReactions.forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceContainerHigh)
                                .clickable {
                                    onReact(emoji)
                                    onDismiss()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = emoji, fontSize = 24.sp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = colors.outlineVariant)
                SheetActionItem(Icons.AutoMirrored.Rounded.Reply, "Reply") {
                    onReply(); onDismiss()
                }
                SheetActionItem(Icons.AutoMirrored.Rounded.Forward, "Forward") {
                    onForward(); onDismiss()
                }
                if (message.text.isNotBlank()) {
                    SheetActionItem(Icons.Rounded.ContentCopy, "Copy text") {
                        onCopy(); onDismiss()
                    }
                }
                if (isMine && message.messageType == MessageType.TEXT) {
                    SheetActionItem(Icons.Rounded.Edit, "Edit message") {
                        onEdit(); onDismiss()
                    }
                }
                if (isMine) {
                    SheetActionItem(Icons.Rounded.DeleteOutline, "Unsend message", tint = colors.error) {
                        onUnsend(); onDismiss()
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetActionItem(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForwardMessageSheet(
    recipients: List<PublicProfile>,
    onDismiss: () -> Unit,
    onSelectRecipient: (PublicProfile) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
        ) {
            Text(
                text = "Forward to…",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            HorizontalDivider(color = colors.outlineVariant)
            if (recipients.isEmpty()) {
                Text(
                    text = "No other contacts available yet. Search for a user on the Chats screen first.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(recipients, key = { it.uid }) { user ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectRecipient(user) }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BerryAvatar(
                                photoData = user.photoData,
                                displayName = user.fullName,
                                size = 44.dp,
                                showOnline = user.online && user.showOnlineStatus,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.fullName, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                                Text("@${user.username}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                            Text(
                                text = "Send",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FullScreenImageDialog(
    base64: String,
    onDismiss: () -> Unit,
) {
    val bmp = remember(base64) { decodeBase64ImageBitmap(base64) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = "Full screen photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close),
                    tint = Color.White,
                )
            }
        }
    }
}
