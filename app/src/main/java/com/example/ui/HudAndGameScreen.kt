package com.example.ui

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.draw.rotate
import kotlinx.coroutines.delay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
    val serviceNegotiation by vm.serviceNegotiation.collectAsStateWithLifecycle()
    val lastCustomerRating by vm.lastCustomerRating.collectAsStateWithLifecycle()
    val isProcessingPayment by vm.isProcessingPayment.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember { NayrexGlRenderer() }
    var mainGlView by remember { mutableStateOf<GLSurfaceView?>(null) }
    var pendingCrashReport by remember { mutableStateOf(CrashGuard.consumePendingReport(context)) }

    LaunchedEffect(snapshot) {
        renderer.snapshot = snapshot
    }

    LaunchedEffect(renderer) {
        vm.derrexWalkRequests.collect { req ->
            renderer.walkToStation(req.targetX, req.targetZ, req.facingYaw) {
                if (req.actionTag == "nanay_counter") {
                    vm.onDerrexArrivedAtNanayCounter()
                }
            }
        }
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
            sceneFadeAlpha.animateTo(1f, animationSpec = tween(durationMillis = 150))
            delay(50L)
            sceneFadeAlpha.animateTo(0f, animationSpec = tween(durationMillis = 320))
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
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val downPos = down.position
                            var movedTotal = 0f
                            var pinchOccurred = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.count { it.pressed }
                                if (pressed == 0) break
                                if (pressed >= 2) {
                                    pinchOccurred = true
                                    val zoom = event.calculateZoom()
                                    if (kotlin.math.abs(zoom - 1f) > 0.005f) {
                                        vm.zoomCameraBy(zoom)
                                    }
                                    val pan = event.calculatePan()
                                    if (pan.getDistance() > 0.5f) {
                                        vm.panCamera(pan.x, pan.y)
                                    }
                                    event.changes.forEach { it.consume() }
                                } else {
                                    val change = event.changes.firstOrNull { it.pressed }
                                    if (change != null) {
                                        val delta = change.position - change.previousPosition
                                        val dist = delta.getDistance()
                                        movedTotal += dist
                                        if (movedTotal > 12f) {
                                            vm.panCamera(delta.x, delta.y)
                                            change.consume()
                                        }
                                    }
                                }
                            }
                            if (!pinchOccurred && movedTotal <= 12f) {
                                val hitId = renderer.pickStationAtScreenTap(downPos.x, downPos.y)
                                if (hitId != null) {
                                    vm.walkDerrexToStation(hitId, renderer)
                                }
                            }
                        }
                    } else if (sceneMode == GameSceneMode.REPAIR_3D) {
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
            val nextEvt = state.events.firstOrNull { it.endDay >= state.day }
            MainMenuScreen(
                isGuestLocalMode = isGuestLocalMode,
                hasLocalSave = hasLocalSave,
                localSaves = localSaves,
                cloudSaves = cloudSaves,
                settings = settings,
                currentDay = state.day,
                currentBalance = state.balance,
                currentReputation = state.reputation,
                currentLevel = state.companyLevelRank,
                upcomingEventTitle = nextEvt?.title ?: "Promo Paket Internet",
                upcomingEventSubtitle = nextEvt?.let { "Hari ke-${it.startDay} s/d ${it.endDay}" } ?: "Hari ke-2 s/d 4",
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
            // Dynamic NPC comic speech bubbles + circular patience rings (hidden during modals/Secret Quest dialogue)
            if (sceneMode == GameSceneMode.OFFICE_25D &&
                activeModal == ActiveModal.NONE &&
                dialogue == null &&
                lastJobGrade == null &&
                !state.showEndOfDayReport
            ) {
                NpcSpeechBubbleAndPatienceOverlay(
                    npcAgents = npcAgents,
                    projectedHeads = renderer.projectedNpcHeads
                )
            }

            // Active Game HUD: Cohesive Dark Navy/Cyan/Gold Command HUD
            if (sceneMode == GameSceneMode.OFFICE_25D || sceneMode == GameSceneMode.FIELD_3D) {
                val waitingNpcs = npcAgents.filter {
                    !it.isNanaySpecial && !it.angryLeaving &&
                        (it.state == NpcState.INTERACTING || it.state == NpcState.WAITING)
                }
                val hasCounterWaiter = waitingNpcs.isNotEmpty()
                val urgentPatienceFrac = waitingNpcs.minOfOrNull { (it.patience / 100f).coerceIn(0f, 1f) }
                GameHudOverlay(
                    state = state,
                    sceneMode = sceneMode,
                    simSpeed = simSpeed,
                    npcCount = npcAgents.size,
                    hasCounterWaiter = hasCounterWaiter,
                    waitingCashierCount = waitingNpcs.size,
                    urgentCashierPatience = urgentPatienceFrac,
                    onToggleShopOpen = { vm.toggleShopOpen() },
                    onSetSimSpeed = { vm.setSimSpeed(it) },
                    onRotateCamera = { vm.rotateCamera() },
                    onZoomIn = { vm.zoomCameraStep(0.18f) },
                    onZoomOut = { vm.zoomCameraStep(-0.18f) },
                    onResetCamera = { vm.resetCameraView() },
                    onOpenPendingEvent = { vm.openPendingEventModal() },
                    onOpenPause = { vm.openModal(ActiveModal.PAUSE_MENU) },
                    onOpenBukuKas = { vm.openModal(ActiveModal.BUKU_KAS) },
                    onWalkStation = { stationId -> vm.walkDerrexToStation(stationId, renderer) },
                    onOpenPhone = { vm.openModal(ActiveModal.SMARTPHONE) },
                    onOpenUpgrade = { vm.openModal(ActiveModal.UPGRADE_BOARD) },
                    onOpenWorkBoard = { vm.openModal(ActiveModal.WORK_BOARD) },
                    onSelectJob = { job ->
                        if (job.readyForPickup && job.status != JobStatus.COMPLETED) {
                            vm.openModal(ActiveModal.CASHIER)
                        } else {
                            vm.openModal(ActiveModal.WORK_BOARD)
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
                ActiveModal.CASHIER -> NayrexPosCashierOverlay(
                    state = state,
                    npcAgents = npcAgents,
                    isProcessingPayment = isProcessingPayment,
                    onServeCounterQueue = { vm.serveWaitingCounterCustomer() },
                    onStartBargain = { npcId -> vm.startServiceNegotiationForCounterNpc(npcId) },
                    onHandoverPickup = { jobId -> vm.handoverCompletedPickupJob(jobId) },
                    onPayOffline = { cid, method -> vm.processOfflineCashierPayment(cid, method) },
                    onVerifyTransfer = { txId -> vm.verifyTransferTransaction(txId) },
                    onOpenReceipt = { tx -> vm.openReceipt(tx) },
                    onOpenPackageArrival = { vm.openModal(ActiveModal.PACKAGE_ARRIVAL) },
                    onClose = { vm.closeModal() }
                )
                ActiveModal.CUSTOMER_RATING -> lastCustomerRating?.let { summary ->
                    CustomerRatingModal(
                        summary = summary,
                        onDone = { vm.dismissCustomerRatingAndAdvance() }
                    )
                }
                ActiveModal.PACKAGE_ARRIVAL -> PackageArrivalModal(
                    shipments = state.arrivingShipments,
                    onDefer = { vm.deferArrivingShipment() },
                    onAccept = { shipId -> vm.receiveArrivingShipment(shipId) }
                )
                ActiveModal.UPDATE_LOG -> UpdateLogModal(
                    onDismiss = { vm.closeModal() }
                )
                ActiveModal.SERVICE_NEGOTIATION -> serviceNegotiation?.let { neg ->
                    ServiceNegotiationModal(
                        negotiation = neg,
                        currentDay = state.day,
                        onBargainAction = { act -> vm.bargainAction(act) },
                        onSelectPickupMode = { mode, days -> vm.setNegotiationPickupMode(mode, days) },
                        onToggleWarranty = { vm.toggleNegotiationWarranty(it) },
                        onConfirm = { vm.confirmNegotiatedService() },
                        onClose = { vm.dismissServiceNegotiation() }
                    )
                }
                ActiveModal.EVENT_CHOICE -> state.eventPolicy.pendingEvent?.let { evt ->
                    EventChoiceModal(
                        event = evt,
                        currentBalance = state.balance,
                        onChoose = { cid -> vm.resolveBusinessEvent(cid) },
                        onClose = { vm.closeModal() }
                    )
                }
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
                ActiveModal.WEDDING_CUTSCENE -> WeddingCutsceneModal(
                    state = state,
                    onComplete = { vm.completeWeddingCutscene() }
                )
                ActiveModal.WORK_BOARD -> WorkBoardModal(
                    state = state,
                    onStartJob = { job ->
                        vm.closeModal()
                        if (job.type == JobType.SERVICE_REPAIR) {
                            vm.startOfficeBenchRepair(job)
                        } else {
                            vm.startFieldJob(job)
                        }
                    },
                    onAssignAuto = { jobId -> vm.assignJobAuto(jobId) },
                    onAssignPlayer = { jobId -> vm.assignJobToPlayer(jobId) },
                    onAssignEmployee = { jobId, empId -> vm.assignJobToEmployee(jobId, empId) },
                    onOpenCashier = { vm.openModal(ActiveModal.CASHIER) },
                    onClose = { vm.closeModal() }
                )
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
                DialogueBarOverlay(
                    dialogue = entry,
                    onSelectChoice = { vm.selectDialogueChoice(it) },
                    onDismiss = { vm.dismissDialogue() }
                )
            }

            // Compact Bottom-Center System Toast (never overlaps top-center pills or NPC speech bubbles)
            AnimatedVisibility(
                visible = banner != null && activeModal == ActiveModal.NONE,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 68.dp)
            ) {
                Surface(
                    color = Color(0xF00B1730),
                    shape = RoundedCornerShape(12.dp),
                    shadowElevation = 8.dp,
                    modifier = Modifier.border(1.5.dp, NayrexCyanBright, RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = banner.orEmpty(),
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameHudOverlay(
    state: GameState,
    sceneMode: GameSceneMode,
    simSpeed: Int,
    npcCount: Int,
    hasCounterWaiter: Boolean,
    waitingCashierCount: Int = 0,
    urgentCashierPatience: Float? = null,
    onToggleShopOpen: () -> Unit = {},
    onSetSimSpeed: (Int) -> Unit,
    onRotateCamera: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onResetCamera: () -> Unit,
    onOpenPendingEvent: () -> Unit,
    onOpenPause: () -> Unit,
    onOpenBukuKas: () -> Unit,
    onWalkStation: (String) -> Unit,
    onOpenPhone: () -> Unit,
    onOpenUpgrade: () -> Unit,
    onOpenWorkBoard: () -> Unit = {},
    onSelectJob: (JobOrder) -> Unit,
    onEndDay: () -> Unit
) {
    val activeJobs = remember(state.jobs) { state.jobs.filter { it.status != JobStatus.COMPLETED } }
    var servisanExpanded by remember { mutableStateOf(true) }
    val chevronRot by animateFloatAsState(
        targetValue = if (servisanExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "servisan_chevron_rot"
    )
    val pendingEvent = state.eventPolicy.pendingEvent
    val eventBadge = state.eventPolicy.activeEventBadge
    val darkCardBg = Color(0xEC0D1E3A)
    val darkCardBorder = Color(0xFF3B82F6).copy(alpha = 0.68f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        // TOP-LEFT: Dark Navy Day/Clock Card + Clickable BUKA/TUTUP + Speed/Camera Bar + Servisan Queue
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .width(204.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Surface(
                color = darkCardBg,
                shape = RoundedCornerShape(14.dp),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, darkCardBorder, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Wifi, contentDescription = null, tint = NayrexCyanBright, modifier = Modifier.size(14.dp))
                            Text(
                                text = "H${state.day} • ${state.dayOfWeekLabel.lowercase().replaceFirstChar { it.uppercase() }}",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        // Clickable BUKA (green) <-> TUTUP (red) toggle synced to 3D door sign & NPC spawning
                        val isOpen = state.isShopOpen
                        val pillBg = when {
                            !isOpen -> Color(0xFFDC2626)
                            state.overtimeActive -> Color(0xFFD97706)
                            else -> Color(0xFF16A34A)
                        }
                        val pillLabel = when {
                            !isOpen -> "TUTUP"
                            state.overtimeActive -> "LEMBUR"
                            else -> "BUKA"
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(pillBg)
                                .border(1.2.dp, Color.White.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                                .clickable(onClick = onToggleShopOpen)
                                .testTag("hud_shop_open_toggle")
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = pillLabel,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = state.timeFormatted,
                            color = NayrexCtaGoldTop,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            val dayFrac = ((state.minuteOfDay - 8 * 60).toFloat() / (9f * 60f)).coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { dayFrac },
                                color = NayrexCtaGoldMid,
                                trackColor = Color(0xFF233C66),
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(state.weather.label, color = Color(0xFFD6E6FA), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text("08–17", color = Color(0xFF9EC3F2), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Dark Speed Controls + Camera + Menu Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(darkCardBg)
                        .border(1.2.dp, darkCardBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(1.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HudSpeedButton("||", simSpeed == 0, false, "speed_0") { onSetSimSpeed(0) }
                    HudSpeedButton("▶", simSpeed == 1, true, "speed_1") { onSetSimSpeed(1) }
                    HudSpeedButton(">>", simSpeed >= 2, false, "speed_2") { onSetSimSpeed(if (simSpeed == 2) 3 else 2) }
                }
                HudMiniCircleButton(Icons.Default.Tune, "Menu & Pengaturan", "hud_menu_button", onOpenPause)
                HudMiniCircleButton(Icons.Default.ZoomIn, "Perbesar Kamera", "hud_zoom_in_button", onZoomIn)
                HudMiniCircleButton(Icons.Default.ZoomOut, "Perkecil Kamera", "hud_zoom_out_button", onZoomOut)
                HudMiniCircleButton(Icons.Default.MyLocation, "Reset Kamera", "hud_reset_camera_button", onResetCamera)
            }

            // Dark Glossy Animated Dropdown "SERVISAN" Header + Ticket Cards
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.horizontalGradient(listOf(NayrexHeaderBlueStart, NayrexDeepNavy)))
                    .border(1.2.dp, NayrexCyanBright.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                    .clickable { servisanExpanded = !servisanExpanded }
                    .testTag("hud_servisan_dropdown_toggle")
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Assignment, contentDescription = null, tint = NayrexCtaGoldTop, modifier = Modifier.size(15.dp))
                Text("SERVISAN", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                Surface(color = NayrexCtaGoldMid, shape = CircleShape) {
                    Text(
                        "${activeJobs.size}",
                        color = NayrexCtaGoldInk,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (servisanExpanded) "Tutup daftar servisan" else "Buka daftar servisan",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp).rotate(chevronRot)
                )
            }

            AnimatedVisibility(
                visible = servisanExpanded,
                enter = expandVertically(animationSpec = tween(240), expandFrom = Alignment.Top) + fadeIn(tween(180)),
                exit = shrinkVertically(animationSpec = tween(200), shrinkTowards = Alignment.Top) + fadeOut(tween(150))
            ) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.heightIn(max = 178.dp)
                ) {
                    if (activeJobs.isEmpty()) {
                        item {
                            Surface(
                                color = Color(0xD80E2242),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            ) {
                                Text(
                                    "Tidak ada servisan aktif.",
                                    color = Color(0xFF9EC3F2),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                    itemsIndexed(activeJobs.take(4), key = { idx, job -> "${idx}_${job.id}" }) { _, job ->
                        val tech = state.employees.firstOrNull { it.id == job.assignedEmployeeId }
                        val isReady = job.readyForPickup && job.status != JobStatus.COMPLETED
                        val badgeBg = when {
                            isReady -> Color(0xFF15803D)
                            job.pickupMode == ServicePickupMode.DITINGGAL -> Color(0xFF1D4ED8)
                            job.isEmergencyOutage -> Color(0xFFB91C1C)
                            else -> Color(0xFFB45309)
                        }
                        val badgeLabel = when {
                            isReady -> "SIAP AMBIL"
                            tech != null -> "${tech.name.substringBefore(" ")} ${(job.progress * 100).toInt()}%"
                            job.assignedEmployeeId == "player" -> "SAYA"
                            job.isEmergencyOutage -> "DARURAT"
                            job.pickupMode == ServicePickupMode.DITINGGAL -> "TITIP • H-${job.pickupScheduledDay}"
                            else -> "OTOMATIS"
                        }
                        Surface(
                            color = Color(0xEB0E2242),
                            shape = RoundedCornerShape(10.dp),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.3.dp,
                                    color = if (isReady) Color(0xFF4ADE80) else Color(0xFF3B82F6).copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectJob(job) }
                                .testTag("sidebar_job_${job.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(badgeBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (job.type == JobType.SERVICE_REPAIR) Icons.Default.Handyman else Icons.Default.Router,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(job.customerName, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                                    Surface(color = badgeBg, shape = RoundedCornerShape(5.dp)) {
                                        Text(
                                            badgeLabel,
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    formatRupiah(job.effectiveFee).replace("Rp ", ""),
                                    color = Color(0xFF4ADE80),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // TOP-CENTER: Bounded FlowRow strictly between Top-Left (204dp) and Top-Right (194dp) — ZERO OVERLAP!
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(start = 212.dp, end = 202.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (pendingEvent != null) {
                    Surface(
                        color = NayrexCtaGoldMid,
                        shape = RoundedCornerShape(10.dp),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.5.dp, Color(0xFFFFF3B0), RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenPendingEvent)
                            .testTag("hud_pending_event_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = NayrexCtaGoldInk, modifier = Modifier.size(14.dp))
                            Text(
                                "EVENT: ${pendingEvent.kind.tagLabel}",
                                color = NayrexCtaGoldInk,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (eventBadge.isNotBlank()) {
                    HudNavyBadgePill(Icons.Default.Campaign, eventBadge, NayrexCyanBright)
                }
                val speedPenaltyPct = ((1f - state.weather.movementMultiplier) * 100).toInt()
                if (speedPenaltyPct > 0) {
                    HudNavyBadgePill(Icons.Default.Thunderstorm, "${state.weather.label} -$speedPenaltyPct%", Color(0xFFFDE047))
                }
                state.activeOutageZone?.let { outage ->
                    HudNavyBadgePill(Icons.Default.Warning, "OUTAGE ${outage.displayName}", Color(0xFFF87171))
                }
                if (sceneMode == GameSceneMode.OFFICE_25D && npcCount > 0) {
                    HudNavyBadgePill(Icons.Default.People, "Tamu: $npcCount", Color.White)
                }
                if (sceneMode == GameSceneMode.OFFICE_25D) {
                    Surface(
                        color = darkCardBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.2.dp, NayrexCyanBright.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                            .clickable(onClick = onRotateCamera)
                            .testTag("hud_rotate_camera_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Putar Kamera", tint = NayrexCyanBright, modifier = Modifier.size(13.dp))
                            Text("Putar", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }

        // TOP-RIGHT: Dark Navy High-Contrast Stat Cards (Saldo, Reputasi, Level)
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .width(194.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalAlignment = Alignment.End
        ) {
            Surface(
                color = darkCardBg,
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.6.dp, NayrexCyanBright.copy(alpha = 0.85f), RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenBukuKas)
                    .testTag("hud_balance_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = NayrexStarAmber, modifier = Modifier.size(19.dp))
                    Text(
                        text = formatRupiah(state.balance),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(NayrexCyanBright),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Buka Buku Kas", tint = NayrexDeepNavy, modifier = Modifier.size(14.dp))
                    }
                }
            }

            Surface(
                color = darkCardBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.2.dp, Color(0x884DA3FF), RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = NayrexStarAmber, modifier = Modifier.size(13.dp))
                            Text("Reputasi", color = Color(0xFFE0F2FE), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Text("${state.reputation}%", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    LinearProgressIndicator(
                        progress = { (state.reputation / 100f).coerceIn(0f, 1f) },
                        color = Color(0xFF38BDF8),
                        trackColor = Color(0xFF233C66),
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                    )
                }
            }

            Surface(
                color = darkCardBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.2.dp, Color(0x88FBBF24), RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Lv.${state.companyLevelRank} • ${state.officeLevel.title}",
                            color = Color(0xFFFDE68A),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${state.activeCustomersCount} Plg", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    val xpFrac = ((state.companyXp % 500) / 500f).coerceIn(0.14f, 1f)
                    LinearProgressIndicator(
                        progress = { xpFrac },
                        color = NayrexCtaGoldMid,
                        trackColor = Color(0xFF233C66),
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                    )
                }
            }
        }

        // BOTTOM-LEFT: Compact Dark Navy Tips Pill (strictly sized so it never collides with bottom-right dock)
        Surface(
            color = darkCardBg,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .widthIn(max = 264.dp)
                .border(1.2.dp, NayrexCyanBright.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(Icons.Default.Lightbulb, contentDescription = null, tint = NayrexStarAmber, modifier = Modifier.size(14.dp))
                val tipText = when {
                    sceneMode == GameSceneMode.FIELD_3D -> "Tap rumah klien atau Van kembali."
                    !state.isShopOpen -> "Toko TUTUP — tap merah untuk buka."
                    state.inventory.routers <= 1 -> "Stok router menipis! Cek Nayrex OS."
                    else -> "Geser pan • Cubit zoom • Tap BUKA/TUTUP."
                }
                Text(tipText, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }

        // BOTTOM-RIGHT: Chunky Glossy Dark Navy Action Tiles (Kasir displays live NPC patience ring & progress bar!)
        Row(
            modifier = Modifier.align(Alignment.BottomEnd),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            if (sceneMode == GameSceneMode.FIELD_3D) {
                ChunkyActionTile(Icons.Default.Home, "Rumah Klien", Color(0xFF4ADE80), "hud_field_house") {
                    onWalkStation("field:customer_house")
                }
                ChunkyActionTile(Icons.Default.Smartphone, "Rexme", NayrexCyanBright, "hud_phone_button", onClick = onOpenPhone)
                ChunkyActionTile(Icons.AutoMirrored.Filled.ExitToApp, "Ke Kantor", NayrexCtaGoldMid, "hud_field_return") {
                    onWalkStation("field:return_office")
                }
            } else {
                ChunkyActionTile(
                    icon = Icons.Default.PointOfSale,
                    label = "Kasir",
                    accent = Color(0xFF4ADE80),
                    testTag = "hud_cashier_button",
                    hasAlertBadge = hasCounterWaiter,
                    badgeCount = waitingCashierCount,
                    patienceProgress = urgentCashierPatience
                ) {
                    onWalkStation("furn:${FurnitureType.CASHIER_COUNTER.name}")
                }
                ChunkyActionTile(Icons.Default.Handyman, "Meja Kerja", NayrexCyanBright, "hud_bench_button", onClick = onOpenWorkBoard)
                ChunkyActionTile(Icons.Default.Dns, "Nayrex OS", Color(0xFF60A5FA), "hud_pc_button") {
                    onWalkStation("furn:${FurnitureType.PC_DESK.name}")
                }
                ChunkyActionTile(Icons.Default.PhoneAndroid, "Rexme", Color(0xFF2DD4BF), "hud_phone_button", onClick = onOpenPhone)
                ChunkyActionTile(Icons.Default.Storefront, "Upgrade", NayrexCtaGoldTop, "hud_upgrade_button", onClick = onOpenUpgrade)
                ChunkyActionTile(
                    Icons.Default.PowerSettingsNew,
                    "Tutup Hari",
                    if (state.minuteOfDay >= 16 * 60) NayrexCtaGoldTop else Color(0xFFE2E8F0),
                    "hud_close_office_button",
                    onClick = onEndDay
                )
            }
        }

        if (sceneMode == GameSceneMode.OFFICE_25D && state.nanayQuest.isNanayInOffice) {
            Button(
                onClick = { onWalkStation("nanay:meet") },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDB2777), contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("hud_meet_nanay_button")
            ) {
                Icon(Icons.Default.Face3, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Temui Nanay", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun HudSpeedButton(label: String, active: Boolean, isGoldPlay: Boolean, tag: String, onClick: () -> Unit) {
    val bg = when {
        active && isGoldPlay -> Brush.verticalGradient(listOf(NayrexCtaGoldTop, NayrexCtaGoldBot))
        active -> Brush.verticalGradient(listOf(NayrexCyanBright, NayrexBlue))
        else -> Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
    }
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(28.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = if (active && isGoldPlay) NayrexCtaGoldInk else Color.White,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun HudMiniCircleButton(
    icon: ImageVector,
    description: String,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(30.dp)
            .clip(CircleShape)
            .background(Color(0xEC0D1E3A))
            .border(1.2.dp, NayrexCyanBright.copy(alpha = 0.72f), CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = NayrexCyanBright, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun HudNavyBadgePill(icon: ImageVector, text: String, tint: Color) {
    Surface(
        color = Color(0xEC0D1E3A),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.border(1.2.dp, tint.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
            Text(text, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
    }
}

@Composable
private fun ChunkyActionTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    testTag: String,
    hasAlertBadge: Boolean = false,
    badgeCount: Int = 0,
    patienceProgress: Float? = null,
    onClick: () -> Unit
) {
    val ringColor = when {
        patienceProgress == null -> accent
        patienceProgress > 0.65f -> Color(0xFF22C55E)
        patienceProgress > 0.40f -> Color(0xFFFACC15)
        patienceProgress > 0.20f -> Color(0xFFF97316)
        else -> Color(0xFFEF4444)
    }
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .width(58.dp)
            .height(56.dp)
            .shadow(6.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF183C75), Color(0xFF0A1B38))))
            .border(
                width = if (patienceProgress != null) 2.dp else if (hasAlertBadge) 1.8.dp else 1.4.dp,
                color = if (patienceProgress != null) ringColor else if (hasAlertBadge) NayrexCtaGoldMid else NayrexCyanBright.copy(alpha = 0.72f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 3.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(modifier = Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                if (patienceProgress != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawArc(
                            color = Color.White.copy(alpha = 0.2f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 2.6.dp.toPx())
                        )
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = 360f * patienceProgress.coerceIn(0f, 1f),
                            useCenter = false,
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
                            topLeft = Offset.Zero,
                            size = Size(size.width, size.height)
                        )
                    }
                }
                Icon(
                    icon,
                    contentDescription = label,
                    tint = if (patienceProgress != null) ringColor else accent,
                    modifier = Modifier.size(if (patienceProgress != null) 16.dp else 21.dp)
                )
            }
            Text(label, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            if (patienceProgress != null) {
                LinearProgressIndicator(
                    progress = { patienceProgress.coerceIn(0f, 1f) },
                    color = ringColor,
                    trackColor = Color(0xFF0A1629),
                    modifier = Modifier.fillMaxWidth().height(3.5.dp).clip(RoundedCornerShape(2.dp))
                )
            }
        }
        if (hasAlertBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(if (patienceProgress != null && patienceProgress < 0.35f) Color(0xFFDC2626) else NayrexCtaGoldMid),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (badgeCount > 0) "$badgeCount" else "!",
                    color = if (patienceProgress != null && patienceProgress < 0.35f) Color.White else NayrexCtaGoldInk,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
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
