package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*

/**
 * Animated shimmering "N" emblem extracted from the official Nayrex Network logo.
 */
@Composable
fun NayrexShimmerEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 92.dp,
    showGlowRing: Boolean = false
) {
    val infinite = rememberInfiniteTransition(label = "nayrex_emblem_sheen")
    val sheenPos by infinite.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sheen_pos"
    )
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (showGlowRing) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            NayrexCyanBright.copy(alpha = glowAlpha * 0.65f),
                            NayrexBlue.copy(alpha = glowAlpha * 0.25f),
                            Color.Transparent
                        )
                    )
                )
            }
        }
        Image(
            painter = painterResource(id = R.drawable.nayrex_emblem_transparent),
            contentDescription = "Emblem Nayrex Network",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize(0.92f)
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    val w = this.size.width
                    val h = this.size.height
                    val x = sheenPos * w
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.55f),
                                NayrexCyanBright.copy(alpha = 0.35f),
                                Color.Transparent
                            ),
                            start = Offset(x - w * 0.28f, 0f),
                            end = Offset(x + w * 0.14f, h)
                        ),
                        blendMode = BlendMode.SrcAtop
                    )
                }
        )
    }
}

/**
 * Premium Main Menu Title: shimmering N emblem + crisp metallic "NAYREX NETWORK" wordmark.
 */
@Composable
fun NayrexPremiumTitleLockup(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val infinite = rememberInfiniteTransition(label = "title_shimmer")
    val shimmerX by infinite.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart),
        label = "title_shimmer_x"
    )
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
    ) {
        NayrexShimmerEmblem(size = if (compact) 58.dp else 84.dp, showGlowRing = true)
        Column {
            val mainStyle = TextStyle(
                fontSize = if (compact) 22.sp else 32.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = if (compact) 1.2.sp else 2.2.sp,
                brush = Brush.linearGradient(
                    colors = listOf(Color.White, Color(0xFFE0F2FE), Color.White),
                    start = Offset(shimmerX * 220f, 0f),
                    end = Offset(shimmerX * 220f + 120f, 60f)
                ),
                shadow = Shadow(color = Color(0xAA03122E), offset = Offset(0f, 3f), blurRadius = 8f)
            )
            Text(text = "NAYREX", style = mainStyle, maxLines = 1)
            Text(
                text = "NETWORK",
                fontSize = if (compact) 13.sp else 18.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = if (compact) 3.4.sp else 5.0.sp,
                color = NayrexCyanBright,
                style = TextStyle(
                    shadow = Shadow(color = Color(0xAA03122E), offset = Offset(0f, 2f), blurRadius = 6f)
                ),
                maxLines = 1
            )
            if (!compact) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Box(Modifier.width(18.dp).height(1.5.dp).background(NayrexCyanBright.copy(alpha = 0.85f)))
                    Text(
                        text = "Connect Better, Live Smarter",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFE2EEFF),
                        letterSpacing = 0.5.sp
                    )
                    Box(Modifier.width(18.dp).height(1.5.dp).background(NayrexCyanBright.copy(alpha = 0.85f)))
                }
            }
        }
    }
}

/**
 * Glossy Gold Primary Call-To-Action button (Lanjutkan, Selesai, Lanjut, Konfirmasi).
 */
@Composable
fun NayrexGoldButton(
    text: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String = "",
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, label = "gold_btn_scale")
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .scale(scale)
            .minimumInteractiveComponentSize()
            .shadow(if (enabled) 8.dp else 0.dp, shape)
            .clip(shape)
            .background(
                if (enabled) Brush.verticalGradient(listOf(NayrexCtaGoldTop, NayrexCtaGoldMid, NayrexCtaGoldBot))
                else Brush.verticalGradient(listOf(Color(0xFF94A3B8), Color(0xFF64748B)))
            )
            .border(
                1.5.dp,
                if (enabled) Color(0xFFFFF3B0) else Color(0xFFCBD5E1),
                shape
            )
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = NayrexCtaGoldInk,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(horizontalAlignment = if (subtitle != null) Alignment.Start else Alignment.CenterHorizontally) {
                Text(
                    text = text,
                    color = NayrexCtaGoldInk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = NayrexCtaGoldInk.copy(alpha = 0.8f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Glossy frosted-white window modal with bright Nayrex blue header bar, diagonal accents,
 * circular icon badge, navy saldo pill, and glowing blue circular close button.
 * Styled closely after the Buku Kas, Laporan Servis & Laporan Akhir Hari mockups.
 */
@Composable
fun NayrexGlossyModal(
    title: String,
    subtitle: String? = null,
    headerIcon: ImageVector? = null,
    balanceText: String? = null,
    ticketBadge: String? = null,
    onClose: () -> Unit,
    closeTestTag: String = "close_modal_button",
    maxWidth: Dp = 880.dp,
    maxHeightFraction: Float = 0.92f,
    dismissOnOutsideClick: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val backdropMod = if (dismissOnOutsideClick) {
        Modifier.clickable(
            indication = null,
            interactionSource = remember { MutableInteractionSource() },
            onClick = onClose
        )
    } else Modifier

    val popScale = remember { Animatable(0.90f) }
    val popAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { popAlpha.animateTo(1f, tween(160)) }
        launch { popScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium)) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8051329).copy(alpha = 0.72f * popAlpha.value))
            .then(backdropMod)
            .safeDrawingPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val outerShape = RoundedCornerShape(22.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = maxWidth)
                .fillMaxHeight(maxHeightFraction)
                .graphicsLayer {
                    scaleX = popScale.value
                    scaleY = popScale.value
                    alpha = popAlpha.value
                }
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) {}
        ) {
            // Main glowing blue-framed dark navy window
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 8.dp, end = 8.dp)
                    .shadow(18.dp, outerShape, ambientColor = NayrexCyanBright, spotColor = NayrexBlue)
                    .clip(outerShape)
                    .background(Brush.verticalGradient(listOf(Color(0xF70E2140), Color(0xFA09172E))))
                    .border(2.2.dp, Brush.linearGradient(listOf(NayrexCyanBright, NayrexBlue, NayrexCyanBright)), outerShape)
            ) {
                // Glossy Blue Header Banner with diagonal stripe motif
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .background(Brush.horizontalGradient(listOf(NayrexHeaderBlueStart, NayrexHeaderBlueEnd, NayrexDeepNavy)))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stripeW = 14.dp.toPx()
                        val sx = size.width * 0.42f
                        for (i in 0..2) {
                            val ox = sx + i * (stripeW + 8.dp.toPx())
                            val p = Path().apply {
                                moveTo(ox, 0f)
                                lineTo(ox + stripeW, 0f)
                                lineTo(ox + stripeW - 18.dp.toPx(), size.height)
                                lineTo(ox - 18.dp.toPx(), size.height)
                                close()
                            }
                            drawPath(p, Color.White.copy(alpha = 0.14f))
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 16.dp, end = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (headerIcon != null) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Brush.verticalGradient(listOf(NayrexCyanBright, NayrexBlue)))
                                    .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(headerIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                            }
                        } else {
                            NayrexShimmerEmblem(size = 40.dp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    color = Color(0xFFD6EAFF),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (!ticketBadge.isNullOrBlank()) {
                            Surface(
                                color = NayrexDeepNavy.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.border(1.dp, NayrexCyanBright.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                            ) {
                                Text(
                                    text = ticketBadge,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }

                        if (!balanceText.isNullOrBlank()) {
                            Surface(
                                color = NayrexDeepNavy,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.border(1.5.dp, NayrexCyanBright, RoundedCornerShape(20.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.MonetizationOn,
                                        contentDescription = null,
                                        tint = NayrexStarAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = balanceText,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }

                // Body content
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    content = content
                )
            }

            // Floating glossy blue circular X close button overlapping top-right corner
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .minimumInteractiveComponentSize()
                    .size(44.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFFEF4444), Color(0xFFB91C1C))))
                    .border(2.5.dp, Color(0xFFFFD4D4), CircleShape)
                    .clickable(onClick = onClose)
                    .testTag(closeTestTag),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Tutup",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}
