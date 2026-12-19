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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Dark-styled Papan Servis (Work Board) opened when clicking the Meja Kerja button or 3D workbench.
 * Lets players inspect pending jobs, choose which task to work on first, or assign tasks to
 * Otomatis / Saya / specific hired technicians via the "SIAPA YANG MENGERJAKAN?" dialog.
 */
@Composable
fun WorkBoardModal(
    state: GameState,
    onStartJob: (JobOrder) -> Unit,
    onAssignAuto: (String) -> Unit,
    onAssignPlayer: (String) -> Unit,
    onAssignEmployee: (jobId: String, employeeId: String) -> Unit,
    onOpenCashier: () -> Unit,
    onClose: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Antrian, 1 = Siap Diambil
    var pickerJobId by remember { mutableStateOf<String?>(null) }

    val queueJobs = remember(state.jobs) {
        state.jobs.filter { it.status != JobStatus.COMPLETED && !it.readyForPickup }
    }
    val readyJobs = remember(state.jobs) {
        state.jobs.filter { it.status != JobStatus.COMPLETED && it.readyForPickup }
    }
    val queueCap = (4 + state.officeLevel.level * 2).coerceAtLeast(queueJobs.size)
    val pickerJob = remember(state.jobs, pickerJobId) {
        state.jobs.firstOrNull { it.id == pickerJobId && it.status != JobStatus.COMPLETED }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NayrexGlossyModal(
            title = "PAPAN SERVIS",
            subtitle = "Pilih pekerjaan yang ingin dikerjakan atau tugaskan ke teknisi",
            headerIcon = Icons.Default.Handyman,
            balanceText = formatRupiah(state.balance),
            onClose = onClose,
            closeTestTag = "close_work_board_button",
            maxWidth = 900.dp,
            maxHeightFraction = 0.92f
        ) {
            // Top tabs: Antrian X/Y | Siap Diambil Z
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WorkBoardTabPill(
                    label = "Antrian ${queueJobs.size}/$queueCap",
                    selected = selectedTab == 0,
                    testTag = "workboard_tab_queue",
                    onClick = { selectedTab = 0 }
                )
                WorkBoardTabPill(
                    label = "Siap Diambil ${readyJobs.size}",
                    selected = selectedTab == 1,
                    testTag = "workboard_tab_ready",
                    onClick = { selectedTab = 1 }
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    color = Color(0xFF12274B),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                ) {
                    val techCount = state.employees.count {
                        it.role == EmployeeRole.INSTALL_TECH || it.role == EmployeeRole.SERVICE_TECH
                    }
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = null, tint = NayrexCyanBright, modifier = Modifier.size(15.dp))
                        Text(
                            text = if (techCount > 0) "$techCount Teknisi Aktif" else "Belum ada teknisi",
                            color = Color(0xFFD6E6FA),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            val displayed = if (selectedTab == 0) queueJobs else readyJobs
            if (displayed.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0C1E3B))
                        .border(1.2.dp, Color(0xFF3B82F6).copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            if (selectedTab == 0) Icons.Default.TaskAlt else Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = NayrexCyanBright.copy(alpha = 0.7f),
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = if (selectedTab == 0) "Belum ada servisan atau pekerjaan di antrean." else "Belum ada perangkat yang siap diambil pelanggan.",
                            color = Color(0xFFCBD5E1),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (selectedTab == 0) "Tunggu pelanggan datang ke konter atau cek orderan di Rexme." else "Selesaikan servisan mode Ditinggal agar muncul di sini.",
                            color = Color(0xFF9EC3F2),
                            fontSize = 11.sp
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 235.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    items(displayed, key = { it.id }) { job ->
                        if (selectedTab == 1) {
                            ReadyPickupBoardCard(
                                job = job,
                                onOpenCashier = onOpenCashier
                            )
                        } else {
                            val assignedEmp = state.employees.firstOrNull { it.id == job.assignedEmployeeId }
                            WorkBoardJobCard(
                                job = job,
                                assignedEmployee = assignedEmp,
                                inventory = state.inventory,
                                onOpenAssigneePicker = { pickerJobId = job.id },
                                onStartWork = {
                                    onAssignPlayer(job.id)
                                    onStartJob(job)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Foreground "SIAPA YANG MENGERJAKAN?" dialog overlay
        pickerJob?.let { job ->
            AssigneePickerDialog(
                job = job,
                employees = state.employees,
                allJobs = state.jobs,
                onSelectAuto = {
                    onAssignAuto(job.id)
                    pickerJobId = null
                },
                onSelectPlayer = {
                    onAssignPlayer(job.id)
                    pickerJobId = null
                },
                onSelectPlayerAndStart = {
                    onAssignPlayer(job.id)
                    pickerJobId = null
                    onStartJob(job)
                },
                onSelectEmployee = { empId ->
                    onAssignEmployee(job.id, empId)
                    pickerJobId = null
                },
                onDismiss = { pickerJobId = null }
            )
        }
    }
}

@Composable
private fun WorkBoardTabPill(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) NayrexCtaGoldMid else Color(0xFF132A52),
        shape = RoundedCornerShape(10.dp),
        shadowElevation = if (selected) 5.dp else 1.dp,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(
                width = 1.5.dp,
                color = if (selected) Color(0xFFFFF3B0) else Color(0xFF3B82F6).copy(alpha = 0.6f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            color = if (selected) NayrexCtaGoldInk else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun WorkBoardJobCard(
    job: JobOrder,
    assignedEmployee: Employee?,
    inventory: InventoryState,
    onOpenAssigneePicker: () -> Unit,
    onStartWork: () -> Unit
) {
    val ticketNum = job.id.filter { it.isDigit() }.ifBlank { "1" }.padStart(3, '0')
    val isPlayerOwned = job.assignedEmployeeId == "player"
    val isAuto = job.assignedEmployeeId == null
    val hasParts = inventory.routers >= job.requiredRouters &&
        inventory.fiberCables >= job.requiredCables &&
        inventory.connectors >= job.requiredConnectors
    val totalSteps = job.minigameSequence.size.coerceAtLeast(1)
    val doneSteps = (job.progress * totalSteps).toInt().coerceIn(0, totalSteps)
    val pct = (job.progress * 100).toInt().coerceIn(0, 100)

    val assigneeLabel = when {
        assignedEmployee != null -> assignedEmployee.name.substringBefore(" ")
        isPlayerOwned -> "Saya"
        else -> "Otomatis"
    }
    val assigneeBg = when {
        assignedEmployee != null -> Color(0xFF1D4ED8)
        isPlayerOwned -> Color(0xFF0F766E)
        else -> Color(0xFF1E355A)
    }
    val accentBorder = when {
        job.isEmergencyOutage -> Color(0xFFEF4444)
        assignedEmployee != null -> NayrexCyanBright
        isPlayerOwned -> Color(0xFF2DD4BF)
        else -> Color(0xFF3B82F6).copy(alpha = 0.65f)
    }

    Surface(
        color = Color(0xFF11264A),
        shape = RoundedCornerShape(14.dp),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.6.dp, accentBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenAssigneePicker)
            .testTag("workboard_card_${job.id}")
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Header row: #Ticket | Assignee Chip | Deadline badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "#$ticketNum",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Surface(
                    color = assigneeBg,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenAssigneePicker)
                        .testTag("workboard_assign_${job.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                assignedEmployee != null -> Icons.Default.Engineering
                                isPlayerOwned -> Icons.Default.Home
                                else -> Icons.Default.AutoAwesome
                            },
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = assigneeLabel,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    color = if (job.isEmergencyOutage) Color(0xFF991B1B) else Color(0xFF0A1933),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.border(1.dp, if (job.isEmergencyOutage) Color(0xFFF87171) else Color(0xFF334E7B), RoundedCornerShape(8.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = if (job.isEmergencyOutage) Color(0xFFFCA5A5) else Color(0xFF9EC3F2), modifier = Modifier.size(10.dp))
                        Text(
                            text = if (job.isEmergencyOutage) "Darurat" else "H-${job.deadlineDay}",
                            color = if (job.isEmergencyOutage) Color(0xFFFCA5A5) else Color(0xFFD6E6FA),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // Device / service summary row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(Color(0xFF1D4ED8), Color(0xFF0E2242))))
                        .border(1.4.dp, NayrexCyanBright.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (job.type == JobType.SERVICE_REPAIR) Icons.Default.Router else Icons.Default.SettingsInputAntenna,
                        contentDescription = null,
                        tint = NayrexCyanBright,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = job.type.label,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = job.customerName,
                        color = Color(0xFF9EC3F2),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Kesulitan ", color = Color(0xFFCBD5E1), fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                        DifficultyBolts(difficulty = job.difficulty)
                    }
                }
            }

            Text(
                text = "\"${job.issueSummary}\"",
                color = Color(0xFFD6E6FA),
                fontSize = 10.sp,
                lineHeight = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Steps dots + Parts availability
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Langkah", color = Color(0xFF9EC3F2), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (i in 0 until totalSteps.coerceAtMost(7)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (i < doneSteps) Color(0xFF4ADE80) else Color(0xFF284775))
                        )
                    }
                }
                Text("$doneSteps/$totalSteps", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                Surface(
                    color = if (hasParts) Color(0xFF0E3228) else Color(0xFF3F1D2B),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (hasParts) "Part ✓" else "Kurang Part",
                        color = if (hasParts) Color(0xFF4ADE80) else Color(0xFFFCA5A5),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            // Bottom row: Payout | Employee Progress Bar OR Gold "Kerjakan" button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatRupiah(job.effectiveFee),
                    color = Color(0xFF4ADE80),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                if (assignedEmployee != null) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.width(126.dp)
                    ) {
                        Surface(
                            color = Color(0xFF153466),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, NayrexCyanBright.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Dikerjakan ${assignedEmployee.name.substringBefore(" ")} $pct%",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                LinearProgressIndicator(
                                    progress = { job.progress.coerceIn(0.03f, 1f) },
                                    color = NayrexCyanBright,
                                    trackColor = Color(0xFF0A1933),
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }
                } else {
                    Button(
                        onClick = onStartWork,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NayrexCtaGoldMid,
                            contentColor = NayrexCtaGoldInk
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(36.dp)
                            .testTag("workboard_start_${job.id}")
                    ) {
                        Text(
                            text = if (isAuto || isPlayerOwned) "Kerjakan" else "Ambil",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadyPickupBoardCard(
    job: JobOrder,
    onOpenCashier: () -> Unit
) {
    val ticketNum = job.id.filter { it.isDigit() }.ifBlank { "1" }.padStart(3, '0')
    Surface(
        color = Color(0xFF0E2F2A),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.6.dp, Color(0xFF22C55E), RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("#$ticketNum • ${job.customerName}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, modifier = Modifier.weight(1f))
                Surface(color = Color(0xFF16A34A), shape = RoundedCornerShape(6.dp)) {
                    Text("SIAP", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }
            Text(job.type.label, color = Color(0xFF86EFAC), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("Jadwal ambil H-${job.pickupScheduledDay}", color = Color(0xFFD6E6FA), fontSize = 10.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(formatRupiah(job.effectiveFee), color = Color(0xFF4ADE80), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                Button(
                    onClick = onOpenCashier,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A), contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("workboard_pickup_${job.id}")
                ) {
                    Text("Ke Kasir", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun AssigneePickerDialog(
    job: JobOrder,
    employees: List<Employee>,
    allJobs: List<JobOrder>,
    onSelectAuto: () -> Unit,
    onSelectPlayer: () -> Unit,
    onSelectPlayerAndStart: () -> Unit,
    onSelectEmployee: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val popScale = remember { Animatable(0.88f) }
    val popAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { popAlpha.animateTo(1f, tween(150)) }
        launch { popScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium)) }
    }

    val ticketNum = job.id.filter { it.isDigit() }.ifBlank { "1" }.padStart(3, '0')
    val currentWorker = employees.firstOrNull { it.id == job.assignedEmployeeId }
    val currentPct = (job.progress * 100).toInt().coerceIn(0, 100)
    val isAutoSelected = job.assignedEmployeeId == null
    val isPlayerSelected = job.assignedEmployeeId == "player"

    val techs = remember(employees) {
        employees.filter { it.role == EmployeeRole.INSTALL_TECH || it.role == EmployeeRole.SERVICE_TECH }
            .ifEmpty { employees.filter { it.role != EmployeeRole.CASHIER } }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC0030C1C).copy(alpha = 0.78f * popAlpha.value))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss
            )
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        val outerShape = RoundedCornerShape(20.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .widthIn(min = 430.dp, max = 660.dp)
                .heightIn(max = 520.dp)
                .graphicsLayer {
                    scaleX = popScale.value
                    scaleY = popScale.value
                    alpha = popAlpha.value
                }
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, end = 6.dp)
                    .shadow(18.dp, outerShape, ambientColor = NayrexCyanBright, spotColor = NayrexBlue)
                    .clip(outerShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFA102447), Color(0xFC0A1730))))
                    .border(2.2.dp, Brush.linearGradient(listOf(NayrexCyanBright, NayrexBlue, NayrexCyanBright)), outerShape)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(end = 36.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(NayrexHeaderBlueStart, NayrexBlue)))
                            .border(1.5.dp, NayrexCyanBright, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PersonSearch, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SIAPA YANG MENGERJAKAN?",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "#$ticketNum • ${job.customerName} — ${job.issueSummary}",
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Kesulitan", color = Color(0xFF9EC3F2), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        DifficultyBolts(difficulty = job.difficulty)
                    }
                }

                // Reassignment progress reset warning banner (matches screenshot!)
                if (currentWorker != null && currentPct > 0) {
                    Surface(
                        color = Color(0xFF3E2A12),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().border(1.2.dp, Color(0xFFF59E0B), RoundedCornerShape(10.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(16.dp))
                            Text(
                                text = "${currentWorker.name} sedang mengerjakannya ($currentPct%). Kalau dipindah ke orang lain, pekerjaannya diulang dari awal.",
                                color = Color(0xFFFDE68A),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Scrollable options list
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    // Option 1: Otomatis
                    AssigneeOptionRow(
                        icon = Icons.Default.Check,
                        iconTint = Color(0xFF4ADE80),
                        title = "Otomatis",
                        subtitle = if (currentWorker != null) {
                            "${currentWorker.name.substringBefore(" ")} meneruskan pekerjaannya."
                        } else {
                            "Teknisi yang kosong dan sanggup mengambilnya sendiri. Kalau tidak ada, menunggu kamu."
                        },
                        selected = isAutoSelected,
                        accentColor = Color(0xFF22C55E),
                        testTag = "assign_option_auto",
                        onClick = onSelectAuto
                    )

                    // Option 2: Saya (Player)
                    AssigneeOptionRow(
                        icon = Icons.Default.Home,
                        iconTint = NayrexCyanBright,
                        title = "Saya",
                        subtitle = "Khusus kamu. Teknisi tidak akan menyentuhnya.",
                        selected = isPlayerSelected,
                        accentColor = NayrexCyanBright,
                        trailingButton = {
                            Button(
                                onClick = onSelectPlayerAndStart,
                                colors = ButtonDefaults.buttonColors(containerColor = NayrexCtaGoldMid, contentColor = NayrexCtaGoldInk),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.minimumInteractiveComponentSize().height(34.dp).testTag("assign_start_now_button")
                            ) {
                                Text("Kerjakan", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        },
                        testTag = "assign_option_player",
                        onClick = onSelectPlayer
                    )

                    // Option 3..N: Hired employees
                    if (techs.isEmpty()) {
                        Surface(
                            color = Color(0xFF0E1F3D),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFF334E7B), RoundedCornerShape(12.dp))
                        ) {
                            Text(
                                text = "Belum ada teknisi yang direkrut. Rekrut staf di menu Upgrade → Staf agar pekerjaan bisa didelegasikan.",
                                color = Color(0xFF9EC3F2),
                                fontSize = 11.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        techs.forEach { emp ->
                            val isSelected = emp.id == job.assignedEmployeeId
                            val busyJob = allJobs.firstOrNull { it.id == emp.assignedJobId && it.status != JobStatus.COMPLETED }
                            val busyTicket = busyJob?.id?.filter { it.isDigit() }?.ifBlank { "1" }?.padStart(3, '0')
                            val tier = when {
                                emp.skill >= 82 -> "Senior"
                                emp.skill >= 68 -> "Madya"
                                else -> "Pemula"
                            }
                            val reqSkill = 55 + job.difficulty * 8
                            val isOverQualified = emp.skill >= reqSkill + 8
                            val isOverwhelmed = emp.skill < reqSkill
                            val estMinutes = ((140f - emp.speed * 0.7f) + job.difficulty * 18f).toInt().coerceIn(25, 210)
                            val estHours = estMinutes / 60
                            val estRemMin = estMinutes % 60
                            val estLabel = if (estHours > 0) "± $estHours jam $estRemMin mnt kerja" else "± $estRemMin mnt kerja"
                            val isWorkingThis = busyJob?.id == job.id
                            val statusText = when {
                                isWorkingThis -> "Mengerjakan ini $currentPct%"
                                busyJob != null -> "Sibuk: #$busyTicket ${(busyJob.progress * 100).toInt()}%"
                                else -> "Tersedia sekarang"
                            }

                            Surface(
                                color = if (isSelected) Color(0xFF163A70) else Color(0xFF11264A),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .border(
                                        width = if (isSelected) 2.2.dp else 1.2.dp,
                                        color = if (isSelected) NayrexCyanBright else Color(0xFF3B82F6).copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onSelectEmployee(emp.id) }
                                    .testTag("assign_option_emp_${emp.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.Build, contentDescription = null, tint = if (isSelected) NayrexCtaGoldTop else NayrexCyanBright, modifier = Modifier.size(19.dp))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(emp.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                            Text(
                                                "${emp.role.title.uppercase()} • $tier • $statusText",
                                                color = Color(0xFFCBD5E1),
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(estLabel, color = Color(0xFF9EC3F2), fontSize = 10.sp)
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            BadgePill(
                                                text = if (!isOverwhelmed) "Hasil BAGUS" else "Hasil LUMAYAN",
                                                bg = if (!isOverwhelmed) Color(0xFF15803D) else Color(0xFFB45309)
                                            )
                                            if (isOverQualified) {
                                                BadgePill(text = "★ SPESIALIS", bg = Color(0xFF0E7490))
                                            }
                                            if (isOverwhelmed) {
                                                BadgePill(text = "⚠ DI ATAS KEMAMPUANNYA", bg = Color(0xFFB91C1C))
                                            }
                                            BadgePill(text = "↑ JAM TERBANG +1", bg = Color(0xFF1E3A66))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Red glossy circular X close button
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFFEF4444), Color(0xFFB91C1C))))
                    .border(2.2.dp, Color(0xFFFFD4D4), CircleShape)
                    .clickable(onClick = onDismiss)
                    .testTag("close_assignee_picker_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color.White, modifier = Modifier.size(21.dp))
            }
        }
    }
}

@Composable
private fun AssigneeOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    selected: Boolean,
    accentColor: Color,
    testTag: String,
    trailingButton: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) accentColor.copy(alpha = 0.16f) else Color(0xFF11264A),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .border(
                width = if (selected) 2.2.dp else 1.2.dp,
                color = if (selected) accentColor else Color(0xFF3B82F6).copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                Text(subtitle, color = Color(0xFFCBD5E1), fontSize = 10.sp)
            }
            trailingButton?.invoke()
        }
    }
}

@Composable
private fun BadgePill(text: String, bg: Color) {
    Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 8.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun DifficultyBolts(difficulty: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        for (i in 1..5) {
            Icon(
                Icons.Default.Bolt,
                contentDescription = null,
                tint = if (i <= difficulty.coerceIn(1, 5)) Color(0xFFFBBF24) else Color(0xFF334E7B),
                modifier = Modifier.size(11.dp)
            )
        }
    }
}
