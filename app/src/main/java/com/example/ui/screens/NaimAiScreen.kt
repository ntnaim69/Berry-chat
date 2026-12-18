package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AiChatMessage
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.NaimAiOrb
import com.example.ui.components.decodeBase64ImageBitmap
import com.example.ui.components.formatMessageTime

private val AiCanvasBg = Color(0xFF060E1F)
private val AiHeaderBg = Color(0xFF09142B)
private val AiBubbleBg = Color(0xFF101F3E)
private val AiBubbleBorder = Color(0xFF1E3560)
private val AiMutedText = Color(0xFF93A8CE)
private val AiGradient = listOf(Color(0xFF0078FF), Color(0xFF5B4BFF), Color(0xFFA855F7))

private val StarterPrompts = listOf(
    "আজকের দিনটা সুন্দর করার একটা টিপস দাও",
    "Write a sweet birthday wish",
    "বাংলায় একটা ছোট কবিতা লেখো",
    "Help me plan a study routine",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NaimAiScreen(
    messages: List<AiChatMessage>,
    streamingText: String,
    isGenerating: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onSend: (String, Uri?) -> Unit,
    onRetry: () -> Unit,
    onClearChat: () -> Unit,
    onDismissError: () -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    var draft by remember { mutableStateOf("") }
    var pendingImageUri by remember { mutableStateOf<Uri?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }
    var previewImageBase64 by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) pendingImageUri = uri
    }

    LaunchedEffect(messages.size, streamingText.length, isGenerating) {
        val total = messages.size + if (isGenerating) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AiCanvasBg)
            .imePadding()
            .testTag("naim_ai_screen"),
    ) {
        // Liquid Glass Header
        LiquidGlassSurface(
            shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
            tintColor = Color(0xFF081736),
            tintAlpha = 0.78f,
            borderAlpha = 0.34f,
            elevation = 10.dp,
            highlightTop = false,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiquidGlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.cd_back),
                    iconSize = 26.dp,
                    onClick = onBack,
                    modifier = Modifier.testTag("naim_ai_back_button"),
                )
                Spacer(modifier = Modifier.width(6.dp))
                NaimAiOrb(size = 36.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Naim AI",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = Color(0xFF5B4BFF).copy(alpha = 0.32f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, Color(0xFF7CEEFF).copy(alpha = 0.5f)),
                        ) {
                            Text(
                                text = "AI",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = Color(0xFF7CEEFF),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                    Text(
                        text = if (isGenerating) "Thinking…" else "Ask me anything in Bengali or English",
                        style = MaterialTheme.typography.labelSmall,
                        color = AiMutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (messages.isNotEmpty() && !isGenerating) {
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.DeleteSweep,
                        contentDescription = stringResource(R.string.cd_clear_ai_chat),
                        tint = AiMutedText,
                        iconSize = 20.dp,
                        onClick = { showClearDialog = true },
                        modifier = Modifier.testTag("naim_ai_clear_button"),
                    )
                }
            }
        }

        // Messages or Empty state
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF060E1F),
                            Color(0xFF0A1632),
                            Color(0xFF060E1F),
                        ),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (messages.isEmpty() && !isGenerating) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    NaimAiOrb(size = 86.dp)
                    Text(
                        text = "Hi! I'm Naim AI",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Chat, ask questions, write messages, or share a photo for instant help.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AiMutedText,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        StarterPrompts.forEachIndexed { idx, prompt ->
                            LiquidGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                tintColor = Color(0xFF0E2146),
                                tintAlpha = 0.65f,
                                borderAlpha = 0.36f,
                                elevation = 4.dp,
                                modifier = Modifier
                                    .clickable { onSend(prompt, null) }
                                    .testTag("naim_ai_starter_$idx"),
                            ) {
                                Text(
                                    text = prompt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.94f),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(messages, key = { it.id }) { msg ->
                        AiMessageBubble(
                            message = msg,
                            onImageClick = { previewImageBase64 = it },
                            onCopy = {
                                clipboard.setText(AnnotatedString(msg.text))
                                onToast("Copied")
                            },
                        )
                    }
                    if (isGenerating) {
                        item(key = "streaming_reply") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                            ) {
                                NaimAiOrb(size = 26.dp, modifier = Modifier.padding(top = 4.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = AiBubbleBg,
                                    shape = RoundedCornerShape(4.dp, 20.dp, 20.dp, 20.dp),
                                    border = BorderStroke(1.dp, AiBubbleBorder),
                                    modifier = Modifier.widthIn(max = 310.dp),
                                ) {
                                    if (streamingText.isBlank()) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = Color(0xFF7CEEFF),
                                            )
                                            Text(
                                                text = "Thinking…",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = AiMutedText,
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = streamingText,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Error Banner
        if (!errorMessage.isNullOrBlank()) {
            Surface(
                color = Color(0xFF3A1220),
                border = BorderStroke(1.dp, Color(0xFFF43F5E).copy(alpha = 0.55f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = Color(0xFFFDA4AF),
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFFE4E6),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onRetry) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Retry",
                            tint = Color.White,
                        )
                    }
                    IconButton(onClick = onDismissError) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = Color(0xFFFDA4AF),
                        )
                    }
                }
            }
        }

        // Floating Liquid Glass Composer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(28.dp),
                tintColor = Color(0xFF081736),
                tintAlpha = 0.78f,
                borderAlpha = 0.42f,
                elevation = 12.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                ) {
                    if (pendingImageUri != null) {
                        Box(
                            modifier = Modifier
                                .padding(start = 8.dp, top = 4.dp, bottom = 8.dp)
                                .size(68.dp),
                        ) {
                            AsyncImage(
                                model = pendingImageUri,
                                contentDescription = "Selected photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, AiBubbleBorder, RoundedCornerShape(12.dp)),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .clickable { pendingImageUri = null },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_close),
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        IconButton(
                            onClick = {
                                imagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            enabled = !isGenerating,
                            modifier = Modifier.testTag("naim_ai_attach_image"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = "Attach photo",
                                tint = Color(0xFF7CEEFF),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 46.dp, max = 120.dp)
                                .padding(horizontal = 6.dp, vertical = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (draft.isEmpty()) {
                                Text(
                                    text = "Ask Naim AI anything…",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = AiMutedText.copy(alpha = 0.8f),
                                )
                            }
                            BasicTextField(
                                value = draft,
                                onValueChange = { if (it.length <= 2000) draft = it },
                                textStyle = TextStyle(
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp,
                                ),
                                cursorBrush = SolidColor(Color(0xFF7CEEFF)),
                                maxLines = 4,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("naim_ai_input"),
                            )
                        }

                    Spacer(modifier = Modifier.width(6.dp))

                    val canSend = !isGenerating && (draft.trim().isNotEmpty() || pendingImageUri != null)
                    IconButton(
                        onClick = {
                            val textToSend = draft
                            val imgToSend = pendingImageUri
                            draft = ""
                            pendingImageUri = null
                            onSend(textToSend, imgToSend)
                        },
                        enabled = canSend,
                        modifier = Modifier.testTag("naim_ai_send_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (canSend) Brush.linearGradient(AiGradient)
                                    else SolidColor(AiBubbleBg),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = stringResource(R.string.cd_send),
                                    tint = if (canSend) Color.White else AiMutedText,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear Naim AI chat?") },
            text = { Text("This deletes your conversation history with Naim AI.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearChat()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            },
        )
    }

    previewImageBase64?.let { b64 ->
        FullScreenImageDialog(base64 = b64, onDismiss = { previewImageBase64 = null })
    }
}

@Composable
private fun AiMessageBubble(
    message: AiChatMessage,
    onImageClick: (String) -> Unit,
    onCopy: () -> Unit,
) {
    val isUser = message.role == "user"
    val imgBitmap = remember(message.imageData) { decodeBase64ImageBitmap(message.imageData) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!isUser) {
            NaimAiOrb(size = 26.dp, modifier = Modifier.padding(top = 4.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Column(
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 310.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(
                        if (isUser) RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp)
                        else RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp),
                    )
                    .then(
                        if (isUser) Modifier.background(Brush.linearGradient(AiGradient))
                        else Modifier
                            .background(AiBubbleBg)
                            .border(1.dp, AiBubbleBorder, RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp)),
                    )
                    .padding(horizontal = 13.dp, vertical = 10.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (imgBitmap != null) {
                        Image(
                            bitmap = imgBitmap,
                            contentDescription = "Shared photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .widthIn(min = 140.dp, max = 240.dp)
                                .heightIn(min = 100.dp, max = 220.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { message.imageData?.let(onImageClick) },
                        )
                    }
                    if (message.text.isNotBlank()) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp),
            ) {
                Text(
                    text = formatMessageTime(message.createdAt),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = AiMutedText,
                )
                if (!isUser && message.text.isNotBlank()) {
                    IconButton(onClick = onCopy) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy),
                            tint = AiMutedText,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
