package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import com.example.R
import com.example.ui.theme.AuthWaveBlue
import com.example.ui.theme.BerryBlue
import com.example.ui.theme.BerryCrownAmber
import com.example.ui.theme.BerryCrownGold
import com.example.ui.theme.BerryHeartPink
import com.example.ui.theme.BerryMessengerEnd
import com.example.ui.theme.BerryMessengerStart
import com.example.ui.theme.BerryNeonBlue
import com.example.ui.theme.BerryNeonCyan
import com.example.ui.theme.InkNavy

private const val FIREBASE_SETTINGS_URL =
    "https://console.firebase.google.com/project/gen-lang-client-0923745394/settings/general"

@Composable
fun BerryLogoMark(
    size: Dp = 76.dp,
    showCrown: Boolean = false,
    glow: Boolean = true,
    invertedOnDark: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.48f
        val cy = h * if (showCrown) 0.56f else 0.50f
        val rx = w * if (showCrown) 0.38f else 0.42f
        val ry = h * if (showCrown) 0.35f else 0.39f

        if (glow) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (invertedOnDark) BerryNeonCyan else BerryMessengerStart).copy(alpha = if (invertedOnDark) 0.45f else 0.28f),
                        BerryNeonBlue.copy(alpha = 0.10f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = w * 0.62f,
                ),
                radius = w * 0.62f,
                center = Offset(cx, cy),
            )
        }

        // Speech bubble body + bottom-left tail
        val bubbleBrush = if (invertedOnDark) {
            Brush.verticalGradient(listOf(Color.White, Color(0xFFE8F4FF)))
        } else {
            Brush.linearGradient(
                colors = listOf(BerryMessengerEnd, BerryMessengerStart, BerryBlue),
                start = Offset(cx - rx, cy - ry),
                end = Offset(cx + rx, cy + ry),
            )
        }

        drawOval(
            brush = bubbleBrush,
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f),
        )

        val tail = Path().apply {
            moveTo(cx - rx * 0.58f, cy + ry * 0.64f)
            lineTo(cx - rx * 0.72f, cy + ry * 1.12f)
            lineTo(cx - rx * 0.16f, cy + ry * 0.88f)
            close()
        }
        drawPath(path = tail, brush = bubbleBrush)

        if (invertedOnDark) {
            // Inner blue ring to match the glowing white-outlined splash logo
            val innerBrush = Brush.linearGradient(
                colors = listOf(BerryMessengerEnd, BerryBlue),
                start = Offset(cx - rx * 0.7f, cy - ry * 0.7f),
                end = Offset(cx + rx * 0.7f, cy + ry * 0.7f),
            )
            drawOval(
                brush = innerBrush,
                topLeft = Offset(cx - rx * 0.72f, cy - ry * 0.72f),
                size = Size(rx * 1.44f, ry * 1.44f),
            )
        }

        // Crisp lightning bolt
        val bolt = Path().apply {
            moveTo(cx - rx * 0.48f, cy + ry * 0.22f)
            lineTo(cx - rx * 0.08f, cy - ry * 0.26f)
            lineTo(cx + rx * 0.12f, cy - ry * 0.04f)
            lineTo(cx + rx * 0.48f, cy - ry * 0.24f)
            lineTo(cx + rx * 0.08f, cy + ry * 0.24f)
            lineTo(cx - rx * 0.12f, cy + ry * 0.03f)
            close()
        }
        drawPath(path = bolt, color = Color.White)

        // Optional tilted golden crown resting on top-right
        if (showCrown) {
            val crownW = w * 0.34f
            val crownH = h * 0.20f
            val crownCx = cx + rx * 0.62f
            val crownCy = cy - ry * 0.84f
            rotate(degrees = 26f, pivot = Offset(crownCx, crownCy)) {
                val crownPath = Path().apply {
                    moveTo(crownCx - crownW * 0.42f, crownCy + crownH * 0.45f)
                    lineTo(crownCx - crownW * 0.50f, crownCy - crownH * 0.30f)
                    lineTo(crownCx - crownW * 0.18f, crownCy + crownH * 0.08f)
                    lineTo(crownCx, crownCy - crownH * 0.48f)
                    lineTo(crownCx + crownW * 0.18f, crownCy + crownH * 0.08f)
                    lineTo(crownCx + crownW * 0.50f, crownCy - crownH * 0.30f)
                    lineTo(crownCx + crownW * 0.42f, crownCy + crownH * 0.45f)
                    close()
                }
                drawPath(
                    path = crownPath,
                    brush = Brush.verticalGradient(listOf(BerryCrownGold, BerryCrownAmber)),
                )
                val dotR = w * 0.022f
                drawCircle(BerryCrownGold, dotR, Offset(crownCx - crownW * 0.50f, crownCy - crownH * 0.38f))
                drawCircle(Color(0xFFFFE57F), dotR * 1.15f, Offset(crownCx, crownCy - crownH * 0.56f))
                drawCircle(BerryCrownGold, dotR, Offset(crownCx + crownW * 0.50f, crownCy - crownH * 0.38f))
            }
        }
    }
}

@Composable
fun MiniCrownIcon(
    size: Dp = 18.dp,
    modifier: Modifier = Modifier,
) {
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
        drawPath(
            path = path,
            brush = Brush.verticalGradient(listOf(BerryCrownGold, BerryCrownAmber)),
        )
    }
}

@Composable
fun BerryWordmark(
    fontSize: TextUnit = 32.sp,
    darkSurface: Boolean = false,
    showCrown: Boolean = false,
    showHeart: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = if (darkSurface) Color.White else InkNavy,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                ) {
                    append("Berry ")
                }
                withStyle(
                    SpanStyle(
                        color = if (darkSurface) BerryNeonBlue else BerryBlue,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                ) {
                    append("Chat")
                }
            },
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = fontSize,
                letterSpacing = (-0.6).sp,
                fontWeight = FontWeight.ExtraBold,
            ),
            maxLines = 1,
        )
        if (showCrown) {
            MiniCrownIcon(
                size = (fontSize.value * 0.72f).dp,
                modifier = Modifier
                    .padding(start = 1.dp, bottom = (fontSize.value * 0.45f).dp)
                    .rotate(22f),
            )
        }
        if (showHeart) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = BerryHeartPink,
                modifier = Modifier
                    .size((fontSize.value * 0.56f).dp)
                    .rotate(14f),
            )
        }
    }
}

@Composable
fun AuthWaveBackground(
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFF6F9FF)),
    ) {
        val w = size.width
        val h = size.height

        // Top-right soft organic blue wave
        val topRight = Path().apply {
            moveTo(w * 0.58f, 0f)
            cubicTo(w * 0.62f, h * 0.12f, w * 0.80f, h * 0.14f, w * 0.84f, h * 0.24f)
            cubicTo(w * 0.88f, h * 0.30f, w * 0.96f, h * 0.28f, w, h * 0.24f)
            lineTo(w, 0f)
            close()
        }
        drawPath(
            path = topRight,
            brush = Brush.linearGradient(
                colors = listOf(AuthWaveBlue.copy(alpha = 0.42f), Color(0xFF4D9FFF).copy(alpha = 0.55f)),
                start = Offset(w * 0.6f, 0f),
                end = Offset(w, h * 0.26f),
            ),
        )
        drawCircle(AuthWaveBlue.copy(alpha = 0.45f), w * 0.018f, Offset(w * 0.72f, h * 0.14f))
        drawCircle(Color(0xFF5FA8FF).copy(alpha = 0.38f), w * 0.012f, Offset(w * 0.77f, h * 0.165f))

        // Bottom-left soft blue wave
        val bottomLeft = Path().apply {
            moveTo(0f, h * 0.80f)
            cubicTo(w * 0.16f, h * 0.82f, w * 0.18f, h * 0.94f, w * 0.34f, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = bottomLeft,
            brush = Brush.linearGradient(
                colors = listOf(AuthWaveBlue.copy(alpha = 0.38f), Color(0xFF4D9FFF).copy(alpha = 0.48f)),
                start = Offset(0f, h * 0.8f),
                end = Offset(w * 0.32f, h),
            ),
        )
        drawCircle(AuthWaveBlue.copy(alpha = 0.35f), w * 0.016f, Offset(w * 0.20f, h * 0.86f))

        // Bottom-right accent wave
        val bottomRight = Path().apply {
            moveTo(w, h * 0.88f)
            cubicTo(w * 0.88f, h * 0.90f, w * 0.84f, h * 0.96f, w * 0.72f, h)
            lineTo(w, h)
            close()
        }
        drawPath(
            path = bottomRight,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF5EA8FF).copy(alpha = 0.45f), AuthWaveBlue.copy(alpha = 0.28f)),
                start = Offset(w, h * 0.88f),
                end = Offset(w * 0.72f, h),
            ),
        )
    }
}

@Composable
fun BerryPrimaryGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingText: String = "Please wait…",
    showArrow: Boolean = true,
) {
    val shape = RoundedCornerShape(50)
    val gradient = Brush.horizontalGradient(listOf(BerryMessengerStart, BerryMessengerEnd))
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .shadow(
                elevation = if (enabled) 10.dp else 0.dp,
                shape = shape,
                ambientColor = BerryBlue.copy(alpha = 0.35f),
                spotColor = BerryBlue.copy(alpha = 0.45f),
            )
            .clip(shape)
            .background(if (enabled) gradient else Brush.horizontalGradient(listOf(Color(0xFFA8C6F5), Color(0xFFA8C6F5))))
            .alpha(if (enabled) 1f else 0.85f)
            .clickable(enabled = enabled && !loading, onClick = onClick)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.4.dp,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = loadingText,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
            }
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
            )
            if (showArrow) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(20.dp),
                )
            }
        }
    }
}

@Composable
fun GoogleGLogo(
    size: Dp = 22.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = this.size.minDimension * 0.19f
        val inset = stroke / 2f
        val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
        val topLeft = Offset(inset, inset)
        // Red (top)
        drawArc(Color(0xFFEA4335), startAngle = -150f, sweepAngle = 110f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        // Yellow (left)
        drawArc(Color(0xFFFBBC05), startAngle = 150f, sweepAngle = 60f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        // Green (bottom)
        drawArc(Color(0xFF34A853), startAngle = 35f, sweepAngle = 115f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        // Blue (right)
        drawArc(Color(0xFF4285F4), startAngle = -4f, sweepAngle = 45f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        // Horizontal bar of G
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(this.size.width * 0.50f, this.size.height * 0.50f),
            end = Offset(this.size.width - inset, this.size.height * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Butt,
        )
    }
}

@Composable
fun Sha1DiagnosticBanner(
    sha1: String,
    onCopied: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    Surface(
        color = Color(0xFFEFF6FF),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("sha1_diagnostic_banner"),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "App Signing SHA-1 (for Firebase Console)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = InkNavy,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = sha1,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                ),
                color = BerryBlue,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(sha1))
                        onCopied()
                    },
                    modifier = Modifier.testTag("copy_sha1_button"),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_copy_sha1), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy SHA-1", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(
                    onClick = { openSafeHttpsUrl(context, FIREBASE_SETTINGS_URL) {} },
                    modifier = Modifier.testTag("open_firebase_console_button"),
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open Firebase", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
