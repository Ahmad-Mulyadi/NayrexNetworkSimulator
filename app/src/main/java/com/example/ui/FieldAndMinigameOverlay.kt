package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.audio.SoundEffect
import com.example.model.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun FieldStepBannerOverlay(
    session: FieldSession,
    job: JobOrder,
    repairWork: RepairWorkState,
    onSetLadderElevation: (Float) -> Unit,
    onConnectFieldCable: (String) -> Unit,
    onPlaySfx: (SoundEffect) -> Unit,
    onChooseSpot: (String) -> Unit
) {
    if (session.stepIndex != 1) return

    var fieldPhase by remember(session.jobId) { mutableIntStateOf(0) }
    var selectedCableId by remember(session.jobId) { mutableStateOf<String?>(null) }
    var feedbackMsg by remember(session.jobId) { mutableStateOf<String?>(null) }
    val socketBounds = remember { mutableStateMapOf<String, Rect>() }
    val allSpansLinked = repairWork.fieldConnections.containsAll(setOf("odp_pole", "pole_clamp", "clamp_house"))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        StickyPaperCard(
            tapeAtTopCenter = true,
            modifier = Modifier.widthIn(min = 420.dp, max = 640.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (fieldPhase == 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "TIANG ODP & KABEL DROPCORE 3D — ${job.customerName.uppercase()}",
                                style = MaterialTheme.typography.titleSmall,
                                color = NayrexCyanBright,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                "Naiki tangga pengaman & seret 3 kabel fiber ke soket tiang hingga melengkung ke rumah (${repairWork.fieldConnections.size}/3):",
                                style = MaterialTheme.typography.labelSmall,
                                color = NayrexTextSecondary
                            )
                        }
                        Surface(
                            color = if (allSpansLinked) NayrexEmerald.copy(alpha = 0.22f) else NayrexNavyElevated,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.border(1.dp, if (allSpansLinked) NayrexEmerald else NayrexPanelBorder, RoundedCornerShape(8.dp))
                        ) {
                            Text(
                                "${repairWork.fieldConnections.size}/3 Terhubung",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (allSpansLinked) NayrexEmerald else NayrexCyanBright,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Stairs, contentDescription = "Tangga", tint = NayrexAmber, modifier = Modifier.size(18.dp))
                        Text("Tangga Tiang:", style = MaterialTheme.typography.labelSmall, color = NayrexTextPrimary, fontWeight = FontWeight.Bold)
                        Slider(
                            value = repairWork.ladderElevation,
                            onValueChange = onSetLadderElevation,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${(repairWork.ladderElevation * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = NayrexCyanBright,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    val cableSpans = listOf(
                        Triple("odp_pole", "1. ODP -> Tiang", "Soket ODP Atas"),
                        Triple("pole_clamp", "2. Span Tiang -> Klem", "Klem Atap Rumah"),
                        Triple("clamp_house", "3. Drop -> Kotak Dinding", "Terminal Rumah")
                    )

                    // Drop Socket Targets
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        cableSpans.forEach { (spanId, _, socketLabel) ->
                            val linked = spanId in repairWork.fieldConnections
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .onGloballyPositioned { coords ->
                                        socketBounds[spanId] = coords.boundsInWindow()
                                    }
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (linked) NayrexEmerald.copy(alpha = 0.24f) else NayrexNavySurface)
                                    .border(
                                        width = 1.5.dp,
                                        color = if (linked) NayrexEmerald else NayrexCyanBright.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable(enabled = !linked && selectedCableId != null) {
                                        if (selectedCableId == spanId) {
                                            onConnectFieldCable(spanId)
                                            selectedCableId = null
                                            feedbackMsg = "Kabel $socketLabel terpasang rapi!"
                                        } else {
                                            onPlaySfx(SoundEffect.MINIGAME_ERROR)
                                            feedbackMsg = "Soket salah! Pilih kabel yang sesuai dengan $socketLabel."
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (linked) "✓ $socketLabel" else socketLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (linked) NayrexEmerald else NayrexTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Draggable Dropcore Cables
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        cableSpans.forEach { (spanId, dragLabel, socketLabel) ->
                            val linked = spanId in repairWork.fieldConnections
                            val isSel = selectedCableId == spanId
                            var dragOffset by remember(spanId, linked) { mutableStateOf(Offset.Zero) }
                            var chipRect by remember { mutableStateOf(Rect.Zero) }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .zIndex(if (dragOffset != Offset.Zero) 10f else 1f)
                                    .offset { IntOffset(dragOffset.x.roundToInt(), dragOffset.y.roundToInt()) }
                                    .onGloballyPositioned { chipRect = it.boundsInWindow() }
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            linked -> NayrexEmerald.copy(alpha = 0.16f)
                                            isSel -> NayrexCyanBright.copy(alpha = 0.25f)
                                            else -> NayrexNavyElevated
                                        }
                                    )
                                    .border(
                                        width = if (isSel) 2.dp else 1.dp,
                                        color = if (linked) NayrexEmerald else NayrexCyanBright,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable(enabled = !linked) {
                                        onPlaySfx(SoundEffect.COMPONENT_PICK)
                                        selectedCableId = if (selectedCableId == spanId) null else spanId
                                    }
                                    .pointerInput(spanId, linked) {
                                        if (!linked) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    onPlaySfx(SoundEffect.COMPONENT_PICK)
                                                    selectedCableId = spanId
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragOffset += dragAmount
                                                },
                                                onDragEnd = {
                                                    val dropCenter = chipRect.center
                                                    val matchedTarget = socketBounds.entries.firstOrNull { (_, rect) ->
                                                        rect.inflate(24f).contains(dropCenter)
                                                    }?.key
                                                    dragOffset = Offset.Zero
                                                    when {
                                                        matchedTarget == spanId -> {
                                                            onConnectFieldCable(spanId)
                                                            selectedCableId = null
                                                            feedbackMsg = "Kabel $socketLabel berhasil ditarik!"
                                                        }
                                                        matchedTarget != null -> {
                                                            onPlaySfx(SoundEffect.MINIGAME_ERROR)
                                                            feedbackMsg = "Soket tujuan salah! Seret ke '$socketLabel'."
                                                        }
                                                    }
                                                },
                                                onDragCancel = { dragOffset = Offset.Zero }
                                            )
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(
                                        if (linked) Icons.Default.CheckCircle else Icons.Default.Cable,
                                        contentDescription = dragLabel,
                                        tint = if (linked) NayrexEmerald else NayrexCyanBright,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        if (linked) "Terpasang" else dragLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (linked) NayrexEmerald else Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = feedbackMsg ?: "Seret kabel ke soket tujuan atau tap kabel lalu tap soket.",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (feedbackMsg?.contains("salah") == true) NayrexCrimson else NayrexAmber,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { fieldPhase = 1 },
                            enabled = allSpansLinked || session.isLearnMode,
                            colors = ButtonDefaults.buttonColors(containerColor = NayrexEmerald, contentColor = Color.White),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("field_next_survey_button")
                        ) {
                            Text("Lanjut Survei Rumah >", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                } else {
                    Text(
                        "SURVEI TITIK ROUTER — ${job.customerName.uppercase()}",
                        style = MaterialTheme.typography.titleMedium,
                        color = NayrexTextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "Kabel dropcore terpasang! Pilih titik pemasangan router terbaik sebelum merakit 3D:",
                        style = MaterialTheme.typography.bodySmall,
                        color = NayrexTextSecondary
                    )
                    val spots = listOf(
                        "Ruang Tamu Tengah" to "Sinyal merata ke semua kamar (Optimal)",
                        "Teras Depan" to "Kabel lebih pendek, jangkauan halaman kuat",
                        "Ruang Kerja / Kasir" to "Koneksi LAN stabil dekat meja komputer"
                    )
                    spots.forEach { (spot, desc) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(NayrexNavySurface)
                                .border(1.dp, NayrexPanelBorder, RoundedCornerShape(10.dp))
                                .clickable { onChooseSpot(spot) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Router, contentDescription = null, tint = NayrexCyanBright)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(spot, fontWeight = FontWeight.Bold, color = NayrexTextPrimary)
                                Text(desc, style = MaterialTheme.typography.labelSmall, color = NayrexTextMuted)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = NayrexCyanBright)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RepairMinigameOverlay(
    session: FieldSession,
    job: JobOrder,
    inventory: InventoryState,
    balance: Long,
    timeFormatted: String,
    weather: WeatherType,
    repairWork: RepairWorkState,
    learnModeEnabled: Boolean,
    onToggleLearnMode: (Boolean) -> Unit,
    onUpdateRepairWork: ((RepairWorkState) -> RepairWorkState) -> Unit,
    onPlaySfx: (SoundEffect) -> Unit,
    onOpenPause: () -> Unit,
    onExitRepair: () -> Unit,
    onUpdate3dVisuals: (signalQuality: Float, coverOpen: Boolean, ledFault: Boolean) -> Unit,
    onCompleteMinigame: (score: Int) -> Unit,
    onSelectScrew: (Int) -> Unit = {},
    onTurnScrew: (Float) -> Unit = {},
    onToggleLid: (Boolean) -> Unit = {},
    onSetMultimeterMode: (MultimeterMode) -> Unit = {},
    onMeasureComponent: (String) -> String = { "0.00 V" },
    onSelectComponent: (String) -> Unit = {},
    onRemoveComponent: () -> Boolean = { true },
    onInstallComponent: (String, Long, Boolean) -> Boolean = { _, _, _ -> true },
    onRotateOrbit: (Float, Float) -> Unit = { _, _ -> },
    onResetOrbit: () -> Unit = {}
) {
    val currentType = job.minigameSequence.getOrNull(session.minigameIndex) ?: MinigameType.INTERNET_TESTING
    var showPreTutorial by remember(currentType, session.minigameIndex) { mutableStateOf(true) }
    var showHelpStrip by remember(currentType, session.minigameIndex) { mutableStateOf(false) }
    var showPartsDrawer by remember { mutableStateOf(false) }
    var resetCounter by remember(currentType, session.minigameIndex) { mutableIntStateOf(0) }

    val recommendedTool = when (currentType) {
        MinigameType.ROUTER_ASSEMBLY, MinigameType.ROUTER_TROUBLESHOOTING, MinigameType.COMPONENT_REPLACE, MinigameType.CABLE_CONNECTION -> WorkbenchTool.OBENG
        MinigameType.CONNECTOR_CRIMP -> WorkbenchTool.CRIMPING
        MinigameType.SOLDERING -> WorkbenchTool.SOLDER
        MinigameType.PCB_DIAGNOSTIC, MinigameType.MULTIMETER_QUIZ, MinigameType.DEVICE_DIAGNOSIS, MinigameType.CABLE_TEST, MinigameType.SIGNAL_CALIBRATION, MinigameType.INTERNET_TESTING, MinigameType.NETWORK_CONFIG, MinigameType.CUSTOMER_COMPLAINT -> WorkbenchTool.MULTIMETER
        MinigameType.FIBER_MAINTENANCE -> WorkbenchTool.CLEAVER
        MinigameType.CLEANING_DUST -> WorkbenchTool.BRUSH
    }
    LaunchedEffect(currentType, session.minigameIndex) {
        onUpdateRepairWork { it.copy(activeTool = recommendedTool) }
    }

    val frostCardBrush = Brush.verticalGradient(listOf(Color(0xEE102546), Color(0xF20A1933)))
    val cardBorder = Color(0xFF3B82F6).copy(alpha = 0.72f)
    val ticketNum = job.id.filter { it.isDigit() }.ifBlank { "1" }.padStart(3, '0')
    val totalSteps = job.minigameSequence.size.coerceAtLeast(1)
    val stepProgress = ((session.minigameIndex.toFloat()) / totalSteps.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        // TOP-LEFT: Frosty White-Blue Ticket Card & Step Dots (matching Minigame mockup)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .widthIn(min = 216.dp, max = 256.dp)
                .shadow(10.dp, RoundedCornerShape(16.dp), ambientColor = NayrexDeepNavy, spotColor = NayrexDeepNavy)
                .clip(RoundedCornerShape(16.dp))
                .background(frostCardBrush)
                .border(1.5.dp, cardBorder, RoundedCornerShape(16.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(
                        if (job.isEmergencyOutage) Brush.horizontalGradient(listOf(NayrexCrimson, Color(0xFFFF6B6B)))
                        else Brush.horizontalGradient(listOf(NayrexHeaderBlueStart, NayrexCyanBright))
                    )
            )
            Column(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (job.isEmergencyOutage) "DARURAT #$ticketNum" else "TICKET #$ticketNum",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (job.isEmergencyOutage) Color(0xFFFF6B6B) else Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Surface(
                        color = when {
                            job.isEmergencyOutage -> NayrexCrimson
                            session.isLearnMode || learnModeEnabled -> NayrexEmerald
                            else -> NayrexCtaGoldTop
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = when {
                                job.isEmergencyOutage -> "Darurat"
                                session.isLearnMode || learnModeEnabled -> "Belajar"
                                session.isOfficeBenchRepair -> "Bengkel 3D"
                                else -> job.locationType.label
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (job.isEmergencyOutage || session.isLearnMode || learnModeEnabled) Color.White else NayrexCtaGoldInk,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                HorizontalDivider(color = cardBorder.copy(alpha = 0.7f))
                TicketMiniRow("Pelanggan", job.customerName)
                TicketMiniRow("Kondisi", job.deviceCondition.label)
                TicketMiniRow("Cuaca", weather.label)
                TicketMiniRow("Keluhan", job.issueSummary)

                HorizontalDivider(color = cardBorder.copy(alpha = 0.7f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Langkah ${session.minigameIndex + 1}/$totalSteps",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFCBD5E1),
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (i in 0 until totalSteps) {
                            val done = i < session.minigameIndex
                            val active = i == session.minigameIndex
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when {
                                            done -> NayrexEmeraldLight
                                            active -> NayrexBlue
                                            else -> Color(0xFF1E3A66)
                                        }
                                    )
                                    .border(1.dp, if (active) NayrexCtaGoldMid else Color(0xFF3B82F6).copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (done) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                                } else {
                                    Text(
                                        "${i + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) Color.White else Color(0xFFCBD5E1),
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
                Text(
                    text = currentType.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = NayrexCyanBright,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }

        // TOP-CENTER: Glowing Blue Step Status Pill (matching Minigame mockup)
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .shadow(10.dp, RoundedCornerShape(16.dp), ambientColor = NayrexFrameGlowBlue, spotColor = NayrexFrameGlowBlue)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(listOf(Color(0xE80A3687), Color(0xF0081F4C)))
                )
                .border(1.6.dp, NayrexCyanBright.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = currentType.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFD8ECFF),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = if (showPreTutorial) "SIAP MULAI!" else "TAHAP ${session.minigameIndex + 1}/$totalSteps",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (showPreTutorial) NayrexCtaGoldTop else Color(0xFF4ADE80),
                    fontWeight = FontWeight.ExtraBold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Progres:", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD8ECFF), fontWeight = FontWeight.Bold)
                    Box(
                        modifier = Modifier
                            .width(96.dp)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF1A3A6E))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(stepProgress.coerceAtLeast(0.12f))
                                .clip(RoundedCornerShape(4.dp))
                                .background(Brush.horizontalGradient(listOf(NayrexEmeraldLight, NayrexCyanBright)))
                        )
                    }
                    Text(
                        "${(stepProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        // TOP-RIGHT: Frosty White-Blue Telemetry & Action Controls
        Column(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .shadow(6.dp, RoundedCornerShape(14.dp), ambientColor = NayrexDeepNavy, spotColor = NayrexDeepNavy)
                    .clip(RoundedCornerShape(14.dp))
                    .background(frostCardBrush)
                    .border(1.4.dp, cardBorder, RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Payments, contentDescription = null, tint = NayrexEmeraldLight, modifier = Modifier.size(15.dp))
                        Text(formatRupiah(balance), style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    }
                    Text("•", color = Color(0xFF9EC3F2))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = NayrexCyanBright, modifier = Modifier.size(15.dp))
                        Text(timeFormatted, style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WorkbenchMiniActionChip(icon = Icons.Default.Tune, label = "Jeda", tint = NayrexCyanBright, tag = "workbench_pause_button", onClick = onOpenPause)
                WorkbenchMiniActionChip(icon = Icons.Default.PauseCircleOutline, label = "Tunda", tint = NayrexAmber, tag = "workbench_defer_button", onClick = onExitRepair)
                WorkbenchMiniActionChip(icon = Icons.AutoMirrored.Filled.HelpOutline, label = "Tips", tint = NayrexCyanBright, tag = "workbench_help_button") {
                    showHelpStrip = !showHelpStrip
                }
                WorkbenchMiniActionChip(icon = Icons.Default.Refresh, label = "Ulangi", tint = Color.White, tag = "workbench_reset_button") {
                    resetCounter++
                }
            }

            if (showHelpStrip) {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(frostCardBrush)
                        .border(1.5.dp, NayrexCyanBright.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = "Tips: ${currentType.proTip}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // BOTTOM-LEFT: Circular Glossy Blue Tool Buttons with Gold Active Ring (matching Minigame mockup)
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 2.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val tools = listOf(
                Triple(WorkbenchTool.OBENG, Icons.Default.Build, NayrexCyanBright),
                Triple(WorkbenchTool.CRIMPING, Icons.Default.Cable, NayrexBlue),
                Triple(WorkbenchTool.SOLDER, Icons.Default.Whatshot, NayrexAmber),
                Triple(WorkbenchTool.MULTIMETER, Icons.Default.Speed, NayrexEmeraldLight),
                Triple(WorkbenchTool.CLEAVER, Icons.Default.ContentCut, Color(0xFF38BDF8)),
                Triple(WorkbenchTool.BRUSH, Icons.Default.CleaningServices, Color(0xFFA78BFA))
            )
            tools.chunked(3).forEach { rowTools ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowTools.forEach { (tool, icon, accent) ->
                        val isSelected = repairWork.activeTool == tool
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .width(56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onPlaySfx(SoundEffect.UI_CLICK)
                                    onUpdateRepairWork { it.copy(activeTool = tool) }
                                }
                                .padding(vertical = 2.dp)
                                .testTag("tool_${tool.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .shadow(if (isSelected) 8.dp else 4.dp, CircleShape, ambientColor = if (isSelected) NayrexCtaGoldMid else NayrexDeepNavy, spotColor = if (isSelected) NayrexCtaGoldMid else NayrexDeepNavy)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) Brush.verticalGradient(listOf(NayrexHeaderBlueEnd, NayrexHeaderBlueStart))
                                        else Brush.verticalGradient(listOf(Color(0xFF1D4589), NayrexDeepNavy))
                                    )
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.4.dp,
                                        color = if (isSelected) NayrexCtaGoldTop else Color(0xFF66B5FF),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    icon,
                                    contentDescription = tool.label,
                                    tint = if (isSelected) NayrexCtaGoldTop else accent,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Surface(
                                color = if (isSelected) NayrexCtaGoldTop else Color(0xD90B2352),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Text(
                                    tool.label.substringBefore("/"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) NayrexCtaGoldInk else Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // BOTTOM-RIGHT: Laci Part Live Stock Drawer + Crisp White Kembali Pill
        Column(
            modifier = Modifier.align(Alignment.BottomEnd),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showPartsDrawer) {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .widthIn(min = 210.dp, max = 250.dp)
                        .shadow(8.dp, RoundedCornerShape(14.dp), ambientColor = NayrexDeepNavy, spotColor = NayrexDeepNavy)
                        .clip(RoundedCornerShape(14.dp))
                        .background(frostCardBrush)
                        .border(1.5.dp, cardBorder, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("LACI PART KANTOR", style = MaterialTheme.typography.labelLarge, color = NayrexCyanBright, fontWeight = FontWeight.ExtraBold)
                        HorizontalDivider(color = cardBorder)
                        StockDrawerRow("Router WiFi", inventory.routers, job.requiredRouters)
                        StockDrawerRow("Kabel Fiber", inventory.fiberCables, job.requiredCables)
                        StockDrawerRow("Konektor SC", inventory.connectors, job.requiredConnectors)
                        StockDrawerRow("Modem ONT", inventory.modems, 0)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .shadow(6.dp, RoundedCornerShape(14.dp), ambientColor = NayrexDeepNavy, spotColor = NayrexDeepNavy)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (showPartsDrawer) Brush.verticalGradient(listOf(NayrexHeaderBlueEnd, NayrexHeaderBlueStart))
                            else Brush.verticalGradient(listOf(Color(0xFF1A438A), NayrexDeepNavy))
                        )
                        .border(1.4.dp, if (showPartsDrawer) NayrexCtaGoldTop else NayrexCyanBright, RoundedCornerShape(14.dp))
                        .clickable { showPartsDrawer = !showPartsDrawer }
                        .testTag("workbench_parts_drawer_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Inventory2,
                            contentDescription = "Laci Part",
                            tint = if (showPartsDrawer) NayrexCtaGoldTop else NayrexCyanBright,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            "Laci Part",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                // Crisp White "Kembali" pill button matching Minigame mockup
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .shadow(6.dp, RoundedCornerShape(14.dp), ambientColor = NayrexDeepNavy, spotColor = NayrexDeepNavy)
                        .clip(RoundedCornerShape(14.dp))
                        .background(frostCardBrush)
                        .border(1.4.dp, cardBorder, RoundedCornerShape(14.dp))
                        .clickable(onClick = onExitRepair)
                        .testTag("workbench_back_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = NayrexCyanBright,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            "Kembali",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        // BOTTOM-CENTER: Sleek Compact Workbench Action Dock (keeps central 3D model + hands unobstructed)
        StickyPaperCard(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.50f)
                .widthIn(min = 340.dp, max = 520.dp)
        ) {
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (showPreTutorial) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "LANGKAH: ${currentType.title.uppercase()}",
                                style = MaterialTheme.typography.titleSmall,
                                color = NayrexCyanBright,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Mode Belajar", style = MaterialTheme.typography.labelSmall, color = NayrexTextPrimary, fontWeight = FontWeight.Bold)
                                Switch(checked = learnModeEnabled, onCheckedChange = onToggleLearnMode)
                            }
                        }
                        currentType.tutorialSteps.take(2).forEach { line ->
                            Text("• $line", style = MaterialTheme.typography.bodySmall, color = NayrexTextSecondary, maxLines = 2)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Tip: ${currentType.proTip}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NayrexCyanBright,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            NayrexGoldButton(
                                text = "Mulai Tahap",
                                onClick = { showPreTutorial = false },
                                modifier = Modifier.height(48.dp).testTag("start_minigame_step_button")
                            )
                        }
                    }
                } else {
                    key(currentType, session.minigameIndex, resetCounter) {
                        when (currentType) {
                            MinigameType.ROUTER_ASSEMBLY -> RouterAssemblyGame(onUpdate3dVisuals, onCompleteMinigame)
                            MinigameType.CABLE_CONNECTION -> CableConnectionGame(repairWork, learnModeEnabled, onUpdate3dVisuals, onCompleteMinigame)
                            MinigameType.ROUTER_TROUBLESHOOTING -> RouterTroubleshootingGame(
                                repairWork = repairWork,
                                onSelectScrew = onSelectScrew,
                                onTurnScrew = onTurnScrew,
                                onToggleLid = onToggleLid,
                                onRotateOrbit = onRotateOrbit,
                                onResetOrbit = onResetOrbit,
                                onUpdate3d = onUpdate3dVisuals,
                                onDone = onCompleteMinigame
                            )
                            MinigameType.DEVICE_DIAGNOSIS -> DeviceDiagnosisGame(onUpdate3dVisuals, onCompleteMinigame)
                            MinigameType.NETWORK_CONFIG -> NetworkConfigGame(job, onUpdate3dVisuals, onCompleteMinigame)
                            MinigameType.SIGNAL_CALIBRATION -> SignalCalibrationGame(onUpdate3dVisuals, onCompleteMinigame)
                            MinigameType.INTERNET_TESTING -> InternetTestingGame(onUpdate3dVisuals, onCompleteMinigame)
                            MinigameType.CUSTOMER_COMPLAINT -> CustomerComplaintGame(job, onUpdate3dVisuals, onCompleteMinigame)
                            MinigameType.CLEANING_DUST -> CleaningDustGame(repairWork, onUpdateRepairWork, onPlaySfx, onUpdate3dVisuals, onCompleteMinigame)
                            MinigameType.PCB_DIAGNOSTIC -> PcbDiagnosticGame(
                                repairWork = repairWork,
                                onSetMode = onSetMultimeterMode,
                                onMeasure = onMeasureComponent,
                                onPlaySfx = onPlaySfx,
                                onUpdate3d = onUpdate3dVisuals,
                                onDone = onCompleteMinigame
                            )
                            MinigameType.MULTIMETER_QUIZ -> MultimeterQuizGame(
                                repairWork = repairWork,
                                isLearnMode = session.isLearnMode || learnModeEnabled,
                                onSetMode = onSetMultimeterMode,
                                onMeasure = onMeasureComponent,
                                onPlaySfx = onPlaySfx,
                                onUpdate3d = onUpdate3dVisuals,
                                onDone = onCompleteMinigame
                            )
                            MinigameType.COMPONENT_REPLACE -> ComponentReplaceGame(
                                repairWork = repairWork,
                                isLearnMode = session.isLearnMode || learnModeEnabled,
                                onSelectComponent = onSelectComponent,
                                onRemoveComponent = onRemoveComponent,
                                onInstallComponent = onInstallComponent,
                                onPlaySfx = onPlaySfx,
                                onUpdate3d = onUpdate3dVisuals,
                                onDone = onCompleteMinigame
                            )
                            MinigameType.SOLDERING -> SolderingGame(repairWork, onUpdateRepairWork, onPlaySfx, onUpdate3dVisuals, onCompleteMinigame)
                            MinigameType.CONNECTOR_CRIMP -> ConnectorCrimpGame(repairWork, learnModeEnabled, onUpdateRepairWork, onPlaySfx, onUpdate3dVisuals, onCompleteMinigame)
                            MinigameType.CABLE_TEST -> CableTestGame(onUpdateRepairWork, onPlaySfx, onUpdate3dVisuals, onCompleteMinigame)
                            MinigameType.FIBER_MAINTENANCE -> FiberMaintenanceGame(onUpdateRepairWork, onPlaySfx, onUpdate3dVisuals, onCompleteMinigame)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TicketMiniRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9EC3F2), fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(6.dp))
        Text(value, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

@Composable
private fun WorkbenchMiniActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .shadow(4.dp, RoundedCornerShape(10.dp), ambientColor = NayrexDeepNavy, spotColor = NayrexDeepNavy)
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(listOf(Color(0xEE142F5C), Color(0xF20B1C3A))))
            .border(1.2.dp, Color(0xFF3B82F6).copy(alpha = 0.72f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(14.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun StockDrawerRow(label: String, stock: Int, required: Int) {
    val ok = stock >= required
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = NayrexTextSecondary)
        Text(
            text = if (required > 0) "$stock pcs (Butuh $required)" else "$stock pcs",
            style = MaterialTheme.typography.labelSmall,
            color = if (ok) NayrexEmerald else NayrexCrimson,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun CustomerComplaintGame(
    job: JobOrder,
    onUpdate3d: (Float, Boolean, Boolean) -> Unit,
    onDone: (Int) -> Unit
) {
    LaunchedEffect(Unit) { onUpdate3d(0.45f, false, true) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Keluhan ${job.customerName}: \"${job.issueSummary}\"",
            color = NayrexTextPrimary,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            "Tentukan langkah penanganan teknis yang paling tepat:",
            style = MaterialTheme.typography.bodySmall,
            color = NayrexTextSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { onDone(96) },
                colors = ButtonDefaults.buttonColors(containerColor = NayrexEmerald, contentColor = Color.White),
                modifier = Modifier.weight(1f)
            ) {
                Text("Periksa Optik, Reset & Kalibrasi Channel", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(
                onClick = { onDone(76) },
                modifier = Modifier.weight(1f)
            ) {
                Text("Restart Modem Jarak Jauh Saja", color = NayrexTextPrimary, style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(
                onClick = { onDone(62) },
                modifier = Modifier.weight(1f)
            ) {
                Text("Minta Tunggu Tanpa Pengecekan", color = NayrexCrimson, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun RouterAssemblyGame(
    onUpdate3d: (Float, Boolean, Boolean) -> Unit,
    onDone: (Int) -> Unit
) {
    val parts = listOf("PCB Mainboard", "Heatsink Chipset", "Modul WiFi Dual-Band", "Casing & 4 Antena")
    var step by remember { mutableIntStateOf(0) }
    var mistakes by remember { mutableIntStateOf(0) }

    LaunchedEffect(step) {
        onUpdate3d(0.4f + step * 0.15f, step < 3, false)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Pasang komponen router berurutan (${step}/${parts.size}):", color = NayrexTextPrimary, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            parts.forEachIndexed { idx, part ->
                val installed = idx < step
                Button(
                    onClick = {
                        if (idx == step) {
                            step++
                            if (step >= parts.size) {
                                onDone((100 - mistakes * 10).coerceAtLeast(65))
                            }
                        } else if (!installed) {
                            mistakes++
                        }
                    },
                    enabled = !installed,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (installed) NayrexEmerald else NayrexNavyElevated,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1f).height(50.dp)
                ) {
                    Text(if (installed) "Terpasang" else "${idx + 1}. $part", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun CableConnectionGame(
    repairWork: RepairWorkState,
    isLearnMode: Boolean,
    onUpdate3d: (Float, Boolean, Boolean) -> Unit,
    onDone: (Int) -> Unit
) {
    val basePairs = remember {
        listOf(
            "Kabel Fiber Hijau (SC-APC)" to "Port PON Optik",
            "Kabel Biru Cat6" to "Port WAN Biru",
            "Kabel Kuning Patch" to "Port LAN 1",
            "Adaptor 12V DC" to "Port Power"
        )
    }
    val orderedCables = remember(repairWork.minigameSeed, repairWork.cableOrderSeed) {
        val idx = repairWork.cableOrderSeed.filter { it in basePairs.indices }.ifEmpty { listOf(0, 1, 2, 3) }
        idx.map { basePairs[it] }
    }
    val orderedPorts = remember(repairWork.minigameSeed) {
        val rng = kotlin.random.Random(repairWork.minigameSeed xor 0x5A3)
        basePairs.shuffled(rng)
    }
    var selectedCable by remember { mutableStateOf<String?>(null) }
    var matched by remember { mutableStateOf(setOf<String>()) }
    var mistakes by remember { mutableIntStateOf(0) }

    LaunchedEffect(matched) {
        onUpdate3d(0.3f + matched.size * 0.17f, false, matched.size < basePairs.size)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Pilih kabel lalu hubungkan ke port yang sesuai (${matched.size}/4) • ${repairWork.difficultyTier}:",
            color = NayrexTextPrimary,
            fontWeight = FontWeight.Bold
        )
        if (isLearnMode) {
            Text(
                "Petunjuk: Cocokkan warna kabel dengan fungsi port (Hijau→PON, Biru→WAN, Kuning→LAN, Adaptor→Power).",
                style = MaterialTheme.typography.labelSmall,
                color = NayrexCyanBright
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                orderedCables.forEach { (cable, _) ->
                    val isMatched = cable in matched
                    val isSel = selectedCable == cable
                    OutlinedButton(
                        onClick = { if (!isMatched) selectedCable = cable },
                        enabled = !isMatched,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = when {
                                isMatched -> NayrexEmerald.copy(alpha = 0.22f)
                                isSel -> NayrexCyanBright.copy(alpha = 0.28f)
                                else -> NayrexNavySurface
                            }
                        ),
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                    ) {
                        Text(cable, style = MaterialTheme.typography.labelSmall, color = NayrexTextPrimary)
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                orderedPorts.forEach { (cable, port) ->
                    val isMatched = cable in matched
                    Button(
                        onClick = {
                            if (selectedCable == cable) {
                                matched = matched + cable
                                selectedCable = null
                                if (matched.size == basePairs.size) {
                                    onDone((100 - mistakes * 8).coerceAtLeast(65))
                                }
                            } else if (selectedCable != null) {
                                mistakes++
                            }
                        },
                        enabled = !isMatched,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isMatched) NayrexEmerald else NayrexBlue
                        ),
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                    ) {
                        Text(port, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun RouterTroubleshootingGame(
    repairWork: RepairWorkState,
    onSelectScrew: (Int) -> Unit,
    onTurnScrew: (Float) -> Unit,
    onToggleLid: (Boolean) -> Unit,
    onRotateOrbit: (Float, Float) -> Unit,
    onResetOrbit: () -> Unit,
    onUpdate3d: (Float, Boolean, Boolean) -> Unit,
    onDone: (Int) -> Unit
) {
    val bolts = repairWork.screws.ifEmpty { defaultRouterScrews() }
    val removedCount = bolts.count { it.removed }
    val remainingCount = (bolts.size - removedCount).coerceAtLeast(0)
    val allRemoved = removedCount >= bolts.size
    val lidOpened = repairWork.lidRemoved
    var inspected by remember { mutableStateOf(false) }
    var dialAngleDeg by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(allRemoved, lidOpened, inspected) {
        onUpdate3d(if (inspected) 0.85f else 0.45f, lidOpened, !inspected)
    }

    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = when {
                    !allRemoved -> "Lepas baut casing: Dilepas $removedCount/${bolts.size} | Tersisa $remainingCount"
                    !lidOpened -> "Semua baut di baki! Lepas tutup casing atas untuk lihat PCB."
                    !inspected -> "Casing terbuka! Inspeksi komponen PCB & lanjut."
                    else -> "Pembongkaran selesai."
                },
                color = if (!inspected) NayrexAmber else NayrexEmerald,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(
                    onClick = { onRotateOrbit(-22f, 0f) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("< Putar", style = MaterialTheme.typography.labelSmall, color = NayrexCyanBright) }
                OutlinedButton(
                    onClick = onResetOrbit,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Reset", style = MaterialTheme.typography.labelSmall, color = NayrexTextPrimary) }
                OutlinedButton(
                    onClick = { onRotateOrbit(22f, 0f) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Putar >", style = MaterialTheme.typography.labelSmall, color = NayrexCyanBright) }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            bolts.forEachIndexed { idx, bolt ->
                val selected = repairWork.selectedScrewIndex == idx && !bolt.removed
                val headMark = if (bolt.headType == ScrewHeadType.PHILLIPS) "(+)" else "(-)"
                OutlinedButton(
                    onClick = { onSelectScrew(idx) },
                    enabled = !bolt.removed,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = when {
                            bolt.removed -> NayrexEmerald.copy(alpha = 0.22f)
                            selected -> NayrexCyanBright.copy(alpha = 0.24f)
                            else -> NayrexNavySurface
                        }
                    ),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text(
                        text = if (bolt.removed) "B${idx + 1} ✓" else "B${idx + 1} $headMark",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (bolt.removed) NayrexEmerald else NayrexTextPrimary
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            // Interactive Circular Rotary Screwdriver Gesture Dial
            val activeBolt = bolts.getOrNull(repairWork.selectedScrewIndex)
            val activeProg = activeBolt?.turnProgress ?: 0f
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1.35f)
                    .heightIn(min = 66.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(NayrexNavySurface)
                    .border(1.dp, if (!allRemoved) NayrexCyanBright else NayrexPanelBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .pointerInput(allRemoved, repairWork.selectedScrewIndex) {
                            if (!allRemoved) {
                                var prevAngleRad: Float? = null
                                detectDragGestures(
                                    onDragStart = { start ->
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        prevAngleRad = atan2(start.y - cy, start.x - cx)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        val curAngle = atan2(change.position.y - cy, change.position.x - cx)
                                        val last = prevAngleRad
                                        if (last != null) {
                                            var diff = curAngle - last
                                            while (diff > PI) diff -= (2f * PI).toFloat()
                                            while (diff < -PI) diff += (2f * PI).toFloat()
                                            val absDeg = kotlin.math.abs(Math.toDegrees(diff.toDouble())).toFloat()
                                            if (absDeg > 1.5f) {
                                                dialAngleDeg += Math.toDegrees(diff.toDouble()).toFloat()
                                                onTurnScrew(absDeg / 260f)
                                            }
                                        }
                                        prevAngleRad = curAngle
                                    },
                                    onDragEnd = { prevAngleRad = null },
                                    onDragCancel = { prevAngleRad = null }
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension * 0.42f
                        drawCircle(color = Color(0xFF23324D), radius = r, center = center, style = Stroke(width = 6f))
                        drawArc(
                            color = NayrexCyanBright,
                            startAngle = -90f,
                            sweepAngle = (activeProg * 360f).coerceIn(0f, 360f),
                            useCenter = false,
                            style = Stroke(width = 6f, cap = StrokeCap.Round)
                        )
                        val rad = Math.toRadians((dialAngleDeg - 90f).toDouble())
                        val knob = Offset(
                            center.x + (cos(rad) * r * 0.7f).toFloat(),
                            center.y + (sin(rad) * r * 0.7f).toFloat()
                        )
                        drawLine(color = Color(0xFFF59E0B), start = center, end = knob, strokeWidth = 4f, cap = StrokeCap.Round)
                        drawCircle(color = Color(0xFF38BDF8), radius = 6f, center = knob)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (allRemoved) "Semua Baut Lepas" else "Putar Obeng Melingkar",
                        style = MaterialTheme.typography.labelSmall,
                        color = NayrexCyanBright,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (allRemoved) "Buka tutup atas" else "Geser melingkar atau tap ->",
                        style = MaterialTheme.typography.labelSmall,
                        color = NayrexTextMuted
                    )
                }
                Button(
                    onClick = { onTurnScrew(0.55f) },
                    enabled = !allRemoved,
                    colors = ButtonDefaults.buttonColors(containerColor = NayrexNavyElevated, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Putar", style = MaterialTheme.typography.labelSmall) }
            }

            Column(
                modifier = Modifier.weight(0.95f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(
                    onClick = { onToggleLid(true) },
                    enabled = allRemoved && !lidOpened,
                    colors = ButtonDefaults.buttonColors(containerColor = NayrexBlue, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Lepas Tutup Atas", style = MaterialTheme.typography.labelSmall) }

                Button(
                    onClick = {
                        inspected = true
                        onDone(98)
                    },
                    enabled = lidOpened && !inspected,
                    colors = ButtonDefaults.buttonColors(containerColor = NayrexEmerald, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Inspeksi PCB >", style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

@Composable
private fun DeviceDiagnosisGame(
    onUpdate3d: (Float, Boolean, Boolean) -> Unit,
    onDone: (Int) -> Unit
) {
    LaunchedEffect(Unit) { onUpdate3d(0.55f, true, true) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Telemetry Perangkat: RX Optical = -31.8 dBm (Kritis) | Temp = 48°C | Packet Loss = 18%", color = NayrexCrimson, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text("Pilih diagnosis akar masalah yang tepat:", color = NayrexTextPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onDone(68) }, modifier = Modifier.weight(1f)) {
                Text("Overheat CPU Router", color = NayrexTextPrimary, style = MaterialTheme.typography.labelSmall)
            }
            Button(
                onClick = { onDone(98) },
                colors = ButtonDefaults.buttonColors(containerColor = NayrexEmerald, contentColor = Color.White),
                modifier = Modifier.weight(1f)
            ) {
                Text("Redaman Kabel Fiber Tinggi (Splice Ulang)", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(onClick = { onDone(70) }, modifier = Modifier.weight(1f)) {
                Text("Client Lupa Password", color = NayrexTextPrimary, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun NetworkConfigGame(
    job: JobOrder,
    onUpdate3d: (Float, Boolean, Boolean) -> Unit,
    onDone: (Int) -> Unit
) {
    var ssid by remember { mutableStateOf("Nayrex_${job.customerName.take(6)}") }
    var vlan by remember { mutableStateOf("100") }
    var pppoeUser by remember { mutableStateOf("nrx_${job.customerId.take(6)}") }
    var dns by remember { mutableStateOf("1.1.1.1") }

    LaunchedEffect(Unit) { onUpdate3d(0.85f, false, false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Konfigurasi Mikrotik / ONT untuk ${job.customerName}:", color = NayrexTextPrimary, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = ssid, onValueChange = { ssid = it }, label = { Text("WiFi SSID") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = vlan, onValueChange = { vlan = it }, label = { Text("VLAN ID (100)") }, singleLine = true, modifier = Modifier.weight(0.7f))
            OutlinedTextField(value = pppoeUser, onValueChange = { pppoeUser = it }, label = { Text("PPPoE User") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = dns, onValueChange = { dns = it }, label = { Text("DNS") }, singleLine = true, modifier = Modifier.weight(0.7f))
        }
        Button(
            onClick = {
                val score = if (vlan == "100" && ssid.isNotBlank() && pppoeUser.isNotBlank()) 96 else 75
                onDone(score)
            },
            colors = ButtonDefaults.buttonColors(containerColor = NayrexCyanBright, contentColor = NayrexOnAccent),
            modifier = Modifier.align(Alignment.End)
        ) { Text("Terapkan Konfigurasi", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun SignalCalibrationGame(
    onUpdate3d: (Float, Boolean, Boolean) -> Unit,
    onDone: (Int) -> Unit
) {
    var angleSlider by remember { mutableFloatStateOf(0.25f) }
    var channelSlider by remember { mutableFloatStateOf(0.8f) }
    val dist = kotlin.math.abs(angleSlider - 0.72f) + kotlin.math.abs(channelSlider - 0.45f)
    val quality = (1f - dist * 0.9f).coerceIn(0.2f, 0.99f)

    LaunchedEffect(quality) {
        onUpdate3d(quality, false, quality < 0.75f)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Putar sudut antena 3D & channel hingga kualitas sinyal > 88%", color = NayrexTextPrimary, fontWeight = FontWeight.Bold)
            Text(
                "Sinyal: ${(quality * 100).toInt()}%",
                color = if (quality >= 0.88f) NayrexEmerald else NayrexCyanBright,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Slider(value = angleSlider, onValueChange = { angleSlider = it })
        Slider(value = channelSlider, onValueChange = { channelSlider = it })
        Button(
            onClick = { onDone((quality * 100).toInt()) },
            enabled = quality >= 0.80f,
            colors = ButtonDefaults.buttonColors(containerColor = if (quality >= 0.88f) NayrexEmerald else NayrexBlue, contentColor = Color.White),
            modifier = Modifier.align(Alignment.End)
        ) {
            Text(if (quality >= 0.88f) "Kunci Kalibrasi Optimal" else "Sesuaikan Sinyal (>80%)")
        }
    }
}

@Composable
private fun InternetTestingGame(
    onUpdate3d: (Float, Boolean, Boolean) -> Unit,
    onDone: (Int) -> Unit
) {
    var running by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var finished by remember { mutableStateOf(false) }

    LaunchedEffect(running) {
        if (running) {
            onUpdate3d(0.98f, false, false)
            for (i in 1..20) {
                delay(70L)
                progress = i / 20f
            }
            finished = true
            running = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Uji Koneksi Akhir & SLA Pelanggan", color = NayrexTextPrimary, fontWeight = FontWeight.Bold)
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(10.dp), color = NayrexEmerald)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val dl = (progress * 52.4f).toInt()
            val ul = (progress * 24.8f).toInt()
            val ping = if (progress > 0f) 9 else 0
            Text("Download: $dl Mbps  |  Upload: $ul Mbps  |  Ping: $ping ms", style = MaterialTheme.typography.labelLarge, color = NayrexEmerald, fontWeight = FontWeight.Bold)

            if (!finished) {
                Button(
                    onClick = { running = true },
                    enabled = !running,
                    colors = ButtonDefaults.buttonColors(containerColor = NayrexBlue),
                    modifier = Modifier.testTag("start_speedtest_button")
                ) {
                    Text(if (running) "Menguji..." else "Mulai SpeedTest")
                }
            } else {
                Button(
                    onClick = { onDone(97) },
                    colors = ButtonDefaults.buttonColors(containerColor = NayrexEmerald),
                    modifier = Modifier.testTag("finish_job_button")
                ) {
                    Text("Selesaikan & Tagih Pelanggan")
                }
            }
        }
    }
}

@Composable
private fun CleaningDustGame(
    repairWork: RepairWorkState,
    onUpdateRepairWork: ((RepairWorkState) -> RepairWorkState) -> Unit,
    onPlaySfx: (SoundEffect) -> Unit,
    onUpdate3d: (Float, Boolean, Boolean) -> Unit,
    onDone: (Int) -> Unit
) {
    val zones = listOf("Ventilasi Atas", "Heatsink SoC", "Port Fiber", "Mainboard PCB")
    var cleaned by remember { mutableStateOf(setOf<String>()) }

    LaunchedEffect(Unit) {
        onUpdateRepairWork { it.copy(activeTool = WorkbenchTool.BRUSH, lidRemoved = true, dustCleaned = false) }
        onUpdate3d(0.55f, true, false)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Bersihkan debu membandel pakai Kuas 3D (${cleaned.size}/4 titik bersih):",
            color = NayrexTextPrimary,
            fontWeight = FontWeight.Bold
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            zones.forEach { spot ->
                val isClean = spot in cleaned
                Button(
                    onClick = {
                        onPlaySfx(SoundEffect.BRUSH_CLEAN)
                        onUpdateRepairWork { it.copy(activeTool = WorkbenchTool.BRUSH) }
                        val next = cleaned + spot
                        cleaned = next
                        if (next.size >= zones.size) {
                            onUpdateRepairWork { it.copy(dustCleaned = true) }
                            onDone(96)
                        }
                    },
                    enabled = !isClean,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isClean) NayrexEmerald else NayrexNavyElevated,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(if (isClean) "Bersih" else spot, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun PcbDiagnosticGame(
    repairWork: RepairWorkState,
    onSetMode: (MultimeterMode) -> Unit,
    onMeasure: (String) -> String,
    onPlaySfx: (SoundEffect) -> Unit,
    onUpdate3d: (Float, Boolean, Boolean) -> Unit,
    onDone: (Int) -> Unit
) {
    val comps = repairWork.components.ifEmpty { defaultPcbComponents("cmp_cap") }
    var checkedReadings by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val faultComp = comps.firstOrNull { it.state == PcbComponentState.DAMAGED } ?: comps.first()

    LaunchedEffect(Unit) {
        onSetMode(MultimeterMode.RESISTANCE)
        onUpdate3d(0.50f, true, true)
    }

    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Putar dial Multimeter & sentuh probe ke komponen PCB (LCD: ${repairWork.lcdDisplayText}):",
                color = NayrexTextPrimary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(MultimeterMode.DC_VOLTS to "V DC", MultimeterMode.RESISTANCE to "Ω", MultimeterMode.CONTINUITY to "Beep").forEach { (m, lbl) ->
                    val active = repairWork.multimeterMode == m
                    Surface(
                        color = if (active) NayrexCyanBright else NayrexNavySurface,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .border(1.dp, if (active) NayrexCyanBright else NayrexPanelBorder, RoundedCornerShape(6.dp))
                            .clickable { onSetMode(m) }
                    ) {
                        Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (active) NayrexOnAccent else NayrexTextSecondary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            comps.take(4).forEach { cmp ->
                val res = checkedReadings[cmp.id]
                val isShort = res != null && (res.contains("SHORT") || res.contains("0.18"))
                OutlinedButton(
                    onClick = {
                        val valText = onMeasure(cmp.id)
                        checkedReadings = checkedReadings + (cmp.id to valText)
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = when {
                            isShort -> NayrexCrimson.copy(alpha = 0.24f)
                            res != null -> NayrexCyanBright.copy(alpha = 0.20f)
                            else -> NayrexNavySurface
                        }
                    ),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        if (res != null) "${cmp.label.substringBefore(" ")}: $res" else "Ukur ${cmp.label.substringBefore(" ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isShort) Color(0xFFFCA5A5) else NayrexTextPrimary,
                        maxLines = 2
                    )
                }
            }
        }

        Button(
            onClick = {
                onPlaySfx(SoundEffect.MINIGAME_SUCCESS)
                onDone(98)
            },
            enabled = faultComp.id in checkedReadings,
            colors = ButtonDefaults.buttonColors(containerColor = NayrexEmerald, contentColor = Color.White),
            modifier = Modifier.align(Alignment.End)
        ) { Text("Tandai ${faultComp.label} Rusak & Lanjut", style = MaterialTheme.typography.labelSmall) }
    }
}

@Composable
private fun MultimeterQuizGame(
    repairWork: RepairWorkState,
    isLearnMode: Boolean,
    onSetMode: (MultimeterMode) -> Unit,
    onMeasure: (String) -> String,
    onPlaySfx: (SoundEffect) -> Unit,
    onUpdate3d: (Float, Boolean, Boolean) -> Unit,
    onDone: (Int) -> Unit
) {
    val scenarios = remember(repairWork.minigameSeed) {
        val pool = listOf(
            Triple(
                "Ukur Resistor R04 di PCB (mode Ω)! Berapakah pembacaan sebenarnya?",
                MultimeterMode.RESISTANCE to "cmp_r220",
                listOf("220,4 Ohm (Ω) — Normal" to true, "220 KiloVolt (kV)" to false, "2,2 MegaOhm (MΩ)" to false)
            ),
            Triple(
                "Ukur jalur Resistor Bias R11 (mode Ω) & cocokkan satuannya:",
                MultimeterMode.RESISTANCE to "cmp_r2k2",
                listOf("2,19 KiloOhm (kΩ) = 2.190 Ω" to true, "2,19 Ampere (A)" to false, "219 Volt DC" to false)
            ),
            Triple(
                "Ukur jalur daya IC WiFi U1 (mode DC V)! Berapa tegangan normalnya?",
                MultimeterMode.DC_VOLTS to "cmp_ic",
                listOf("3,31 Volt DC — Normal" to true, "331 MegaOhm (MΩ)" to false, "3,31 Hertz (Hz)" to false)
            ),
            Triple(
                "Cek Kapasitor C12 (mode DC V)! Nilai tegangan rail suplai normal?",
                MultimeterMode.DC_VOLTS to "cmp_cap",
                listOf("11,9 Volt DC — Normal" to true, "11,9 KiloOhm (kΩ)" to false, "0,18 Volt (Drop)" to false)
            )
        )
        val rng = kotlin.random.Random(repairWork.minigameSeed xor 0x2F1)
        pool.shuffled(rng).take(3).map { (q, modeAndId, opts) ->
            Triple(q, modeAndId, opts.shuffled(rng))
        }
    }
    var roundIdx by remember { mutableIntStateOf(0) }
    var measuredThisRound by remember { mutableStateOf(false) }
    var mistakes by remember { mutableIntStateOf(0) }
    val current = scenarios[roundIdx]

    LaunchedEffect(roundIdx) {
        measuredThisRound = false
        onSetMode(current.second.first)
        onUpdate3d(0.65f, true, false)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (isLearnMode || roundIdx == 0) {
            Surface(
                color = Color(0xFF10223A),
                shape = RoundedCornerShape(7.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, NayrexCyan.copy(alpha = 0.5f), RoundedCornerShape(7.dp))
            ) {
                Text(
                    "Panduan Satuan: Ω = Ohm • kΩ = KiloOhm (×1.000) • MΩ = MegaOhm • V DC = Tegangan Searah | LCD 3D: ${repairWork.lcdDisplayText}",
                    style = MaterialTheme.typography.labelSmall,
                    color = NayrexCyanBright,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "(${roundIdx + 1}/${scenarios.size}) ${current.first}",
                style = MaterialTheme.typography.labelLarge,
                color = NayrexTextPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    onMeasure(current.second.second)
                    measuredThisRound = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = NayrexCyanBright, contentColor = NayrexOnAccent),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(if (measuredThisRound) "LCD: ${repairWork.lcdDisplayText}" else "Sentuh Probe ke PCB", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            current.third.forEach { (answerText, isRight) ->
                Button(
                    onClick = {
                        if (isRight) {
                            onPlaySfx(SoundEffect.MINIGAME_SUCCESS)
                            if (roundIdx + 1 < scenarios.size) {
                                roundIdx++
                            } else {
                                onDone((98 - mistakes * 10).coerceAtLeast(65))
                            }
                        } else {
                            mistakes++
                            onPlaySfx(SoundEffect.MINIGAME_ERROR)
                        }
                    },
                    enabled = measuredThisRound,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (measuredThisRound) NayrexNavyElevated else NayrexNavySurface,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(answerText, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun ComponentReplaceGame(
    repairWork: RepairWorkState,
    isLearnMode: Boolean,
    onSelectComponent: (String) -> Unit,
    onRemoveComponent: () -> Boolean,
    onInstallComponent: (String, Long, Boolean) -> Boolean,
    onPlaySfx: (SoundEffect) -> Unit,
    onUpdate3d: (Float, Boolean, Boolean) -> Unit,
    onDone: (Int) -> Unit
) {
    val comps = repairWork.components.ifEmpty { defaultPcbComponents("cmp_cap") }
    val targetComp = comps.firstOrNull { it.state == PcbComponentState.DAMAGED || it.state == PcbComponentState.REMOVED }
        ?: comps.first()
    val spareCost = targetComp.kind.spareCost
    val isRemoved = targetComp.state == PcbComponentState.REMOVED
    val isReplaced = targetComp.state == PcbComponentState.REPLACED
    var feedbackMsg by remember { mutableStateOf<String?>(null) }
    var mistakes by remember { mutableIntStateOf(0) }
    var dragOffset by remember(isRemoved, isReplaced) { mutableStateOf(Offset.Zero) }
    var partChipRect by remember { mutableStateOf(Rect.Zero) }
    var slotTargetRect by remember { mutableStateOf(Rect.Zero) }

    LaunchedEffect(targetComp.id) {
        onUpdate3d(0.58f, true, !isReplaced)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = feedbackMsg ?: when {
                isReplaced -> "${targetComp.label} baru terpasang presisi! Siap lanjut solder."
                isRemoved -> "Seret komponen baru ke [SLOT PCB ${targetComp.code}] di kanan (${if (isLearnMode) "Gratis" else formatRupiah(spareCost)}):"
                else -> "Pilih komponen rusak (${targetComp.code}) di PCB lalu lepas:"
            },
            color = when {
                feedbackMsg?.contains("salah", ignoreCase = true) == true || feedbackMsg?.contains("sehat", ignoreCase = true) == true -> NayrexCrimson
                isReplaced -> NayrexEmerald
                else -> NayrexTextPrimary
            },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )

        if (!isRemoved && !isReplaced) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                comps.take(4).forEach { cmp ->
                    val isSel = repairWork.selectedComponentId == cmp.id
                    OutlinedButton(
                        onClick = {
                            onSelectComponent(cmp.id)
                            feedbackMsg = null
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isSel) NayrexCyanBright.copy(alpha = 0.24f) else NayrexNavySurface
                        ),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(cmp.code, style = MaterialTheme.typography.labelSmall, color = if (isSel) NayrexCyanBright else NayrexTextPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Button(
                onClick = {
                    if (onRemoveComponent()) {
                        feedbackMsg = "Komponen rusak masuk ke baki! Sekarang seret pengganti ke slot PCB."
                    } else {
                        mistakes++
                        feedbackMsg = "Komponen ini masih sehat! Pilih komponen yang SHORT/rusak (${targetComp.code})."
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NayrexCrimson, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("1. Lepas Komponen Terpilih (${repairWork.selectedComponentId?.let { id -> comps.firstOrNull { it.id == id }?.code } ?: "-"})", style = MaterialTheme.typography.labelSmall)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                // Draggable Replacement Component Card
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 54.dp)
                        .zIndex(if (dragOffset != Offset.Zero) 10f else 1f)
                        .offset { IntOffset(dragOffset.x.roundToInt(), dragOffset.y.roundToInt()) }
                        .onGloballyPositioned { partChipRect = it.boundsInWindow() }
                        .clip(RoundedCornerShape(10.dp))
                        .background(NayrexBlue)
                        .border(1.5.dp, NayrexCyanBright, RoundedCornerShape(10.dp))
                        .pointerInput(isRemoved, isReplaced) {
                            if (isRemoved && !isReplaced) {
                                detectDragGestures(
                                    onDragStart = { onPlaySfx(SoundEffect.COMPONENT_PICK) },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragOffset += amount
                                    },
                                    onDragEnd = {
                                        val hitSlot = slotTargetRect.inflate(26f).contains(partChipRect.center)
                                        dragOffset = Offset.Zero
                                        if (hitSlot) {
                                            val ok = onInstallComponent(targetComp.id, spareCost, isLearnMode)
                                            if (ok) {
                                                onUpdate3d(0.86f, true, false)
                                                onDone((98 - mistakes * 8).coerceAtLeast(65))
                                            }
                                        } else {
                                            onPlaySfx(SoundEffect.MINIGAME_ERROR)
                                            feedbackMsg = "Drop meleset! Seret tepat ke kotak [SLOT PCB ${targetComp.code}]."
                                        }
                                    },
                                    onDragCancel = { dragOffset = Offset.Zero }
                                )
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "⠿ Geser ${targetComp.kind.label.substringBefore(" ")} Baru",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                // Highlighted PCB Drop Target Slot
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 54.dp)
                        .onGloballyPositioned { slotTargetRect = it.boundsInWindow() }
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isReplaced) NayrexEmerald.copy(alpha = 0.25f) else NayrexEmerald.copy(alpha = 0.14f))
                        .border(2.dp, NayrexEmerald, RoundedCornerShape(10.dp))
                        .clickable(enabled = isRemoved && !isReplaced) {
                            val ok = onInstallComponent(targetComp.id, spareCost, isLearnMode)
                            if (ok) {
                                onUpdate3d(0.86f, true, false)
                                onDone((98 - mistakes * 8).coerceAtLeast(65))
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (isReplaced) "✓ Terpasang!" else "[ SLOT PCB ${targetComp.code} ]",
                        style = MaterialTheme.typography.labelSmall,
                        color = NayrexEmerald,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SolderingGame(
    repairWork: RepairWorkState,
    onUpdateRepairWork: ((RepairWorkState) -> RepairWorkState) -> Unit,
    onPlaySfx: (SoundEffect) -> Unit,
    onUpdate3d: (Float, Boolean, Boolean) -> Unit,
    onDone: (Int) -> Unit
) {
    var tempC by remember { mutableIntStateOf(300) }
    var solderedPads by remember { mutableStateOf(setOf<String>()) }
    val pads = listOf("Kaki (+)", "Kaki (-)", "Ground Pad")
    val tempReady = tempC in 335..365

    LaunchedEffect(Unit) {
        onUpdateRepairWork { it.copy(activeTool = WorkbenchTool.SOLDER, lidRemoved = true, soldered = false) }
        onUpdate3d(0.75f, true, false)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Atur Suhu Solder (Target 340–360°C) & Solder 3 Pin:", color = NayrexTextPrimary, fontWeight = FontWeight.Bold)
            Text(
                "$tempC°C",
                color = if (tempReady) NayrexEmerald else NayrexAmber,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Slider(
            value = tempC.toFloat(),
            onValueChange = {
                tempC = it.toInt()
                onUpdateRepairWork { rw -> rw.copy(solderTempC = tempC) }
            },
            valueRange = 260f..400f
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            pads.forEach { pad ->
                val done = pad in solderedPads
                Button(
                    onClick = {
                        onPlaySfx(SoundEffect.SOLDER_SPARK)
                        val next = solderedPads + pad
                        solderedPads = next
                        if (next.size >= pads.size) {
                            onUpdateRepairWork { it.copy(soldered = true) }
                            onUpdate3d(0.95f, false, false)
                            onDone(if (tempReady) 98 else 82)
                        }
                    },
                    enabled = tempReady && !done,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (done) NayrexEmerald else NayrexAmber,
                        contentColor = if (done) Color.White else NayrexOnAccent
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (done) "OK" else "Solder $pad", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun ConnectorCrimpGame(
    repairWork: RepairWorkState,
    isLearnMode: Boolean,
    onUpdateRepairWork: ((RepairWorkState) -> RepairWorkState) -> Unit,
    onPlaySfx: (SoundEffect) -> Unit,
    onUpdate3d: (Float, Boolean, Boolean) -> Unit,
    onDone: (Int) -> Unit
) {
    val std = repairWork.rj45Standard.ifBlank { "T568B" }
    val stdHint = if (std == "T568A") "Putih-Hijau, Hijau, Putih-Oranye, Biru..." else "Putih-Oranye, Oranye, Putih-Hijau, Biru..."
    var step by remember { mutableIntStateOf(0) }
    val stages = remember(std) {
        listOf(
            "1. Kupas Jaket Kabel Biru Cat6",
            "2. Susun $std (${if (std == "T568A") "P-Hijau .. Cokelat" else "P-Oranye .. Cokelat"})",
            "3. Masukkan Plug RJ45 & Kunci Tang Crimp"
        )
    }

    LaunchedEffect(Unit) {
        onUpdateRepairWork { it.copy(activeTool = WorkbenchTool.CRIMPING, cableCrimped = false) }
        onUpdate3d(0.65f, false, true)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Zoom 3D Kabel Ethernet: Ikuti standar $std (${step}/3) • ${repairWork.difficultyTier}:",
            color = NayrexCyanBright,
            fontWeight = FontWeight.Bold
        )
        if (isLearnMode) {
            Text("Urutan $std: $stdHint", style = MaterialTheme.typography.labelSmall, color = Color(0xFFBAE6FD))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            stages.forEachIndexed { idx, label ->
                val done = idx < step
                Button(
                    onClick = {
                        if (idx == step) {
                            if (idx == 2) {
                                onPlaySfx(SoundEffect.CRIMP_SNAP)
                                onUpdateRepairWork { it.copy(cableCrimped = true) }
                                onUpdate3d(0.96f, false, false)
                                step = 3
                                onDone(97)
                            } else {
                                onPlaySfx(SoundEffect.WORK_REPAIR)
                                step++
                            }
                        }
                    },
                    enabled = idx == step,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (done) NayrexEmerald else NayrexBlue,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1f).height(50.dp).minimumInteractiveComponentSize()
                ) {
                    Text(if (done) "Selesai" else label, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun CableTestGame(
    onUpdateRepairWork: ((RepairWorkState) -> RepairWorkState) -> Unit,
    onPlaySfx: (SoundEffect) -> Unit,
    onUpdate3d: (Float, Boolean, Boolean) -> Unit,
    onDone: (Int) -> Unit
) {
    var sweptPins by remember { mutableIntStateOf(0) }
    var testing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onUpdateRepairWork { it.copy(activeTool = WorkbenchTool.MULTIMETER, cableTested = false) }
        onUpdate3d(0.75f, false, true)
    }

    LaunchedEffect(testing) {
        if (testing) {
            for (pin in 1..8) {
                delay(120L)
                sweptPins = pin
                onPlaySfx(SoundEffect.ROUTER_BEEP)
            }
            onUpdateRepairWork { it.copy(cableTested = true) }
            onUpdate3d(0.98f, false, false)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("LAN Cable Tester 1–8 LED (${sweptPins}/8 Pin Terhubung):", color = NayrexTextPrimary, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            for (pin in 1..8) {
                val lit = pin <= sweptPins
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (lit) NayrexEmerald else NayrexNavySurface)
                        .border(1.dp, if (lit) Color.White else NayrexPanelBorder, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("$pin", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            if (sweptPins < 8) {
                Button(
                    onClick = { testing = true },
                    enabled = !testing,
                    colors = ButtonDefaults.buttonColors(containerColor = NayrexBlue, contentColor = Color.White)
                ) { Text(if (testing) "Memindai Pin..." else "Uji Urutan Pin 1-8") }
            } else {
                Button(
                    onClick = { onDone(98) },
                    colors = ButtonDefaults.buttonColors(containerColor = NayrexEmerald, contentColor = Color.White)
                ) { Text("Kabel & Power Lulus Uji") }
            }
        }
    }
}

@Composable
private fun FiberMaintenanceGame(
    onUpdateRepairWork: ((RepairWorkState) -> RepairWorkState) -> Unit,
    onPlaySfx: (SoundEffect) -> Unit,
    onUpdate3d: (Float, Boolean, Boolean) -> Unit,
    onDone: (Int) -> Unit
) {
    var cleaved by remember { mutableStateOf(false) }
    var measured by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onUpdateRepairWork { it.copy(activeTool = WorkbenchTool.CLEAVER, fiberCleaned = false) }
        onUpdate3d(0.45f, false, true)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            if (measured) "Optical Power Meter: -18.2 dBm (OPTIMAL!)" else "Perawatan Core Fiber Optik & Uji OPM:",
            color = if (measured) NayrexEmerald else NayrexTextPrimary,
            fontWeight = FontWeight.Bold
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    onPlaySfx(SoundEffect.CRIMP_SNAP)
                    cleaved = true
                },
                enabled = !cleaved,
                colors = ButtonDefaults.buttonColors(containerColor = NayrexBlue, contentColor = Color.White),
                modifier = Modifier.weight(1f)
            ) { Text("1. Potong Core (Cleaver)", style = MaterialTheme.typography.labelSmall) }

            Button(
                onClick = {
                    onPlaySfx(SoundEffect.MINIGAME_SUCCESS)
                    measured = true
                    onUpdateRepairWork { it.copy(fiberCleaned = true) }
                    onUpdate3d(0.96f, false, false)
                    onDone(98)
                },
                enabled = cleaved && !measured,
                colors = ButtonDefaults.buttonColors(containerColor = NayrexEmerald, contentColor = Color.White),
                modifier = Modifier.weight(1f)
            ) { Text("2. Cek Redaman OPM (-18.2 dBm)", style = MaterialTheme.typography.labelSmall) }
        }
    }
}
