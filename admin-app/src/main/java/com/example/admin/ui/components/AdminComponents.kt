package com.example.admin.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.admin.R
import com.example.admin.model.FIREBASE_SETTINGS_URL
import com.example.admin.ui.theme.AdminAmber
import com.example.admin.ui.theme.AdminBlue
import com.example.admin.ui.theme.AdminBlueEnd
import com.example.admin.ui.theme.AdminBlueStart
import com.example.admin.ui.theme.AdminCard
import com.example.admin.ui.theme.AdminCardBorder
import com.example.admin.ui.theme.AdminGold
import com.example.admin.ui.theme.AdminNavy
import com.example.admin.ui.theme.AdminObsidian
import com.example.admin.ui.theme.AdminOnline
import com.example.admin.ui.theme.AdminTextMuted
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun openSafeHttpsUrl(context: Context, url: String, onError: (String) -> Unit = {}) {
    val trimmed = url.trim()
    if (!trimmed.startsWith("https://")) {
        onError("Only https:// links can be opened.")
        return
    }
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        onError("No browser found to open this link.")
    }
}

fun formatLastSeen(online: Boolean, lastSeen: Timestamp?): String {
    if (online) return "Online now"
    val date = lastSeen?.toDate() ?: return "Offline"
    val diffMs = (System.currentTimeMillis() - date.time).coerceAtLeast(0L)
    val mins = diffMs / 60_000L
    return when {
        mins < 1 -> "Just now"
        mins < 60 -> "${mins}m ago"
        mins < 1_440 -> "${mins / 60}h ago"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
    }
}

fun formatTimestamp(ts: Timestamp?): String {
    val date: Date = ts?.toDate() ?: return "Not saved yet"
    return SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()).format(date)
}

@Composable
fun AdminLogoMark(
    size: Dp = 76.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.48f
        val cy = h * 0.56f
        val rx = w * 0.36f
        val ry = h * 0.33f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(AdminBlueStart.copy(alpha = 0.42f), AdminBlue.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(cx, cy),
                radius = w * 0.58f,
            ),
            radius = w * 0.58f,
            center = Offset(cx, cy),
        )

        val bubbleBrush = Brush.linearGradient(
            colors = listOf(AdminBlueStart, AdminBlue, AdminBlueEnd),
            start = Offset(cx - rx, cy - ry),
            end = Offset(cx + rx, cy + ry),
        )
        drawOval(bubbleBrush, Offset(cx - rx, cy - ry), Size(rx * 2f, ry * 2f))
        val tail = Path().apply {
            moveTo(cx - rx * 0.56f, cy + ry * 0.64f)
            lineTo(cx - rx * 0.72f, cy + ry * 1.12f)
            lineTo(cx - rx * 0.14f, cy + ry * 0.88f)
            close()
        }
        drawPath(tail, bubbleBrush)

        // Shield inlay
        val shield = Path().apply {
            moveTo(cx, cy - ry * 0.58f)
            lineTo(cx + rx * 0.50f, cy - ry * 0.36f)
            lineTo(cx + rx * 0.44f, cy + ry * 0.16f)
            quadraticTo(cx + rx * 0.28f, cy + ry * 0.48f, cx, cy + ry * 0.60f)
            quadraticTo(cx - rx * 0.28f, cy + ry * 0.48f, cx - rx * 0.44f, cy + ry * 0.16f)
            lineTo(cx - rx * 0.50f, cy - ry * 0.36f)
            close()
        }
        drawPath(shield, AdminObsidian)

        // Crisp white lightning bolt
        val bolt = Path().apply {
            moveTo(cx + rx * 0.12f, cy - ry * 0.36f)
            lineTo(cx - rx * 0.24f, cy + ry * 0.04f)
            lineTo(cx - rx * 0.02f, cy + ry * 0.04f)
            lineTo(cx - rx * 0.14f, cy + ry * 0.38f)
            lineTo(cx + rx * 0.24f, cy - ry * 0.04f)
            lineTo(cx + rx * 0.02f, cy - ry * 0.04f)
            close()
        }
        drawPath(bolt, Color.White)

        // Golden crown
        val crownW = w * 0.36f
        val crownH = h * 0.21f
        val crownCx = cx + rx * 0.62f
        val crownCy = cy - ry * 0.84f
        rotate(degrees = 26f, pivot = Offset(crownCx, crownCy)) {
            val crown = Path().apply {
                moveTo(crownCx - crownW * 0.42f, crownCy + crownH * 0.45f)
                lineTo(crownCx - crownW * 0.50f, crownCy - crownH * 0.30f)
                lineTo(crownCx - crownW * 0.18f, crownCy + crownH * 0.08f)
                lineTo(crownCx, crownCy - crownH * 0.48f)
                lineTo(crownCx + crownW * 0.18f, crownCy + crownH * 0.08f)
                lineTo(crownCx + crownW * 0.50f, crownCy - crownH * 0.30f)
                lineTo(crownCx + crownW * 0.42f, crownCy + crownH * 0.45f)
                close()
            }
            drawPath(crown, Brush.verticalGradient(listOf(AdminGold, AdminAmber)))
        }
    }
}

@Composable
fun AdminCrownIcon(size: Dp = 18.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.14f, h * 0.82f)
            lineTo(w * 0.08f, h * 0.30f)
            lineTo(w * 0.36f, h * 0.56f)
            lineTo(w * 0.50f, h * 0.18f)
            lineTo(w * 0.64f, h * 0.56f)
            lineTo(w * 0.92f, h * 0.30f)
            lineTo(w * 0.86f, h * 0.82f)
            close()
        }
        drawPath(path, Brush.verticalGradient(listOf(AdminGold, AdminAmber)))
    }
}

@Composable
fun AdminWordmark(fontSize: TextUnit = 26.sp, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.ExtraBold)) {
                    append("Berry ")
                }
                withStyle(SpanStyle(color = AdminBlueStart, fontWeight = FontWeight.ExtraBold)) {
                    append("Admin")
                }
            },
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = fontSize, letterSpacing = (-0.5).sp),
            maxLines = 1,
        )
        AdminCrownIcon(
            size = (fontSize.value * 0.72f).dp,
            modifier = Modifier
                .padding(start = 2.dp, bottom = (fontSize.value * 0.42f).dp)
                .rotate(20f),
        )
    }
}

@Composable
fun GoogleGIcon(size: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = this.size.minDimension * 0.19f
        val inset = stroke / 2f
        val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
        val topLeft = Offset(inset, inset)
        drawArc(Color(0xFFEA4335), -150f, 110f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawArc(Color(0xFFFBBC05), 150f, 60f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawArc(Color(0xFF34A853), 35f, 115f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawArc(Color(0xFF4285F4), -4f, 45f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawLine(Color(0xFF4285F4), Offset(this.size.width * 0.50f, this.size.height * 0.50f), Offset(this.size.width - inset, this.size.height * 0.50f), strokeWidth = stroke)
    }
}

@Composable
fun AdminGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    showArrow: Boolean = false,
) {
    val shape = RoundedCornerShape(50)
    val brush = if (enabled) {
        Brush.horizontalGradient(listOf(AdminBlueStart, AdminBlue, AdminBlueEnd))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF28416E), Color(0xFF28416E)))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(shape)
            .background(brush)
            .clickable(enabled = enabled && !loading, onClick = onClick)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.4.dp, modifier = Modifier.size(22.dp))
        } else {
            Text(text = text, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White, maxLines = 1)
            if (showArrow) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.align(Alignment.CenterEnd).size(20.dp),
                )
            }
        }
    }
}

@Composable
fun AdminCardSurface(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            color = AdminCard,
            shape = shape,
            border = BorderStroke(1.dp, AdminCardBorder),
            modifier = modifier.fillMaxWidth(),
            content = content,
        )
    } else {
        Surface(
            color = AdminCard,
            shape = shape,
            border = BorderStroke(1.dp, AdminCardBorder),
            modifier = modifier.fillMaxWidth(),
            content = content,
        )
    }
}

@Composable
fun AdminOfflineBanner(visible: Boolean) {
    AnimatedVisibility(visible = visible) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF3B1A12))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = AdminAmber, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Offline — reconnect to sync changes", style = MaterialTheme.typography.labelSmall, color = AdminGold)
        }
    }
}

@Composable
fun AdminUserAvatar(
    photoData: String?,
    displayName: String,
    size: Dp = 46.dp,
    showOnline: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val trimmed = photoData?.trim().orEmpty()
    val decodedBitmap = remember(trimmed) {
        if (trimmed.isEmpty() || trimmed.startsWith("https://")) {
            null
        } else {
            val raw = if (trimmed.startsWith("data:image/")) trimmed.substringAfter("base64,", "") else trimmed
            if (raw.length < 32) {
                null
            } else {
                runCatching {
                    val bytes = Base64.decode(raw, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }

    val initial = displayName.trim().firstOrNull()?.uppercase() ?: "B"
    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(AdminBlueStart, AdminBlueEnd)))
                .border(1.5.dp, AdminBlueStart.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (size.value * 0.38f).sp,
                ),
                color = Color.White,
            )
            when {
                decodedBitmap != null -> Image(
                    bitmap = decodedBitmap,
                    contentDescription = "$displayName avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
                trimmed.startsWith("https://") -> AsyncImage(
                    model = trimmed,
                    contentDescription = "$displayName avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
            }
        }
        if (showOnline) {
            val dotSize = (size * 0.27f).coerceIn(10.dp, 16.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(AdminNavy)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(AdminOnline),
            )
        }
    }
}

@Composable
fun Sha1InfoCard(
    sha1: String,
    packageName: String? = null,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    Surface(
        color = Color(0xFF0A1B3A),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, AdminBlue.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!packageName.isNullOrBlank()) {
                Text("Package Name", style = MaterialTheme.typography.labelSmall, color = AdminTextMuted)
                Text(
                    text = packageName,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = AdminGold,
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
            Text("Signing SHA-1 Fingerprint", style = MaterialTheme.typography.labelSmall, color = AdminTextMuted)
            Text(
                text = sha1,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                color = AdminBlueStart,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(sha1))
                        onToast("SHA-1 copied")
                    },
                    modifier = Modifier.testTag("admin_copy_sha1"),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_copy), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy SHA-1")
                }
                if (!packageName.isNullOrBlank()) {
                    TextButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(packageName))
                            onToast("Package name copied")
                        },
                        modifier = Modifier.testTag("admin_copy_pkg"),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_copy), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Pkg")
                    }
                }
                TextButton(
                    onClick = { openSafeHttpsUrl(context, FIREBASE_SETTINGS_URL, onToast) },
                    modifier = Modifier.testTag("admin_open_firebase"),
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = stringResource(R.string.cd_open_link), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Firebase")
                }
            }
        }
    }
}
