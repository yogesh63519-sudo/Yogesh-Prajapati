package com.example.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.HoverboardStyle
import com.example.game.PowerUpType
import com.example.game.RunnerOutfit
import com.example.ui.theme.CoinAmber
import com.example.ui.theme.CoinGold
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.SurfaceGlass
import com.example.ui.theme.WarmWhite
import kotlin.math.sin

/**
 * Tactile arcade button with crisp bottom bevel and bouncy spring press state.
 */
@Composable
fun ArcadeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    bottomLipColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = WarmWhite,
    icon: ImageVector? = null,
    testTag: String = ""
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "arcade_btn_scale"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .heightIn(min = 54.dp)
            .shadow(elevation = 8.dp, shape = RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(bottomLipColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(bottom = if (pressed) 2.dp else 5.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 49.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(containerColor.copy(alpha = 1f), containerColor)
                    )
                )
                .border(
                    width = 1.5.dp,
                    color = Color.White.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 17.sp),
                    color = contentColor
                )
            }
        }
    }
}

@Composable
fun GlassStatPill(
    value: String,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier,
    accentLabel: String? = null
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(SurfaceGlass)
            .border(1.2.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(iconTint.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(15.dp)
            )
        }
        Spacer(Modifier.width(6.dp))
        Column {
            if (accentLabel != null) {
                Text(
                    text = accentLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp, lineHeight = 10.sp),
                    color = iconTint
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                color = WarmWhite
            )
        }
    }
}

@Composable
fun CoinBadge(amount: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceGlass)
            .border(1.2.dp, CoinGold.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.MonetizationOn,
            contentDescription = null,
            tint = CoinGold,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = "$amount",
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
            color = CoinGold
        )
    }
}

@Composable
fun PowerUpTimerBar(
    type: PowerUpType,
    fraction: Float,
    remainingSec: Float,
    modifier: Modifier = Modifier
) {
    val icon = when (type) {
        PowerUpType.MAGNET -> Icons.Rounded.Bolt
        PowerUpType.SHIELD -> Icons.Rounded.Shield
        PowerUpType.MULTIPLIER -> Icons.Rounded.Star
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceGlass)
            .border(1.dp, type.color.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(type.color),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = type.displayName,
                tint = MidnightNavy,
                modifier = Modifier.size(14.dp)
            )
        }
        Spacer(Modifier.width(7.dp))
        Column(modifier = Modifier.width(86.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = type.displayName,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                    color = WarmWhite
                )
                Text(
                    text = "${remainingSec.toInt() + 1}s",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                    color = type.glowColor
                )
            }
            Spacer(Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceIn(0f, 1f))
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(type.color)
                )
            }
        }
    }
}

/**
 * Animated mini-preview of the selected runner outfit and hoverboard for the Shop & Start screen.
 */
@Composable
fun RunnerSkinPreview(
    outfit: RunnerOutfit,
    board: HoverboardStyle,
    modifier: Modifier = Modifier,
    timeOffset: Float = 0f,
    contentDesc: String = "Runner skin preview"
) {
    Canvas(
        modifier = modifier.semantics { contentDescription = contentDesc }
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val s = minOf(w, h) * 0.34f
        val bob = sin(timeOffset * 3.5f) * s * 0.08f
        val boardY = h * 0.78f + bob

        // Spotlight ring under board
        drawOval(
            color = board.glow.copy(alpha = 0.35f),
            topLeft = Offset(cx - s * 1.1f, h * 0.80f),
            size = Size(s * 2.2f, s * 0.45f)
        )

        // Hoverboard deck
        val boardW = s * 1.95f
        val boardH = s * 0.38f
        drawRoundRect(
            color = board.deckEdge,
            topLeft = Offset(cx - boardW * 0.5f, boardY - boardH * 0.2f),
            size = Size(boardW, boardH),
            cornerRadius = CornerRadius(boardH * 0.6f, boardH * 0.6f)
        )
        drawRoundRect(
            color = board.deckTop,
            topLeft = Offset(cx - boardW * 0.46f, boardY - boardH * 0.42f),
            size = Size(boardW * 0.92f, boardH * 0.7f),
            cornerRadius = CornerRadius(boardH * 0.5f, boardH * 0.5f)
        )
        drawRect(
            color = board.railStripe,
            topLeft = Offset(cx - boardW * 0.1f, boardY - boardH * 0.42f),
            size = Size(boardW * 0.2f, boardH * 0.68f)
        )

        // Runner character
        val bottom = boardY - boardH * 0.34f
        val legH = s * 0.76f
        val torsoH = s * 0.9f
        val torsoW = s * 0.82f

        // Shoes
        drawRoundRect(
            color = outfit.shoe,
            topLeft = Offset(cx - torsoW * 0.46f, bottom - s * 0.18f),
            size = Size(torsoW * 0.38f, s * 0.22f),
            cornerRadius = CornerRadius(8f, 8f)
        )
        drawRoundRect(
            color = outfit.shoe,
            topLeft = Offset(cx + torsoW * 0.08f, bottom - s * 0.18f),
            size = Size(torsoW * 0.38f, s * 0.22f),
            cornerRadius = CornerRadius(8f, 8f)
        )
        // Pants
        drawRoundRect(
            color = outfit.pants,
            topLeft = Offset(cx - torsoW * 0.42f, bottom - legH),
            size = Size(torsoW * 0.34f, legH),
            cornerRadius = CornerRadius(10f, 10f)
        )
        drawRoundRect(
            color = outfit.pants,
            topLeft = Offset(cx + torsoW * 0.08f, bottom - legH),
            size = Size(torsoW * 0.34f, legH),
            cornerRadius = CornerRadius(10f, 10f)
        )

        val torsoTop = bottom - legH - torsoH + s * 0.1f
        // Arms
        drawRoundRect(
            color = outfit.jacketShade,
            topLeft = Offset(cx - torsoW * 0.72f, torsoTop + s * 0.08f),
            size = Size(torsoW * 0.28f, torsoH * 0.76f),
            cornerRadius = CornerRadius(12f, 12f)
        )
        drawRoundRect(
            color = outfit.jacketShade,
            topLeft = Offset(cx + torsoW * 0.44f, torsoTop + s * 0.08f),
            size = Size(torsoW * 0.28f, torsoH * 0.76f),
            cornerRadius = CornerRadius(12f, 12f)
        )
        // Jacket
        drawRoundRect(
            color = outfit.jacket,
            topLeft = Offset(cx - torsoW * 0.5f, torsoTop),
            size = Size(torsoW, torsoH),
            cornerRadius = CornerRadius(16f, 16f)
        )
        // Chest stripe accent
        drawRoundRect(
            color = outfit.accent,
            topLeft = Offset(cx - torsoW * 0.48f, torsoTop + torsoH * 0.34f),
            size = Size(torsoW * 0.96f, torsoH * 0.18f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        // Head
        val headR = s * 0.42f
        val headY = torsoTop - headR * 0.85f
        drawCircle(color = outfit.skin, radius = headR, center = Offset(cx, headY))
        // Cap
        drawArc(
            color = outfit.cap,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(cx - headR * 1.04f, headY - headR * 1.06f),
            size = Size(headR * 2.08f, headR * 1.85f)
        )
        drawRoundRect(
            color = outfit.cap,
            topLeft = Offset(cx - headR * 0.65f, headY - headR * 0.14f),
            size = Size(headR * 1.45f, headR * 0.3f),
            cornerRadius = CornerRadius(6f, 6f)
        )
        // Expressive arcade sunglasses
        drawRoundRect(
            color = MidnightNavy,
            topLeft = Offset(cx - headR * 0.68f, headY - headR * 0.02f),
            size = Size(headR * 1.36f, headR * 0.34f),
            cornerRadius = CornerRadius(6f, 6f)
        )
        drawCircle(
            color = CoinGold.copy(alpha = 0.85f),
            radius = headR * 0.1f,
            center = Offset(cx - headR * 0.32f, headY + headR * 0.12f)
        )
        drawCircle(
            color = CoinAmber.copy(alpha = 0.55f),
            radius = headR * 0.07f,
            center = Offset(cx + headR * 0.3f, headY + headR * 0.12f)
        )
    }
}
