package com.example.ui.components

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.MediaCodecHelper
import com.example.model.ChatThemeId
import com.example.model.ChatThemes
import com.example.model.ChatWallpaperId
import com.example.model.ChatWallpapers
import kotlinx.coroutines.launch
import java.io.File

data class NicknameParticipant(
    val uid: String,
    val realName: String,
    val photoData: String?,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatCustomizeSheet(
    currentThemeId: String,
    currentWallpaperId: String,
    currentWallpaperData: String?,
    currentNicknames: Map<String, String>,
    participants: List<NicknameParticipant>,
    onSave: (
        themeId: String,
        wallpaperId: String,
        wallpaperData: String?,
        clearWallpaperData: Boolean,
        nicknames: Map<String, String>,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedTheme by remember(currentThemeId) {
        mutableStateOf(currentThemeId.ifBlank { ChatThemeId.CLASSIC })
    }
    var selectedWallpaper by remember(currentWallpaperId) {
        mutableStateOf(currentWallpaperId.ifBlank { ChatWallpaperId.DEFAULT })
    }
    var customWallpaperData by remember(currentWallpaperData) {
        mutableStateOf(currentWallpaperData)
    }
    var isEncodingPhoto by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }

    val nickDrafts = remember(currentNicknames, participants) {
        mutableStateMapOf<String, String>().apply {
            participants.forEach { p -> put(p.uid, currentNicknames[p.uid].orEmpty()) }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isEncodingPhoto = true
            photoError = null
            val res = MediaCodecHelper.encodeImageUri(
                context = context,
                uri = uri,
                maxDimension = 960,
                maxBase64Chars = 240_000,
            )
            isEncodingPhoto = false
            res.onSuccess { encoded ->
                customWallpaperData = encoded.base64
                selectedWallpaper = ChatWallpaperId.CUSTOM
            }.onFailure { err ->
                photoError = err.message ?: "Could not load photo."
            }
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                text = "Customize Chat",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            // 1. Bubble Theme
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Chat Theme",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    items(ChatThemes, key = { it.id }) { preset ->
                        val chosen = selectedTheme == preset.id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedTheme = preset.id }
                                .padding(4.dp)
                                .testTag("theme_option_${preset.id}"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(preset.startColor, preset.endColor)))
                                    .then(
                                        if (chosen) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else Modifier,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (chosen) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }

            // 2. Wallpaper / Background
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Chat Background",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !isEncodingPhoto,
                        modifier = Modifier.testTag("pick_wallpaper_photo_button"),
                    ) {
                        if (isEncodingPhoto) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Photo")
                    }
                }
                photoError?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!customWallpaperData.isNullOrBlank()) {
                        item(key = "CUSTOM") {
                            val chosen = selectedWallpaper == ChatWallpaperId.CUSTOM
                            val bmp = remember(customWallpaperData) { decodeBase64ImageBitmap(customWallpaperData) }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedWallpaper = ChatWallpaperId.CUSTOM }
                                    .padding(2.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 64.dp, height = 84.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(
                                            width = if (chosen) 3.dp else 1.dp,
                                            color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            shape = RoundedCornerShape(14.dp),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = "Custom wallpaper",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    if (chosen) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = Color.White,
                                        )
                                    }
                                }
                                Text("Custom", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    items(ChatWallpapers, key = { it.id }) { preset ->
                        val chosen = selectedWallpaper == preset.id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedWallpaper = preset.id }
                                .padding(2.dp)
                                .testTag("wallpaper_option_${preset.id}"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 64.dp, height = 84.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Brush.verticalGradient(preset.colors))
                                    .border(
                                        width = if (chosen) 3.dp else 1.dp,
                                        color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(14.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (preset.isAnimated) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "Animated theme",
                                        tint = Color(0xFFFFE57F),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(5.dp)
                                            .size(14.dp),
                                    )
                                }
                                if (chosen) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = if (preset.isDark) Color.White else MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // 3. Nicknames
            if (participants.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Nicknames",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    participants.forEach { p ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BerryAvatar(photoData = p.photoData, displayName = p.realName, size = 38.dp)
                            OutlinedTextField(
                                value = nickDrafts[p.uid].orEmpty(),
                                onValueChange = { if (it.length <= 40) nickDrafts[p.uid] = it },
                                label = { Text(p.realName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                placeholder = { Text("Set nickname") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("nickname_input_${p.uid}"),
                                shape = RoundedCornerShape(14.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val isCustom = selectedWallpaper == ChatWallpaperId.CUSTOM && !customWallpaperData.isNullOrBlank()
                        val finalWallpaperId = if (isCustom) ChatWallpaperId.CUSTOM else selectedWallpaper.takeIf { it != ChatWallpaperId.CUSTOM } ?: ChatWallpaperId.DEFAULT
                        val clearData = !isCustom && !currentWallpaperData.isNullOrBlank()
                        onSave(
                            selectedTheme,
                            finalWallpaperId,
                            if (isCustom) customWallpaperData else null,
                            clearData,
                            nickDrafts.toMap(),
                        )
                        onDismiss()
                    },
                    enabled = !isEncodingPhoto,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_chat_customization_button"),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Text("Save Changes")
                }
            }
        }
    }
}

@Composable
fun FullScreenVideoDialog(
    videoFile: File,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        val controller = MediaController(ctx)
                        controller.setAnchorView(this)
                        setMediaController(controller)
                        setVideoPath(videoFile.absolutePath)
                        setOnPreparedListener { mp ->
                            mp.isLooping = false
                            start()
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .testTag("close_video_dialog_button"),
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
