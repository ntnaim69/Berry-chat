package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.BerryTheme
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

fun decodeBase64ImageBitmap(base64: String?): ImageBitmap? {
    if (base64.isNullOrBlank()) return null
    val clean = base64.substringAfter("base64,", base64).trim()
    if (clean.isEmpty()) return null
    return runCatching {
        val bytes = Base64.decode(clean, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

@Composable
fun Base64Image(
    base64: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val bmp = remember(base64) { decodeBase64ImageBitmap(base64) }
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
    }
}

fun formatRelativeTime(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return "just now"
    val diffMin = ((Date().time - date.time) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMin < 1 -> "just now"
        diffMin < 60 -> "${diffMin}m ago"
        diffMin < 24 * 60 -> "${diffMin / 60}h ago"
        diffMin < 7 * 24 * 60 -> "${diffMin / (24 * 60)}d ago"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
    }
}

private val AvatarGradients = listOf(
    listOf(Color(0xFF0078FF), Color(0xFF00C6FF)),
    listOf(Color(0xFF2563EB), Color(0xFF60A5FA)),
    listOf(Color(0xFF0EA5E9), Color(0xFF38BDF8)),
    listOf(Color(0xFF1D4ED8), Color(0xFF3B82F6)),
    listOf(Color(0xFF0284C7), Color(0xFF22D3EE)),
    listOf(Color(0xFF3730A3), Color(0xFF3B82F6)),
)

@Composable
fun BerryAvatar(
    photoData: String?,
    displayName: String,
    size: Dp = 48.dp,
    showOnline: Boolean = false,
    borderColor: Color = MaterialTheme.colorScheme.surface,
    modifier: Modifier = Modifier,
) {
    val berryColors = BerryTheme.colors
    val initials = remember(displayName) {
        val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        when {
            parts.isEmpty() -> "B"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts.first().first()}${parts.last().first()}".uppercase()
        }
    }
    val gradient = remember(displayName) {
        AvatarGradients[abs(displayName.hashCode()) % AvatarGradients.size]
    }
    val isUrl = !photoData.isNullOrBlank() &&
        (photoData.startsWith("https://") || photoData.startsWith("http://"))
    val decoded = remember(photoData) {
        if (!isUrl && !photoData.isNullOrBlank()) decodeBase64ImageBitmap(photoData) else null
    }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Brush.linearGradient(gradient)),
            contentAlignment = Alignment.Center,
        ) {
            when {
                isUrl -> AsyncImage(
                    model = photoData,
                    contentDescription = stringResource(R.string.cd_avatar),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                decoded != null -> Image(
                    bitmap = decoded,
                    contentDescription = stringResource(R.string.cd_avatar),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                else -> Text(
                    text = initials,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.36f).sp,
                )
            }
        }

        if (showOnline) {
            val dotSize = (size.value * 0.28f).coerceIn(10f, 20f).dp
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(borderColor)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(berryColors.onlineDot),
            )
        }
    }
}

@Composable
fun BerryLogoBadge(
    size: Dp = 72.dp,
    glow: Boolean = true,
    showCrown: Boolean = false,
    invertedOnDark: Boolean = false,
    modifier: Modifier = Modifier,
) {
    BerryLogoMark(
        size = size,
        showCrown = showCrown,
        glow = glow,
        invertedOnDark = invertedOnDark,
        modifier = modifier,
    )
}

@Composable
fun OfflineBanner(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val berryColors = BerryTheme.colors
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(),
        exit = shrinkVertically(),
        modifier = modifier,
    ) {
        Surface(
            color = berryColors.warningContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = berryColors.warning,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.offline_banner),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

enum class DeliveryReceipt { PENDING, SENT, DELIVERED, SEEN }

@Composable
fun MessageStatusTicks(
    receipt: DeliveryReceipt,
    tintDefault: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier,
) {
    val berryColors = BerryTheme.colors
    val icon = when (receipt) {
        DeliveryReceipt.PENDING -> Icons.Rounded.Schedule
        DeliveryReceipt.SENT -> Icons.Rounded.Check
        DeliveryReceipt.DELIVERED, DeliveryReceipt.SEEN -> Icons.Rounded.DoneAll
    }
    val tint = when (receipt) {
        DeliveryReceipt.PENDING -> tintDefault.copy(alpha = 0.72f)
        DeliveryReceipt.SEEN -> berryColors.neonCyan
        else -> tintDefault
    }
    Icon(
        imageVector = icon,
        contentDescription = when (receipt) {
            DeliveryReceipt.PENDING -> "Sending"
            DeliveryReceipt.SENT -> "Sent"
            DeliveryReceipt.DELIVERED -> "Delivered"
            DeliveryReceipt.SEEN -> "Seen"
        },
        tint = tint,
        modifier = modifier.size(15.dp),
    )
}

@Composable
fun TypingDotsBubble(
    modifier: Modifier = Modifier,
) {
    val berryColors = BerryTheme.colors
    val transition = rememberInfiniteTransition(label = "typingDots")
    Surface(
        color = berryColors.bubbleIncoming,
        shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(3) { index ->
                val offsetY by transition.animateFloat(
                    initialValue = 0f,
                    targetValue = -5f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(
                            durationMillis = 420,
                            delayMillis = index * 120,
                            easing = FastOutSlowInEasing,
                        ),
                        repeatMode = RepeatMode.Reverse,
                    ),
                    label = "dot$index",
                )
                Box(
                    modifier = Modifier
                        .offset(y = offsetY.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)),
                )
            }
        }
    }
}

fun formatChatListTime(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return ""
    val now = Calendar.getInstance()
    val cal = Calendar.getInstance().apply { time = date }
    return when {
        isSameDay(now, cal) -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
        isYesterday(now, cal) -> "Yesterday"
        now.get(Calendar.WEEK_OF_YEAR) == cal.get(Calendar.WEEK_OF_YEAR) &&
            now.get(Calendar.YEAR) == cal.get(Calendar.YEAR) ->
            SimpleDateFormat("EEE", Locale.getDefault()).format(date)
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
    }
}

fun formatMessageTime(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return ""
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
}

fun formatDayHeader(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return "Today"
    val now = Calendar.getInstance()
    val cal = Calendar.getInstance().apply { time = date }
    return when {
        isSameDay(now, cal) -> "Today"
        isYesterday(now, cal) -> "Yesterday"
        now.get(Calendar.YEAR) == cal.get(Calendar.YEAR) ->
            SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(date)
        else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(date)
    }
}

fun formatLastSeen(
    online: Boolean,
    showOnlineStatus: Boolean,
    lastSeen: Timestamp?,
    showLastSeen: Boolean = true,
): String {
    if (!showOnlineStatus) return "Status hidden"
    if (online) return "Active now"
    if (!showLastSeen) return "Last seen hidden"
    val date = lastSeen?.toDate() ?: return "Offline"
    val diffMin = ((Date().time - date.time) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMin < 1 -> "Active just now"
        diffMin < 60 -> "Active ${diffMin}m ago"
        diffMin < 24 * 60 -> "Active ${diffMin / 60}h ago"
        else -> "Last seen ${SimpleDateFormat("MMM d", Locale.getDefault()).format(date)}"
    }
}

fun formatDurationSec(seconds: Int): String {
    val clamped = seconds.coerceAtLeast(0)
    val mins = clamped / 60
    val secs = clamped % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

fun formatFileSize(bytes: Long?): String {
    val b = (bytes ?: 0L).coerceAtLeast(0L)
    return when {
        b < 1024L -> "$b B"
        b < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", b / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", b / (1024.0 * 1024.0))
    }
}

private fun isSameDay(a: Calendar, b: Calendar): Boolean =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

private fun isYesterday(now: Calendar, target: Calendar): Boolean {
    val yesterday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    return isSameDay(yesterday, target)
}

fun dayBucketKey(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: Date()
    val cal = Calendar.getInstance().apply { time = date }
    return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
}
