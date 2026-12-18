package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BadgeRed
import com.example.ui.theme.BerryNeonBlue
import com.example.ui.theme.BerryNeonCyan
import com.example.ui.theme.InkMutedBlue

/**
 * Translucent layered liquid-glass surface that renders cleanly on API 24+
 * without relying on RenderEffect backdrop blur.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    tintColor: Color = Color(0xFF0A1A3A),
    tintAlpha: Float = 0.72f,
    borderAlpha: Float = 0.42f,
    elevation: Dp = 12.dp,
    highlightTop: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val bodyBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to Color.White.copy(alpha = 0.16f),
            0.30f to tintColor.copy(alpha = (tintAlpha + 0.06f).coerceAtMost(0.95f)),
            1.0f to tintColor.copy(alpha = (tintAlpha + 0.14f).coerceAtMost(0.96f)),
        ),
    )
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = borderAlpha),
            BerryNeonCyan.copy(alpha = borderAlpha * 0.65f),
            Color.White.copy(alpha = borderAlpha * 0.18f),
            BerryNeonBlue.copy(alpha = borderAlpha * 0.45f),
        ),
    )

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = BerryNeonBlue.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.65f),
            )
            .clip(shape)
            .background(bodyBrush)
            .border(width = 1.dp, brush = rimBrush, shape = shape),
    ) {
        if (highlightTop) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.76f)
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.55f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
        }
        content()
    }
}

/**
 * Circular frosted liquid-glass icon button with a guaranteed 48.dp touch target.
 */
@Composable
fun LiquidGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visualSize: Dp = 40.dp,
    iconSize: Dp = 22.dp,
    tint: Color = Color.White,
    tintColor: Color = Color(0xFF0A1A3A),
    tintAlpha: Float = 0.55f,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = 24.dp, color = BerryNeonCyan),
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.22f),
                            tintColor.copy(alpha = tintAlpha),
                        ),
                    ),
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.48f),
                            BerryNeonCyan.copy(alpha = 0.20f),
                        ),
                    ),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

data class LiquidNavItem(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
    val badgeCount: Long = 0L,
    val testTag: String,
    val onClick: () -> Unit,
)

/**
 * Floating liquid-glass bottom navigation dock with a spring-animated sliding
 * active capsule indicator and subtle active glow.
 */
@Composable
fun LiquidGlassBottomNav(
    items: List<LiquidNavItem>,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val clampedIndex = selectedIndex.coerceIn(0, items.lastIndex)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(32.dp),
            tintColor = Color(0xFF07132E),
            tintAlpha = 0.78f,
            borderAlpha = 0.50f,
            elevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .heightIn(min = 66.dp),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                val slotWidth = maxWidth / items.size
                val indicatorOffset by animateDpAsState(
                    targetValue = slotWidth * clampedIndex,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "liquidNavOffset",
                )

                // Sliding active liquid-glass capsule pill
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(slotWidth)
                        .height(54.dp)
                        .padding(horizontal = 2.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    BerryNeonCyan.copy(alpha = 0.28f),
                                    BerryNeonBlue.copy(alpha = 0.24f),
                                    Color.White.copy(alpha = 0.08f),
                                ),
                            ),
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.58f),
                                    BerryNeonCyan.copy(alpha = 0.35f),
                                    Color.Transparent,
                                ),
                            ),
                            shape = RoundedCornerShape(26.dp),
                        ),
                ) {
                    // Subtle inner top specular glint on active pill
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth(0.55f)
                            .height(1.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.75f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )
                }

                // Nav items row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items.forEachIndexed { index, item ->
                        val isSelected = index == selectedIndex
                        val iconTint by animateColorAsState(
                            targetValue = if (isSelected) Color.White else InkMutedBlue,
                            animationSpec = tween(durationMillis = 180),
                            label = "navIconTint$index",
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.12f else 0.96f,
                            animationSpec = spring(
                                dampingRatio = 0.62f,
                                stiffness = Spring.StiffnessMedium,
                            ),
                            label = "navIconScale$index",
                        )
                        val interactionSource = remember { MutableInteractionSource() }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(26.dp))
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = ripple(bounded = true, color = BerryNeonCyan),
                                    role = Role.Tab,
                                    onClick = item.onClick,
                                )
                                .testTag(item.testTag),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.radialGradient(
                                                    listOf(
                                                        BerryNeonCyan.copy(alpha = 0.35f),
                                                        Color.Transparent,
                                                    ),
                                                ),
                                            ),
                                    )
                                }
                                Icon(
                                    imageVector = if (isSelected) item.selectedIcon else item.icon,
                                    contentDescription = item.label,
                                    tint = iconTint,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .scale(iconScale),
                                )
                                if (item.badgeCount > 0L) {
                                    Box(
                                        modifier = Modifier
                                            .offset(x = 8.dp, y = (-5).dp)
                                            .widthIn(min = 17.dp)
                                            .height(17.dp)
                                            .clip(CircleShape)
                                            .background(BadgeRed)
                                            .border(1.dp, Color(0xFF07132E), CircleShape)
                                            .padding(horizontal = 4.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = if (item.badgeCount > 99) "99" else item.badgeCount.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = Color.White,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (isSelected) BerryNeonCyan else InkMutedBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
