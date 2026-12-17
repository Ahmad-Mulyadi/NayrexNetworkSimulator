package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.*

/**
 * Sleek Midnight-Slate & Fiber-Cyan ISP Card replacing legacy yellow/cream sticky paper.
 */
@Composable
fun StickyPaperCard(
    modifier: Modifier = Modifier,
    tapeAtTopCenter: Boolean = false,
    tapeAtTopLeft: Boolean = false,
    containerColor: Color = NayrexSlateChrome,
    cornerRadius: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .shadow(12.dp, RoundedCornerShape(cornerRadius))
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor)
            .border(1.2.dp, NayrexPanelBorder, RoundedCornerShape(cornerRadius))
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
                    .background(Brush.horizontalGradient(listOf(NayrexCyanBright, NayrexBlue, NayrexEmerald)))
            )
        }
        content()
    }
}

/**
 * Full-screen dimmed backdrop holding a sleek dark-slate Nayrex ISP modal board
 * with fiber-cyan header accent, balance pill, and circular close button.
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC8090E17))
            .then(backdropModifier)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        StickyPaperCard(
            tapeAtTopCenter = true,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = maxWidth)
                .fillMaxHeight(0.92f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = NayrexTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = NayrexTextMuted
                            )
                        }
                    }

                    if (!balanceText.isNullOrBlank()) {
                        Surface(
                            color = NayrexNavyElevated,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.border(1.dp, NayrexCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = balanceText,
                                style = MaterialTheme.typography.titleMedium,
                                color = NayrexEmerald,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(NayrexCrimson)
                            .clickable(onClick = onClose)
                            .testTag(closeTestTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                content()
            }
        }
    }
}
