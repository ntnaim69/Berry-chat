package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.model.ChatWallpaperId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ParticleSeed(
    val x: Float,
    val y: Float,
    val radius: Float,
    val speed: Float,
    val drift: Float,
    val phase: Float,
    val alpha: Float,
)

@Composable
fun AnimeChatBackground(
    wallpaperId: String,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "anime_bg_$wallpaperId")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "anime_phase",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "anime_pulse",
    )

    val seeds = remember(wallpaperId) {
        val rng = Random(wallpaperId.hashCode())
        List(32) {
            ParticleSeed(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                radius = 0.4f + rng.nextFloat() * 0.9f,
                speed = 0.5f + rng.nextFloat() * 1.1f,
                drift = (rng.nextFloat() - 0.5f) * 0.14f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.35f + rng.nextFloat() * 0.55f,
            )
        }
    }

    when (wallpaperId) {
        ChatWallpaperId.ANIME_SAKURA -> SakuraNightCanvas(phase, pulse, seeds, modifier)
        ChatWallpaperId.ANIME_CYBER -> TokyoCyberCanvas(phase, pulse, seeds, modifier)
        ChatWallpaperId.ANIME_STARLIGHT -> MoonlitStarlightCanvas(phase, pulse, seeds, modifier)
        ChatWallpaperId.ANIME_SUNSET -> SkyDuskCanvas(phase, pulse, seeds, modifier)
        ChatWallpaperId.ANIME_SPIRIT -> SpiritForestCanvas(phase, pulse, seeds, modifier)
        else -> Box(modifier = modifier.fillMaxSize().background(Color(0xFF0A1228)))
    }
}

@Composable
private fun SakuraNightCanvas(
    phase: Float,
    pulse: Float,
    seeds: List<ParticleSeed>,
    modifier: Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF1A0F33), Color(0xFF3D1A4A), Color(0xFF7B3160), Color(0xFF2B1237)),
            ),
        )
        // Soft glowing moon behind petals
        val moonCenter = Offset(w * 0.76f, h * 0.2f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0x55FFD6EA), Color(0x22FF9FCC), Color.Transparent),
                center = moonCenter,
                radius = w * 0.42f * pulse,
            ),
            radius = w * 0.42f * pulse,
            center = moonCenter,
        )
        drawCircle(
            color = Color(0xFFFFEDF5),
            radius = w * 0.085f,
            center = moonCenter,
        )
        // Falling sakura petals
        seeds.forEach { s ->
            val py = ((s.y + phase * s.speed) % 1.15f - 0.08f) * h
            val px = ((s.x + sin(phase * 2f * PI + s.phase).toFloat() * 0.06f + phase * s.drift + 1f) % 1f) * w
            val petalSize = (6f + s.radius * 9f) * density / 2.2f
            val angle = (phase * 360f * s.speed + s.phase * 57f) % 360f
            rotate(degrees = angle, pivot = Offset(px, py)) {
                val path = Path().apply {
                    moveTo(px, py - petalSize * 0.6f)
                    cubicTo(
                        px + petalSize * 0.9f, py - petalSize * 0.2f,
                        px + petalSize * 0.7f, py + petalSize * 0.8f,
                        px, py + petalSize * 0.55f,
                    )
                    cubicTo(
                        px - petalSize * 0.7f, py + petalSize * 0.8f,
                        px - petalSize * 0.9f, py - petalSize * 0.2f,
                        px, py - petalSize * 0.6f,
                    )
                    close()
                }
                drawPath(path, color = Color(0xFFFFC1DF).copy(alpha = s.alpha * 0.72f))
            }
        }
    }
}

@Composable
private fun TokyoCyberCanvas(
    phase: Float,
    pulse: Float,
    seeds: List<ParticleSeed>,
    modifier: Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF05061B), Color(0xFF140B3D), Color(0xFF082244), Color(0xFF050918)),
            ),
        )
        // Neon horizon glow
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0x44FF2D95), Color(0x1100E5FF), Color.Transparent),
                center = Offset(w * 0.2f, h * 0.35f),
                radius = w * 0.6f * pulse,
            ),
            radius = w * 0.6f * pulse,
            center = Offset(w * 0.2f, h * 0.35f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0x4400E5FF), Color(0x118B5CF6), Color.Transparent),
                center = Offset(w * 0.85f, h * 0.68f),
                radius = w * 0.55f * pulse,
            ),
            radius = w * 0.55f * pulse,
            center = Offset(w * 0.85f, h * 0.68f),
        )
        // Subtle animated perspective grid at bottom
        val horizon = h * 0.72f
        val lineCount = 8
        for (i in 0 until lineCount) {
            val t = ((i.toFloat() / lineCount) + phase * 1.0f) % 1f
            val y = horizon + (h - horizon) * (t * t)
            drawLine(
                color = Color(0xFF00E5FF).copy(alpha = 0.08f + t * 0.14f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.5f,
            )
        }
        // Diagonal anime neon rain streaks
        seeds.take(24).forEach { s ->
            val t = (phase * (s.speed + 1.2f) + s.y) % 1.2f - 0.1f
            val startX = s.x * w - t * w * 0.12f
            val startY = t * h
            val len = 28f + s.radius * 46f
            val col = if (s.phase > PI) Color(0xFF00E5FF) else Color(0xFFFF4FD8)
            drawLine(
                color = col.copy(alpha = s.alpha * 0.42f),
                start = Offset(startX, startY),
                end = Offset(startX - len * 0.14f, startY + len),
                strokeWidth = 1.8f,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun MoonlitStarlightCanvas(
    phase: Float,
    pulse: Float,
    seeds: List<ParticleSeed>,
    modifier: Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF03081C), Color(0xFF0C1E4F), Color(0xFF17366E), Color(0xFF061028)),
            ),
        )
        // Crescent anime moon
        val mCenter = Offset(w * 0.72f, h * 0.19f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0x557AD7FF), Color(0x1E38BDF8), Color.Transparent),
                center = mCenter,
                radius = w * 0.36f * pulse,
            ),
            radius = w * 0.36f * pulse,
            center = mCenter,
        )
        drawCircle(color = Color(0xFFE0F4FF), radius = w * 0.08f, center = mCenter)
        drawCircle(color = Color(0xFF0B1C49), radius = w * 0.068f, center = Offset(mCenter.x + w * 0.025f, mCenter.y - w * 0.014f))

        // Twinkling stars
        seeds.forEach { s ->
            val twinkle = 0.35f + 0.65f * ((sin(phase * 2f * PI * 2f + s.phase) + 1.0) / 2.0).toFloat()
            val pos = Offset(s.x * w, s.y * h * 0.85f)
            drawCircle(
                color = Color(0xFFD6F0FF).copy(alpha = s.alpha * twinkle),
                radius = 1.6f + s.radius * 2.8f,
                center = pos,
            )
        }
        // Two shooting comets sweeping diagonally
        for (i in 0..1) {
            val localP = ((phase * 1.4f + i * 0.5f) % 1f)
            if (localP < 0.45f) {
                val progress = localP / 0.45f
                val headX = w * (0.12f + i * 0.38f + progress * 0.75f)
                val headY = h * (0.08f + i * 0.18f + progress * 0.32f)
                val tailX = headX - w * 0.18f
                val tailY = headY - h * 0.08f
                val fade = (1f - progress).coerceIn(0f, 1f)
                drawLine(
                    brush = Brush.linearGradient(
                        listOf(Color.Transparent, Color(0xFF7DD3FC).copy(alpha = fade * 0.75f), Color.White.copy(alpha = fade)),
                        start = Offset(tailX, tailY),
                        end = Offset(headX, headY),
                    ),
                    start = Offset(tailX, tailY),
                    end = Offset(headX, headY),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round,
                )
            }
        }
        // Distant mountain silhouette
        val mountain = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.86f)
            lineTo(w * 0.24f, h * 0.79f)
            lineTo(w * 0.5f, h * 0.84f)
            lineTo(w * 0.76f, h * 0.76f)
            lineTo(w, h * 0.83f)
            lineTo(w, h)
            close()
        }
        drawPath(mountain, color = Color(0xFF040B1F).copy(alpha = 0.75f))
    }
}

@Composable
private fun SkyDuskCanvas(
    phase: Float,
    pulse: Float,
    seeds: List<ParticleSeed>,
    modifier: Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF1F0E35), Color(0xFF6B2358), Color(0xFFD96948), Color(0xFFF3B36C)),
            ),
        )
        // Setting sun glow
        val sunCenter = Offset(w * 0.5f, h * 0.68f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0x66FFE2A8), Color(0x28FF855F), Color.Transparent),
                center = sunCenter,
                radius = w * 0.6f * pulse,
            ),
            radius = w * 0.6f * pulse,
            center = sunCenter,
        )
        // Drifting anime clouds
        for (i in 0..4) {
            val cy = h * (0.2f + i * 0.14f)
            val cx = (((i * 0.29f) + phase * (0.2f + (i % 2) * 0.12f)) % 1.3f - 0.15f) * w
            val cw = w * (0.42f + (i % 3) * 0.14f)
            val ch = 22f + (i % 2) * 14f
            drawOval(
                color = Color(0xFFFFD8C4).copy(alpha = 0.16f + (i % 2) * 0.06f),
                topLeft = Offset(cx - cw / 2f, cy - ch / 2f),
                size = Size(cw, ch),
            )
        }
        // Floating golden embers / dust
        seeds.take(20).forEach { s ->
            val py = ((1f - ((s.y + phase * s.speed * 0.7f) % 1f)) * h)
            val px = ((s.x + sin(phase * 2f * PI + s.phase).toFloat() * 0.04f + 1f) % 1f) * w
            drawCircle(
                color = Color(0xFFFFEAB8).copy(alpha = s.alpha * 0.58f),
                radius = 2f + s.radius * 3.5f,
                center = Offset(px, py),
            )
        }
    }
}

@Composable
private fun SpiritForestCanvas(
    phase: Float,
    pulse: Float,
    seeds: List<ParticleSeed>,
    modifier: Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF03141D), Color(0xFF093446), Color(0xFF10565B), Color(0xFF062028)),
            ),
        )
        // Soft mystic mist orbs
        val orb1 = Offset(w * (0.3f + 0.08f * cos(phase * 2f * PI).toFloat()), h * 0.32f)
        val orb2 = Offset(w * (0.72f + 0.08f * sin(phase * 2f * PI).toFloat()), h * 0.65f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0x364EF2D2), Color.Transparent),
                center = orb1,
                radius = w * 0.45f * pulse,
            ),
            radius = w * 0.45f * pulse,
            center = orb1,
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0x3038BDF8), Color.Transparent),
                center = orb2,
                radius = w * 0.45f * pulse,
            ),
            radius = w * 0.45f * pulse,
            center = orb2,
        )
        // Floating spirit fireflies
        seeds.forEach { s ->
            val py = ((s.y - phase * s.speed * 0.55f + 2f) % 1f) * h
            val px = ((s.x + sin(phase * 2f * PI + s.phase).toFloat() * 0.06f + 1f) % 1f) * w
            val glow = 0.45f + 0.55f * ((sin(phase * 4f * PI + s.phase) + 1.0) / 2.0).toFloat()
            val radius = 2.5f + s.radius * 4.5f
            val tint = if (s.phase > PI) Color(0xFF6EFCE0) else Color(0xFFB5FFAB)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(tint.copy(alpha = glow * 0.85f), tint.copy(alpha = 0f)),
                    center = Offset(px, py),
                    radius = radius * 3.2f,
                ),
                radius = radius * 3.2f,
                center = Offset(px, py),
            )
            drawCircle(
                color = Color.White.copy(alpha = glow),
                radius = radius * 0.65f,
                center = Offset(px, py),
            )
        }
    }
}
