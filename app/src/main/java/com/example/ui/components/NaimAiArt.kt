package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.ChatWallpaperId
import com.example.model.chatWallpaperById

private val NaimAiSweepColors = listOf(
    Color(0xFF00E5FF),
    Color(0xFF006EFF),
    Color(0xFF5B4BFF),
    Color(0xFFA855F7),
    Color(0xFFEC4899),
    Color(0xFF00C6FF),
    Color(0xFF00E5FF),
)

@Composable
fun NaimAiOrb(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "naimAiOrb")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbAngle",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orbPulse",
    )

    Canvas(modifier = modifier.size(size)) {
        val diameter = this.size.minDimension
        val radius = diameter / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        // Soft ambient glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF5B4BFF).copy(alpha = 0.42f),
                    Color(0xFF00E5FF).copy(alpha = 0.16f),
                    Color.Transparent,
                ),
                center = center,
                radius = radius * 1.15f * pulse,
            ),
            radius = radius * 1.15f * pulse,
            center = center,
        )

        // Inner dark core for crisp ring contrast
        drawCircle(
            color = Color(0xFF060E20).copy(alpha = 0.72f),
            radius = radius * 0.72f,
            center = center,
        )

        // Rotating iridescent gradient ring
        val strokeWidth = (diameter * 0.17f).coerceAtLeast(3.dp.toPx())
        rotate(degrees = angle, pivot = center) {
            drawCircle(
                brush = Brush.sweepGradient(colors = NaimAiSweepColors, center = center),
                radius = radius - strokeWidth * 0.75f,
                center = center,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
            // Bright highlight arc on one edge
            drawArc(
                color = Color.White.copy(alpha = 0.55f),
                startAngle = 210f,
                sweepAngle = 54f,
                useCenter = false,
                style = Stroke(width = strokeWidth * 0.36f, cap = StrokeCap.Round),
                topLeft = Offset(
                    center.x - (radius - strokeWidth * 0.75f),
                    center.y - (radius - strokeWidth * 0.75f),
                ),
                size = androidx.compose.ui.geometry.Size(
                    (radius - strokeWidth * 0.75f) * 2f,
                    (radius - strokeWidth * 0.75f) * 2f,
                ),
            )
        }

        // Subtle center sparkle dot
        drawCircle(
            color = Color(0xFF7CEEFF).copy(alpha = 0.85f * pulse.coerceAtMost(1f)),
            radius = (diameter * 0.065f).coerceAtLeast(1.5.dp.toPx()),
            center = center,
        )
    }
}

@Composable
fun ChatWallpaperBackground(
    wallpaperId: String?,
    wallpaperData: String?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val defaultBg = MaterialTheme.colorScheme.background
    val customBitmap = remember(wallpaperId, wallpaperData) {
        if (wallpaperId == ChatWallpaperId.CUSTOM && !wallpaperData.isNullOrBlank()) {
            decodeBase64ImageBitmap(wallpaperData)
        } else null
    }

    Box(modifier = modifier) {
        when {
            customBitmap != null -> {
                Image(
                    bitmap = customBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f)),
                )
            }
            wallpaperId.isNullOrBlank() || wallpaperId == ChatWallpaperId.DEFAULT -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(defaultBg),
                )
            }
            ChatWallpaperId.isAnime(wallpaperId) -> {
                AnimeChatBackground(
                    wallpaperId = wallpaperId.orEmpty(),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                val preset = chatWallpaperById(wallpaperId)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(preset.colors)),
                )
                if (wallpaperId == ChatWallpaperId.MIDNIGHT_STARS) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stars = listOf(
                            0.12f to 0.08f, 0.28f to 0.16f, 0.64f to 0.11f, 0.82f to 0.19f,
                            0.19f to 0.34f, 0.48f to 0.28f, 0.76f to 0.38f, 0.91f to 0.46f,
                            0.09f to 0.56f, 0.36f to 0.62f, 0.67f to 0.59f, 0.84f to 0.72f,
                            0.22f to 0.81f, 0.53f to 0.78f, 0.74f to 0.89f, 0.15f to 0.92f,
                        )
                        stars.forEachIndexed { idx, (fx, fy) ->
                            val r = if (idx % 3 == 0) 2.2.dp.toPx() else 1.2.dp.toPx()
                            drawCircle(
                                color = Color.White.copy(alpha = if (idx % 2 == 0) 0.55f else 0.3f),
                                radius = r,
                                center = Offset(size.width * fx, size.height * fy),
                            )
                        }
                    }
                }
            }
        }
        content()
    }
}
