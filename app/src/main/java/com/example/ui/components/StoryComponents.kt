package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.MediaCodecHelper
import com.example.model.PublicProfile
import com.example.model.StoryItem
import kotlinx.coroutines.launch

private val STORY_BG_PRESETS = listOf(
    "AURORA" to listOf(Color(0xFF0A1D42), Color(0xFF0E7490), Color(0xFF38BDF8)),
    "BERRY" to listOf(Color(0xFF1D4ED8), Color(0xFF6366F1), Color(0xFFEC4899)),
    "SAKURA" to listOf(Color(0xFF4A1942), Color(0xFF9D174D), Color(0xFFF472B6)),
    "SUNSET" to listOf(Color(0xFF7C2D12), Color(0xFFEA580C), Color(0xFFFACC15)),
    "EMERALD" to listOf(Color(0xFF064E3B), Color(0xFF059669), Color(0xFF34D399)),
)

private fun storyGradient(preset: String): List<Color> =
    STORY_BG_PRESETS.firstOrNull { it.first == preset }?.second ?: STORY_BG_PRESETS.first().second

@Composable
fun StoriesStrip(
    myUid: String,
    myProfile: PublicProfile?,
    stories: List<StoryItem>,
    profileCache: Map<String, PublicProfile>,
    onAddStoryClick: () -> Unit,
    onStoryGroupClick: (List<StoryItem>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val grouped = remember(stories) {
        stories.groupBy { it.uid }
    }
    val myStories = grouped[myUid].orEmpty()
    val otherEntries = grouped.entries.filter { it.key != myUid }

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "my_story") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(68.dp)
                    .clickable(
                        onClick = {
                            if (myStories.isNotEmpty()) onStoryGroupClick(myStories)
                            else onAddStoryClick()
                        },
                    )
                    .testTag("my_story_tile"),
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    val ringBrush = if (myStories.isNotEmpty()) {
                        Brush.sweepGradient(listOf(Color(0xFF00C6FF), Color(0xFF7C3AED), Color(0xFFEC4899), Color(0xFF00C6FF)))
                    } else {
                        Brush.linearGradient(listOf(MaterialTheme.colorScheme.outlineVariant, MaterialTheme.colorScheme.outlineVariant))
                    }
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .border(2.5.dp, ringBrush, CircleShape)
                            .padding(3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BerryAvatar(
                            photoData = myProfile?.photoData,
                            displayName = myProfile?.fullName ?: "You",
                            size = 50.dp,
                            showOnline = false,
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(22.dp)
                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                            .clickable(onClick = onAddStoryClick),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add story",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (myStories.isNotEmpty()) "Your story" else "Add story",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        items(otherEntries, key = { it.key }) { (uid, userStories) ->
            val profile = profileCache[uid]
            val unseen = userStories.any { myUid !in it.viewerUids }
            val ringBrush = if (unseen) {
                Brush.sweepGradient(listOf(Color(0xFF00C6FF), Color(0xFF6366F1), Color(0xFFEC4899), Color(0xFF00C6FF)))
            } else {
                Brush.linearGradient(listOf(MaterialTheme.colorScheme.outlineVariant, MaterialTheme.colorScheme.outlineVariant))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(68.dp)
                    .clickable { onStoryGroupClick(userStories) }
                    .testTag("story_item_$uid"),
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .border(2.5.dp, ringBrush, CircleShape)
                        .padding(3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BerryAvatar(
                        photoData = profile?.photoData,
                        displayName = profile?.fullName ?: "User",
                        size = 50.dp,
                        showOnline = false,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = profile?.fullName?.substringBefore(" ") ?: "Friend",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (unseen) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun StoryComposerDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onPostStory: (mediaType: String, text: String, imageData: String?, bgPreset: String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var bgPreset by remember { mutableStateOf("BERRY") }
    var imageData by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                MediaCodecHelper.encodeImageUri(
                    context = context,
                    uri = uri,
                    maxDimension = 900,
                    maxBase64Chars = 240_000,
                ).onSuccess { encoded -> imageData = encoded.base64 }
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Create Story", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Spacer(Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(storyGradient(bgPreset))),
                    contentAlignment = Alignment.Center,
                ) {
                    val b64 = imageData
                    if (!b64.isNullOrBlank()) {
                        Base64Image(
                            base64 = b64,
                            contentDescription = "Story preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.28f)),
                        )
                    }
                    Text(
                        text = text.ifBlank { if (b64 != null) "Add a caption…" else "Share a moment for 24h" },
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp),
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    STORY_BG_PRESETS.forEach { (id, colors) ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(colors))
                                .border(
                                    width = if (bgPreset == id && imageData == null) 3.dp else 1.dp,
                                    color = if (bgPreset == id && imageData == null) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.4f),
                                    shape = CircleShape,
                                )
                                .clickable {
                                    bgPreset = id
                                    imageData = null
                                },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.testTag("story_pick_photo_button"),
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Photo")
                    }
                }

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(240) },
                    label = { Text(if (imageData != null) "Caption (optional)" else "Your story text") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_text_input"),
                )

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = {
                        val type = if (!imageData.isNullOrBlank()) StoryItem.MEDIA_IMAGE else StoryItem.MEDIA_TEXT
                        onPostStory(type, text, imageData, bgPreset)
                    },
                    enabled = !isBusy && (text.isNotBlank() || !imageData.isNullOrBlank()),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("story_post_button"),
                ) {
                    Text(if (isBusy) "Posting…" else "Share Story", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun StoryViewerDialog(
    myUid: String,
    stories: List<StoryItem>,
    ownerProfile: PublicProfile?,
    onViewed: (StoryItem) -> Unit,
    onDeleteStory: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (stories.isEmpty()) return
    var index by remember { mutableStateOf(0) }
    val safeIndex = index.coerceIn(0, stories.lastIndex)
    val current = stories[safeIndex]
    val isMine = current.uid == myUid
    val progress = remember { Animatable(0f) }

    LaunchedEffect(current.id) {
        onViewed(current)
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(durationMillis = 5_500, easing = LinearEasing))
        if (safeIndex < stories.lastIndex) {
            index = safeIndex + 1
        } else {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(storyGradient(current.bgPreset)))
                .clickable {
                    if (safeIndex < stories.lastIndex) index = safeIndex + 1 else onDismiss()
                },
        ) {
            if (current.mediaType == StoryItem.MEDIA_IMAGE && !current.imageData.isNullOrBlank()) {
                Base64Image(
                    base64 = current.imageData,
                    contentDescription = "Story image",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
            }

            // Progress bars & header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 42.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    stories.forEachIndexed { idx, _ ->
                        val p = when {
                            idx < safeIndex -> 1f
                            idx == safeIndex -> progress.value
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { p },
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.35f),
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(CircleShape),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BerryAvatar(
                        photoData = ownerProfile?.photoData,
                        displayName = ownerProfile?.fullName ?: "User",
                        size = 40.dp,
                        showOnline = false,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isMine) "Your story" else ownerProfile?.fullName ?: "My Chat User",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = formatRelativeTime(current.createdAt),
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    if (isMine) {
                        IconButton(onClick = { onDeleteStory(current.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete story", tint = Color.White)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close story", tint = Color.White)
                    }
                }
            }

            if (current.text.isNotBlank()) {
                Text(
                    text = current.text,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(if (current.mediaType == StoryItem.MEDIA_IMAGE) Alignment.BottomCenter else Alignment.Center)
                        .padding(horizontal = 24.dp, vertical = 96.dp),
                )
            }

            if (isMine) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.45f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 36.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${current.viewerUids.size} views",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}
