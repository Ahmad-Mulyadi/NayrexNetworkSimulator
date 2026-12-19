package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.example.ui.theme.*

/**
 * Rich Navy & Cyan-Trimmed Nayrex ISP Card with subtle elevation.
 */
@Composable
fun StickyPaperCard(
    modifier: Modifier = Modifier,
    tapeAtTopCenter: Boolean = false,
    tapeAtTopLeft: Boolean = false,
    containerColor: Color = NayrexSlateChrome,
    cornerRadius: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .shadow(12.dp, RoundedCornerShape(cornerRadius))
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor)
            .border(1.4.dp, NayrexPanelBorder.copy(alpha = 0.72f), RoundedCornerShape(cornerRadius))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {}
    ) {
        if (tapeAtTopCenter || tapeAtTopLeft) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .align(Alignment.TopCenter)
                    .background(Brush.horizontalGradient(listOf(NayrexCyanBright, NayrexBlue, NayrexCyanBright)))
            )
        }
        content()
    }
}

/**
 * Upgraded PaperBoardModal now renders the crisp glossy blue-bordered Nayrex window shell
 * while keeping dark-navy body compatibility for screens using NayrexTextPrimary/white text.
 */
@Composable
fun PaperBoardModal(
    title: String,
    subtitle: String? = null,
    balanceText: String? = null,
    onClose: () -> Unit,
    closeTestTag: String = "close_paper_modal_button",
    maxWidth: Dp = 840.dp,
    dismissOnOutsideClick: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val backdropModifier = if (dismissOnOutsideClick) {
        Modifier.clickable(
            indication = null,
            interactionSource = remember { MutableInteractionSource() },
            onClick = onClose
        )
    } else {
        Modifier.clickable(
            indication = null,
            interactionSource = remember { MutableInteractionSource() }
        ) {}
    }

    val popScale = remember { Animatable(0.90f) }
    val popAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { popAlpha.animateTo(1f, tween(160)) }
        launch { popScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium)) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC2051228).copy(alpha = 0.76f * popAlpha.value))
            .then(backdropModifier)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val outerShape = RoundedCornerShape(20.dp)
        StickyPaperCard(
            tapeAtTopCenter = false,
            containerColor = NayrexDeepNavy,
            cornerRadius = 20.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = maxWidth)
                .fillMaxHeight(0.92f)
                .graphicsLayer {
                    scaleX = popScale.value
                    scaleY = popScale.value
                    alpha = popAlpha.value
                }
                .border(2.dp, Brush.linearGradient(listOf(NayrexCyanBright, NayrexBlue, NayrexCyanBright)), outerShape)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Glossy Blue Header Bar matching brand redesign
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(Brush.horizontalGradient(listOf(NayrexHeaderBlueStart, NayrexHeaderBlueEnd, NayrexDeepNavy)))
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NayrexShimmerEmblem(size = 38.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 1
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD6EAFF),
                                maxLines = 1
                            )
                        }
                    }

                    if (!balanceText.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(NayrexDeepNavy)
                                .border(1.3.dp, NayrexCyanBright, RoundedCornerShape(16.dp))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = balanceText,
                                style = MaterialTheme.typography.titleSmall,
                                color = NayrexCtaGoldTop
                            )
                        }
                    }

                    NayrexCloseCircleButton(onClick = onClose, testTag = closeTestTag)
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
fun NayrexCloseCircleButton(
    onClick: () -> Unit,
    testTag: String = "close_circle_btn"
) {
    androidx.compose.material3.IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .shadow(4.dp, androidx.compose.foundation.shape.CircleShape)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFFEF4444), Color(0xFFB91C1C))))
                .border(2.dp, Color(0xFFFFD4D4), androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.material3.Icon(
                imageVector = androidx.compose.material.icons.Icons.Default.Close,
                contentDescription = "Tutup",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
