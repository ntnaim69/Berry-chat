package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.BerryLogoMark
import com.example.ui.components.BerryWordmark
import com.example.ui.theme.BerryNeonBlue
import com.example.ui.theme.BerryNeonCyan
import com.example.ui.theme.ObsidianNavy

@Composable
fun SplashScreen(
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "splash")
    val pulse by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "spin",
    )
    val floatY by infinite.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "floatY",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("splash_screen")
            .background(ObsidianNavy),
    ) {
        // Moonlit silhouette artwork matching the reference mockup
        Image(
            painter = painterResource(id = R.drawable.img_splash_moon_1797486022480),
            contentDescription = stringResource(R.string.cd_splash_art),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        // Subtle atmospheric scrim for logo legibility in upper half and footer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ObsidianNavy.copy(alpha = 0.85f),
                        0.42f to Color(0xFF041438).copy(alpha = 0.55f),
                        0.68f to Color.Transparent,
                        0.88f to ObsidianNavy.copy(alpha = 0.72f),
                        1.0f to ObsidianNavy.copy(alpha = 0.96f),
                    ),
                ),
        )

        // Upper-center brand emblem + Berry Chat wordmark + tagline
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 86.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = BerryNeonBlue,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = (-22).dp, y = (-10 + floatY).dp)
                        .rotate(-18f)
                        .size(18.dp)
                        .alpha(0.88f),
                )
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = BerryNeonCyan,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 18.dp, y = (-12 - floatY).dp)
                        .rotate(16f)
                        .size(16.dp)
                        .alpha(0.82f),
                )
                BerryLogoMark(
                    size = 152.dp,
                    showCrown = true,
                    glow = true,
                    invertedOnDark = true,
                    modifier = Modifier.scale(pulse),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            BerryWordmark(
                fontSize = 38.sp,
                darkSurface = true,
                showHeart = true,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(R.string.berry_tagline),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.2.sp,
                    ),
                    color = Color.White.copy(alpha = 0.90f),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = BerryNeonBlue,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        // Bottom glowing circular loading spinner + Loading... label
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(modifier = Modifier.size(30.dp)) {
                val stroke = 3.dp.toPx()
                drawCircle(
                    color = Color.White.copy(alpha = 0.16f),
                    style = Stroke(width = stroke),
                )
                drawArc(
                    brush = Brush.sweepGradient(listOf(Color.Transparent, BerryNeonCyan, BerryNeonBlue)),
                    startAngle = spin,
                    sweepAngle = 250f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Loading...",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = Color.White.copy(alpha = 0.92f),
            )
        }
    }
}
