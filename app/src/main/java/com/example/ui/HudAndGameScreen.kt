package com.example.ui

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CrashGuard
import com.example.engine3d.NayrexGlRenderer
import com.example.model.*
import com.example.ui.theme.*
import com.example.viewmodel.ActiveModal
import com.example.viewmodel.GameViewModel

@Composable
fun NayrexGameRoot(
    vm: GameViewModel
) {
    val state by vm.gameState.collectAsStateWithLifecycle()
    val sceneMode by vm.sceneMode.collectAsStateWithLifecycle()
    val activeModal by vm.activeModal.collectAsStateWithLifecycle()
    val fieldSession by vm.fieldSession.collectAsStateWithLifecycle()
    val dialogue by vm.activeDialogue.collectAsStateWithLifecycle()
    val selectedReceipt by vm.selectedReceipt.collectAsStateWithLifecycle()
    val snapshot by vm.renderSnapshot.collectAsStateWithLifecycle()
    val simSpeed by vm.simSpeed.collectAsStateWithLifecycle()
    val hasLocalSave by vm.hasLocalSave.collectAsStateWithLifecycle()
    val localSaves by vm.localSaves.collectAsStateWithLifecycle()
    val cloudSaves by vm.cloudSaves.collectAsStateWithLifecycle()
    val isGuestLocalMode = vm.isGuestLocalMode
    val settings by vm.settings.collectAsStateWithLifecycle()
    val banner by vm.statusBanner.collectAsStateWithLifecycle()
    val aiResponse by vm.aiResponseText.collectAsStateWithLifecycle()
    val aiLoading by vm.aiLoading.collectAsStateWithLifecycle()
    val aiError by vm.aiError.collectAsStateWithLifecycle()
    val selectedFurnId by vm.selectedFurnitureId.collectAsStateWithLifecycle()
    val incomingCallJob by vm.incomingCallJob.collectAsStateWithLifecycle()
    val isAppLoading by vm.isAppLoading.collectAsStateWithLifecycle()
    val loadingProgress by vm.loadingProgress.collectAsStateWithLifecycle()
    val loadingMessage by vm.loadingMessage.collectAsStateWithLifecycle()
    val tutorialStep by vm.tutorialStep.collectAsStateWithLifecycle()
    val tappedTutorialObjects by vm.tappedTutorialObjects.collectAsStateWithLifecycle()
    val learnModeEnabled by vm.learnModeEnabled.collectAsStateWithLifecycle()
    val lastJobGrade by vm.lastJobGrade.collectAsStateWithLifecycle()
    val repairWork by vm.repairWorkState.collectAsStateWithLifecycle()
    val npcAgents by vm.npcAgents.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember { NayrexGlRenderer() }
    var mainGlView by remember { mutableStateOf<GLSurfaceView?>(null) }
    var pendingCrashReport by remember { mutableStateOf(CrashGuard.consumePendingReport(context)) }

    LaunchedEffect(snapshot) {
        renderer.snapshot = snapshot
    }

    LaunchedEffect(activeModal, isAppLoading) {
        val glView = mainGlView ?: return@LaunchedEffect
        if (activeModal == ActiveModal.UPGRADE_BOARD) {
            glView.onPause()
        } else {
            glView.onResume()
        }
    }

    DisposableEffect(lifecycleOwner, activeModal) {
        val observer = LifecycleEventObserver { _, event ->
            val glView = mainGlView ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                Lifecycle.Event.ON_RESUME -> {
                    if (activeModal != ActiveModal.UPGRADE_BOARD) {
                        glView.onResume()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // BackHandler for modals, dialogue, or pause menu
    BackHandler(enabled = sceneMode != GameSceneMode.MAIN_MENU) {
        when {
            lastJobGrade != null -> vm.dismissJobGradeResult()
            activeModal != ActiveModal.NONE -> vm.closeModal()
            dialogue != null -> vm.dismissDialogue()
            sceneMode == GameSceneMode.OFFICE_25D -> vm.openModal(ActiveModal.PAUSE_MENU)
            else -> vm.openModal(ActiveModal.SMARTPHONE)
        }
    }

    val sceneFadeAlpha = remember { Animatable(0f) }
    var previousSceneMode by remember { mutableStateOf(sceneMode) }
    LaunchedEffect(sceneMode) {
        if (sceneMode != previousSceneMode) {
            previousSceneMode = sceneMode
            sceneFadeAlpha.snapTo(0.85f)
            sceneFadeAlpha.animateTo(0f, animationSpec = tween(durationMillis = 280))
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Real-time OpenGL ES 2.5D/3D World Layer + Tap-to-Interact raycast + 3D Orbit Drag
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    preserveEGLContextOnPause = true
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    mainGlView = this
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(sceneMode) {
                    if (sceneMode == GameSceneMode.OFFICE_25D || sceneMode == GameSceneMode.FIELD_3D) {
                        detectTapGestures { offset ->
                            val hitId = renderer.pickStationAtScreenTap(offset.x, offset.y)
                            if (hitId != null) {
                                vm.walkDerrexToStation(hitId, renderer)
                            }
                        }
                    }
                }
                .pointerInput(sceneMode) {
                    if (sceneMode == GameSceneMode.REPAIR_3D) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            vm.rotateWorkbenchOrbit(dragAmount.x * 0.35f, dragAmount.y * 0.25f)
                        }
                    }
                }
        )

        if (isAppLoading) {
            StartupLoadingScreen(
                progress = loadingProgress,
                message = loadingMessage
            )
        } else if (sceneMode == GameSceneMode.MAIN_MENU) {
            MainMenuScreen(
                isGuestLocalMode = isGuestLocalMode,
                hasLocalSave = hasLocalSave,
                localSaves = localSaves,
                cloudSaves = cloudSaves,
                settings = settings,
                onNewGame = { slotId, diff, tut -> vm.startNewGame(slotId, diff, tut) },
                onContinueLocal = { vm.continueLocalGame() },
                onReplayTutorial = { vm.replayTutorialFromMenu() },
                onLoadLocalSlot = { vm.loadLocalSlot(it) },
                onDeleteLocalSlot = { vm.deleteLocalSlot(it) },
                onLoadCloud = { vm.loadCloudSave(it) },
                onDeleteCloud = { vm.deleteCloudSave(it) },
                onUpdateSettings = { updated -> vm.updateSettings(updated) }
            )
        } else {
            // Active Game HUD: Distinct Nayrex ISP Blueprint & Fiber Command Theme
            if (sceneMode == GameSceneMode.OFFICE_25D || sceneMode == GameSceneMode.FIELD_3D) {
                GameHudOverlay(
                    state = state,
                    sceneMode = sceneMode,
                    simSpeed = simSpeed,
                    npcCount = npcAgents.size,
                    onSetSimSpeed = { vm.setSimSpeed(it) },
                    onRotateCamera = { vm.rotateCamera() },
                    onOpenPause = { vm.openModal(ActiveModal.PAUSE_MENU) },
                    onOpenBukuKas = { vm.openModal(ActiveModal.BUKU_KAS) },
                    onWalkStation = { stationId -> vm.walkDerrexToStation(stationId, renderer) },
                    onOpenPhone = { vm.openModal(ActiveModal.SMARTPHONE) },
                    onOpenUpgrade = { vm.openModal(ActiveModal.UPGRADE_BOARD) },
                    onSelectJob = { job ->
                        if (job.type == JobType.SERVICE_REPAIR) {
                            vm.startOfficeBenchRepair(job)
                        } else {
                            vm.startFieldJob(job)
                        }
                    },
                    onEndDay = { vm.endDay() }
                )
            }

            // Field 3D utility pole, ODP cable linking & indoor spot survey
            if (sceneMode == GameSceneMode.FIELD_3D && fieldSession != null) {
                val job = state.jobs.firstOrNull { it.id == fieldSession!!.jobId }
                if (job != null && dialogue == null) {
                    FieldStepBannerOverlay(
                        session = fieldSession!!,
                        job = job,
                        repairWork = repairWork,
                        onSetLadderElevation = vm::setFieldLadderElevation,
                        onConnectFieldCable = vm::connectFieldCableSpan,
                        onPlaySfx = vm::playWorkshopSfx,
                        onChooseSpot = { spot -> vm.chooseInstallSpotAndStartMinigames(spot) }
                    )
                }
            }

            // Repair 3D Workbench Minigames
            if (sceneMode == GameSceneMode.REPAIR_3D && fieldSession != null) {
                val job = state.jobs.firstOrNull { it.id == fieldSession!!.jobId }
                if (job != null) {
                    RepairMinigameOverlay(
                        session = fieldSession!!,
                        job = job,
                        inventory = state.inventory,
                        balance = state.balance,
                        timeFormatted = state.timeFormatted,
                        weather = state.weather,
                        repairWork = repairWork,
                        learnModeEnabled = learnModeEnabled,
                        onToggleLearnMode = { vm.toggleLearnMode(it) },
                        onUpdateRepairWork = vm::updateRepairWorkState,
                        onPlaySfx = vm::playWorkshopSfx,
                        onOpenPause = { vm.openModal(ActiveModal.PAUSE_MENU) },
                        onExitRepair = { vm.exitRepairWithoutPenalty() },
                        onUpdate3dVisuals = { sig, cov, fault -> vm.updateRepairVisuals(sig, cov, fault) },
                        onCompleteMinigame = { score -> vm.completeCurrentMinigame(score) },
                        onSelectScrew = vm::selectScrewBolt,
                        onTurnScrew = vm::turnSelectedScrewBolt,
                        onToggleLid = vm::toggleRouterLid,
                        onSetMultimeterMode = vm::setMultimeterMode,
                        onMeasureComponent = vm::measurePcbComponent,
                        onSelectComponent = vm::selectPcbComponent,
                        onRemoveComponent = vm::removeSelectedComponent,
                        onInstallComponent = vm::installReplacementComponent,
                        onRotateOrbit = vm::rotateWorkbenchOrbit,
                        onResetOrbit = vm::resetWorkbenchOrbit
                    )
                }
            }

            // End of day operational closing modal (17:00) rendered beneath BukuKas/Receipt when inspecting kas
            if (state.showEndOfDayReport) {
                EndOfDayReportModal(
                    state = state,
                    onOpenBukuKas = { vm.openModal(ActiveModal.BUKU_KAS) },
                    onOvertime = { vm.startOvertime() },
                    onEndDay = { vm.endDay() }
                )
            }

            // Modals
            when (activeModal) {
                ActiveModal.COMPUTER_OS -> ComputerOsOverlay(
                    state = state,
                    vm = vm,
                    aiResponse = aiResponse,
                    aiLoading = aiLoading,
                    aiError = aiError,
                    onClose = { vm.closeModal() }
                )
                ActiveModal.SMARTPHONE -> SmartphoneOverlay(
                    state = state,
                    vm = vm,
                    aiResponse = aiResponse,
                    aiLoading = aiLoading,
                    aiError = aiError,
                    onClose = { vm.closeModal() }
                )
                ActiveModal.CASHIER -> CashierOverlay(
                    state = state,
                    onPayOffline = { cid, method -> vm.processOfflineCashierPayment(cid, method) },
                    onVerifyTransfer = { txId -> vm.verifyTransferTransaction(txId) },
                    onOpenReceipt = { tx -> vm.openReceipt(tx) },
                    onClose = { vm.closeModal() }
                )
                ActiveModal.RECEIPT -> selectedReceipt?.let { tx ->
                    ReceiptModal(tx = tx, onDismiss = { vm.closeModal() })
                }
                ActiveModal.UPGRADE_BOARD -> UpgradeBoardModal(
                    state = state,
                    vm = vm,
                    onClose = { vm.closeModal() }
                )
                ActiveModal.BUKU_KAS -> BukuKasModal(
                    state = state,
                    onOpenReceipt = { tx -> vm.openReceipt(tx) },
                    onClose = { vm.closeModal() }
                )
                ActiveModal.INVENTORY_RACK -> InventoryRackModal(
                    state = state,
                    onOpenComputerOs = { vm.openModal(ActiveModal.COMPUTER_OS) },
                    onClose = { vm.closeModal() }
                )
                ActiveModal.PAUSE_MENU -> PauseMenuModal(
                    state = state,
                    isGuestLocalMode = isGuestLocalMode,
                    onResume = { vm.closeModal() },
                    onHowToPlay = { vm.openModal(ActiveModal.HOW_TO_PLAY) },
                    onSettings = { vm.openModal(ActiveModal.SETTINGS) },
                    onOpenBukuKas = { vm.openModal(ActiveModal.BUKU_KAS) },
                    onSave = { vm.manualSaveAndSync("Manual Save") },
                    onMainMenu = { vm.returnToMainMenu() }
                )
                ActiveModal.HOW_TO_PLAY -> HowToPlayModal(
                    isGuestLocalMode = isGuestLocalMode,
                    onClose = { vm.openModal(ActiveModal.PAUSE_MENU) }
                )
                ActiveModal.SETTINGS -> SettingsDialog(
                    isGuestLocalMode = isGuestLocalMode,
                    settings = settings,
                    onSave = { updated ->
                        vm.updateSettings(updated)
                        vm.closeModal()
                    },
                    onDismiss = { vm.closeModal() }
                )
                ActiveModal.FURNITURE_EDITOR -> FurnitureEditorOverlay(
                    furniture = state.furniture,
                    selectedId = selectedFurnId,
                    onSelect = { vm.selectFurnitureForEdit(it) },
                    onTransform = { id, dx, dz, rot -> vm.moveOrRotateFurniture(id, dx, dz, rot) },
                    onClose = { vm.closeModal() }
                )
                ActiveModal.INCOMING_CALL -> incomingCallJob?.let { job ->
                    IncomingCallModal(
                        job = job,
                        onAccept = { vm.startFieldJob(job) },
                        onDismiss = { vm.closeModal() }
                    )
                }
                ActiveModal.NONE -> Unit
            }

            // Interactive 8-Step New Player Tutorial Overlay (when in office and no fullscreen modal)
            val activeTutorial = tutorialStep
            if (activeTutorial != null &&
                activeTutorial != TutorialStep.COMPLETED &&
                sceneMode == GameSceneMode.OFFICE_25D &&
                activeModal == ActiveModal.NONE &&
                !state.showEndOfDayReport
            ) {
                TutorialOverlay(
                    step = activeTutorial,
                    tappedObjects = tappedTutorialObjects,
                    onAdvance = { vm.advanceTutorialStep() },
                    onSkip = { vm.skipTutorial() },
                    onOpenRexme = { vm.openModal(ActiveModal.SMARTPHONE) },
                    onOpenPc = { vm.openModal(ActiveModal.COMPUTER_OS) },
                    onOpenUpgrade = { vm.openModal(ActiveModal.UPGRADE_BOARD) },
                    onStartFirstJob = {
                        val firstJob = state.jobs.firstOrNull { it.status != JobStatus.COMPLETED }
                        if (firstJob != null) {
                            if (firstJob.type == JobType.SERVICE_REPAIR) vm.startOfficeBenchRepair(firstJob)
                            else vm.startFieldJob(firstJob)
                        }
                    }
                )
            }

            // Job Grade S/A/B/C/D Celebration Result Modal
            lastJobGrade?.let { res ->
                JobGradeResultModal(
                    result = res,
                    currentXp = state.technicianXp,
                    rank = state.technicianRank,
                    onContinue = { vm.dismissJobGradeResult() }
                )
            }

            // Bottom-Center Voice Dialogue Bar
            dialogue?.let { entry ->
                DialogueBarOverlay(dialogue = entry, onDismiss = { vm.dismissDialogue() })
            }

            // Center Toast Pill
            AnimatedVisibility(
                visible = banner != null,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
            ) {
                Surface(
                    color = NayrexObsidian.copy(alpha = 0.95f),
                    shape = RoundedCornerShape(12.dp),
                    shadowElevation = 8.dp,
                    modifier = Modifier.border(1.5.dp, NayrexCyan, RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = banner.orEmpty(),
                        color = NayrexCyanBright,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }

        if (sceneFadeAlpha.value > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NayrexObsidian.copy(alpha = sceneFadeAlpha.value)),
                contentAlignment = Alignment.Center
            ) {
                if (sceneFadeAlpha.value > 0.35f) {
                    CircularProgressIndicator(
                        color = NayrexCyanBright,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }

        if (!isAppLoading && pendingCrashReport != null) {
            CrashRecoveryModal(
                report = pendingCrashReport!!,
                onDismiss = { pendingCrashReport = null }
            )
        }
    }
}

@Composable
private fun GameHudOverlay(
    state: GameState,
    sceneMode: GameSceneMode,
    simSpeed: Int,
    npcCount: Int,
    onSetSimSpeed: (Int) -> Unit,
    onRotateCamera: () -> Unit,
    onOpenPause: () -> Unit,
    onOpenBukuKas: () -> Unit,
    onWalkStation: (String) -> Unit,
    onOpenPhone: () -> Unit,
    onOpenUpgrade: () -> Unit,
    onSelectJob: (JobOrder) -> Unit,
    onEndDay: () -> Unit
) {
    val activeJobs = remember(state.jobs) { state.jobs.filter { it.status != JobStatus.COMPLETED } }
    val cardBg = Color(0xEB141D2E)
    val cardBorder = Color(0xFF2D4163)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // TOP-LEFT: Midnight Blueprint ISP Telemetry Card + Speed Controls + Job Queue
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .widthIn(min = 216.dp, max = 246.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
            ) {
                // Cyan fiber-optic top strip
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Brush.horizontalGradient(listOf(NayrexCyan, NayrexBlue, NayrexEmerald)))
                )
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Default.Wifi, contentDescription = null, tint = NayrexCyanBright, modifier = Modifier.size(14.dp))
                            Text(
                                text = "HARI ${state.day} • ${state.dayOfWeekLabel}",
                                style = MaterialTheme.typography.labelLarge,
                                color = NayrexTextPrimary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Surface(
                            color = if (state.overtimeActive) NayrexAmber else NayrexEmerald,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (state.overtimeActive) "LEMBUR" else "ONLINE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.overtimeActive) NayrexOnAccent else Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = state.timeFormatted,
                            style = MaterialTheme.typography.titleLarge,
                            color = NayrexCyanBright,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val dayFrac = ((state.minuteOfDay - 8 * 60).toFloat() / (9f * 60f)).coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { dayFrac },
                                color = NayrexCyanBright,
                                trackColor = Color(0xFF23324D),
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("08:00", style = MaterialTheme.typography.labelSmall, color = NayrexTextMuted, fontSize = 9.sp)
                                Text(state.weather.label, style = MaterialTheme.typography.labelSmall, color = NayrexTextSecondary, fontSize = 9.sp)
                                Text("17:00", style = MaterialTheme.typography.labelSmall, color = NayrexTextMuted, fontSize = 9.sp)
                            }
                        }
                    }
                }
            }

            // Sleek ISP Simulation Speed Bar & Menu Trigger
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    IspSpeedButton("||", simSpeed == 0, "speed_0") { onSetSimSpeed(0) }
                    IspSpeedButton("1x", simSpeed == 1, "speed_1") { onSetSimSpeed(1) }
                    IspSpeedButton("2x", simSpeed == 2, "speed_2") { onSetSimSpeed(2) }
                    IspSpeedButton("3x", simSpeed == 3, "speed_3") { onSetSimSpeed(3) }
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(cardBg)
                        .border(1.dp, NayrexCyan.copy(alpha = 0.65f), CircleShape)
                        .clickable(onClick = onOpenPause)
                        .testTag("hud_menu_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Tune, contentDescription = "Jeda & Menu", tint = NayrexCyanBright, modifier = Modifier.size(18.dp))
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(cardBg)
                        .border(1.dp, NayrexCyanBright.copy(alpha = 0.72f), CircleShape)
                        .clickable(onClick = onRotateCamera)
                        .testTag("hud_rotate_camera_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.RotateRight, contentDescription = "Putar Kamera", tint = NayrexCyanBright, modifier = Modifier.size(19.dp))
                }
            }

            // Left Sidebar: Active ISP Work Orders
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(NayrexCyanBright))
                Text(
                    text = "TIKET JARINGAN (${activeJobs.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = NayrexTextSecondary,
                    fontWeight = FontWeight.Bold
                )
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.heightIn(max = 220.dp)
            ) {
                itemsIndexed(activeJobs.take(4), key = { idx, job -> "${idx}_${job.id}" }) { _, job ->
                    val tech = state.employees.firstOrNull { it.id == job.assignedEmployeeId }
                    val accent = when {
                        tech != null -> NayrexEmerald
                        job.type == JobType.SERVICE_REPAIR -> NayrexAmber
                        else -> NayrexCyanBright
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(11.dp))
                            .clickable { onSelectJob(job) }
                            .testTag("sidebar_job_${job.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left Fiber Accent Stripe
                        Box(modifier = Modifier.width(4.dp).height(52.dp).background(accent))
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp).weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (job.type == JobType.SERVICE_REPAIR) Icons.Default.Handyman else Icons.Default.Router,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    job.customerName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NayrexTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                val badgeText = when {
                                    tech != null -> "${tech.name.substringBefore(" ")} ${(job.progress * 100).toInt()}%"
                                    job.isEmergencyOutage -> "DARURAT OUTAGE • ${job.zone.displayName}"
                                    job.type == JobType.SERVICE_REPAIR -> "Servis: ${job.deviceCondition.label}"
                                    else -> "Pasang: ${job.locationType.label}"
                                }
                                Text(badgeText, style = MaterialTheme.typography.labelSmall, color = if (job.isEmergencyOutage) NayrexCrimson else accent, fontSize = 10.sp, maxLines = 1)
                            }
                            Text(
                                formatRupiah(job.rewardFee),
                                style = MaterialTheme.typography.labelSmall,
                                color = NayrexTextSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // TOP-CENTER: Compact ISP Telemetry, Weather & Emergency Outage Pills
        Row(
            modifier = Modifier.align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IspPill("OLT: ${state.usedBandwidthMbps}/${state.bandwidthCapacityMbps} Mbps")
            val speedPenaltyPct = ((1f - state.weather.movementMultiplier) * 100).toInt()
            if (speedPenaltyPct > 0) {
                IspPill(
                    text = "${state.weather.label} • Kerja -$speedPenaltyPct%",
                    accentColor = if (state.weather == WeatherType.STORM) NayrexAmber else NayrexCyanBright
                )
            }
            state.activeOutageZone?.let { outage ->
                IspPill(
                    text = "OUTAGE: ${outage.displayName}",
                    accentColor = NayrexCrimson
                )
            }
            if (sceneMode == GameSceneMode.OFFICE_25D && npcCount > 0) {
                IspPill("Tamu Bengkel: $npcCount")
            }
            if (state.loan.active) {
                IspPill("Cicilan ${formatRupiah(state.loan.dailyInstallment)} (${state.loan.daysRemaining}h)")
            }
            val nextEvent = state.events.firstOrNull { it.endDay >= state.day }
            if (nextEvent != null) {
                val daysLeft = (nextEvent.startDay - state.day).coerceAtLeast(0)
                IspPill(if (daysLeft == 0) "${nextEvent.title} (Aktif)" else "Event: ${nextEvent.title} (${daysLeft}h)")
            }
        }

        // TOP-RIGHT: Blueprint Financial Balance & ISP Rank Card
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .widthIn(min = 216.dp, max = 252.dp)
                .shadow(8.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenBukuKas)
                .testTag("hud_balance_card")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Brush.horizontalGradient(listOf(NayrexEmerald, NayrexCyan)))
            )
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = NayrexEmerald.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            "KAS",
                            style = MaterialTheme.typography.labelSmall,
                            color = NayrexEmerald,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = formatRupiah(state.balance),
                        style = MaterialTheme.typography.titleLarge,
                        color = NayrexEmerald,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val litStars = ((state.reputation / 20f).toInt()).coerceIn(1, 5)
                    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                        for (s in 1..5) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = null,
                                tint = if (s <= litStars) NayrexStarAmber else Color(0xFF334155),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text("${state.reputationTierLabel} • ${state.activeCustomersCount} Plg", style = MaterialTheme.typography.labelSmall, color = NayrexTextSecondary)
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Brush.linearGradient(listOf(NayrexCyan, NayrexBlue))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${state.companyLevelRank}", style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(state.officeLevel.title, style = MaterialTheme.typography.labelSmall, color = NayrexTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
                        val xpFrac = ((state.companyXp % 500) / 500f).coerceIn(0.15f, 1f)
                        LinearProgressIndicator(
                            progress = { xpFrac },
                            color = NayrexCyanBright,
                            trackColor = Color(0xFF23324D),
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                        )
                    }
                }
            }
        }

        // BOTTOM-LEFT: ISP Telemetry Tip Strip
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Default.Bolt, contentDescription = null, tint = NayrexCyanBright, modifier = Modifier.size(14.dp))
            val tipText = when {
                sceneMode == GameSceneMode.FIELD_3D -> "Tap rumah pelanggan bercahaya untuk pemasangan, atau tap Van untuk kembali."
                state.inventory.routers <= 1 || state.inventory.fiberCables <= 1 -> "Stok menipis! Pesan router & kabel di Nayrex OS sebelum mulai servis."
                else -> "Tap meja/objek di kantor 2.5D atau modul perintah di kanan — Derrex berjalan otomatis."
            }
            Text(tipText, color = NayrexTextPrimary, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }

        // BOTTOM-RIGHT: Custom Nayrex ISP Command Dock (Rounded Squircle Tech Tiles in a Fiber Tray!)
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .shadow(10.dp, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xE8111929))
                .border(1.dp, NayrexCyan.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (sceneMode == GameSceneMode.FIELD_3D) {
                IspCommandButton(Icons.Default.Home, "Rumah Klien", NayrexEmerald, "hud_field_house") {
                    onWalkStation("field:customer_house")
                }
                IspCommandButton(Icons.Default.Smartphone, "Rexme", NayrexBlue, "hud_phone_button", onOpenPhone)
                IspCommandButton(Icons.AutoMirrored.Filled.ExitToApp, "Ke Kantor", NayrexCyanBright, "hud_field_return") {
                    onWalkStation("field:return_office")
                }
            } else {
                IspCommandButton(Icons.Default.PointOfSale, "Kasir", NayrexEmerald, "hud_cashier_button") {
                    onWalkStation("furn:${FurnitureType.CASHIER_COUNTER.name}")
                }
                IspCommandButton(Icons.Default.Handyman, "Meja Servis", NayrexCyanBright, "hud_bench_button") {
                    onWalkStation("furn:${FurnitureType.REPAIR_BENCH.name}")
                }
                IspCommandButton(Icons.Default.Dns, "Nayrex OS", NayrexBlue, "hud_pc_button") {
                    onWalkStation("furn:${FurnitureType.PC_DESK.name}")
                }
                IspCommandButton(Icons.Default.PhoneAndroid, "Rexme", Color(0xFF14B8A6), "hud_phone_button", onOpenPhone)
                IspCommandButton(Icons.Default.DomainAdd, "Upgrade NOC", NayrexCyanBright, "hud_upgrade_button", onOpenUpgrade)
                IspCommandButton(
                    Icons.Default.PowerSettingsNew,
                    "Tutup Shift",
                    if (state.minuteOfDay >= 16 * 60) NayrexCyanBright else Color(0xFF94A3B8),
                    "hud_close_office_button",
                    onEndDay
                )
            }
        }
    }
}

@Composable
private fun IspSpeedButton(label: String, active: Boolean, tag: String, onClick: () -> Unit) {
    Surface(
        color = if (active) NayrexCyanBright else Color.Transparent,
        shape = RoundedCornerShape(7.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) Color(0xFF061322) else NayrexTextSecondary,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun IspPill(text: String, accentColor: Color = NayrexCyanBright) {
    Surface(
        color = Color(0xE6141D2E),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun IspCommandButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 2.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.16f))
                .border(1.2.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = NayrexTextPrimary, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun FurnitureEditorOverlay(
    furniture: List<PlacedFurniture>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onTransform: (String, Float, Float, Int) -> Unit,
    onClose: () -> Unit
) {
    val active = furniture.firstOrNull { it.id == selectedId } ?: furniture.firstOrNull()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(16.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        StickyPaperCard(
            tapeAtTopCenter = true,
            modifier = Modifier.fillMaxWidth(0.86f)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("TATA RUANG FURNITURE 2.5D", style = MaterialTheme.typography.titleMedium, color = NayrexTextPrimary, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(containerColor = NayrexCyanBright, contentColor = NayrexOnAccent)
                    ) { Text("Selesai", fontWeight = FontWeight.Bold) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    furniture.take(6).forEach { f ->
                        FilterChip(
                            selected = f.id == active?.id,
                            onClick = { onSelect(f.id) },
                            label = { Text(f.type.displayName.substringBefore(" "), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                if (active != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onTransform(active.id, -0.5f, 0f, 0) }) { Text("Kiri", color = NayrexTextPrimary) }
                        OutlinedButton(onClick = { onTransform(active.id, 0.5f, 0f, 0) }) { Text("Kanan", color = NayrexTextPrimary) }
                        OutlinedButton(onClick = { onTransform(active.id, 0f, -0.5f, 0) }) { Text("Maju", color = NayrexTextPrimary) }
                        OutlinedButton(onClick = { onTransform(active.id, 0f, 0.5f, 0) }) { Text("Mundur", color = NayrexTextPrimary) }
                        Button(
                            onClick = { onTransform(active.id, 0f, 0f, 90) },
                            colors = ButtonDefaults.buttonColors(containerColor = NayrexBlue, contentColor = Color.White)
                        ) { Text("Putar 90°") }
                    }
                }
            }
        }
    }
}
