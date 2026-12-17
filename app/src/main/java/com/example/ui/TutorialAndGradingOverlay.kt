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
        "S" -> NayrexCyanBright
        "A" -> NayrexEmerald
        "B" -> NayrexBlue
        "C" -> NayrexAmber
        else -> NayrexCrimson
    }
    val stampLabel = when {
        result.averageScore >= 95 -> "SEMPURNA!"
        result.averageScore >= 85 -> "SANGAT BAIK!"
        result.averageScore >= 72 -> "BAIK!"
        else -> "GRADE ${result.grade}"
    }
    val nextRank = TechnicianRank.nextRank(rank)
    val prevMin = rank.minXp
    val nextMin = nextRank?.minXp ?: (prevMin + 500)
    val xpFrac = ((currentXp - prevMin).toFloat() / (nextMin - prevMin).coerceAtLeast(1)).coerceIn(0.06f, 1f)
    val stepsList = result.stepBreakdowns.ifEmpty {
        listOf(
            StepScoreBreakdown("Pemeriksaan & Rakit", result.averageScore, if (result.averageScore >= 90) "SEMPURNA!" else "BAGUS!"),
            StepScoreBreakdown("Koneksi & Konfigurasi", result.averageScore, if (result.averageScore >= 90) "SEMPURNA!" else "BAGUS!"),
            StepScoreBreakdown("Uji Kecepatan SLA", result.averageScore, if (result.averageScore >= 90) "SEMPURNA!" else "BAGUS!")
        )
    }

    var showDetail by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD0090E17))
            .clickable(enabled = false) {}
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        StickyPaperCard(
            tapeAtTopCenter = true,
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .widthIn(min = 460.dp, max = 680.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header: LAPORAN SERVIS + TICKET chip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (result.isLearnMode) "LAPORAN LATIHAN SERVIS" else "LAPORAN SERVIS",
                            style = MaterialTheme.typography.headlineSmall,
                            color = NayrexTextPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${result.deviceOrPackage} • ${result.customerName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NayrexTextSecondary,
                            maxLines = 1
                        )
                        if (result.issueSummary.isNotBlank()) {
                            Text(
                                text = result.issueSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = NayrexCyanBright,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        color = NayrexNavyElevated,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.border(1.dp, NayrexCyanBright.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = "TICKET ${result.ticketCode}",
                            style = MaterialTheme.typography.labelLarge,
                            color = NayrexCyanBright,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                HorizontalDivider(color = NayrexPanelBorder)

                // Numbered Step Performance Rows
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    val visibleSteps = if (showDetail) stepsList else stepsList.take(4)
                    visibleSteps.forEachIndexed { idx, step ->
                        val stepFrac = (step.score / 100f).coerceIn(0.1f, 1f)
                        val barColor = when {
                            step.score >= 92 -> NayrexEmerald
                            step.score >= 78 -> NayrexCyanBright
                            else -> NayrexAmber
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(barColor.copy(alpha = 0.18f))
                                    .border(1.dp, barColor, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${idx + 1}", style = MaterialTheme.typography.labelSmall, color = barColor, fontWeight = FontWeight.ExtraBold)
                            }
                            Text(
                                text = step.stepName,
                                style = MaterialTheme.typography.labelLarge,
                                color = NayrexTextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.widthIn(min = 130.dp, max = 165.dp)
                            )
                            LinearProgressIndicator(
                                progress = { stepFrac },
                                color = barColor,
                                trackColor = Color(0xFF23324D),
                                modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = if (showDetail) "${step.score}% • ${step.statusLabel}" else step.statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = barColor,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.width(if (showDetail) 118.dp else 74.dp)
                            )
                        }
                    }
                }

                if (showDetail) {
                    Surface(
                        color = Color(0xFF0E1626),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, NayrexCyanBright.copy(alpha = 0.4f), RoundedCornerShape(9.dp))
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Rincian Laporan Teknis & Keuangan", style = MaterialTheme.typography.labelLarge, color = NayrexCyanBright, fontWeight = FontWeight.Bold)
                            Text("• Tiket: ${result.ticketCode} (${result.jobTitle})", style = MaterialTheme.typography.labelSmall, color = NayrexTextSecondary)
                            Text("• Upah Dasar: ${formatRupiah(result.baseFee)}  |  Bonus Kualitas/Tip: ${formatRupiah(result.tipBonus)}", style = MaterialTheme.typography.labelSmall, color = NayrexTextSecondary)
                            Text("• Material: Router ×${result.usedRouters}, Kabel ×${result.usedCables}, SC ×${result.usedConnectors}", style = MaterialTheme.typography.labelSmall, color = NayrexTextSecondary)
                            Text("• Dampak: +${result.xpGained} Tech EXP, Reputasi ${if (result.repDelta >= 0) "+${result.repDelta}" else "${result.repDelta}"}", style = MaterialTheme.typography.labelSmall, color = NayrexEmerald)
                        }
                    }
                }

                HorizontalDivider(color = NayrexPanelBorder)

                // Kualitas Servis Meter + Stamp Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Kualitas Servis", style = MaterialTheme.typography.titleMedium, color = NayrexTextPrimary, fontWeight = FontWeight.ExtraBold)
                            Text("${result.averageScore}%", style = MaterialTheme.typography.titleLarge, color = gradeColor, fontWeight = FontWeight.ExtraBold)
                        }
                        LinearProgressIndicator(
                            progress = { (result.averageScore / 100f).coerceIn(0.05f, 1f) },
                            color = gradeColor,
                            trackColor = Color(0xFF23324D),
                            modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(5.dp))
                        )
                        Text(
                            text = "\"${result.customerFeedback}\"",
                            style = MaterialTheme.typography.labelSmall,
                            color = NayrexTextSecondary,
                            maxLines = 2
                        )
                    }

                    // Grade Stamp Badge
                    Box(
                        modifier = Modifier
                            .shadow(4.dp, RoundedCornerShape(10.dp))
                            .clip(RoundedCornerShape(10.dp))
                            .background(gradeColor.copy(alpha = 0.14f))
                            .border(2.dp, gradeColor, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stampLabel, style = MaterialTheme.typography.labelLarge, color = gradeColor, fontWeight = FontWeight.ExtraBold)
                            Text("Nilai ${result.grade}", style = MaterialTheme.typography.labelSmall, color = NayrexTextPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Part terpakai + Financials + Tech Rank EXP
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = NayrexNavySurface,
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.weight(1f).border(1.dp, NayrexPanelBorder, RoundedCornerShape(9.dp))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Part terpakai", style = MaterialTheme.typography.labelSmall, color = NayrexTextMuted)
                            Text(
                                "Router ×${result.usedRouters}  •  Kabel ×${result.usedCables}  •  SC ×${result.usedConnectors}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NayrexCyanBright,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        color = NayrexNavySurface,
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.weight(0.95f).border(1.dp, NayrexPanelBorder, RoundedCornerShape(9.dp))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            val repSign = if (result.repDelta >= 0) "+${result.repDelta}" else "${result.repDelta}"
                            val satSign = if (result.satisfactionDelta >= 0) "+${result.satisfactionDelta}%" else "${result.satisfactionDelta}%"
                            Text("Reputasi & Rank (${rank.title})", style = MaterialTheme.typography.labelSmall, color = NayrexTextMuted, maxLines = 1)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("$repSign Rep • $satSign", style = MaterialTheme.typography.labelSmall, color = NayrexEmerald, fontWeight = FontWeight.Bold)
                                LinearProgressIndicator(
                                    progress = { xpFrac },
                                    color = NayrexCyanBright,
                                    trackColor = Color(0xFF1E293B),
                                    modifier = Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }
                }

                if (result.reServiceRisk) {
                    Surface(
                        color = Color(0xFF2D151B),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, NayrexCrimson.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            "Peringatan: Skor di bawah 65% berisiko memicu komplain servis ulang dari pelanggan!",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFCA5A5),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (result.isLearnMode) "Mode Latihan (Tanpa biaya/stok)" else "Total Dibayar: ${formatRupiah(result.totalPay)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = NayrexEmerald,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (!result.isLearnMode) {
                            Text(
                                text = "Upah ${formatRupiah(result.baseFee)} + Tip ${formatRupiah(result.tipBonus)} • +${result.xpGained} EXP",
                                style = MaterialTheme.typography.labelSmall,
                                color = NayrexTextSecondary
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showDetail = !showDetail },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("job_grade_detail_button")
                        ) {
                            Text(if (showDetail) "Tutup Detail" else "Lihat Detail", color = NayrexCyanBright, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onContinue,
                            colors = ButtonDefaults.buttonColors(containerColor = NayrexCyanBright, contentColor = NayrexOnAccent),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("job_grade_continue_button")
                        ) {
                            Text("Lanjutkan", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}
