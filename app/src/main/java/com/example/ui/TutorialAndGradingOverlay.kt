package com.example.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*

@Composable
fun TutorialOverlay(
    step: TutorialStep,
    tappedObjects: Set<String>,
    onAdvance: () -> Unit,
    onSkip: () -> Unit,
    onOpenRexme: () -> Unit,
    onOpenPc: () -> Unit,
    onOpenUpgrade: () -> Unit,
    onStartFirstJob: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "tut_arrow")
    val bounceOffset by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(tween(550, easing = LinearEasing), RepeatMode.Reverse),
        label = "arrow_bounce"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Floating Highlight Target Pointer Badge (Top-Center or Directional)
        Surface(
            color = Color(0xF2111B2E),
            shape = RoundedCornerShape(12.dp),
            shadowElevation = 10.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (54 + bounceOffset).dp)
                .border(1.5.dp, NayrexCyanBright, RoundedCornerShape(12.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = NayrexCyanBright, modifier = Modifier.size(16.dp))
                Text(
                    text = step.targetHint,
                    style = MaterialTheme.typography.labelLarge,
                    color = NayrexCyanBright,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // Bottom-Center Interactive Guide Card with Derrex Avatar & Actions
        StickyPaperCard(
            tapeAtTopLeft = true,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.78f)
                .widthIn(max = 760.dp)
                .padding(bottom = 66.dp)
                .testTag("tutorial_guide_card")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(NayrexNavyElevated)
                            .border(2.dp, NayrexCyanBright, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Engineering, contentDescription = "Derrex", tint = NayrexCyanBright, modifier = Modifier.size(26.dp))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(color = NayrexNavyElevated, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "TUTORIAL ${step.stepNumber}/8",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NayrexCyanBright,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = step.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = NayrexTextPrimary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = step.derrexSpeech,
                            style = MaterialTheme.typography.bodySmall,
                            color = NayrexTextSecondary
                        )
                    }
                }

                // Step 1 Checklist Badges
                if (step == TutorialStep.STEP_1_OFFICE) {
                    val checks = listOf(
                        "PC" to "Komputer",
                        "BENCH" to "Meja Servis",
                        "CASHIER" to "Kasir",
                        "RACK" to "Rak Stok",
                        "REXME" to "HP Rexme"
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        checks.forEach { (key, label) ->
                            val done = key in tappedObjects
                            Surface(
                                color = if (done) NayrexEmerald else NayrexNavyElevated,
                                shape = RoundedCornerShape(7.dp),
                                modifier = Modifier.border(1.dp, if (done) NayrexEmerald else NayrexPanelBorder, RoundedCornerShape(7.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (done) Color.White else NayrexTextMuted,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (done) Color.White else NayrexTextPrimary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onSkip,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("tutorial_skip_button")
                    ) {
                        Text("Lewati Tutorial", color = NayrexCrimson, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        when (step) {
                            TutorialStep.STEP_2_REXME -> {
                                OutlinedButton(onClick = onOpenRexme, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                    Text("Buka Rexme", color = NayrexCyanBright, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                            TutorialStep.STEP_3_NAYREX_OS -> {
                                OutlinedButton(onClick = onOpenPc, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                    Text("Buka Nayrex OS", color = NayrexCyanBright, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                            TutorialStep.STEP_4_FIRST_CALL, TutorialStep.STEP_5_FIRST_SERVICE -> {
                                OutlinedButton(onClick = onStartFirstJob, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                    Text("Kerjakan Order #1", color = NayrexEmerald, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                            TutorialStep.STEP_8_UPGRADE -> {
                                OutlinedButton(onClick = onOpenUpgrade, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                    Text("Buka Upgrade 3D", color = NayrexCyanBright, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                            else -> Unit
                        }

                        Button(
                            onClick = onAdvance,
                            colors = ButtonDefaults.buttonColors(containerColor = NayrexCyanBright, contentColor = NayrexOnAccent),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("tutorial_next_button")
                        ) {
                            Text(
                                text = if (step == TutorialStep.STEP_8_UPGRADE) "Selesai (+Rp 500rb)" else "Lanjutkan",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun JobGradeResultModal(
    result: JobGradeResult,
    currentXp: Int,
    rank: TechnicianRank,
    onContinue: () -> Unit
) {
    val gradeColor = when (result.grade) {
        "S" -> Color(0xFF16A34A)
        "A" -> Color(0xFF0284C7)
        "B" -> NayrexBlue
        "C" -> Color(0xFFD97706)
        else -> Color(0xFFDC2626)
    }
    val stampLabel = when {
        result.averageScore >= 95 -> "SEMPURNA!"
        result.averageScore >= 85 -> "SANGAT BAIK!"
        result.averageScore >= 72 -> "BAIK!"
        else -> "GRADE ${result.grade}"
    }
    val stepsList = result.stepBreakdowns.ifEmpty {
        listOf(
            StepScoreBreakdown("Buka Cover & Diagnosa", result.averageScore, if (result.averageScore >= 90) "Sempurna" else "Baik"),
            StepScoreBreakdown("Tes Nilai Komponen PCB", result.averageScore, if (result.averageScore >= 90) "Sempurna" else "Baik"),
            StepScoreBreakdown("Ganti & Solder Sambungan", result.averageScore, if (result.averageScore >= 90) "Sempurna" else "Baik"),
            StepScoreBreakdown("Pasang Cover & Uji Sinyal", result.averageScore, if (result.averageScore >= 90) "Sempurna" else "Baik")
        )
    }
    val nextRank = TechnicianRank.nextRank(rank)
    val prevMin = rank.minXp
    val nextMin = nextRank?.minXp ?: (prevMin + 500)
    val xpFrac = ((currentXp - prevMin).toFloat() / (nextMin - prevMin).coerceAtLeast(1)).coerceIn(0.08f, 1f)

    NayrexGlossyModal(
        title = if (result.isLearnMode) "Laporan Latihan Servis" else "Laporan Servis",
        subtitle = "${result.deviceOrPackage} • ${result.customerName}",
        headerIcon = Icons.AutoMirrored.Filled.FactCheck,
        ticketBadge = "TICKET ${result.ticketCode}",
        onClose = onContinue,
        closeTestTag = "job_grade_close_x",
        maxWidth = 780.dp,
        maxHeightFraction = 0.88f,
        dismissOnOutsideClick = false
    ) {
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left device preview card
            Surface(
                color = Color(0xFF12274B),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(0.34f).fillMaxHeight().border(1.2.dp, Color(0xFF3B82F6).copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Brush.verticalGradient(listOf(Color(0xFF1B3F78), Color(0xFF0E2242))))
                                .border(1.5.dp, NayrexCyanBright.copy(alpha = 0.6f), RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Router, contentDescription = null, tint = NayrexCyanBright, modifier = Modifier.size(54.dp))
                        }
                        Text(result.deviceOrPackage, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 2)
                        if (result.issueSummary.isNotBlank()) {
                            Text(result.issueSummary, fontSize = 10.sp, color = Color(0xFFCBD5E1), lineHeight = 14.sp, maxLines = 3)
                        }
                    }
                    Surface(
                        color = Color(0xFF0E1F3D),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(rank.title, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = NayrexCyanBright)
                            LinearProgressIndicator(
                                progress = { xpFrac },
                                color = NayrexCyanBright,
                                trackColor = Color(0xFF233C66),
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }
            }

            // Right Detail Pekerjaan checklist + Kualitas Servis % + SEMPURNA! Stamp
            Column(
                modifier = Modifier.weight(0.66f).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = Color(0xFF12274B),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().border(1.2.dp, Color(0xFF3B82F6).copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Settings, contentDescription = null, tint = NayrexCyanBright, modifier = Modifier.size(16.dp))
                            Text("Detail Pekerjaan", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                        stepsList.take(5).forEachIndexed { idx, step ->
                            val ok = step.score >= 70
                            val pillColor = if (ok) Color(0xFF4ADE80) else Color(0xFFFBBF24)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(20.dp).clip(CircleShape).background(NayrexBlue),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("${idx + 1}", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
                                }
                                Text(step.stepName, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = pillColor, modifier = Modifier.size(15.dp))
                                Surface(color = pillColor.copy(alpha = 0.18f), shape = RoundedCornerShape(8.dp)) {
                                    Text(step.statusLabel, fontSize = 9.sp, color = pillColor, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                                }
                            }
                        }
                    }
                }

                // Kualitas Servis % + Glowing SEMPURNA! Stamp
                Surface(
                    color = Color(0xFF153466),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().border(1.2.dp, NayrexCyanBright.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.Star, contentDescription = null, tint = NayrexStarAmber, modifier = Modifier.size(15.dp))
                                Text("Kualitas Servis", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFD6E6FA))
                            }
                            Text("${result.averageScore}%", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            Text("\"${result.customerFeedback}\"", fontSize = 10.sp, color = Color(0xFFCBD5E1), maxLines = 2)
                        }
                        Box(
                            modifier = Modifier
                                .shadow(6.dp, RoundedCornerShape(12.dp), ambientColor = gradeColor, spotColor = gradeColor)
                                .clip(RoundedCornerShape(12.dp))
                                .background(gradeColor.copy(alpha = 0.22f))
                                .border(2.5.dp, gradeColor, RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(stampLabel, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                    }
                }

                // Bottom rewards bar
                Surface(
                    color = Color(0xFF12274B),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (result.isLearnMode) "Latihan Gratis" else formatRupiah(result.totalPay),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF4ADE80)
                        )
                        Text("•", color = Color(0xFF64748B))
                        Text("EXP +${result.xpGained}", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = NayrexCyanBright)
                        Text("•", color = Color(0xFF64748B))
                        Text("Router ×${result.usedRouters}  Kabel ×${result.usedCables}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFCBD5E1))
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            NayrexGoldButton(
                text = "Selesai",
                leadingIcon = Icons.Default.Check,
                testTag = "job_grade_continue_button",
                modifier = Modifier.widthIn(min = 180.dp).height(46.dp),
                onClick = onContinue
            )
        }
    }
}
