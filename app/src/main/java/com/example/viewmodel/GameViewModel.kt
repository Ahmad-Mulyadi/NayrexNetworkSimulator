package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.NayrexAiService
import com.example.audio.SoundEffect
import com.example.audio.VoiceAndAudioManager
import com.example.data.CloudSaveSlot
import com.example.data.CrashGuard
import com.example.data.LocalSaveSlot
import com.example.data.SaveRepository
import com.example.data.UserSettings
import com.example.engine3d.NayrexGlRenderer
import com.example.engine3d.RenderSceneSnapshot
import com.example.model.*
import java.util.concurrent.atomic.AtomicLong
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

sealed interface CloudUiState {
    data object Loading : CloudUiState
    data class Success(val slots: List<CloudSaveSlot>) : CloudUiState
    data class Error(val message: String) : CloudUiState
}

enum class ActiveModal {
    NONE,
    COMPUTER_OS,
    SMARTPHONE,
    CASHIER,
    RECEIPT,
    UPGRADE_BOARD,
    BUKU_KAS,
    INVENTORY_RACK,
    PAUSE_MENU,
    HOW_TO_PLAY,
    SETTINGS,
    FURNITURE_EDITOR,
    INCOMING_CALL,
    WEDDING_CUTSCENE,
    SERVICE_NEGOTIATION,
    EVENT_CHOICE,
    WORK_BOARD,
    CUSTOMER_RATING,
    PACKAGE_ARRIVAL,
    UPDATE_LOG
}

data class PendingDerrexWalkRequest(
    val targetX: Float,
    val targetZ: Float,
    val facingYaw: Float,
    val actionTag: String
)

class GameViewModel(
    private val saveRepository: SaveRepository,
    private val aiService: NayrexAiService,
    private val audioManager: VoiceAndAudioManager,
    private val currentUserId: String
) : ViewModel() {

    private val idSeq = AtomicLong(1000L)
    private fun nextId(prefix: String): String = "${prefix}_${System.currentTimeMillis()}_${idSeq.incrementAndGet()}"

    private val _gameState = MutableStateFlow(GameState())
    val gameState: StateFlow<GameState> = _gameState.asStateFlow()

    private val _sceneMode = MutableStateFlow(GameSceneMode.MAIN_MENU)
    val sceneMode: StateFlow<GameSceneMode> = _sceneMode.asStateFlow()

    private val _activeModal = MutableStateFlow(ActiveModal.NONE)
    val activeModal: StateFlow<ActiveModal> = _activeModal.asStateFlow()

    private val _fieldSession = MutableStateFlow<FieldSession?>(null)
    val fieldSession: StateFlow<FieldSession?> = _fieldSession.asStateFlow()

    private val _activeDialogue = MutableStateFlow<DialogueEntry?>(null)
    val activeDialogue: StateFlow<DialogueEntry?> = _activeDialogue.asStateFlow()

    private val _selectedReceipt = MutableStateFlow<TransactionRecord?>(null)
    val selectedReceipt: StateFlow<TransactionRecord?> = _selectedReceipt.asStateFlow()

    private val _simSpeed = MutableStateFlow(1) // 0=Pause, 1=1x, 2=2x, 3=3x
    val simSpeed: StateFlow<Int> = _simSpeed.asStateFlow()

    private val _cameraYaw = MutableStateFlow(0f)
    private val _cameraZoom = MutableStateFlow(1.0f)
    private val _cameraPanX = MutableStateFlow(0f)
    private val _cameraPanZ = MutableStateFlow(0f)
    private val _cctvMode = MutableStateFlow(false)
    val cctvMode: StateFlow<Boolean> = _cctvMode.asStateFlow()

    private val _serviceNegotiation = MutableStateFlow<ServiceNegotiationState?>(null)
    val serviceNegotiation: StateFlow<ServiceNegotiationState?> = _serviceNegotiation.asStateFlow()

    private val _repairSignalQuality = MutableStateFlow(0.45f)
    private val _repairCoverOpen = MutableStateFlow(false)
    private val _repairLedFault = MutableStateFlow(false)
    private val _repairWorkState = MutableStateFlow(RepairWorkState())
    val repairWorkState: StateFlow<RepairWorkState> = _repairWorkState.asStateFlow()

    private val _npcAgents = MutableStateFlow(defaultInitialNpcs())
    val npcAgents: StateFlow<List<NpcCustomerAgent>> = _npcAgents.asStateFlow()

    private val _derrexWalkRequests = MutableSharedFlow<PendingDerrexWalkRequest>(extraBufferCapacity = 8)
    val derrexWalkRequests: SharedFlow<PendingDerrexWalkRequest> = _derrexWalkRequests.asSharedFlow()

    private val dialogueQueue = ArrayDeque<DialogueEntry>()
    private var nanayVisitedDay: Int = 0
    private var nanayWaitingCounterTriggered: Boolean = false
    private var nanayDerrexWalkPending: Boolean = false

    private val _doorOpenAngle = MutableStateFlow(0f)
    private val _cameraFocusMode = MutableStateFlow(CameraFocusMode.DEFAULT)
    private val _lightningFlash = MutableStateFlow(0f)
    private var weatherTickCounter = 0
    private var simSubTick = 0
    private var npcSpawnCooldownTicks = 28

    private val _activePose = MutableStateFlow("idle")
    private val _selectedStationId = MutableStateFlow<String?>(null)
    val selectedStationId: StateFlow<String?> = _selectedStationId.asStateFlow()

    private val _aiResponseText = MutableStateFlow("")
    val aiResponseText: StateFlow<String> = _aiResponseText.asStateFlow()

    private val _aiLoading = MutableStateFlow(false)
    val aiLoading: StateFlow<Boolean> = _aiLoading.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val isGuestLocalMode: Boolean
        get() = currentUserId.isBlank()

    private val _hasLocalSave = MutableStateFlow(saveRepository.hasLocalSave())
    val hasLocalSave: StateFlow<Boolean> = _hasLocalSave.asStateFlow()

    private val _localSaves = MutableStateFlow<List<LocalSaveSlot>>(emptyList())
    val localSaves: StateFlow<List<LocalSaveSlot>> = _localSaves.asStateFlow()

    private val _selectedFurnitureId = MutableStateFlow<String?>(null)
    val selectedFurnitureId: StateFlow<String?> = _selectedFurnitureId.asStateFlow()

    private val _incomingCallJob = MutableStateFlow<JobOrder?>(null)
    val incomingCallJob: StateFlow<JobOrder?> = _incomingCallJob.asStateFlow()

    // Startup Loading Screen State
    private val _isAppLoading = MutableStateFlow(true)
    val isAppLoading: StateFlow<Boolean> = _isAppLoading.asStateFlow()

    private val _loadingProgress = MutableStateFlow(0f)
    val loadingProgress: StateFlow<Float> = _loadingProgress.asStateFlow()

    private val _loadingMessage = MutableStateFlow("Menyiapkan grafis...")
    val loadingMessage: StateFlow<String> = _loadingMessage.asStateFlow()

    // 8-Step Interactive Tutorial State
    private val _tutorialStep = MutableStateFlow<TutorialStep?>(null)
    val tutorialStep: StateFlow<TutorialStep?> = _tutorialStep.asStateFlow()

    private val _tappedTutorialObjects = MutableStateFlow<Set<String>>(emptySet())
    val tappedTutorialObjects: StateFlow<Set<String>> = _tappedTutorialObjects.asStateFlow()

    // Minigame Learn Mode + S/A/B/C/D Grading Summary
    private val _learnModeEnabled = MutableStateFlow(false)
    val learnModeEnabled: StateFlow<Boolean> = _learnModeEnabled.asStateFlow()

    private val _lastJobGrade = MutableStateFlow<JobGradeResult?>(null)
    val lastJobGrade: StateFlow<JobGradeResult?> = _lastJobGrade.asStateFlow()

    private val _lastCustomerRating = MutableStateFlow<CustomerRatingSummary?>(null)
    val lastCustomerRating: StateFlow<CustomerRatingSummary?> = _lastCustomerRating.asStateFlow()

    private val _isProcessingPayment = MutableStateFlow(false)
    val isProcessingPayment: StateFlow<Boolean> = _isProcessingPayment.asStateFlow()

    val settings: StateFlow<UserSettings> = saveRepository.userSettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettings())

    val cloudSaves: StateFlow<CloudUiState> = saveRepository.observeCloudSaves(currentUserId)
        .map<List<CloudSaveSlot>, CloudUiState> { CloudUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w("GameVM", "Error observing cloud saves", rootError)
            emit(CloudUiState.Error(rootError.message ?: "Gagal memuat cloud save"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudUiState.Loading)

    private val baseRenderCombine = combine(
        gameState,
        sceneMode,
        fieldSession,
        _cameraYaw,
        _cameraZoom,
        _cctvMode,
        _repairSignalQuality,
        _repairCoverOpen,
        _repairLedFault,
        settings,
        _activePose,
        _selectedStationId
    ) { arr ->
        arr
    }

    private val liveWorkshopCombine = combine(
        _repairWorkState,
        _npcAgents,
        _doorOpenAngle,
        _cameraFocusMode,
        _lightningFlash
    ) { rws, npcs, doorAng, camFocus, flash ->
        LiveWorkshopState(rws, npcs, doorAng, camFocus, flash)
    }

    private val cameraPanCombine = combine(_cameraPanX, _cameraPanZ) { px, pz -> px to pz }

    private data class LiveWorkshopState(
        val rws: RepairWorkState,
        val npcs: List<NpcCustomerAgent>,
        val doorAng: Float,
        val camFocus: CameraFocusMode,
        val flash: Float
    )

    val renderSnapshot: StateFlow<RenderSceneSnapshot> = combine(
        baseRenderCombine,
        liveWorkshopCombine,
        cameraPanCombine
    ) { arr, live, pan ->
        val st = arr[0] as GameState
        val mode = arr[1] as GameSceneMode
        val fs = arr[2] as FieldSession?
        val yaw = arr[3] as Float
        val zoom = arr[4] as Float
        val cctv = arr[5] as Boolean
        val sig = arr[6] as Float
        val cover = arr[7] as Boolean
        val fault = arr[8] as Boolean
        val sett = arr[9] as UserSettings
        val pose = arr[10] as String
        val selStation = arr[11] as String?

        val activeJob = fs?.let { s -> st.jobs.firstOrNull { it.id == s.jobId } }
        val activeMini = if (mode == GameSceneMode.REPAIR_3D && fs != null && activeJob != null) {
            activeJob.minigameSequence.getOrNull(fs.minigameIndex)
        } else null

        RenderSceneSnapshot(
            sceneMode = mode,
            officeLevel = st.officeLevel,
            pcTier = st.pcTier,
            wallAccentIndex = st.wallAccentIndex,
            furniture = st.furniture,
            employees = st.employees,
            customersCount = st.customers.size,
            minuteOfDay = st.minuteOfDay,
            weather = st.weather,
            activeOutageZone = st.activeOutageZone,
            vehicle = st.ownedVehicle,
            effectiveVehicleSpeedBoost = st.effectiveVehicleSpeedBoost,
            vehicleCargoLevel = st.vehicleLogistics.cargoUpgradeLevel,
            fieldTargetHouseIndex = fs?.houseIndex ?: 0,
            fieldZone = fs?.zone ?: ServiceZone.PERKAMPUNGAN,
            fieldLocationType = activeJob?.locationType ?: FieldLocationType.SIMPLE_HOUSE,
            deviceCondition = activeJob?.deviceCondition ?: DeviceCondition.NORMAL,
            activeMinigame = activeMini,
            repairSignalQuality = sig,
            repairCoverOpen = cover,
            repairLedFault = fault,
            repairWorkState = live.rws,
            npcAgents = live.npcs,
            doorOpenAngle = live.doorAng,
            cameraFocusMode = live.camFocus,
            lightningFlash = live.flash,
            cameraYawOffset = yaw,
            cameraZoom = zoom,
            cameraPanX = pan.first,
            cameraPanZ = pan.second,
            cctvMode = cctv,
            graphicsQuality = sett.graphicsQuality,
            targetFps = sett.targetFps,
            activePose = pose,
            selectedStationId = selStation,
            bannerInstalled = st.eventPolicy.bannerInstalled,
            waitingRoutersCount = st.jobs.count { it.pickupMode == ServicePickupMode.DITINGGAL && it.status != JobStatus.COMPLETED },
            waitingSeatLevel = st.waitingSeatLevel,
            isShopOpen = st.isShopOpen
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), RenderSceneSnapshot())

    init {
        viewModelScope.launch {
            runStartupPreload()
        }
        viewModelScope.launch {
            refreshLocalSaves()
            settings.collect { s ->
                audioManager.voiceVolume = s.voiceVolume
                audioManager.sfxVolume = s.sfxVolume
                audioManager.musicVolume = s.musicVolume
                audioManager.ambienceVolume = s.ambienceVolume
            }
        }
        viewModelScope.launch {
            gameState.map { it.weather }.distinctUntilChanged().collect { w ->
                audioManager.setWeatherAmbience(w.rainIntensity)
            }
        }
        startSimulationClock()
    }

    private suspend fun runStartupPreload() {
        val stages = listOf(
            0.18f to "Menyiapkan shader & pencahayaan 3D...",
            0.42f to "Memuat tekstur kayu, bata & sirkuit PCB...",
            0.68f to "Memuat model 3D kantor & perangkat router...",
            0.88f to "Menyiapkan sistem Rexme & Nayrex OS...",
            1.00f to "Siap beroperasi!"
        )
        for ((prog, msg) in stages) {
            _loadingProgress.value = prog
            _loadingMessage.value = msg
            delay(260L)
        }
        _isAppLoading.value = false
    }

    private fun startSimulationClock() {
        viewModelScope.launch {
            while (true) {
                val spd = _simSpeed.value.coerceIn(0, 3)
                val waitMs = when (spd) {
                    3 -> 83L
                    2 -> 125L
                    else -> 250L
                }
                delay(waitMs)
                val mode = _sceneMode.value
                val modal = _activeModal.value
                val st = _gameState.value
                if (spd > 0 &&
                    (mode == GameSceneMode.OFFICE_25D || mode == GameSceneMode.FIELD_3D) &&
                    modal == ActiveModal.NONE &&
                    _activeDialogue.value == null &&
                    !st.showEndOfDayReport
                ) {
                    simSubTick++
                    tickNpcCustomerAgents()
                    if (simSubTick % 4 == 0) {
                        advanceMinuteTick()
                    }
                }
            }
        }
    }

    private fun defaultInitialNpcs(): List<NpcCustomerAgent> = listOf(
        NpcCustomerAgent(
            id = "npc_init_1",
            name = "Pak Hendra",
            isFemale = false,
            shirtIndex = 0,
            hairIndex = 1,
            state = NpcState.INTERACTING,
            x = -2.17f,
            z = 1.35f,
            yaw = 90f,
            carryingRouter = true,
            paymentMethod = PaymentMethod.QRIS,
            amountDue = 250_000L,
            intentRepair = true,
            outfitStyle = NpcOutfitStyle.BATIK_ID,
            ageGroup = NpcAgeGroup.ADULT,
            heightFactor = 1.02f,
            isSpeaking = true
        ),
        NpcCustomerAgent(
            id = "npc_init_2",
            name = "Ibu Nita",
            isFemale = true,
            shirtIndex = 2,
            hairIndex = 0,
            state = NpcState.WAITING,
            x = -3.36f,
            z = 2.25f,
            yaw = 90f,
            carryingRouter = false,
            paymentMethod = PaymentMethod.CASH,
            amountDue = 185_000L,
            outfitStyle = NpcOutfitStyle.HIJAB_CASUAL,
            ageGroup = NpcAgeGroup.ADULT,
            heightFactor = 0.96f,
            isSpeaking = false
        )
    )

    internal fun advanceMinuteTick() {
        weatherTickCounter++
        val lightningHit = _gameState.value.weather == WeatherType.STORM && Random.nextFloat() < 0.04f
        if (lightningHit) {
            _lightningFlash.value = 1.0f
            audioManager.playSfx(SoundEffect.THUNDER)
            viewModelScope.launch {
                delay(180L)
                _lightningFlash.value = 0f
            }
        }

        _gameState.update { st ->
            val nextMin = st.minuteOfDay + 1
            val updatedEmployees = st.employees.toMutableList()
            val updatedJobs = st.jobs.toMutableList()
            val updatedTx = st.transactions.toMutableList()
            val updatedCustomers = st.customers.toMutableList()
            val updatedNotifs = st.notifications.toMutableList()
            var revDelta = 0L
            var jobsDoneDelta = 0
            var repDelta = 0
            var xpDelta = 0

            // Dynamic intra-day weather shifting
            var nextWeather = st.weather
            if (weatherTickCounter % 24 == 0 && Random.nextFloat() < 0.42f) {
                nextWeather = when (st.weather) {
                    WeatherType.SUNNY -> if (Random.nextFloat() < 0.7f) WeatherType.CLOUDY else WeatherType.SUNNY
                    WeatherType.CLOUDY -> when (Random.nextInt(3)) {
                        0 -> WeatherType.RAINY
                        1 -> WeatherType.SUNNY
                        else -> WeatherType.CLOUDY
                    }
                    WeatherType.RAINY -> when (Random.nextInt(3)) {
                        0 -> WeatherType.STORM
                        1 -> WeatherType.CLOUDY
                        else -> WeatherType.RAINY
                    }
                    WeatherType.STORM -> if (Random.nextFloat() < 0.55f) WeatherType.RAINY else WeatherType.STORM
                }
                if (nextWeather != st.weather) {
                    updatedNotifs.add(0, "Perkiraan Cuaca: berubah menjadi ${nextWeather.label}.")
                }
            }

            // Storm/Heavy rain random regional outage event
            var nextOutageZone = st.activeOutageZone
            if (nextWeather.rainIntensity > 0.5f && updatedJobs.count { it.isEmergencyOutage && it.status != JobStatus.COMPLETED } == 0) {
                if (Random.nextFloat() < nextWeather.outageChancePerTick) {
                    val outageZone = st.unlockedZones.random()
                    nextOutageZone = outageZone
                    val affectedCustomer = updatedCustomers.firstOrNull { it.zone == outageZone }
                    if (affectedCustomer != null) {
                        val cIdx = updatedCustomers.indexOf(affectedCustomer)
                        updatedCustomers[cIdx] = affectedCustomer.copy(status = CustomerStatus.OUTAGE, signalQuality = 12)
                    }
                    val emergencyJob = JobOrder(
                        id = nextId("job_out"),
                        customerId = affectedCustomer?.id ?: nextId("cust_out"),
                        customerName = affectedCustomer?.name ?: "ODP ${outageZone.displayName}",
                        zone = outageZone,
                        houseIndex = affectedCustomer?.houseIndex ?: Random.nextInt(0, 3),
                        type = JobType.SERVICE_REPAIR,
                        packageId = affectedCustomer?.packageId ?: "pkg_family",
                        issueSummary = "DARURAT ${nextWeather.label}: Kabel fiber ODP putus & modem kena lonjakan petir!",
                        minigameSequence = listOf(
                            MinigameType.ROUTER_TROUBLESHOOTING,
                            MinigameType.PCB_DIAGNOSTIC,
                            MinigameType.COMPONENT_REPLACE,
                            MinigameType.SOLDERING,
                            MinigameType.FIBER_MAINTENANCE,
                            MinigameType.INTERNET_TESTING
                        ),
                        requiredRouters = 0,
                        requiredCables = 1,
                        requiredConnectors = 2,
                        rewardFee = 580_000L,
                        difficulty = 2,
                        deadlineDay = st.day,
                        deviceCondition = DeviceCondition.FAULTY_COMPONENT,
                        locationType = zoneToLocation(outageZone),
                        isEmergencyOutage = true
                    )
                    updatedJobs.add(0, emergencyJob)
                    updatedNotifs.add(0, "DARURAT OUTAGE: Jaringan ${outageZone.displayName} terputus akibat ${nextWeather.label}!")
                    postBanner("Darurat ${nextWeather.label}: Gangguan jaringan di ${outageZone.displayName}!")
                    audioManager.playSfx(SoundEffect.NOTIFICATION)
                }
            }

            // Dynamic Business Events: Price War (Day 2+), Rain Delivery (when raining), Power Outage / Flash Sale / Viral Review
            var nextEventPolicy = st.eventPolicy
            if (nextEventPolicy.priceWarEndDay > 0 && st.day > nextEventPolicy.priceWarEndDay) {
                nextEventPolicy = nextEventPolicy.copy(
                    priceWarEndDay = 0,
                    priceMultiplier = 1.0f,
                    priceWarResponse = "",
                    activeEventBadge = if (nextEventPolicy.bannerInstalled) nextEventPolicy.bannerText else ""
                )
            }
            if (nextEventPolicy.pendingEvent == null) {
                if (nextWeather.rainIntensity >= 0.45f && !nextEventPolicy.rainDeliveryActive && nextEventPolicy.lastRainEventDay < st.day && st.minuteOfDay >= 8 * 60 + 20) {
                    nextEventPolicy = nextEventPolicy.copy(
                        lastRainEventDay = st.day,
                        pendingEvent = buildDynamicEvent(DynamicEventKind.RAIN_DELIVERY_SERVICE, st.day)
                    )
                    updatedNotifs.add(0, "Event Hujan: Tawaran buka jasa antar-jemput router!")
                } else if (st.day >= 2 && nextEventPolicy.lastDynamicEventDay < st.day && st.minuteOfDay == 10 * 60 + 15) {
                    val pool = listOf(
                        DynamicEventKind.COMPETITOR_PRICE_WAR,
                        DynamicEventKind.SUPPLIER_FLASH_SALE,
                        DynamicEventKind.VIRAL_LOCAL_REVIEW,
                        DynamicEventKind.POWER_OUTAGE_GENSET,
                        DynamicEventKind.FIBER_BACKBONE_SURGE,
                        DynamicEventKind.COMPETITOR_OUTAGE_OPP,
                        DynamicEventKind.CORPORATE_CONTRACT
                    )
                    val picked = pool[(st.day + st.reputation) % pool.size]
                    nextEventPolicy = nextEventPolicy.copy(
                        lastDynamicEventDay = st.day,
                        pendingEvent = buildDynamicEvent(picked, st.day)
                    )
                    updatedNotifs.add(0, "Event Bisnis Baru: ${picked.title}!")
                }
            }

            // Staff progression slowed by harsh weather + skill-based priority auto-pick with duplicate guard
            val weatherEff = nextWeather.efficiencyMultiplier
            val assignedJobIds = updatedEmployees.mapNotNull { it.assignedJobId }.toMutableSet()
            for (i in updatedEmployees.indices) {
                val emp = updatedEmployees[i]
                if (emp.assignedJobId == null && (emp.role == EmployeeRole.INSTALL_TECH || emp.role == EmployeeRole.SERVICE_TECH)) {
                    val candidates = updatedJobs.withIndex().filter { (_, j) ->
                        j.status != JobStatus.COMPLETED && !j.readyForPickup && j.assignedEmployeeId == null && j.id !in assignedJobIds
                    }
                    val best = candidates.minByOrNull { (_, j) ->
                        val emergencyRank = if (j.isEmergencyOutage) 0 else 1
                        val roleMismatch = when (emp.role) {
                            EmployeeRole.SERVICE_TECH -> if (j.type == JobType.SERVICE_REPAIR) 0 else 1
                            EmployeeRole.INSTALL_TECH -> if (j.type == JobType.NEW_INSTALL || j.type == JobType.UPGRADE) 0 else 1
                            EmployeeRole.CUSTOMER_SERVICE, EmployeeRole.CASHIER, EmployeeRole.ADMIN, EmployeeRole.OPS_MANAGER -> 1
                        }
                        val diffPenalty = (j.difficulty * 22 - emp.skill).coerceAtLeast(0)
                        emergencyRank * 10_000 + roleMismatch * 1_000 + j.deadlineDay * 40 + diffPenalty
                    }
                    if (best != null) {
                        val (autoIdx, pickedJob) = best
                        assignedJobIds.add(pickedJob.id)
                        updatedEmployees[i] = emp.copy(assignedJobId = pickedJob.id)
                        updatedJobs[autoIdx] = pickedJob.copy(assignedEmployeeId = emp.id, status = JobStatus.IN_PROGRESS)
                    }
                }
            }
            for (i in updatedEmployees.indices) {
                val emp = updatedEmployees[i]
                val jobId = emp.assignedJobId ?: continue
                val jIdx = updatedJobs.indexOfFirst { it.id == jobId && it.status != JobStatus.COMPLETED }
                if (jIdx >= 0) {
                    val job = updatedJobs[jIdx]
                    val stepProgress = (emp.speed / 100f) * 0.045f * (emp.morale / 85f) * weatherEff
                    val newProg = (job.progress + stepProgress).coerceAtMost(1f)
                    if (newProg >= 1f) {
                        updatedJobs[jIdx] = job.copy(status = JobStatus.COMPLETED, progress = 1f)
                        updatedEmployees[i] = emp.copy(assignedJobId = null, experience = emp.experience + 1)
                        revDelta += job.rewardFee
                        jobsDoneDelta += 1
                        repDelta += 2
                        xpDelta += 35
                        if (job.isEmergencyOutage && updatedJobs.none { it.isEmergencyOutage && it.status != JobStatus.COMPLETED }) {
                            nextOutageZone = null
                        }
                        updatedTx.add(
                            0,
                            TransactionRecord(
                                id = nextId("tx_emp"),
                                txCode = "NRX-${st.day}-${Random.nextInt(1000, 9999)}",
                                customerId = job.customerId,
                                customerName = "${job.customerName} (Teknisi: ${emp.name})",
                                packageName = job.type.label,
                                amount = job.rewardFee,
                                method = PaymentMethod.TRANSFER,
                                day = st.day,
                                timeLabel = st.timeFormatted,
                                dateLabel = st.dateFormatted,
                                status = "Lunas",
                                isVerified = true,
                                isExpense = false,
                                runningBalance = st.balance + revDelta
                            )
                        )
                    } else {
                        updatedJobs[jIdx] = job.copy(status = JobStatus.IN_PROGRESS, progress = newProg)
                    }
                } else {
                    updatedEmployees[i] = emp.copy(assignedJobId = null)
                }
            }

            val triggerClosing = !st.overtimeActive && st.minuteOfDay < 17 * 60 && nextMin >= 17 * 60
            val triggerOvertimeEnd = st.overtimeActive && nextMin >= 22 * 60

            val summary = if (triggerClosing || triggerOvertimeEnd) {
                val todayTx = updatedTx.filter { it.day == st.day }
                val totalRev = st.todayRevenue + revDelta
                val subRev = todayTx.filter { !it.isExpense && it.txCode.startsWith("KSR") }.sumOf { it.amount }
                val svcRev = (totalRev - subRev).coerceAtLeast(0L)
                val stockExp = todayTx.filter { it.isExpense && (it.txCode.startsWith("PO") || it.id.startsWith("tx_stk")) }.sumOf { it.amount }
                val hrExp = todayTx.filter { it.isExpense && (it.txCode.startsWith("HR") || it.txCode.startsWith("PAY") || it.id.startsWith("tx_hr")) }.sumOf { it.amount }
                val billExp = todayTx.filter { it.isExpense && it.txCode.startsWith("BILL") }.sumOf { it.amount }
                val promoUpgExp = (st.todayExpenses - stockExp - hrExp - billExp - (if (st.overtimeActive) 220_000L else 0L)).coerceAtLeast(0L)
                DailyFinanceSummary(
                    day = st.day,
                    revenue = totalRev,
                    expenses = st.todayExpenses,
                    overtimeCost = if (st.overtimeActive) 220_000L else 0L,
                    jobsCompleted = st.todayJobsCompleted + jobsDoneDelta,
                    jobsPending = updatedJobs.count { it.status != JobStatus.COMPLETED },
                    newComplaints = st.complaints.count { !it.isResolved && it.day == st.day },
                    avgSatisfaction = updatedCustomers.map { it.satisfaction }.average().takeIf { !it.isNaN() }?.roundToInt() ?: 85,
                    serviceRevenue = svcRev,
                    subscriptionRevenue = subRev,
                    stockExpense = stockExp,
                    staffAndPayrollExpense = hrExp,
                    billsAndTaxExpense = billExp,
                    promoAndUpgradeExpense = promoUpgExp,
                    perfectJobsToday = st.technicianStats.perfectCount,
                    staffJobsToday = todayTx.count { it.id.startsWith("tx_emp") } + jobsDoneDelta,
                    xpGainedToday = st.companyXp + xpDelta
                )
            } else st.lastClosingSummary

            st.copy(
                minuteOfDay = nextMin.coerceAtMost(23 * 60 + 55),
                weather = nextWeather,
                activeOutageZone = nextOutageZone,
                balance = st.balance + revDelta,
                companyXp = st.companyXp + xpDelta,
                todayRevenue = st.todayRevenue + revDelta,
                monthlyRevenue = st.monthlyRevenue + revDelta,
                todayJobsCompleted = st.todayJobsCompleted + jobsDoneDelta,
                reputation = (st.reputation + repDelta).coerceIn(0, 100),
                employees = updatedEmployees,
                jobs = updatedJobs,
                customers = updatedCustomers,
                transactions = updatedTx.take(45),
                notifications = updatedNotifs.take(16),
                showEndOfDayReport = triggerClosing || triggerOvertimeEnd,
                lastClosingSummary = summary,
                eventPolicy = nextEventPolicy
            )
        }
        tryTriggerScheduledNanayArrival()
    }

    private data class NpcProfileSeed(
        val name: String,
        val isFemale: Boolean,
        val outfit: NpcOutfitStyle,
        val age: NpcAgeGroup,
        val heightFactor: Float
    )

    private fun movePointTowards(
        x: Float,
        z: Float,
        tx: Float,
        tz: Float,
        step: Float
    ): Triple<Float, Float, Boolean> {
        val dx = tx - x
        val dz = tz - z
        val dist = kotlin.math.hypot(dx, dz)
        if (dist <= step) return Triple(tx, tz, true)
        return Triple(x + (dx / dist) * step, z + (dz / dist) * step, false)
    }

    fun tickNpcCustomerAgents() {
        val stNow = _gameState.value
        val hw = stNow.officeLevel.halfWidth
        val doorX = -hw + 0.05f
        val doorZ = 0.20f
        val aisleX = (-hw + 1.45f).coerceAtMost(-2.65f)
        val prevDoorOpen = _doorOpenAngle.value > 5f
        var doorNeedsOpen = false

        val counter = stNow.furniture.firstOrNull { it.type == FurnitureType.CASHIER_COUNTER }
        val radC = Math.toRadians((counter?.rotationDeg ?: 90).toDouble()).toFloat()
        val counterDirX = sin(radC)
        val counterDirZ = cos(radC)
        val counterFrontX = (counter?.gridX ?: -1.35f) - counterDirX * 0.82f
        val counterFrontZ = (counter?.gridZ ?: 1.35f) - counterDirZ * 0.82f
        val counterSlot1X = counterFrontX - counterDirX * 0.85f
        val counterSlot1Z = counterFrontZ - counterDirZ * 0.85f
        val counterCustomerYaw = (counter?.rotationDeg ?: 90).toFloat()

        val chairs = stNow.furniture.firstOrNull { it.type == FurnitureType.WAITING_CHAIRS }
        val radW = Math.toRadians((chairs?.rotationDeg ?: 90).toDouble()).toFloat()
        val chairBaseX = (chairs?.gridX ?: -3.72f) + sin(radW) * 0.34f
        val chairBaseZ = (chairs?.gridZ ?: 2.25f) + cos(radW) * 0.34f
        val chairPerpX = -cos(radW)
        val chairPerpZ = sin(radW)
        val chairYaw = (chairs?.rotationDeg ?: 90).toFloat()
        val maxSeats = (3 + (stNow.waitingSeatLevel - 1)).coerceIn(3, 5)

        val hasStandingFan = stNow.furniture.any { it.type == FurnitureType.STANDING_FAN }
        val patienceDrainRate = when {
            hasStandingFan && stNow.waitingSeatLevel >= 2 -> 0.55f
            hasStandingFan -> 0.72f
            stNow.waitingSeatLevel >= 2 -> 0.80f
            else -> 1.0f
        }

        val hasCashierEmployee = stNow.employees.any {
            (it.role == EmployeeRole.CASHIER || it.role == EmployeeRole.ADMIN) && it.assignedJobId == null
        }
        val playerServingCounter = _activeModal.value == ActiveModal.CASHIER ||
            _activeModal.value == ActiveModal.SERVICE_NEGOTIATION ||
            _activePose.value == "cashier"
        val hasServerOnDuty = hasCashierEmployee || playerServingCounter

        val list = _npcAgents.value.toMutableList()
        val visitorSeeds = listOf(
            NpcProfileSeed("Mas Dimas", false, NpcOutfitStyle.CASUAL, NpcAgeGroup.YOUNG, 1.01f),
            NpcProfileSeed("Ibu Rani", true, NpcOutfitStyle.HIJAB_CASUAL, NpcAgeGroup.ADULT, 0.96f),
            NpcProfileSeed("Pak Wahyu", false, NpcOutfitStyle.SENIOR_JACKET, NpcAgeGroup.SENIOR, 0.97f),
            NpcProfileSeed("Mbak Sinta", true, NpcOutfitStyle.BATIK_ID, NpcAgeGroup.YOUNG, 0.95f),
            NpcProfileSeed("Bang Agus", false, NpcOutfitStyle.WORK_SHIRT, NpcAgeGroup.ADULT, 1.04f),
            NpcProfileSeed("Ibu Dewi", true, NpcOutfitStyle.BATIK_ID, NpcAgeGroup.SENIOR, 0.94f),
            NpcProfileSeed("Mas Tegar", false, NpcOutfitStyle.CASUAL, NpcAgeGroup.YOUNG, 1.02f)
        )

        // Realistic arrival pacing: up to 5 active NPCs (2 queue + up to 3-5 seated overflow); paused when shop is TUTUP
        val maxActiveNpcs = (2 + maxSeats).coerceAtMost(6)
        npcSpawnCooldownTicks = (npcSpawnCooldownTicks - 1).coerceAtLeast(0)
        if (stNow.isShopOpen && npcSpawnCooldownTicks <= 0 && list.size < maxActiveNpcs && stNow.minuteOfDay < 16 * 60 + 45) {
            if (Random.nextFloat() < 0.28f) {
                npcSpawnCooldownTicks = Random.nextInt(26, 44)
            } else {
                val burst = if (list.size < 2 && Random.nextFloat() < 0.35f) 2 else 1
                val toAdd = burst.coerceAtMost(maxActiveNpcs - list.size)
                repeat(toAdd) { idxOffset ->
                    val seed = visitorSeeds.random()
                    val baseAmt = listOf(185_000L, 250_000L, 295_000L, 340_000L).random()
                    val isRepair = Random.nextFloat() < 0.55f
                    val adjAmt = (baseAmt * stNow.eventPolicy.priceMultiplier).toLong().coerceAtLeast(100_000L)
                    val maxP = if (hasStandingFan) 210 else 165
                    list += NpcCustomerAgent(
                        id = nextId("npc"),
                        name = seed.name,
                        isFemale = seed.isFemale,
                        shirtIndex = Random.nextInt(0, 5),
                        hairIndex = Random.nextInt(0, 3),
                        state = NpcState.ARRIVING,
                        x = -hw - 1.55f - idxOffset * 0.68f,
                        z = doorZ,
                        yaw = 90f,
                        carryingRouter = isRepair || Random.nextFloat() < 0.45f,
                        paymentMethod = if (Random.nextFloat() < 0.55f) PaymentMethod.QRIS else PaymentMethod.CASH,
                        amountDue = adjAmt,
                        intentRepair = isRepair,
                        outfitStyle = seed.outfit,
                        ageGroup = seed.age,
                        heightFactor = seed.heightFactor,
                        isSpeaking = false,
                        queueSlot = -1,
                        patience = 100,
                        maxPatienceTicks = maxP,
                        bubbleText = "",
                        bubbleTimerTicks = 0
                    )
                }
                val demandFaster = if (stNow.eventPolicy.bannerInstalled || stNow.eventPolicy.rainDeliveryActive) 0.85f else 1.0f
                npcSpawnCooldownTicks = (Random.nextInt(40, 82) * demandFaster).toInt().coerceAtLeast(24)
            }
        }

        // Helper to resolve seat coordinates strictly along waiting wall span
        fun seatCoords(idx: Int): Pair<Float, Float> {
            val clamped = idx.coerceIn(0, maxSeats - 1)
            val halfSpan = 0.34f * (maxSeats - 1).coerceAtLeast(1)
            val offset = (clamped * 0.68f) - halfSpan
            val maxShift = 0.92f
            val finalOffset = offset.coerceIn(-maxShift, maxShift)
            return (chairBaseX + chairPerpX * finalOffset) to (chairBaseZ + chairPerpZ * finalOffset)
        }

        // Promote queue slots cleanly: ensure non-Nanay INTERACTING/TRANSACTION/WAITING fill slots 0 and 1
        var slot0Owner = list.firstOrNull { !it.isNanaySpecial && !it.angryLeaving && it.queueSlot == 0 && (it.state == NpcState.INTERACTING || it.state == NpcState.TRANSACTION) }?.id
        var slot1Owner = list.firstOrNull { !it.isNanaySpecial && !it.angryLeaving && it.queueSlot == 1 && (it.state == NpcState.INTERACTING || it.state == NpcState.WAITING) }?.id
        if (slot0Owner == null && slot1Owner != null) {
            val pIdx = list.indexOfFirst { it.id == slot1Owner }
            if (pIdx >= 0) {
                val p = list[pIdx]
                list[pIdx] = p.copy(queueSlot = 0, waitTicks = 0)
                slot0Owner = p.id
                slot1Owner = null
            }
        }
        if (slot0Owner == null) {
            val nextSeated = list.indexOfFirst { !it.isNanaySpecial && !it.angryLeaving && it.state == NpcState.WAITING }
            if (nextSeated >= 0) {
                val p = list[nextSeated]
                list[nextSeated] = p.copy(queueSlot = 0, waitTicks = 0)
                slot0Owner = p.id
            }
        }
        if (slot1Owner == null && slot0Owner != null) {
            val nextSeated = list.indexOfFirst { !it.isNanaySpecial && !it.angryLeaving && it.id != slot0Owner && it.state == NpcState.WAITING && it.queueSlot != 0 }
            if (nextSeated >= 0) {
                val p = list[nextSeated]
                list[nextSeated] = p.copy(queueSlot = 1)
                slot1Owner = p.id
            }
        }

        val iterator = list.listIterator()
        var angryWalkOutsAdded = 0
        var angryRepLoss = 0
        val angryNames = mutableListOf<String>()

        while (iterator.hasNext()) {
            val raw = iterator.next()
            val nextBubbleTimer = (raw.bubbleTimerTicks - 1).coerceAtLeast(0)
            val npc = if (nextBubbleTimer == 0 && raw.bubbleText.isNotBlank() && !raw.angryLeaving) {
                raw.copy(bubbleText = "", bubbleTimerTicks = 0)
            } else {
                raw.copy(bubbleTimerTicks = nextBubbleTimer)
            }

            when (npc.state) {
                NpcState.ARRIVING -> {
                    if (!stNow.isShopOpen && !npc.isNanaySpecial) {
                        iterator.set(
                            npc.copy(
                                state = NpcState.LEAVING,
                                queueSlot = -1,
                                yaw = 270f,
                                bubbleText = "Oh, sudah tutup ya...",
                                bubbleTimerTicks = 14,
                                isSpeaking = false
                            )
                        )
                    } else {
                        val (nx, nz, reachedDoor) = movePointTowards(npc.x, npc.z, doorX + 0.08f, doorZ, 0.16f)
                        if (nx >= doorX - 0.55f) doorNeedsOpen = true
                        if (reachedDoor) {
                            doorNeedsOpen = true
                            val greet = if (!npc.isNanaySpecial) "Permisi, buka ya?" else ""
                            iterator.set(
                                npc.copy(
                                    x = nx,
                                    z = nz,
                                    yaw = 90f,
                                    walkPhase = npc.walkPhase + 0.6f,
                                    state = NpcState.ENTERING,
                                    isSpeaking = false,
                                    bubbleText = greet,
                                    bubbleTimerTicks = if (greet.isNotBlank()) 12 else 0
                                )
                            )
                        } else {
                            iterator.set(npc.copy(x = nx, z = nz, yaw = 90f, walkPhase = npc.walkPhase + 0.6f, isSpeaking = false))
                        }
                    }
                }
                NpcState.ENTERING -> {
                    if (npc.x < doorX + 0.65f) doorNeedsOpen = true
                    val slot0Taken = !npc.isNanaySpecial && list.any { it.id != npc.id && !it.isNanaySpecial && !it.angryLeaving && it.queueSlot == 0 && it.state != NpcState.LEAVING }
                    val slot1Taken = !npc.isNanaySpecial && list.any { it.id != npc.id && !it.isNanaySpecial && !it.angryLeaving && it.queueSlot == 1 && it.state != NpcState.LEAVING }
                    val assignedSlot = when {
                        npc.isNanaySpecial -> 0
                        !slot0Taken -> 0
                        !slot1Taken -> 1
                        else -> -1
                    }
                    val waitIdx = list.count { it.id != npc.id && it.state == NpcState.WAITING && it.queueSlot == -1 }
                    val (seatX, seatZ) = seatCoords(waitIdx)
                    val (destX, destZ) = when (assignedSlot) {
                        0 -> counterFrontX to counterFrontZ
                        1 -> counterSlot1X to counterSlot1Z
                        else -> seatX to seatZ
                    }

                    val reachedAisle = npc.x >= aisleX - 0.12f
                    val (nx, nz, arrived) = if (!reachedAisle) {
                        val stepAisle = movePointTowards(npc.x, npc.z, aisleX, doorZ + 0.15f, 0.17f)
                        Triple(stepAisle.first, stepAisle.second, false)
                    } else {
                        movePointTowards(npc.x, npc.z, destX, destZ, 0.16f)
                    }
                    val moveYaw = Math.toDegrees(kotlin.math.atan2((nx - npc.x).toDouble(), (nz - npc.z).toDouble())).toFloat()
                        .let { if (kotlin.math.hypot(nx - npc.x, nz - npc.z) > 0.01f) ((it + 360f) % 360f) else npc.yaw }

                    if (arrived) {
                        when (assignedSlot) {
                            0 -> {
                                val ask = if (!npc.isNanaySpecial) {
                                    if (npc.intentRepair) "Mau servis router, Mas!" else "Mau bayar WiFi ya."
                                } else ""
                                iterator.set(
                                    npc.copy(
                                        x = counterFrontX,
                                        z = counterFrontZ,
                                        yaw = counterCustomerYaw,
                                        state = NpcState.INTERACTING,
                                        queueSlot = 0,
                                        waitTicks = 0,
                                        isSpeaking = true,
                                        bubbleText = ask,
                                        bubbleTimerTicks = if (ask.isNotBlank()) 18 else 0
                                    )
                                )
                            }
                            1 -> {
                                iterator.set(
                                    npc.copy(
                                        x = counterSlot1X,
                                        z = counterSlot1Z,
                                        yaw = counterCustomerYaw,
                                        state = NpcState.WAITING,
                                        queueSlot = 1,
                                        waitTicks = 0,
                                        isSpeaking = false,
                                        bubbleText = "Saya antri di belakang.",
                                        bubbleTimerTicks = 12
                                    )
                                )
                            }
                            else -> {
                                iterator.set(
                                    npc.copy(
                                        x = seatX,
                                        z = seatZ,
                                        yaw = chairYaw,
                                        state = NpcState.WAITING,
                                        queueSlot = -1,
                                        waitTicks = 0,
                                        isSpeaking = false,
                                        bubbleText = "Duduk dulu ya, ramai.",
                                        bubbleTimerTicks = 12
                                    )
                                )
                            }
                        }
                    } else {
                        iterator.set(npc.copy(x = nx, z = nz, yaw = moveYaw, walkPhase = npc.walkPhase + 0.6f, queueSlot = assignedSlot, isSpeaking = false))
                    }
                }
                NpcState.WAITING -> {
                    if (npc.isNanaySpecial && npc.nanayActivity == NanayActivityMode.WAITING_SEATED) {
                        val stayIdle = stNow.nanayQuest.highestCompletedChapter >= 5 && npc.waitTicks > 40
                        if (stayIdle) {
                            val partnerAct = listOf(
                                NanayActivityMode.HELPING_OFFICE_ADMIN,
                                NanayActivityMode.CHECKING_STOCK,
                                NanayActivityMode.HELPING_CUSTOMERS,
                                NanayActivityMode.RESTING_IN_OFFICE
                            )[(stNow.minuteOfDay / 18) % 4]
                            iterator.set(npc.copy(nanayActivity = partnerAct, waitTicks = 0))
                        } else {
                            iterator.set(npc.copy(yaw = chairYaw, waitTicks = npc.waitTicks + 1, isSpeaking = false))
                        }
                    } else {
                        val nextTicks = npc.waitTicks + 1
                        // Slower patience drain while seated than standing
                        val seatBonus = if (npc.queueSlot == -1) 0.65f else 0.90f
                        val drained = (100f - (nextTicks * patienceDrainRate * seatBonus * 100f / npc.maxPatienceTicks.coerceAtLeast(60))).toInt().coerceIn(0, 100)
                        if (drained <= 0 && !npc.isNanaySpecial && !npc.isCourier) {
                            angryWalkOutsAdded++
                            angryRepLoss += 3
                            angryNames += npc.name
                            iterator.set(
                                npc.copy(
                                    state = NpcState.LEAVING,
                                    queueSlot = -1,
                                    patience = 0,
                                    angryLeaving = true,
                                    bubbleText = "Kelamaan! Saya pergi dulu.",
                                    bubbleTimerTicks = 22,
                                    isSpeaking = false
                                )
                            )
                        } else if (npc.queueSlot == 0) {
                            val (nx, nz, arrived) = movePointTowards(npc.x, npc.z, counterFrontX, counterFrontZ, 0.16f)
                            val moveYaw = Math.toDegrees(kotlin.math.atan2((nx - npc.x).toDouble(), (nz - npc.z).toDouble())).toFloat()
                                .let { if (kotlin.math.hypot(nx - npc.x, nz - npc.z) > 0.01f) ((it + 360f) % 360f) else counterCustomerYaw }
                            if (arrived) {
                                val ask = if (npc.intentRepair) "Giliran saya, mau servis!" else "Giliran saya bayar WiFi."
                                iterator.set(
                                    npc.copy(
                                        x = counterFrontX, z = counterFrontZ, yaw = counterCustomerYaw,
                                        state = NpcState.INTERACTING, waitTicks = 0, patience = drained,
                                        isSpeaking = true, bubbleText = ask, bubbleTimerTicks = 16
                                    )
                                )
                            } else {
                                iterator.set(npc.copy(x = nx, z = nz, yaw = moveYaw, walkPhase = npc.walkPhase + 0.55f, waitTicks = nextTicks, patience = drained, isSpeaking = false))
                            }
                        } else if (npc.queueSlot == 1) {
                            val (nx, nz, arrived) = movePointTowards(npc.x, npc.z, counterSlot1X, counterSlot1Z, 0.15f)
                            val warnText = if (drained < 35 && npc.bubbleTimerTicks <= 0) "Masih lama ya, Mas?" else npc.bubbleText
                            val warnTimer = if (drained < 35 && npc.bubbleTimerTicks <= 0) 14 else npc.bubbleTimerTicks
                            iterator.set(
                                npc.copy(
                                    x = nx, z = nz, yaw = counterCustomerYaw,
                                    walkPhase = if (arrived) 0f else npc.walkPhase + 0.45f,
                                    waitTicks = nextTicks, patience = drained,
                                    bubbleText = warnText, bubbleTimerTicks = warnTimer,
                                    isSpeaking = false
                                )
                            )
                        } else {
                            val warnText = if (drained < 30 && npc.bubbleTimerTicks <= 0) "Capek nunggu nih..." else npc.bubbleText
                            val warnTimer = if (drained < 30 && npc.bubbleTimerTicks <= 0) 14 else npc.bubbleTimerTicks
                            iterator.set(
                                npc.copy(
                                    yaw = chairYaw, waitTicks = nextTicks, patience = drained,
                                    bubbleText = warnText, bubbleTimerTicks = warnTimer,
                                    isSpeaking = false
                                )
                            )
                        }
                    }
                }
                NpcState.INTERACTING -> {
                    if (npc.isNanaySpecial) {
                        // Preserve Secret Quest Nanay & Derrex logic strictly (never show comic bubble over Nanay)
                        if (!nanayWaitingCounterTriggered) {
                            nanayWaitingCounterTriggered = true
                            val cashierEmp = stNow.employees.firstOrNull {
                                (it.role == EmployeeRole.CASHIER || it.role == EmployeeRole.ADMIN) && it.assignedJobId == null
                            }
                            if (cashierEmp != null) {
                                val callMsg = "${cashierEmp.name}: Kak Nanay sudah di konter & menunggu di kursi tunggu! Mas Derrex dipanggil ke depan."
                                postBanner(callMsg)
                                _gameState.update { st ->
                                    st.copy(notifications = (listOf(callMsg) + st.notifications).take(16))
                                }
                                audioManager.speakDialogue("Selamat datang Kak Nanay! Sebentar ya, saya panggilkan Mas Derrex.", "customer_female")
                            } else {
                                postBanner("Nanay datang di konter depan! Derrex berjalan menyambut...")
                            }
                            requestDerrexWalkToCounter(counter)
                        }
                        if (hasCashierEmployee && chairs != null && nanayDerrexWalkPending) {
                            val (sx, sz, arrivedChair) = movePointTowards(npc.x, npc.z, chairBaseX, chairBaseZ, 0.14f)
                            if (arrivedChair) {
                                iterator.set(npc.copy(x = chairBaseX, z = chairBaseZ, yaw = chairYaw, state = NpcState.WAITING, nanayActivity = NanayActivityMode.WAITING_SEATED, waitTicks = npc.waitTicks + 1, isSpeaking = false, bubbleText = ""))
                            } else {
                                iterator.set(npc.copy(x = sx, z = sz, yaw = chairYaw, waitTicks = npc.waitTicks + 1, isSpeaking = false, bubbleText = ""))
                            }
                        } else if (stNow.nanayQuest.highestCompletedChapter >= 5 && npc.waitTicks > 24 && _activeDialogue.value == null) {
                            val partnerAct = listOf(
                                NanayActivityMode.HELPING_OFFICE_ADMIN,
                                NanayActivityMode.CHECKING_STOCK,
                                NanayActivityMode.HELPING_CUSTOMERS,
                                NanayActivityMode.RESTING_IN_OFFICE
                            )[(stNow.minuteOfDay / 18) % 4]
                            val (tx, tz, targetYaw) = partnerStationTarget(stNow, partnerAct)
                            val (px, pz, arrivedStation) = movePointTowards(npc.x, npc.z, tx, tz, 0.14f)
                            iterator.set(npc.copy(x = px, z = pz, yaw = if (arrivedStation) targetYaw else npc.yaw, walkPhase = if (arrivedStation) 0f else npc.walkPhase + 0.5f, nanayActivity = partnerAct, waitTicks = npc.waitTicks + 1, isSpeaking = false, bubbleText = ""))
                        } else {
                            iterator.set(npc.copy(yaw = counterCustomerYaw, waitTicks = npc.waitTicks + 1, isSpeaking = _activeDialogue.value != null, bubbleText = ""))
                        }
                    } else {
                        val nextTicks = npc.waitTicks + 1
                        val isPausedByBargain = _activeModal.value == ActiveModal.SERVICE_NEGOTIATION && _serviceNegotiation.value?.npcId == npc.id
                        val drained = if (isPausedByBargain) npc.patience else (100f - (nextTicks * patienceDrainRate * 100f / npc.maxPatienceTicks.coerceAtLeast(60))).toInt().coerceIn(0, 100)

                        if (nextTicks == 2) {
                            val line = if (npc.intentRepair) {
                                "Permisi Mas Derrex, saya ${npc.name}, mau servis router ini dan bayar tagihan."
                            } else {
                                "Halo kasir Nayrex! Saya ${npc.name}, mau bayar langganan WiFi bulan ini."
                            }
                            if (_sceneMode.value == GameSceneMode.OFFICE_25D &&
                                _activeModal.value == ActiveModal.NONE &&
                                _activeDialogue.value == null &&
                                _lastJobGrade.value == null &&
                                !stNow.showEndOfDayReport
                            ) {
                                audioManager.speakDialogue(line, if (npc.isFemale) "customer_female" else "customer_male")
                            }
                        }

                        if (drained <= 0) {
                            angryWalkOutsAdded++
                            angryRepLoss += 4
                            angryNames += npc.name
                            iterator.set(
                                npc.copy(
                                    state = NpcState.LEAVING,
                                    queueSlot = -1,
                                    patience = 0,
                                    angryLeaving = true,
                                    bubbleText = "Aduh lama banget, batal!",
                                    bubbleTimerTicks = 24,
                                    isSpeaking = false
                                )
                            )
                        } else if (!hasServerOnDuty) {
                            val bText = when {
                                drained < 28 -> "Halo? Ada orang di kasir?"
                                nextTicks % 24 == 0 -> "Mas, tolong layani dulu ya!"
                                else -> npc.bubbleText.ifBlank { if (npc.intentRepair) "Mau servis router, bisa?" else "Mau bayar tagihan WiFi." }
                            }
                            val bTimer = if (drained < 28 || nextTicks % 24 == 0 || npc.bubbleText.isBlank()) 20 else npc.bubbleTimerTicks
                            iterator.set(npc.copy(yaw = counterCustomerYaw, waitTicks = nextTicks, patience = drained, isSpeaking = true, bubbleText = bText, bubbleTimerTicks = bTimer))
                        } else if (!isPausedByBargain && nextTicks >= 10 && !npc.intentRepair) {
                            iterator.set(npc.copy(yaw = counterCustomerYaw, state = NpcState.TRANSACTION, waitTicks = 0, patience = drained, isSpeaking = false, bubbleText = "Terima kasih, saya bayar ya!", bubbleTimerTicks = 12))
                        } else if (!isPausedByBargain && nextTicks >= 14 && npc.intentRepair && hasCashierEmployee && !playerServingCounter) {
                            // Cashier employee can only handle billing smoothly; repair customers wait briefly for negotiation
                            iterator.set(npc.copy(yaw = counterCustomerYaw, state = NpcState.TRANSACTION, waitTicks = 0, patience = drained, isSpeaking = false, bubbleText = "Oke, dibantu admin ya!", bubbleTimerTicks = 12))
                        } else {
                            iterator.set(npc.copy(yaw = counterCustomerYaw, waitTicks = nextTicks, patience = drained, isSpeaking = true))
                        }
                    }
                }
                NpcState.TRANSACTION -> {
                    if (npc.waitTicks == 0) {
                        audioManager.playSfx(SoundEffect.CASH_REGISTER)
                        audioManager.playSfx(SoundEffect.PRINTER_RECEIPT)
                        val payAmt = npc.amountDue
                        _gameState.update { st ->
                            val nextBal = st.balance + payAmt
                            val tx = TransactionRecord(
                                id = nextId("tx_npc"),
                                txCode = "KSR-${st.day}-${Random.nextInt(1000, 9999)}",
                                customerId = npc.id,
                                customerName = npc.name,
                                packageName = if (npc.intentRepair) "Servis Ringan Konter" else "Bayar Tagihan Konter",
                                amount = payAmt,
                                method = npc.paymentMethod,
                                day = st.day,
                                timeLabel = st.timeFormatted,
                                dateLabel = st.dateFormatted,
                                status = "Lunas (${npc.paymentMethod.label})",
                                isVerified = true,
                                isExpense = false,
                                runningBalance = nextBal
                            )
                            st.copy(
                                balance = nextBal,
                                todayRevenue = st.todayRevenue + payAmt,
                                monthlyRevenue = st.monthlyRevenue + payAmt,
                                todayJobsCompleted = st.todayJobsCompleted + 1,
                                transactions = listOf(tx) + st.transactions.take(44),
                                notifications = listOf("${npc.name} bayar ${npc.paymentMethod.label} ${formatRupiah(payAmt)} di kasir!") + st.notifications.take(15)
                            )
                        }
                    }
                    if (npc.waitTicks >= 5) {
                        iterator.set(
                            npc.copy(
                                state = NpcState.LEAVING,
                                queueSlot = -1,
                                carryingRouter = false,
                                waitTicks = 0,
                                isSpeaking = false,
                                bubbleText = "Makasih Mas Derrex!",
                                bubbleTimerTicks = 14
                            )
                        )
                    } else {
                        iterator.set(npc.copy(waitTicks = npc.waitTicks + 1, isSpeaking = false))
                    }
                }
                NpcState.LEAVING -> {
                    val pastAisle = npc.x <= aisleX + 0.15f && kotlin.math.abs(npc.z - doorZ) < 0.35f
                    val (nx, nz, exited) = if (!pastAisle && npc.x > doorX + 0.25f) {
                        val stepAisle = movePointTowards(npc.x, npc.z, aisleX, doorZ, 0.17f)
                        Triple(stepAisle.first, stepAisle.second, false)
                    } else {
                        movePointTowards(npc.x, npc.z, -hw - 1.65f, doorZ, if (npc.angryLeaving) 0.22f else 0.18f)
                    }
                    val moveYaw = Math.toDegrees(kotlin.math.atan2((nx - npc.x).toDouble(), (nz - npc.z).toDouble())).toFloat()
                        .let { if (kotlin.math.hypot(nx - npc.x, nz - npc.z) > 0.01f) ((it + 360f) % 360f) else 270f }
                    if (nx <= doorX + 0.65f && nx >= doorX - 0.65f) {
                        doorNeedsOpen = true
                    }
                    if (exited || nx < -hw - 1.55f) {
                        if (npc.isNanaySpecial) {
                            _gameState.update { it.copy(nanayQuest = it.nanayQuest.copy(isNanayInOffice = false)) }
                        }
                        iterator.remove()
                    } else {
                        iterator.set(npc.copy(x = nx, z = nz, yaw = moveYaw, queueSlot = -1, walkPhase = npc.walkPhase + 0.65f, isSpeaking = false))
                    }
                }
            }
        }

        // Apply simple NPC-to-NPC separation for moving characters so models never overlap
        for (i in list.indices) {
            val a = list[i]
            if (a.state == NpcState.WAITING && a.queueSlot == -1) continue
            for (j in i + 1 until list.size) {
                val b = list[j]
                if (b.state == NpcState.WAITING && b.queueSlot == -1) continue
                val dx = b.x - a.x
                val dz = b.z - a.z
                val d = kotlin.math.hypot(dx, dz)
                if (d > 0.001f && d < 0.42f) {
                    val push = (0.42f - d) * 0.25f
                    val px = (dx / d) * push
                    val pz = (dz / d) * push
                    if (a.state == NpcState.ENTERING || a.state == NpcState.LEAVING) {
                        list[i] = list[i].copy(x = a.x - px, z = a.z - pz)
                    }
                    if (b.state == NpcState.ENTERING || b.state == NpcState.LEAVING) {
                        list[j] = list[j].copy(x = b.x + px, z = b.z + pz)
                    }
                }
            }
        }

        if (angryWalkOutsAdded > 0) {
            _gameState.update { st ->
                val newComplaints = angryNames.map { nm ->
                    CustomerComplaint(
                        id = nextId("cmp_wait"),
                        customerId = "walkout",
                        customerName = nm,
                        message = "Kelamaan menunggu di antrian kasir, langsung pergi!",
                        day = st.day
                    )
                }
                st.copy(
                    reputation = (st.reputation - angryRepLoss).coerceIn(0, 100),
                    angryWalkOutsCount = st.angryWalkOutsCount + angryWalkOutsAdded,
                    complaints = (newComplaints + st.complaints).take(20),
                    notifications = (angryNames.map { "$it pergi marah karena kelamaan antri! Reputasi turun." } + st.notifications).take(16)
                )
            }
            postBanner("${angryNames.joinToString(", ")} pergi karena kesabaran habis!")
        }

        if (doorNeedsOpen && !prevDoorOpen) {
            audioManager.playSfx(SoundEffect.DOOR_CHIME)
        }
        _npcAgents.value = list
        _doorOpenAngle.value = if (doorNeedsOpen) 82f else 0f
    }

    fun serveWaitingCounterCustomer() {
        if (_isProcessingPayment.value) return
        val list = _npcAgents.value.toMutableList()
        val idx = list.indexOfFirst { !it.isNanaySpecial && !it.isCourier && !it.angryLeaving && (it.state == NpcState.INTERACTING || it.state == NpcState.WAITING) }
        if (idx < 0) {
            postBanner("Belum ada pelanggan yang mengantri di Konter Kasir.")
            return
        }
        _isProcessingPayment.value = true
        try {
            val npc = list[idx]
            val payAmt = npc.amountDue.coerceAtLeast(50_000L)
            val method = npc.paymentMethod
            val ticketNum = (npc.id.hashCode().and(0x3FF)).coerceIn(100, 999)
            val serviceTitle = if (npc.intentRepair) "Servis Router WiFi" else "Pembayaran Tagihan WiFi"
            val txCode = "POS-${_gameState.value.day}-$ticketNum"
            list[idx] = npc.copy(state = NpcState.LEAVING, queueSlot = -1, waitTicks = 0, isSpeaking = false, bubbleText = "Makasih banyak!")
            _npcAgents.value = list

            val repGain = if (npc.patience >= 50) 2 else 1
            val xpGain = if (npc.intentRepair) 45 else 30
            _gameState.update { st ->
                val nextBal = st.balance + payAmt
                val tx = TransactionRecord(
                    id = nextId("tx_pos"),
                    txCode = txCode,
                    customerId = npc.id,
                    customerName = npc.name,
                    packageName = serviceTitle,
                    amount = payAmt,
                    method = method,
                    day = st.day,
                    timeLabel = st.timeFormatted,
                    dateLabel = st.dateFormatted,
                    status = "Lunas",
                    isVerified = true,
                    isExpense = false,
                    runningBalance = nextBal
                )
                st.copy(
                    balance = nextBal,
                    todayRevenue = st.todayRevenue + payAmt,
                    monthlyRevenue = st.monthlyRevenue + payAmt,
                    reputation = (st.reputation + repGain).coerceIn(0, 100),
                    companyXp = st.companyXp + xpGain,
                    technicianXp = st.technicianXp + xpGain,
                    transactions = listOf(tx) + st.transactions.take(44),
                    notifications = listOf("Pembayaran ${npc.name} diterima: ${formatRupiah(payAmt)} ($txCode)") + st.notifications.take(15)
                )
            }
            val stars = if (npc.patience >= 70) 5 else if (npc.patience >= 35) 4 else 3
            val comment = when (stars) {
                5 -> "Wah, mantap & cepat banget! Makasih banyak ya, Mas!"
                4 -> "Pelayanannya ramah dan rapi. Terima kasih!"
                else -> "Akhirnya selesai juga. Terima kasih ya."
            }
            _lastCustomerRating.value = CustomerRatingSummary(
                customerName = npc.name,
                ticketCode = "#$ticketNum",
                serviceTitle = serviceTitle,
                comment = comment,
                stars = stars,
                sentimentLabel = if (stars == 5) "Puas banget!" else if (stars == 4) "Puas!" else "Cukup puas",
                payoutAmount = payAmt,
                reputationDelta = repGain,
                xpDelta = xpGain,
                portraitSeed = npc.shirtIndex + npc.hairIndex,
                isFemale = npc.isFemale,
                isPickupHandover = false
            )
            audioManager.playSfx(SoundEffect.CASH_REGISTER)
            audioManager.playSfx(SoundEffect.PRINTER_RECEIPT)
            _activeModal.value = ActiveModal.CUSTOMER_RATING
            autosaveNow(syncCloud = false)
        } finally {
            _isProcessingPayment.value = false
        }
    }

    fun setTransientCameraFocus(mode: CameraFocusMode, durationMs: Long = 2200L) {
        _cameraFocusMode.value = mode
        if (mode != CameraFocusMode.DEFAULT && durationMs > 0L) {
            viewModelScope.launch {
                delay(durationMs)
                if (_cameraFocusMode.value == mode) {
                    _cameraFocusMode.value = CameraFocusMode.DEFAULT
                }
            }
        }
    }

    fun updateRepairWorkState(transform: (RepairWorkState) -> RepairWorkState) {
        _repairWorkState.update(transform)
    }

    internal fun buildRepairWorkStateForJob(job: JobOrder?): RepairWorkState {
        val seed = (job?.id ?: "default_job").hashCode()
        val rng = Random(seed)
        val tierLabel = when ((job?.difficulty ?: 1).coerceIn(1, 5)) {
            1 -> "Pemula"
            2 -> "Normal"
            3 -> "Menengah"
            else -> "Profesional"
        }
        val variant = when (job?.packageId) {
            "pkg_vip", "pkg_pro" -> RouterVariant.MESH_SIX_ANTENNA
            "pkg_family" -> RouterVariant.QUAD_ANTENNA
            else -> RouterVariant.entries[rng.nextInt(RouterVariant.entries.size)]
        }
        val rj45Standard = if (rng.nextBoolean()) "T568B" else "T568A"
        val faultPool = listOf("cmp_cap", "cmp_r220", "cmp_r2k2", "cmp_ic")
        val faultId = if (job?.deviceCondition == DeviceCondition.FAULTY_COMPONENT || (job?.difficulty ?: 1) >= 2) {
            faultPool[rng.nextInt(faultPool.size)]
        } else {
            ""
        }
        val shuffledScrews = defaultRouterScrews().map { bolt ->
            bolt.copy(headType = if (rng.nextBoolean()) ScrewHeadType.PHILLIPS else ScrewHeadType.FLAT)
        }
        val cableOrder = listOf(0, 1, 2, 3).shuffled(rng)
        val needsCleaning = job?.deviceCondition == DeviceCondition.DIRTY || job?.deviceCondition == DeviceCondition.FAULTY_COMPONENT
        return RepairWorkState(
            activeTool = WorkbenchTool.OBENG,
            routerVariant = variant,
            screws = shuffledScrews,
            components = defaultPcbComponents(damagedId = faultId),
            dustCleaned = !needsCleaning,
            minigameSeed = seed,
            rj45Standard = rj45Standard,
            faultComponentId = faultId.ifBlank { "cmp_cap" },
            difficultyTier = tierLabel,
            cableOrderSeed = cableOrder
        )
    }

    fun selectScrewBolt(index: Int) {
        _repairWorkState.update { st ->
            if (index !in st.screws.indices) st else st.copy(selectedScrewIndex = index, activeTool = WorkbenchTool.OBENG)
        }
    }

    fun turnSelectedScrewBolt(delta: Float = 0.52f) {
        var didDrop = false
        _repairWorkState.update { st ->
            val idx = st.selectedScrewIndex.coerceIn(0, (st.screws.size - 1).coerceAtLeast(0))
            val target = st.screws.getOrNull(idx) ?: return@update st
            if (target.removed) return@update st
            val nextProg = (target.turnProgress + delta).coerceIn(0f, 1f)
            val nowRemoved = nextProg >= 0.99f
            if (nowRemoved) didDrop = true
            val updated = st.screws.mapIndexed { i, bolt ->
                if (i == idx) bolt.copy(turnProgress = nextProg, removed = nowRemoved) else bolt
            }
            val removedCount = updated.count { it.removed }
            val nextIdx = if (nowRemoved) updated.indexOfFirst { !it.removed }.takeIf { it >= 0 } ?: idx else idx
            st.copy(
                activeTool = WorkbenchTool.OBENG,
                screws = updated,
                screwsRemoved = removedCount,
                selectedScrewIndex = nextIdx
            )
        }
        audioManager.playSfx(if (didDrop) SoundEffect.BOLT_DROP_TRAY else SoundEffect.SCREW_TURN)
    }

    fun toggleRouterLid(open: Boolean) {
        audioManager.playSfx(SoundEffect.CASING_SNAP)
        _repairCoverOpen.value = open
        _repairWorkState.update { it.copy(lidRemoved = open) }
    }

    fun setMultimeterMode(mode: MultimeterMode) {
        audioManager.playSfx(SoundEffect.METER_DIAL)
        val defaultText = when (mode) {
            MultimeterMode.DC_VOLTS -> "0.00 V"
            MultimeterMode.RESISTANCE -> "0L Ω"
            MultimeterMode.CONTINUITY -> "BEEP"
            MultimeterMode.OFF -> "---"
        }
        _repairWorkState.update {
            it.copy(
                activeTool = WorkbenchTool.MULTIMETER,
                multimeterMode = mode,
                lcdDisplayText = defaultText,
                measuringActive = false
            )
        }
    }

    fun measurePcbComponent(componentId: String): String {
        val st = _repairWorkState.value
        val comp = st.components.firstOrNull { it.id == componentId } ?: return "0L"
        val isDamaged = comp.state == PcbComponentState.DAMAGED
        val reading = when (st.multimeterMode) {
            MultimeterMode.DC_VOLTS -> when {
                isDamaged -> "0.18 V"
                comp.kind == ComponentKind.IC_WIFI_SOC -> "3.31 V"
                comp.kind == ComponentKind.CAPACITOR_470UF -> "11.9 V"
                else -> "5.02 V"
            }
            MultimeterMode.RESISTANCE -> when {
                isDamaged -> "SHORT 0.1Ω"
                comp.kind == ComponentKind.RESISTOR_220 -> "220.4 Ω"
                comp.kind == ComponentKind.RESISTOR_2K2 -> "2.19 kΩ"
                else -> "4.72 kΩ"
            }
            MultimeterMode.CONTINUITY -> if (isDamaged) "SHORT BEEP!" else "OPEN 0L"
            MultimeterMode.OFF -> "OFF"
        }
        audioManager.playSfx(
            if (st.multimeterMode == MultimeterMode.CONTINUITY || !isDamaged) SoundEffect.ROUTER_BEEP else SoundEffect.UI_CLICK
        )
        _repairWorkState.update {
            it.copy(
                activeTool = WorkbenchTool.MULTIMETER,
                measuredTargetId = componentId,
                selectedComponentId = componentId,
                measuringActive = true,
                lcdDisplayText = reading
            )
        }
        return reading
    }

    fun rotateWorkbenchOrbit(deltaYaw: Float, deltaPitch: Float = 0f) {
        _repairWorkState.update { st ->
            st.copy(
                workbenchYaw = (st.workbenchYaw + deltaYaw).coerceIn(-75f, 75f),
                workbenchPitch = (st.workbenchPitch + deltaPitch).coerceIn(-22f, 22f)
            )
        }
    }

    fun resetWorkbenchOrbit() {
        _repairWorkState.update { it.copy(workbenchYaw = 0f, workbenchPitch = 0f) }
    }

    fun selectPcbComponent(componentId: String) {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        _repairWorkState.update { it.copy(selectedComponentId = componentId) }
    }

    fun removeSelectedComponent(): Boolean {
        val stNow = _repairWorkState.value
        val targetId = stNow.selectedComponentId ?: return false
        val targetComp = stNow.components.firstOrNull { it.id == targetId } ?: return false
        if (targetComp.state != PcbComponentState.DAMAGED) {
            audioManager.playSfx(SoundEffect.MINIGAME_ERROR)
            postBanner("${targetComp.label} masih normal! Lepas komponen yang rusak/short saja.")
            return false
        }
        audioManager.playSfx(SoundEffect.COMPONENT_PICK)
        _repairWorkState.update { st ->
            st.copy(
                activeTool = WorkbenchTool.SOLDER,
                components = st.components.map { c ->
                    if (c.id == targetId) c.copy(state = PcbComponentState.REMOVED) else c
                }
            )
        }
        return true
    }

    fun installReplacementComponent(componentId: String, spareCost: Long, isLearn: Boolean): Boolean {
        if (!isLearn && spareCost > 0L) {
            val bal = _gameState.value.balance
            if (bal < spareCost) {
                postBanner("Saldo kurang untuk membeli komponen pengganti (${formatRupiah(spareCost)})!")
                return false
            }
            _gameState.update { st ->
                st.copy(
                    balance = st.balance - spareCost,
                    todayExpenses = st.todayExpenses + spareCost
                )
            }
        }
        audioManager.playSfx(SoundEffect.COMPONENT_SNAP)
        audioManager.playSfx(SoundEffect.MINIGAME_SUCCESS)
        _repairWorkState.update { st ->
            st.copy(
                activeTool = WorkbenchTool.SOLDER,
                componentReplaced = true,
                components = st.components.map { c ->
                    if (c.id == componentId) c.copy(state = PcbComponentState.REPLACED) else c
                },
                sparePartsCostAccumulated = st.sparePartsCostAccumulated + (if (isLearn) 0L else spareCost)
            )
        }
        return true
    }

    private fun zoneToLocation(zone: ServiceZone): FieldLocationType = when (zone) {
        ServiceZone.PERKAMPUNGAN -> if (Random.nextFloat() < 0.5f) FieldLocationType.SIMPLE_HOUSE else FieldLocationType.WARUNG_SHOP
        ServiceZone.PERUMAHAN -> if (Random.nextFloat() < 0.6f) FieldLocationType.MODERN_HOUSE else FieldLocationType.SIMPLE_HOUSE
        ServiceZone.PERTOKOAN -> if (Random.nextFloat() < 0.5f) FieldLocationType.WARUNG_SHOP else FieldLocationType.CAFE_MINIMARKET
        ServiceZone.KAWASAN_BISNIS -> if (Random.nextFloat() < 0.5f) FieldLocationType.SMALL_OFFICE else FieldLocationType.CAFE_MINIMARKET
    }

    fun setSimSpeed(speed: Int) {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        _simSpeed.value = speed.coerceIn(0, 3)
    }

    // --- AUTO-WALK STATION NAVIGATION (NO JOYSTICK!) ---
    fun walkDerrexToStation(stationId: String, renderer: NayrexGlRenderer) {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        _selectedStationId.value = stationId

        if (_sceneMode.value == GameSceneMode.FIELD_3D) {
            when (stationId) {
                "field:customer_house" -> {
                    val fs = _fieldSession.value ?: return
                    val targetX = -4.5f + (fs.houseIndex % 3) * 4.5f
                    renderer.walkToStation(targetX, -2.0f, 180f) {
                        viewModelScope.launch { onArrivedAtCustomerHouse() }
                    }
                }
                "field:return_office" -> {
                    renderer.walkToStation(-6.5f, 1.6f, 270f) {
                        viewModelScope.launch {
                            _fieldSession.value = null
                            _activePose.value = "idle"
                            _sceneMode.value = GameSceneMode.OFFICE_25D
                            postBanner("Kembali ke kantor Nayrex Network.")
                        }
                    }
                }
            }
            return
        }

        if (_sceneMode.value != GameSceneMode.OFFICE_25D) return

        if (stationId == "nanay:meet") {
            val nanay = _npcAgents.value.firstOrNull { it.isNanaySpecial }
            val counter = _gameState.value.furniture.firstOrNull { it.type == FurnitureType.CASHIER_COUNTER }
            val targetX: Float
            val targetZ: Float
            val facingYaw: Float
            if (nanay != null && nanay.nanayActivity != NanayActivityMode.VISITING_COUNTER && nanay.nanayActivity != NanayActivityMode.WAITING_SEATED) {
                targetX = (nanay.x - 0.72f).coerceIn(-_gameState.value.officeLevel.halfWidth + 0.6f, _gameState.value.officeLevel.halfWidth - 0.6f)
                targetZ = nanay.z
                facingYaw = 90f
            } else {
                val rad = Math.toRadians((counter?.rotationDeg ?: 90).toDouble()).toFloat()
                targetX = (counter?.gridX ?: -1.35f) + sin(rad) * 0.95f
                targetZ = (counter?.gridZ ?: 1.35f) + cos(rad) * 0.95f
                facingYaw = ((counter?.rotationDeg ?: 90) + 180f) % 360f
            }
            nanayDerrexWalkPending = true
            renderer.walkToStation(targetX, targetZ, facingYaw) {
                viewModelScope.launch { onDerrexArrivedAtNanayCounter() }
            }
            return
        }

        if (stationId == "door:field") {
            val doorX = -_gameState.value.officeLevel.halfWidth + 0.9f
            renderer.walkToStation(doorX, 0.2f, 270f) {
                viewModelScope.launch {
                    audioManager.playSfx(SoundEffect.DOOR_CHIME)
                    val pending = _gameState.value.jobs.firstOrNull { it.status != JobStatus.COMPLETED && it.assignedEmployeeId == null }
                    if (pending != null) {
                        startFieldJob(pending)
                    } else {
                        postBanner("Semua orderan selesai! Cek Komputer Nayrex OS untuk menunggu hari esok.")
                    }
                }
            }
            return
        }

        val typeName = stationId.removePrefix("furn:")
        val targetType = FurnitureType.entries.firstOrNull { it.name == typeName }
        val placed = _gameState.value.furniture.firstOrNull { it.type == targetType }
        if (placed == null) {
            // Fallback direct open if furniture type isn't placed yet
            executeStationAction(targetType)
            return
        }

        val rad = Math.toRadians(placed.rotationDeg.toDouble()).toFloat()
        val approachX = placed.gridX + sin(rad) * 0.95f
        val approachZ = placed.gridZ + cos(rad) * 0.95f
        val facingYaw = (placed.rotationDeg + 180f) % 360f

        renderer.walkToStation(approachX, approachZ, facingYaw) {
            viewModelScope.launch {
                executeStationAction(placed.type)
            }
        }
    }

    private fun executeStationAction(type: FurnitureType?) {
        when (type) {
            FurnitureType.PC_DESK, FurnitureType.MANAGER_DESK, FurnitureType.TECH_DESK, FurnitureType.MEETING_TABLE -> {
                onTutorialObjectTapped("PC")
                _activePose.value = "typing"
                _activeModal.value = ActiveModal.COMPUTER_OS
            }
            FurnitureType.REPAIR_BENCH, FurnitureType.LED_WORK_LAMP -> {
                onTutorialObjectTapped("BENCH")
                _activeModal.value = ActiveModal.WORK_BOARD
            }
            FurnitureType.CASHIER_COUNTER -> {
                onTutorialObjectTapped("CASHIER")
                _activePose.value = "cashier"
                val st = _gameState.value
                when {
                    st.arrivingShipments.isNotEmpty() -> {
                        _activeModal.value = ActiveModal.PACKAGE_ARRIVAL
                    }
                    hasWaitingCounterWork() -> {
                        _activeModal.value = ActiveModal.CASHIER
                    }
                    else -> {
                        postBanner("Konter kasir kosong — belum ada pelanggan menunggu.")
                    }
                }
            }
            FurnitureType.SUPPLY_RACK, FurnitureType.COMPONENT_DRAWER, FurnitureType.TOOL_CABINET -> {
                onTutorialObjectTapped("RACK")
                _activePose.value = "idle"
                _activeModal.value = ActiveModal.INVENTORY_RACK
            }
            FurnitureType.PROMO_BOARD -> {
                _activeModal.value = ActiveModal.COMPUTER_OS
            }
            FurnitureType.CUSTOMER_SOFA, FurnitureType.WAITING_CHAIRS -> {
                showDialogue(
                    "Pelanggan Kantor", "Tamu Menunggu", "Ramah",
                    "Halo Mas Derrex, internet Nayrex di rumah tetangga saya stabil banget! Saya mau daftar pemasangan baru ya.",
                    voiceType = "customer_female"
                )
            }
            FurnitureType.SERVER_RACK -> {
                val st = _gameState.value
                postBanner("Server NOC: Beban ${st.usedBandwidthMbps}/${st.bandwidthCapacityMbps} Mbps")
            }
            FurnitureType.CCTV_CAMERA -> {
                _cctvMode.value = !_cctvMode.value
                postBanner(if (_cctvMode.value) "Kamera CCTV Kantor aktif" else "Kamera kembali ke tampilan isometrik")
            }
            FurnitureType.WALL_PLANT, FurnitureType.STANDING_FAN, FurnitureType.WALL_LOGO,
            FurnitureType.WALL_CLOCK, FurnitureType.ISP_CALENDAR, FurnitureType.TECH_CERTIFICATE,
            FurnitureType.WORKSHOP_RUG, FurnitureType.PENDANT_LIGHT, FurnitureType.ROUTER_SHOWCASE -> {
                postBanner("${type.displayName}: ${type.bonusDesc}")
            }
            null -> Unit
        }
    }

    fun startNewGame(
        slotId: String = "slot_1",
        difficultyLabel: String = "Normal",
        startTutorial: Boolean = true,
        scheduleSeed: Long = Random.nextLong()
    ) {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        val startBalance = when (difficultyLabel) {
            "Santai" -> 15_000_000L
            "Sulit" -> 6_500_000L
            else -> 10_000_000L
        }
        val nanayInit = NanayQuestEngine.initNanayScheduleForNewSave(scheduleSeed)
        val fresh = GameState(
            balance = startBalance,
            openingBalanceToday = startBalance,
            activeSlotId = slotId,
            difficultyLabel = difficultyLabel,
            tutorialCompleted = !startTutorial,
            nanayQuest = nanayInit
        )
        dialogueQueue.clear()
        nanayVisitedDay = 0
        nanayWaitingCounterTriggered = false
        nanayDerrexWalkPending = false
        _npcAgents.value = defaultInitialNpcs()
        _gameState.value = fresh
        _fieldSession.value = null
        _activeModal.value = ActiveModal.NONE
        _lastJobGrade.value = null
        _activePose.value = "idle"
        _simSpeed.value = 1
        _sceneMode.value = GameSceneMode.OFFICE_25D

        if (startTutorial && settings.value.showTutorialHints) {
            beginTutorialSequence()
        } else {
            showDialogue(
                speakerName = "Derrex (Founder)",
                speakerRole = "CEO Nayrex Network",
                emotion = "Bersemangat",
                text = "Hari pertama Nayrex Network dibuka! Tap Meja Komputer, Konter Kasir, atau Meja Servis untuk langsung bekerja — aku akan berjalan otomatis ke sana.",
                voiceType = "derrex"
            )
        }
        autosaveNow(syncCloud = false)
        if (isGuestLocalMode) {
            postBanner("Slot '$slotId' disimpan di Local Storage (Data hilang bila game dihapus).")
        }
    }

    fun beginTutorialSequence() {
        _tappedTutorialObjects.value = emptySet()
        val first = TutorialStep.STEP_1_OFFICE
        _tutorialStep.value = first
        audioManager.speakDialogue(first.derrexSpeech, "derrex")
    }

    fun replayTutorialFromMenu() {
        if (_gameState.value.balance <= 0L || _sceneMode.value == GameSceneMode.MAIN_MENU) {
            if (!saveRepository.hasLocalSave()) {
                startNewGame(slotId = "slot_1", difficultyLabel = "Normal", startTutorial = true)
                return
            } else {
                continueLocalGame()
            }
        }
        beginTutorialSequence()
    }

    fun onTutorialObjectTapped(objKey: String) {
        val current = _tutorialStep.value ?: return
        _tappedTutorialObjects.update { it + objKey }
        if (current == TutorialStep.STEP_2_REXME && objKey == "REXME") {
            setTutorialStep(TutorialStep.STEP_3_NAYREX_OS)
        } else if (current == TutorialStep.STEP_3_NAYREX_OS && objKey == "PC") {
            setTutorialStep(TutorialStep.STEP_4_FIRST_CALL)
        } else if (current == TutorialStep.STEP_6_PAYMENT && (objKey == "CASHIER" || objKey == "RECEIPT")) {
            setTutorialStep(TutorialStep.STEP_7_END_DAY)
        }
    }

    fun advanceTutorialStep() {
        val cur = _tutorialStep.value ?: return
        val next = TutorialStep.entries.getOrNull(cur.ordinal + 1) ?: TutorialStep.COMPLETED
        if (next == TutorialStep.COMPLETED) {
            completeTutorialWithReward()
        } else {
            setTutorialStep(next)
        }
    }

    private fun setTutorialStep(step: TutorialStep) {
        audioManager.playSfx(SoundEffect.NOTIFICATION)
        _tutorialStep.value = step
        audioManager.speakDialogue(step.derrexSpeech, "derrex")
    }

    fun skipTutorial() {
        audioManager.stopVoice()
        _tutorialStep.value = null
        _gameState.update { it.copy(tutorialCompleted = true) }
        autosaveNow(syncCloud = false)
        postBanner("Tutorial dilewati. Kamu dapat memutarnya ulang kapan saja di Menu Utama / Pengaturan.")
    }

    private fun completeTutorialWithReward() {
        audioManager.stopVoice()
        _tutorialStep.value = null
        val alreadyDone = _gameState.value.tutorialCompleted
        _gameState.update { st ->
            if (alreadyDone) st else {
                st.copy(
                    tutorialCompleted = true,
                    balance = st.balance + 500_000L,
                    technicianXp = st.technicianXp + 50,
                    notifications = listOf("Tutorial selesai! Bonus modal pemula +Rp 500.000 & +50 Tech EXP.") + st.notifications.take(14)
                )
            }
        }
        audioManager.playSfx(SoundEffect.MINIGAME_SUCCESS)
        autosaveNow(syncCloud = false)
        if (!alreadyDone) {
            postBanner("Selamat! Tutorial selesai: Bonus +Rp 500.000 & +50 Technician EXP!")
        }
    }

    fun continueLocalGame() {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        viewModelScope.launch {
            val loaded = saveRepository.loadLocal()
            if (loaded != null) {
                val restored = loaded.copy(
                    nanayQuest = NanayQuestEngine.ensureScheduleInitialized(loaded, loaded.day * 9973L + loaded.balance)
                        .copy(isNanayInOffice = false, activeChapterTrigger = 0)
                )
                dialogueQueue.clear()
                nanayVisitedDay = 0
                nanayWaitingCounterTriggered = false
                nanayDerrexWalkPending = false
                _gameState.value = restored
                _cameraZoom.value = restored.cameraZoomPref.coerceIn(0.55f, 1.85f)
                _cameraYaw.value = restored.cameraYawPref
                _cameraPanX.value = restored.cameraPanXPref
                _cameraPanZ.value = restored.cameraPanZPref
                _fieldSession.value = null
                _activeModal.value = ActiveModal.NONE
                _lastJobGrade.value = null
                _activePose.value = "idle"
                _sceneMode.value = GameSceneMode.OFFICE_25D
                if (!restored.tutorialCompleted && settings.value.showTutorialHints) {
                    beginTutorialSequence()
                }
                postBanner("Save lokal dimuat: Hari ke-${restored.day}")
            } else {
                startNewGame()
            }
        }
    }

    fun loadLocalSlot(slot: LocalSaveSlot) {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        val parsed = saveRepository.deserializeState(slot.stateJson)
        if (parsed != null) {
            val restored = parsed.copy(
                nanayQuest = NanayQuestEngine.ensureScheduleInitialized(parsed, parsed.day * 9973L + parsed.balance)
                    .copy(isNanayInOffice = false, activeChapterTrigger = 0)
            )
            dialogueQueue.clear()
            _activeDialogue.value = null
            nanayVisitedDay = 0
            nanayWaitingCounterTriggered = false
            nanayDerrexWalkPending = false
            _gameState.value = restored
            _cameraZoom.value = restored.cameraZoomPref.coerceIn(0.55f, 1.85f)
            _cameraYaw.value = restored.cameraYawPref
            _cameraPanX.value = restored.cameraPanXPref
            _cameraPanZ.value = restored.cameraPanZPref
            _fieldSession.value = null
            _activeModal.value = ActiveModal.NONE
            _activePose.value = "idle"
            _sceneMode.value = GameSceneMode.OFFICE_25D
            autosaveNow(syncCloud = false)
            postBanner("Save lokal '${slot.slotName}' dimuat!")
        } else {
            postBanner("Format save lokal rusak.")
        }
    }

    fun deleteLocalSlot(slotId: String) {
        viewModelScope.launch {
            if (saveRepository.deleteLocalSlot(slotId)) {
                _hasLocalSave.value = saveRepository.hasLocalSave()
                refreshLocalSaves()
                postBanner("Slot lokal dihapus.")
            }
        }
    }

    fun loadCloudSave(slot: CloudSaveSlot) {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        val parsed = saveRepository.deserializeState(slot.stateJson)
        if (parsed != null) {
            val restored = parsed.copy(
                nanayQuest = NanayQuestEngine.ensureScheduleInitialized(parsed, parsed.day * 9973L + parsed.balance)
                    .copy(isNanayInOffice = false, activeChapterTrigger = 0)
            )
            dialogueQueue.clear()
            nanayVisitedDay = 0
            nanayWaitingCounterTriggered = false
            nanayDerrexWalkPending = false
            _gameState.value = restored
            _cameraZoom.value = restored.cameraZoomPref.coerceIn(0.55f, 1.85f)
            _cameraYaw.value = restored.cameraYawPref
            _cameraPanX.value = restored.cameraPanXPref
            _cameraPanZ.value = restored.cameraPanZPref
            _fieldSession.value = null
            _activeModal.value = ActiveModal.NONE
            _activePose.value = "idle"
            _sceneMode.value = GameSceneMode.OFFICE_25D
            autosaveNow(syncCloud = false)
            postBanner("Cloud save '${slot.slotName}' berhasil dimuat!")
        } else {
            postBanner("Format cloud save rusak.")
        }
    }

    fun manualSaveAndSync(slotName: String = "Manual Save") {
        audioManager.playSfx(SoundEffect.MINIGAME_SUCCESS)
        viewModelScope.launch {
            val st = _gameState.value
            saveRepository.saveLocal(st)
            saveRepository.saveLocalSlot("slot_manual", slotName, st)
            _hasLocalSave.value = true
            refreshLocalSaves()
            if (isGuestLocalMode) {
                postBanner("Disimpan ke Local Storage! Perhatian: Data akan hilang jika game dihapus.")
            } else {
                val res = saveRepository.syncSaveToCloud("slot_manual", slotName, st)
                if (res.isSuccess) {
                    postBanner("Progres disimpan ke Local Storage & disinkronkan ke Cloud!")
                } else {
                    postBanner("Tersimpan di Local Storage (Cloud gagal: ${res.exceptionOrNull()?.localizedMessage ?: "offline"})")
                }
            }
        }
    }

    fun deleteCloudSave(slotId: String) {
        if (isGuestLocalMode) return
        viewModelScope.launch {
            val res = saveRepository.deleteCloudSave(slotId)
            if (res.isSuccess) postBanner("Slot cloud dihapus.")
        }
    }

    fun returnToMainMenu() {
        autosaveNow(syncCloud = false)
        _activeModal.value = ActiveModal.NONE
        _activeDialogue.value = null
        _activePose.value = "idle"
        _sceneMode.value = GameSceneMode.MAIN_MENU
    }

    fun toggleLearnMode(enabled: Boolean) {
        _learnModeEnabled.value = enabled
        _fieldSession.update { it?.copy(isLearnMode = enabled) }
    }

    fun startOfficeBenchRepair(job: JobOrder) {
        val isLearn = _learnModeEnabled.value
        val inv = _gameState.value.inventory
        if (!isLearn && (inv.routers < job.requiredRouters || inv.fiberCables < job.requiredCables || inv.connectors < job.requiredConnectors)) {
            postBanner("Stok kurang! Butuh ${job.requiredRouters} router, ${job.requiredCables} kabel, ${job.requiredConnectors} konektor.")
            return
        }
        audioManager.playSfx(SoundEffect.WORK_REPAIR)
        CrashGuard.recordBreadcrumb("servis meja ${job.customerName}")
        _activeModal.value = ActiveModal.NONE
        _activePose.value = "repairing"
        _fieldSession.value = FieldSession(
            jobId = job.id,
            customerId = job.customerId,
            customerName = job.customerName,
            zone = job.zone,
            houseIndex = job.houseIndex,
            stepIndex = 2,
            chosenSpot = "Meja Servis Kantor",
            minigameIndex = 0,
            isOfficeBenchRepair = true,
            isLearnMode = isLearn,
            startTimeMs = System.currentTimeMillis()
        )
        _repairSignalQuality.value = 0.42f
        _repairCoverOpen.value = false
        _repairLedFault.value = true
        _repairWorkState.value = buildRepairWorkStateForJob(job)
        _cameraFocusMode.value = CameraFocusMode.WORKBENCH
        _sceneMode.value = GameSceneMode.REPAIR_3D
    }

    fun startFieldJob(job: JobOrder) {
        val isLearn = _learnModeEnabled.value
        val st = _gameState.value
        val inv = st.inventory
        val totalRouters = inv.routers + st.vehicleLogistics.loadedRouters
        val totalCables = inv.fiberCables + st.vehicleLogistics.loadedCables
        if (!isLearn && (totalRouters < job.requiredRouters || totalCables < job.requiredCables || inv.connectors < job.requiredConnectors)) {
            postBanner("Stok material kurang! Butuh ${job.requiredRouters} router, ${job.requiredCables} kabel, ${job.requiredConnectors} konektor.")
            return
        }
        val useVehicle = st.ownedVehicle != VehicleType.FOOT
        val fuelBurn = st.fuelBurnPerTripPct
        val hasFuel = !useVehicle || st.vehicleLogistics.fuelPercent >= fuelBurn
        val travelMins = if (useVehicle && !hasFuel) {
            (28f / st.weather.movementMultiplier).toInt().coerceIn(22, 55)
        } else {
            st.estimatedFieldTravelMinutes
        }
        if (!isLearn) {
            _gameState.update { cur ->
                val nextFuel = if (useVehicle && hasFuel) {
                    (cur.vehicleLogistics.fuelPercent - fuelBurn).coerceAtLeast(0f)
                } else {
                    cur.vehicleLogistics.fuelPercent
                }
                cur.copy(
                    minuteOfDay = (cur.minuteOfDay + travelMins).coerceAtMost(23 * 60 + 50),
                    vehicleLogistics = cur.vehicleLogistics.copy(fuelPercent = nextFuel)
                )
            }
        }
        audioManager.playSfx(SoundEffect.NOTIFICATION)
        _activeModal.value = ActiveModal.NONE
        _activePose.value = "carrying"
        _repairWorkState.value = buildRepairWorkStateForJob(job).copy(
            fieldStage = 0,
            fieldConnections = emptySet(),
            ladderElevation = 0f
        )
        _fieldSession.value = FieldSession(
            jobId = job.id,
            customerId = job.customerId,
            customerName = job.customerName,
            zone = job.zone,
            houseIndex = job.houseIndex,
            stepIndex = 0,
            isOfficeBenchRepair = false,
            isLearnMode = isLearn,
            startTimeMs = System.currentTimeMillis()
        )
        _sceneMode.value = GameSceneMode.FIELD_3D
        val travelMsg = if (useVehicle && !hasFuel) {
            "BBM ${st.ownedVehicle.displayName} habis! Berjalan kaki (${travelMins}m) ke ${job.zone.displayName}."
        } else {
            "Tiba di ${job.zone.displayName} (${travelMins}m dengan ${st.ownedVehicle.displayName}) — Tap rumah bercahaya!"
        }
        postBanner(travelMsg)
    }

    fun setFieldLadderElevation(elev: Float) {
        val clamped = elev.coerceIn(0f, 1f)
        val prev = _repairWorkState.value.ladderElevation
        if ((prev * 4f).toInt() != (clamped * 4f).toInt()) {
            audioManager.playSfx(SoundEffect.LADDER_STEP)
        }
        _repairWorkState.update { it.copy(ladderElevation = clamped) }
    }

    fun connectFieldCableSpan(spanId: String) {
        audioManager.playSfx(SoundEffect.CABLE_RUSTLE)
        _repairWorkState.update { st ->
            val nextConns = st.fieldConnections + spanId
            val allLinked = nextConns.containsAll(setOf("odp_pole", "pole_clamp", "clamp_house"))
            if (allLinked) {
                audioManager.playSfx(SoundEffect.COMPONENT_SNAP)
            }
            st.copy(
                fieldConnections = nextConns,
                fieldStage = if (allLinked) 1 else st.fieldStage
            )
        }
    }

    fun exitRepairWithoutPenalty() {
        _fieldSession.value = null
        _activePose.value = "idle"
        _cameraFocusMode.value = CameraFocusMode.DEFAULT
        _sceneMode.value = GameSceneMode.OFFICE_25D
    }

    fun playWorkshopSfx(effect: SoundEffect) {
        audioManager.playSfx(effect)
    }

    fun onArrivedAtCustomerHouse() {
        val fs = _fieldSession.value ?: return
        val job = _gameState.value.jobs.firstOrNull { it.id == fs.jobId } ?: return
        if (!fs.greetedCustomer) {
            _fieldSession.value = fs.copy(greetedCustomer = true, stepIndex = 1)
            val isFemale = job.customerName.contains("Ibu") || job.customerName.contains("Sari") || job.customerName.contains("Ayu")
            val greeting = when (job.type) {
                JobType.NEW_INSTALL -> "Halo Mas Derrex dari Nayrex Network! Silakan masuk, saya mau pasang WiFi di bagian ruang tamu supaya sinyalnya merata."
                JobType.SERVICE_REPAIR -> "Wah akhirnya Mas Derrex datang! Dari tadi pagi internet kami putus nyambung nih, tolong dicek ya Mas."
                JobType.UPGRADE -> "Halo Mas Derrex, usaha saya makin ramai jadi mau upgrade kecepatan internet Nayrex biar pelanggan nyaman."
            }
            showDialogue(
                speakerName = job.customerName,
                speakerRole = "Pelanggan (${job.zone.displayName})",
                emotion = if (job.type == JobType.SERVICE_REPAIR) "Cemas" else "Ramah",
                text = greeting,
                voiceType = if (isFemale) "customer_female" else "customer_male"
            )
        }
    }

    fun chooseInstallSpotAndStartMinigames(spotName: String) {
        val fs = _fieldSession.value ?: return
        val job = _gameState.value.jobs.firstOrNull { it.id == fs.jobId }
        _fieldSession.value = fs.copy(chosenSpot = spotName, stepIndex = 2, minigameIndex = 0)
        _repairSignalQuality.value = 0.42f
        _repairCoverOpen.value = false
        _repairLedFault.value = true
        _repairWorkState.value = buildRepairWorkStateForJob(job)
        _cameraFocusMode.value = CameraFocusMode.WORKBENCH
        _activePose.value = "repairing"
        _sceneMode.value = GameSceneMode.REPAIR_3D
    }

    fun updateRepairVisuals(signalQuality: Float, coverOpen: Boolean, ledFault: Boolean) {
        _repairSignalQuality.value = signalQuality.coerceIn(0f, 1f)
        _repairCoverOpen.value = coverOpen
        _repairLedFault.value = ledFault
    }

    fun completeCurrentMinigame(score: Int) {
        val fs = _fieldSession.value ?: return
        val st = _gameState.value
        val job = st.jobs.firstOrNull { it.id == fs.jobId } ?: return
        audioManager.playSfx(SoundEffect.MINIGAME_SUCCESS)

        val lampBonus = if (st.furniture.any { it.type == FurnitureType.LED_WORK_LAMP }) 4 else 0
        val finalStepScore = (score + lampBonus).coerceIn(40, 100)
        val stepMeta = job.minigameSequence.getOrNull(fs.minigameIndex)
        val stepStatus = when {
            finalStepScore >= 92 -> "SEMPURNA!"
            finalStepScore >= 80 -> "BAGUS!"
            finalStepScore >= 65 -> "LUMAYAN"
            else -> "KURANG"
        }
        val stepBreakdown = StepScoreBreakdown(
            stepName = stepMeta?.title ?: "Tahap ${fs.minigameIndex + 1}",
            score = finalStepScore,
            statusLabel = stepStatus
        )
        val newScores = fs.minigameScores + finalStepScore
        val newDetails = fs.stepScoresDetail + stepBreakdown
        val nextIdx = fs.minigameIndex + 1
        if (nextIdx < job.minigameSequence.size) {
            _fieldSession.value = fs.copy(
                minigameIndex = nextIdx,
                minigameScores = newScores,
                stepScoresDetail = newDetails
            )
        } else {
            finishFieldJob(job, fs.copy(stepScoresDetail = newDetails), newScores)
        }
    }

    private data class GradeSpec(
        val grade: String,
        val label: String,
        val repDelta: Int,
        val satDelta: Int,
        val tipMult: Double,
        val comment: String
    )

    private fun finishFieldJob(job: JobOrder, fs: FieldSession, scores: List<Int>) {
        val avgScore = scores.average().takeIf { !it.isNaN() }?.roundToInt() ?: 85
        val spec = when {
            avgScore >= 95 -> GradeSpec("S", "Sempurna", 6, 15, 0.25, "Luar biasa! Pemasangan sangat rapi, sinyal penuh, dan teknisi amat profesional!")
            avgScore >= 85 -> GradeSpec("A", "Sangat Baik", 4, 10, 0.15, "Mantap Mas Derrex! Koneksi langsung kencang dan stabil.")
            avgScore >= 70 -> GradeSpec("B", "Cukup", 2, 5, 0.0, "Bagus, internet berjalan normal sesuai paket.")
            avgScore >= 55 -> GradeSpec("C", "Kurang", -2, -6, -0.10, "Koneksi agak lambat dan pemasangan sedikit kurang rapi.")
            else -> GradeSpec("D", "Buruk", -5, -14, -0.25, "Pelanggan kecewa! Koneksi masih bermasalah dan berisiko servis ulang.")
        }

        val gradeStr = spec.grade
        val labelStr = spec.label
        val rDelta = if (fs.isLearnMode) 0 else spec.repDelta
        val sDelta = if (fs.isLearnMode) 0 else spec.satDelta
        val tMult = spec.tipMult
        val feedback = spec.comment
        val reServiceRisk = avgScore < 65 && !fs.isLearnMode

        val curPolicy = _gameState.value.eventPolicy
        val rainCutFactor = if (curPolicy.rainDeliveryActive && !fs.isLearnMode) (1f - curPolicy.rainDeliveryCutPct / 100f).coerceIn(0.6f, 1.0f) else 1f
        val policyBaseFee = if (fs.isLearnMode) 0L else (job.effectiveFee * curPolicy.priceMultiplier * rainCutFactor).toLong().coerceAtLeast(0L)
        val deliveryBonus = if (curPolicy.rainDeliveryActive && !fs.isLearnMode) _gameState.value.pickupDeliveryFee else 0L
        val baseFee = policyBaseFee + deliveryBonus
        val tipBonus = if (fs.isLearnMode) 0L else (policyBaseFee * tMult).toLong().coerceAtLeast(0L)
        val penaltyCut = if (!fs.isLearnMode && tMult < 0) (policyBaseFee * tMult).toLong() else 0L
        val totalPay = (baseFee + tipBonus + penaltyCut).coerceAtLeast(0L)
        val isDeferredPickup = !fs.isLearnMode && job.pickupMode == ServicePickupMode.DITINGGAL && !job.readyForPickup
        val immediatePay = if (isDeferredPickup) 0L else totalPay
        val xpGain = if (fs.isLearnMode) 25 else when (gradeStr) {
            "S" -> 85; "A" -> 60; "B" -> 40; "C" -> 20; else -> 10
        }

        if (!fs.isLearnMode) {
            _gameState.update { st ->
                val cargoRoutersUsed = if (!fs.isOfficeBenchRepair) minOf(st.vehicleLogistics.loadedRouters, job.requiredRouters) else 0
                val cargoCablesUsed = if (!fs.isOfficeBenchRepair) minOf(st.vehicleLogistics.loadedCables, job.requiredCables) else 0
                val invRoutersUsed = (job.requiredRouters - cargoRoutersUsed).coerceAtLeast(0)
                val invCablesUsed = (job.requiredCables - cargoCablesUsed).coerceAtLeast(0)
                val updatedInv = st.inventory.copy(
                    routers = (st.inventory.routers - invRoutersUsed).coerceAtLeast(0),
                    fiberCables = (st.inventory.fiberCables - invCablesUsed).coerceAtLeast(0),
                    connectors = (st.inventory.connectors - job.requiredConnectors).coerceAtLeast(0)
                )
                val updatedLogistics = st.vehicleLogistics.copy(
                    loadedRouters = (st.vehicleLogistics.loadedRouters - cargoRoutersUsed).coerceAtLeast(0),
                    loadedCables = (st.vehicleLogistics.loadedCables - cargoCablesUsed).coerceAtLeast(0)
                )
                val updatedJobs = st.jobs.map {
                    if (it.id == job.id) {
                        if (isDeferredPickup) {
                            it.copy(
                                status = JobStatus.IN_PROGRESS,
                                progress = 1f,
                                readyForPickup = true,
                                agreedPrice = totalPay
                            )
                        } else {
                            it.copy(status = JobStatus.COMPLETED, progress = 1f, readyForPickup = false)
                        }
                    } else it
                }
                val clearOutage = if (job.isEmergencyOutage && updatedJobs.none { it.isEmergencyOutage && it.status != JobStatus.COMPLETED }) {
                    null
                } else {
                    st.activeOutageZone
                }
                val pkg = st.packages.firstOrNull { it.id == job.packageId } ?: st.packages.first()
                val updatedCustomers = st.customers.toMutableList()
                val existingIdx = updatedCustomers.indexOfFirst { it.id == job.customerId }
                if (existingIdx >= 0) {
                    val c = updatedCustomers[existingIdx]
                    updatedCustomers[existingIdx] = c.copy(
                        status = CustomerStatus.ACTIVE,
                        signalQuality = avgScore.coerceIn(55, 99),
                        satisfaction = (c.satisfaction + sDelta).coerceIn(10, 100),
                        packageId = job.packageId,
                        monthlyFee = pkg.monthlyPrice
                    )
                } else {
                    updatedCustomers.add(
                        Customer(
                            id = job.customerId,
                            name = job.customerName,
                            zone = job.zone,
                            houseIndex = job.houseIndex,
                            packageId = job.packageId,
                            installDay = st.day,
                            dueDayOfMonth = ((st.dayOfMonth + 2) % 28).coerceAtLeast(1),
                            monthlyFee = job.customMonthlyFee.takeIf { it > 0 } ?: pkg.monthlyPrice,
                            status = CustomerStatus.ACTIVE,
                            satisfaction = avgScore.coerceIn(60, 99),
                            isVip = job.zone == ServiceZone.KAWASAN_BISNIS,
                            businessType = if (job.zone == ServiceZone.PERTOKOAN) "Ruko / Toko" else "Rumah Tangga",
                            signalQuality = avgScore.coerceIn(60, 99),
                            lastPaidDay = st.day
                        )
                    )
                }

                val nextBalance = st.balance + immediatePay
                val txList = if (isDeferredPickup) {
                    st.transactions
                } else {
                    val tx = TransactionRecord(
                        id = nextId("tx"),
                        txCode = "NRX-${st.day}-${Random.nextInt(1000, 9999)}",
                        customerId = job.customerId,
                        customerName = job.customerName,
                        packageName = "${pkg.name} (Nilai $gradeStr)",
                        amount = immediatePay,
                        method = PaymentMethod.CASH,
                        day = st.day,
                        timeLabel = st.timeFormatted,
                        dateLabel = st.dateFormatted,
                        status = "Lunas",
                        isVerified = true,
                        isExpense = false,
                        runningBalance = nextBalance
                    )
                    listOf(tx) + st.transactions
                }

                val prevStats = st.technicianStats
                val newStats = prevStats.copy(
                    totalServices = prevStats.totalServices + if (job.type == JobType.SERVICE_REPAIR) 1 else 0,
                    totalInstalls = prevStats.totalInstalls + if (job.type != JobType.SERVICE_REPAIR) 1 else 0,
                    perfectCount = prevStats.perfectCount + if (gradeStr == "S") 1 else 0,
                    completedCount = prevStats.completedCount + if (isDeferredPickup) 0 else 1,
                    ratingSum = prevStats.ratingSum + avgScore,
                    customersServed = prevStats.customersServed + if (isDeferredPickup) 0 else 1
                )

                val newLoyalCount = updatedCustomers.count { it.satisfaction >= 90 }
                val newDailyProg = st.dailyChallengeProgress + 1
                val newWeeklyProg = st.weeklyJobsCompleted + 1
                val dailyJustClaimed = !st.dailyChallengeClaimed && newDailyProg >= st.dailyChallengeTarget
                val challengeBonus = if (dailyJustClaimed) 250_000L else 0L
                val challengeXp = if (dailyJustClaimed) 45 else 0
                val finalBalance = nextBalance + challengeBonus

                val unlocked = st.unlockedAchievementIds.toMutableSet()
                if (gradeStr == "S") unlocked += "first_perfect"
                if (newStats.completedCount >= 5) unlocked += "network_builder_5"
                if (newStats.completedCount >= 10) unlocked += "network_builder_10"
                if (newLoyalCount >= 5) unlocked += "loyal_vip_5"
                if (job.isEmergencyOutage) unlocked += "outage_hero"

                val baseNotif = if (isDeferredPickup) {
                    "Servis ${job.customerName} ($gradeStr) selesai! SIAP DIAMBIL (Hari ke-${job.pickupScheduledDay}) • ${formatRupiah(totalPay)} di Kasir."
                } else {
                    "Pekerjaan ${job.customerName} ($gradeStr • $avgScore%). Dibayar ${formatRupiah(totalPay)}."
                }
                val extraNotif = if (dailyJustClaimed) listOf("Tantangan Harian selesai! Bonus +Rp 250.000!") else emptyList()

                st.copy(
                    balance = finalBalance,
                    companyXp = st.companyXp + xpGain + challengeXp,
                    technicianXp = st.technicianXp + xpGain + challengeXp,
                    technicianStats = newStats,
                    todayRevenue = st.todayRevenue + immediatePay + challengeBonus,
                    monthlyRevenue = st.monthlyRevenue + immediatePay + challengeBonus,
                    todayJobsCompleted = st.todayJobsCompleted + if (isDeferredPickup) 0 else 1,
                    reputation = (st.reputation + rDelta).coerceIn(0, 100),
                    fatigue = (st.fatigue + 10).coerceIn(0, 100),
                    activeOutageZone = clearOutage,
                    inventory = updatedInv,
                    vehicleLogistics = updatedLogistics,
                    jobs = updatedJobs,
                    customers = updatedCustomers,
                    transactions = txList,
                    notifications = (extraNotif + baseNotif + st.notifications).take(15),
                    dailyChallengeProgress = newDailyProg,
                    dailyChallengeClaimed = st.dailyChallengeClaimed || dailyJustClaimed,
                    weeklyJobsCompleted = newWeeklyProg,
                    loyalCustomersCount = newLoyalCount,
                    unlockedAchievementIds = unlocked.toList()
                )
            }
            _selectedReceipt.value = if (isDeferredPickup) null else _gameState.value.transactions.firstOrNull()
        } else {
            _gameState.update { st ->
                st.copy(
                    technicianXp = st.technicianXp + xpGain,
                    notifications = listOf("Latihan Mode Belajar selesai (Skor $avgScore%, +$xpGain Tech EXP).") + st.notifications.take(14)
                )
            }
        }

        val pkgDisplay = _gameState.value.packages.firstOrNull { it.id == job.packageId }?.name ?: "Router WiFi 6"
        val shortTicket = "#${job.id.takeLast(4).uppercase()}"
        audioManager.playSfx(SoundEffect.CASH_REGISTER)
        _lastJobGrade.value = JobGradeResult(
            jobTitle = job.type.label,
            customerName = job.customerName,
            averageScore = avgScore,
            grade = gradeStr,
            gradeLabel = labelStr,
            baseFee = baseFee,
            tipBonus = tipBonus,
            totalPay = totalPay,
            xpGained = xpGain,
            repDelta = rDelta,
            satisfactionDelta = sDelta,
            reServiceRisk = reServiceRisk,
            customerFeedback = feedback,
            isLearnMode = fs.isLearnMode,
            ticketCode = shortTicket,
            deviceOrPackage = pkgDisplay,
            issueSummary = job.issueSummary,
            stepBreakdowns = fs.stepScoresDetail,
            usedRouters = if (fs.isLearnMode) 0 else job.requiredRouters,
            usedCables = if (fs.isLearnMode) 0 else job.requiredCables,
            usedConnectors = if (fs.isLearnMode) 0 else job.requiredConnectors
        )

        _fieldSession.value = null
        _activePose.value = "idle"
        _cameraFocusMode.value = CameraFocusMode.DEFAULT
        _sceneMode.value = GameSceneMode.OFFICE_25D
        if (_tutorialStep.value == TutorialStep.STEP_5_FIRST_SERVICE) {
            setTutorialStep(TutorialStep.STEP_6_PAYMENT)
        }
        autosaveNow(syncCloud = !fs.isLearnMode)
    }

    fun dismissJobGradeResult() {
        val hadRealReceipt = _lastJobGrade.value?.isLearnMode == false && _selectedReceipt.value != null
        _lastJobGrade.value = null
        if (hadRealReceipt) {
            _activeModal.value = ActiveModal.RECEIPT
        }
    }

    fun startOvertime() {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        _gameState.update { st ->
            val nextBal = st.balance - 220_000L
            val tx = TransactionRecord(
                id = nextId("tx_ot"),
                txCode = "OPR-${st.day}",
                customerId = "internal",
                customerName = "Biaya Operasional Lembur",
                packageName = "Listrik & Lembur",
                amount = 220_000L,
                method = PaymentMethod.CASH,
                day = st.day,
                timeLabel = st.timeFormatted,
                dateLabel = st.dateFormatted,
                status = "Tercatat",
                isVerified = true,
                isExpense = true,
                runningBalance = nextBal
            )
            st.copy(
                overtimeActive = true,
                showEndOfDayReport = false,
                balance = nextBal,
                todayExpenses = st.todayExpenses + 220_000L,
                fatigue = (st.fatigue + 18).coerceIn(0, 100),
                transactions = listOf(tx) + st.transactions.take(44),
                notifications = listOf("Lembur diaktifkan! Biaya listrik & operasional ekstra Rp 220.000.") + st.notifications.take(14)
            )
        }
    }

    fun endDay() {
        audioManager.playSfx(SoundEffect.NOTIFICATION)
        CrashGuard.recordBreadcrumb("tutup hari ${_gameState.value.day}")
        _gameState.update { st ->
            val nextDay = st.day + 1
            val nextDom = if (st.dayOfMonth >= 30) 1 else st.dayOfMonth + 1
            val nextMonth = if (st.dayOfMonth >= 30) (if (st.month >= 12) 1 else st.month + 1) else st.month
            val nextYear = if (st.dayOfMonth >= 30 && st.month >= 12) st.year + 1 else st.year

            var newBalance = st.balance
            val openingBal = st.balance
            var dayExpenses = 0L
            var dayRevenue = 0L
            val newNotifs = mutableListOf<String>()
            val newMessages = st.phoneMessages.toMutableList()
            val newTx = st.transactions.toMutableList()
            val updatedCustomers = st.customers.toMutableList()
            val updatedBills = st.bills.toMutableList()
            val updatedEmployees = st.employees.toMutableList()

            // Arriving supplier shipments now wait at counter with a courier NPC for player acceptance
            val nextInv = st.inventory
            val stillInTransit = mutableListOf<StockShipment>()
            val newlyArrived = st.arrivingShipments.toMutableList()
            for (ship in st.pendingShipments) {
                if (nextDay >= ship.arrivalDay) {
                    newlyArrived.add(ship)
                    newNotifs.add("Kurir mengantar paket stok dari ${ship.supplierName}! Terima di Kasir.")
                } else {
                    stillInTransit.add(ship)
                }
            }

            if (st.aiTier != AiTier.NONE) {
                newBalance -= st.aiTier.dailySubscriptionCost
                dayExpenses += st.aiTier.dailySubscriptionCost
            }

            var nextLoan = st.loan
            if (st.loan.active && st.loan.daysRemaining > 0) {
                newBalance -= st.loan.dailyInstallment
                dayExpenses += st.loan.dailyInstallment
                val remDays = st.loan.daysRemaining - 1
                nextLoan = if (remDays <= 0) {
                    newNotifs.add("Pinjaman modal usaha Nayrex telah LUNAS!")
                    LoanAccount()
                } else {
                    st.loan.copy(
                        principalRemaining = (st.loan.principalRemaining - st.loan.dailyInstallment).coerceAtLeast(0),
                        daysRemaining = remDays
                    )
                }
            }

            if (nextDay % 7 == 0 && updatedEmployees.isNotEmpty()) {
                val payroll = updatedEmployees.sumOf { it.weeklySalary }
                if (newBalance >= payroll) {
                    newBalance -= payroll
                    dayExpenses += payroll
                    newTx.add(0, TransactionRecord("tx_pay_$nextDay", "GAJI-$nextDay", "staff", "Gaji Mingguan ${updatedEmployees.size} Pegawai", "Payroll", payroll, PaymentMethod.TRANSFER, nextDay, "08:00", "Hari $nextDay", "Lunas", true, true, newBalance))
                    newNotifs.add("Gaji mingguan ${updatedEmployees.size} karyawan dibayar: ${formatRupiah(payroll)}.")
                } else {
                    newNotifs.add("PERINGATAN: Saldo tidak cukup untuk gaji karyawan! Moral tim turun.")
                    for (i in updatedEmployees.indices) {
                        val emp = updatedEmployees[i]
                        updatedEmployees[i] = emp.copy(
                            morale = (emp.morale - 22).coerceAtLeast(10),
                            productivity = (emp.productivity - 15).coerceAtLeast(25)
                        )
                    }
                }
            }

            for (i in updatedCustomers.indices) {
                val c = updatedCustomers[i]
                if (c.dueDayOfMonth == nextDom && c.status != CustomerStatus.SUSPENDED) {
                    if (Random.nextFloat() < 0.65f) {
                        val txCode = "TRF-${nextDay}-${Random.nextInt(1000, 9999)}"
                        val pkgName = st.packages.firstOrNull { it.id == c.packageId }?.name ?: "Nayrex Fiber"
                        val autoVerify = st.aiTier.ordinal >= AiTier.ADVANCED.ordinal
                        if (autoVerify) {
                            newBalance += c.monthlyFee
                            dayRevenue += c.monthlyFee
                            updatedCustomers[i] = c.copy(status = CustomerStatus.ACTIVE, hasUnpaidBill = false, lastPaidDay = nextDay)
                            newTx.add(0, TransactionRecord("tx_${nextDay}_$i", txCode, c.id, c.name, pkgName, c.monthlyFee, PaymentMethod.TRANSFER, nextDay, "08:15", "Hari $nextDay", "Lunas (Auto AI)", true, false, newBalance))
                        } else {
                            updatedCustomers[i] = c.copy(status = CustomerStatus.DUE_SOON, hasUnpaidBill = true)
                            newTx.add(0, TransactionRecord("tx_${nextDay}_$i", txCode, c.id, c.name, pkgName, c.monthlyFee, PaymentMethod.TRANSFER, nextDay, "08:15", "Hari $nextDay", "Menunggu Verifikasi", false, false, newBalance))
                            newNotifs.add("Transfer masuk dari ${c.name} (${formatRupiah(c.monthlyFee)}) menunggu verifikasi.")
                        }
                    } else {
                        updatedCustomers[i] = c.copy(status = CustomerStatus.DUE_SOON, hasUnpaidBill = true)
                        if (st.aiTier.ordinal >= AiTier.BASIC.ordinal) {
                            newMessages.add(0, "AI Auto-Reminder terkirim ke ${c.name} untuk tagihan ${formatRupiah(c.monthlyFee)}.")
                        }
                    }
                } else if (c.hasUnpaidBill && nextDay - c.lastPaidDay > 4 && st.aiTier.ordinal >= AiTier.ADVANCED.ordinal && c.status != CustomerStatus.SUSPENDED) {
                    updatedCustomers[i] = c.copy(status = CustomerStatus.SUSPENDED)
                    newNotifs.add("AI Network Control menangguhkan layanan ${c.name} karena menunggak.")
                }
            }

            for (i in updatedBills.indices) {
                val b = updatedBills[i]
                if (!b.isPaid && nextDay > b.dueDay) {
                    updatedBills[i] = b.copy(lateFee = b.lateFee + 50_000L)
                }
            }
            if (nextDay % 5 == 0) {
                updatedBills.add(CompanyBill(nextId("bill_maint"), "Maintenance & Pajak Hari $nextDay", "Operasional", 450_000L + st.officeLevel.level * 150_000L, nextDay + 3))
            }

            val activeZone = st.unlockedZones.random()
            val pkg = st.packages.random()
            val candidateNames = listOf("Pak Hendra", "Ibu Lestari", "Toko Berkah", "Kafe Senja", "Mas Dimas", "Klinik Harapan", "Ibu Ayu", "Warnet Jaya")
            val newOrders = mutableListOf<JobOrder>()
            val orderCount = 1 + (st.reputation / 35)
            for (k in 0 until orderCount) {
                val isRepair = (k == 1 || Random.nextFloat() < 0.45f) && updatedCustomers.isNotEmpty()
                if (isRepair) {
                    val targetC = updatedCustomers.random()
                    val cond = listOf(
                        DeviceCondition.DIRTY,
                        DeviceCondition.BROKEN_CONNECTOR,
                        DeviceCondition.FAULTY_COMPONENT,
                        DeviceCondition.LOOSE_CABLE
                    ).random()
                    val seq = when (cond) {
                        DeviceCondition.DIRTY -> listOf(MinigameType.CUSTOMER_COMPLAINT, MinigameType.ROUTER_TROUBLESHOOTING, MinigameType.CLEANING_DUST, MinigameType.INTERNET_TESTING)
                        DeviceCondition.BROKEN_CONNECTOR -> listOf(MinigameType.CUSTOMER_COMPLAINT, MinigameType.CONNECTOR_CRIMP, MinigameType.CABLE_TEST, MinigameType.INTERNET_TESTING)
                        DeviceCondition.FAULTY_COMPONENT -> listOf(MinigameType.CUSTOMER_COMPLAINT, MinigameType.ROUTER_TROUBLESHOOTING, MinigameType.PCB_DIAGNOSTIC, MinigameType.MULTIMETER_QUIZ, MinigameType.COMPONENT_REPLACE, MinigameType.SOLDERING, MinigameType.INTERNET_TESTING)
                        else -> listOf(MinigameType.CUSTOMER_COMPLAINT, MinigameType.MULTIMETER_QUIZ, MinigameType.FIBER_MAINTENANCE, MinigameType.SIGNAL_CALIBRATION, MinigameType.INTERNET_TESTING)
                    }
                    newOrders.add(
                        JobOrder(
                            id = nextId("job_${nextDay}_$k"),
                            customerId = targetC.id,
                            customerName = targetC.name,
                            zone = targetC.zone,
                            houseIndex = targetC.houseIndex,
                            type = JobType.SERVICE_REPAIR,
                            packageId = targetC.packageId,
                            issueSummary = cond.repairNote,
                            minigameSequence = seq,
                            requiredRouters = 0,
                            requiredCables = 1,
                            requiredConnectors = 1,
                            rewardFee = 280_000L + st.officeLevel.level * 45_000L,
                            difficulty = st.officeLevel.level,
                            deadlineDay = nextDay + 2,
                            deviceCondition = cond,
                            locationType = zoneToLocation(targetC.zone)
                        )
                    )
                } else {
                    val cname = "${candidateNames.random()} #${Random.nextInt(10, 99)}"
                    newOrders.add(
                        JobOrder(
                            id = nextId("job_${nextDay}_$k"),
                            customerId = nextId("cust_${nextDay}_$k"),
                            customerName = cname,
                            zone = activeZone,
                            houseIndex = Random.nextInt(0, 3),
                            type = JobType.NEW_INSTALL,
                            packageId = pkg.id,
                            issueSummary = "Pemasangan baru ${pkg.name} di ${activeZone.displayName}.",
                            minigameSequence = listOf(MinigameType.ROUTER_ASSEMBLY, MinigameType.CONNECTOR_CRIMP, MinigameType.CABLE_CONNECTION, MinigameType.NETWORK_CONFIG, MinigameType.INTERNET_TESTING),
                            requiredRouters = 1,
                            requiredCables = 1,
                            requiredConnectors = 2,
                            rewardFee = pkg.installFee + pkg.monthlyPrice,
                            difficulty = activeZone.ordinal + 1,
                            deadlineDay = nextDay + 2,
                            customInstallFee = pkg.installFee,
                            customMonthlyFee = pkg.monthlyPrice,
                            deviceCondition = DeviceCondition.NORMAL,
                            locationType = zoneToLocation(activeZone)
                        )
                    )
                }
            }

            val nextWeather = WeatherType.entries.random()
            val updatedComps = st.competitors.map { comp ->
                val outageRoll = Random.nextFloat() < 0.14f
                comp.copy(
                    isOutage = outageRoll,
                    customers = (comp.customers + if (outageRoll) -2 else Random.nextInt(-1, 3)).coerceAtLeast(10)
                )
            }

            val keptJobs = st.jobs.filter { it.status != JobStatus.COMPLETED }.take(5) + newOrders
            val nextDailyTarget = 2 + (nextDay % 3)
            val dailyTitles = listOf(
                "Selesaikan $nextDailyTarget Tiket Pelanggan Hari Ini",
                "Capai $nextDailyTarget Layanan WiFi Stabil",
                "Layani $nextDailyTarget Pelanggan Nayrex"
            )

            val qNow = st.nanayQuest
            val isWeddingDueToday = qNow.weddingPrepStage == 2 && qNow.weddingDateDay > 0 && nextDay >= qNow.weddingDateDay && !qNow.isMarried
            val isAnniversaryNext = qNow.isMarried && qNow.marriedDay > 0 && (nextDay - qNow.marriedDay) > 0 && (nextDay - qNow.marriedDay) % 30 == 0
            if (isWeddingDueToday) {
                newNotifs.add(0, "Hari Pernikahan Derrex & Nanay tiba! Buka Kontak Rexme untuk memulai upacara.")
            }
            if (isAnniversaryNext) {
                newNotifs.add(0, "Hari Jadi Pernikahan Derrex & Nanay! Nanay akan berkunjung ke kantor hari ini.")
            }
            val updatedNanay = qNow.copy(
                isNanayInOffice = false,
                activeChapterTrigger = 0,
                assistAdminDoneToday = false,
                assistStockDoneToday = false,
                assistCustomerDoneToday = false,
                nextVisitScheduledDay = if (isAnniversaryNext) nextDay else qNow.nextVisitScheduledDay
            )

            val readyPickupToday = keptJobs.count { it.pickupMode == ServicePickupMode.DITINGGAL && it.readyForPickup && it.status != JobStatus.COMPLETED && it.pickupScheduledDay <= nextDay }
            if (readyPickupToday > 0) {
                newNotifs.add(0, "$readyPickupToday router servisan SIAP DIAMBIL pelanggan hari ini di Kasir!")
            }
            val nextPolicy = st.eventPolicy.copy(
                rainDeliveryActive = if (nextWeather.rainIntensity < 0.35f) false else st.eventPolicy.rainDeliveryActive
            )

            st.copy(
                day = nextDay,
                dayOfMonth = nextDom,
                month = nextMonth,
                year = nextYear,
                minuteOfDay = 8 * 60,
                balance = newBalance,
                openingBalanceToday = openingBal,
                fatigue = 5,
                overtimeActive = false,
                showEndOfDayReport = false,
                weather = nextWeather,
                inventory = nextInv,
                pendingShipments = stillInTransit,
                arrivingShipments = newlyArrived,
                customers = updatedCustomers,
                jobs = keptJobs,
                employees = updatedEmployees,
                bills = updatedBills,
                transactions = newTx.take(45),
                competitors = updatedComps,
                loan = nextLoan,
                todayRevenue = dayRevenue,
                todayExpenses = dayExpenses,
                todayJobsCompleted = 0,
                monthlyRevenue = if (nextDom == 1) dayRevenue else st.monthlyRevenue + dayRevenue,
                monthlyExpenses = if (nextDom == 1) dayExpenses else st.monthlyExpenses + dayExpenses,
                notifications = (newNotifs + "Hari ke-$nextDay dimulai! Cuaca: ${nextWeather.label}." + st.notifications).take(16),
                phoneMessages = newMessages.take(16),
                dailyChallengeTitle = dailyTitles[nextDay % dailyTitles.size],
                dailyChallengeProgress = 0,
                dailyChallengeTarget = nextDailyTarget,
                dailyChallengeClaimed = false,
                weeklyJobsCompleted = if (nextDay % 7 == 1) 0 else st.weeklyJobsCompleted,
                loyalCustomersCount = updatedCustomers.count { it.satisfaction >= 90 },
                nanayQuest = updatedNanay,
                eventPolicy = nextPolicy
            )
        }
        nanayVisitedDay = 0
        nanayWaitingCounterTriggered = false
        nanayDerrexWalkPending = false
        _npcAgents.update { npcs ->
            val kept = npcs.filterNot { it.isNanaySpecial }.toMutableList()
            if (_gameState.value.arrivingShipments.isNotEmpty() && kept.none { it.isCourier }) {
                val counter = _gameState.value.furniture.firstOrNull { it.type == FurnitureType.CASHIER_COUNTER }
                val radC = Math.toRadians((counter?.rotationDeg ?: 90).toDouble()).toFloat()
                val cx = (counter?.gridX ?: -1.35f) - sin(radC) * 0.92f
                val cz = (counter?.gridZ ?: 1.35f) - cos(radC) * 0.92f
                kept += NpcCustomerAgent(
                    id = nextId("courier"),
                    name = "Kurir Paket",
                    isFemale = false,
                    shirtIndex = 3,
                    hairIndex = 1,
                    state = NpcState.INTERACTING,
                    x = cx,
                    z = cz,
                    yaw = (counter?.rotationDeg ?: 90).toFloat(),
                    carryingRouter = true,
                    outfitStyle = NpcOutfitStyle.WORK_SHIRT,
                    ageGroup = NpcAgeGroup.ADULT,
                    queueSlot = 0,
                    patience = 100,
                    maxPatienceTicks = 9999,
                    bubbleText = "Permisi, paket stok tiba!",
                    bubbleTimerTicks = 60,
                    isCourier = true
                )
            }
            kept
        }
        autosaveNow(syncCloud = true)
    }

    fun hasWaitingCounterWork(): Boolean {
        val st = _gameState.value
        val hasNpc = _npcAgents.value.any {
            !it.isNanaySpecial && !it.angryLeaving &&
                (it.state == NpcState.INTERACTING || it.state == NpcState.WAITING || it.state == NpcState.TRANSACTION)
        }
        val hasPickup = st.jobs.any { it.readyForPickup && it.status != JobStatus.COMPLETED }
        val hasPendingTx = st.transactions.any { !it.isVerified && it.method == PaymentMethod.TRANSFER }
        val hasUnpaid = st.customers.any { it.hasUnpaidBill || it.status == CustomerStatus.DUE_SOON }
        return hasNpc || hasPickup || hasPendingTx || hasUnpaid || st.arrivingShipments.isNotEmpty()
    }

    fun receiveArrivingShipment(shipmentId: String) {
        val stNow = _gameState.value
        val ship = stNow.arrivingShipments.firstOrNull { it.id == shipmentId } ?: stNow.arrivingShipments.firstOrNull() ?: return
        _gameState.update { st ->
            val rem = st.arrivingShipments.filterNot { it.id == ship.id }
            st.copy(
                inventory = st.inventory.copy(
                    routers = st.inventory.routers + ship.routers,
                    fiberCables = st.inventory.fiberCables + ship.cables,
                    connectors = st.inventory.connectors + ship.connectors,
                    modems = st.inventory.modems + ship.modems
                ),
                arrivingShipments = rem,
                notifications = listOf("Paket ${ship.supplierName} diterima ke gudang!") + st.notifications.take(15)
            )
        }
        if (_gameState.value.arrivingShipments.isEmpty()) {
            _npcAgents.update { npcs ->
                npcs.map { if (it.isCourier) it.copy(state = NpcState.LEAVING, queueSlot = -1, bubbleText = "Terima kasih!", isCourier = true) else it }
            }
        }
        audioManager.playSfx(SoundEffect.MINIGAME_SUCCESS)
        postBanner("Paket diterima: +${ship.routers}R +${ship.cables}K +${ship.connectors}C +${ship.modems}M")
        _activeModal.value = if (_gameState.value.arrivingShipments.isNotEmpty()) ActiveModal.PACKAGE_ARRIVAL else ActiveModal.NONE
        autosaveNow(syncCloud = false)
    }

    fun deferArrivingShipment() {
        _activeModal.value = ActiveModal.NONE
        postBanner("Paket masih menunggu kurir di Konter Kasir.")
    }

    fun dismissCustomerRatingAndAdvance() {
        _lastCustomerRating.value = null
        val nextNpcWaiting = _npcAgents.value.any {
            !it.isNanaySpecial && !it.isCourier && !it.angryLeaving &&
                (it.state == NpcState.INTERACTING || it.state == NpcState.WAITING)
        }
        val nextPickupReady = _gameState.value.jobs.any { it.readyForPickup && it.status != JobStatus.COMPLETED }
        _activeModal.value = when {
            _gameState.value.arrivingShipments.isNotEmpty() -> ActiveModal.PACKAGE_ARRIVAL
            nextNpcWaiting || nextPickupReady -> ActiveModal.CASHIER
            else -> ActiveModal.NONE
        }
        if (_activeModal.value == ActiveModal.NONE) {
            _activePose.value = "idle"
            _cameraFocusMode.value = CameraFocusMode.DEFAULT
        }
    }

    // --- PC & BUSINESS ACTIONS ---
    fun toggleCustomerSuspension(customerId: String) {
        audioManager.playSfx(SoundEffect.ROUTER_BEEP)
        _gameState.update { st ->
            st.copy(
                customers = st.customers.map { c ->
                    if (c.id == customerId) {
                        val nextStatus = if (c.status == CustomerStatus.SUSPENDED) CustomerStatus.ACTIVE else CustomerStatus.SUSPENDED
                        c.copy(status = nextStatus)
                    } else c
                }
            )
        }
    }

    fun verifyTransferTransaction(txId: String) {
        audioManager.playSfx(SoundEffect.CASH_REGISTER)
        _gameState.update { st ->
            val tx = st.transactions.firstOrNull { it.id == txId } ?: return@update st
            if (tx.isVerified) return@update st
            val nextBal = st.balance + tx.amount
            st.copy(
                balance = nextBal,
                todayRevenue = st.todayRevenue + tx.amount,
                monthlyRevenue = st.monthlyRevenue + tx.amount,
                transactions = st.transactions.map {
                    if (it.id == txId) it.copy(isVerified = true, status = "Lunas (Terverifikasi)", runningBalance = nextBal) else it
                },
                customers = st.customers.map { c ->
                    if (c.id == tx.customerId) c.copy(status = CustomerStatus.ACTIVE, hasUnpaidBill = false, lastPaidDay = st.day) else c
                },
                notifications = listOf("Transfer ${tx.txCode} (${formatRupiah(tx.amount)}) diverifikasi!") + st.notifications.take(14)
            )
        }
        autosaveNow(syncCloud = false)
    }

    fun processOfflineCashierPayment(customerId: String, method: PaymentMethod) {
        if (_isProcessingPayment.value) return
        _isProcessingPayment.value = true
        try {
            var createdTx: TransactionRecord? = null
            var custName = "Pelanggan"
            var pkgLabel = "Nayrex Fiber"
            var paidAmount = 0L
            _gameState.update { st ->
                val cust = st.customers.firstOrNull { it.id == customerId } ?: return@update st
                if (!cust.hasUnpaidBill && cust.status != CustomerStatus.DUE_SOON) return@update st
                custName = cust.name
                pkgLabel = st.packages.firstOrNull { it.id == cust.packageId }?.name ?: "Nayrex Fiber"
                paidAmount = cust.monthlyFee
                val nextBal = st.balance + cust.monthlyFee
                val tx = TransactionRecord(
                    id = nextId("tx"),
                    txCode = "KSR-${st.day}-${Random.nextInt(1000, 9999)}",
                    customerId = cust.id,
                    customerName = cust.name,
                    packageName = pkgLabel,
                    amount = cust.monthlyFee,
                    method = method,
                    day = st.day,
                    timeLabel = st.timeFormatted,
                    dateLabel = st.dateFormatted,
                    status = "Lunas",
                    isVerified = true,
                    isExpense = false,
                    runningBalance = nextBal
                )
                createdTx = tx
                st.copy(
                    balance = nextBal,
                    todayRevenue = st.todayRevenue + cust.monthlyFee,
                    monthlyRevenue = st.monthlyRevenue + cust.monthlyFee,
                    reputation = (st.reputation + 1).coerceIn(0, 100),
                    companyXp = st.companyXp + 25,
                    customers = st.customers.map {
                        if (it.id == customerId) it.copy(status = CustomerStatus.ACTIVE, hasUnpaidBill = false, lastPaidDay = st.day) else it
                    },
                    transactions = listOf(tx) + st.transactions.take(44)
                )
            }
            if (createdTx != null) {
                audioManager.playSfx(SoundEffect.CASH_REGISTER)
                audioManager.playSfx(SoundEffect.PRINTER_RECEIPT)
                _selectedReceipt.value = createdTx
                _lastCustomerRating.value = CustomerRatingSummary(
                    customerName = custName,
                    ticketCode = createdTx.txCode,
                    serviceTitle = "Tagihan $pkgLabel",
                    comment = "Pembayaran lancar! Internet Nayrex memang mantap.",
                    stars = 5,
                    sentimentLabel = "Puas banget!",
                    payoutAmount = paidAmount,
                    reputationDelta = 1,
                    xpDelta = 25,
                    portraitSeed = custName.hashCode().and(0xFF)
                )
                _activeModal.value = ActiveModal.CUSTOMER_RATING
                autosaveNow(syncCloud = false)
            }
        } finally {
            _isProcessingPayment.value = false
        }
    }

    fun buyInventory(
        routers: Int,
        cables: Int,
        connectors: Int,
        modems: Int,
        supplierMultiplier: Double,
        supplierName: String = "PT FiberNusa",
        expressDelivery: Boolean = true
    ) {
        val st = _gameState.value
        val activePriceEvent = st.events.firstOrNull { st.day in it.startDay..it.endDay }
        val eventMult = 1.0 + ((activePriceEvent?.priceDeltaPct ?: 0) / 100.0)
        val rawCost = (routers * 320_000L + cables * 180_000L + connectors * 25_000L + modems * 280_000L)
        val expressFee = if (expressDelivery) 0L else 0L
        val totalCost = (rawCost * supplierMultiplier * eventMult).toLong() + expressFee
        if (totalCost <= 0L) return
        if (st.balance < totalCost) {
            postBanner("Saldo tidak mencukupi (${formatRupiah(totalCost)})")
            return
        }
        audioManager.playSfx(SoundEffect.CASH_REGISTER)
        _gameState.update { cur ->
            val nextBal = cur.balance - totalCost
            val tx = TransactionRecord(
                id = nextId("tx_stk"),
                txCode = "PO-${cur.day}-${Random.nextInt(100, 999)}",
                customerId = "supplier",
                customerName = "Beli Stok ($supplierName)",
                packageName = "${routers}R ${cables}K",
                amount = totalCost,
                method = PaymentMethod.TRANSFER,
                day = cur.day,
                timeLabel = cur.timeFormatted,
                dateLabel = cur.dateFormatted,
                status = "Lunas",
                isVerified = true,
                isExpense = true,
                runningBalance = nextBal
            )
            if (expressDelivery) {
                cur.copy(
                    balance = nextBal,
                    todayExpenses = cur.todayExpenses + totalCost,
                    monthlyExpenses = cur.monthlyExpenses + totalCost,
                    inventory = cur.inventory.copy(
                        routers = cur.inventory.routers + routers,
                        fiberCables = cur.inventory.fiberCables + cables,
                        connectors = cur.inventory.connectors + connectors,
                        modems = cur.inventory.modems + modems
                    ),
                    transactions = listOf(tx) + cur.transactions.take(44),
                    notifications = listOf("Stok tiba langsung (${formatRupiah(totalCost)}).") + cur.notifications.take(14)
                )
            } else {
                val shipment = StockShipment(
                    id = nextId("ship"),
                    supplierName = supplierName,
                    routers = routers,
                    cables = cables,
                    connectors = connectors,
                    modems = modems,
                    arrivalDay = cur.day + 1,
                    totalCost = totalCost
                )
                cur.copy(
                    balance = nextBal,
                    todayExpenses = cur.todayExpenses + totalCost,
                    monthlyExpenses = cur.monthlyExpenses + totalCost,
                    pendingShipments = cur.pendingShipments + shipment,
                    transactions = listOf(tx) + cur.transactions.take(44),
                    notifications = listOf("Pesanan stok reguler dikirim, tiba besok (Hari ke-${cur.day + 1}).") + cur.notifications.take(14)
                )
            }
        }
        autosaveNow(syncCloud = false)
    }

    fun hireEmployee(name: String, role: EmployeeRole) {
        val st = _gameState.value
        if (st.employees.size >= st.officeLevel.maxEmployees) {
            postBanner("Kapasitas kantor Lv.${st.officeLevel.level} penuh (${st.officeLevel.maxEmployees} staf). Upgrade kantor dulu!")
            return
        }
        val hireBonus = 500_000L
        if (st.balance < hireBonus) {
            postBanner("Butuh biaya rekrutmen Rp 500.000")
            return
        }
        audioManager.playSfx(SoundEffect.MINIGAME_SUCCESS)
        val idx = st.employees.size
        val deskX = if (idx % 2 == 0) 1.5f + (idx / 2) * 1.3f else -1.5f - (idx / 2) * 1.3f
        val deskZ = -0.8f + (idx % 3) * 1.1f
        val emp = Employee(
            id = nextId("emp"),
            name = name,
            role = role,
            weeklySalary = role.baseWeeklySalary,
            skill = Random.nextInt(70, 92),
            speed = Random.nextInt(70, 90),
            deskX = deskX.coerceIn(-st.officeLevel.halfWidth + 1f, st.officeLevel.halfWidth - 1f),
            deskZ = deskZ.coerceIn(-st.officeLevel.halfDepth + 1f, st.officeLevel.halfDepth - 1f)
        )
        _gameState.update { cur ->
            val nextBal = cur.balance - hireBonus
            val tx = TransactionRecord(nextId("tx_hr"), "HR-${cur.day}", emp.id, "Rekrut $name (${role.title})", "SDM", hireBonus, PaymentMethod.TRANSFER, cur.day, cur.timeFormatted, cur.dateFormatted, "Lunas", true, true, nextBal)
            cur.copy(
                balance = nextBal,
                todayExpenses = cur.todayExpenses + hireBonus,
                employees = cur.employees + emp,
                transactions = listOf(tx) + cur.transactions.take(44),
                notifications = listOf("$name bergabung sebagai ${role.title}!") + cur.notifications.take(14)
            )
        }
        autosaveNow(syncCloud = false)
    }

    fun assignJobToEmployee(jobId: String, employeeId: String) {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        _gameState.update { st ->
            val job = st.jobs.firstOrNull { it.id == jobId && it.status != JobStatus.COMPLETED } ?: return@update st
            val emp = st.employees.firstOrNull { it.id == employeeId } ?: return@update st
            if (job.assignedEmployeeId == employeeId) return@update st
            if (emp.assignedJobId != null && emp.assignedJobId != jobId) {
                postBanner("${emp.name} sedang mengerjakan tugas lain.")
                return@update st
            }
            val prevWorkerId = job.assignedEmployeeId?.takeIf { it != "player" && it != employeeId }
            val resetProg = prevWorkerId != null
            val updatedEmps = st.employees.map { e ->
                when (e.id) {
                    employeeId -> e.copy(assignedJobId = jobId)
                    prevWorkerId -> e.copy(assignedJobId = null)
                    else -> e
                }
            }
            val updatedJobs = st.jobs.map { j ->
                if (j.id == jobId) {
                    j.copy(
                        assignedEmployeeId = employeeId,
                        status = JobStatus.IN_PROGRESS,
                        progress = if (resetProg) 0f else j.progress
                    )
                } else j
            }
            st.copy(
                jobs = updatedJobs,
                employees = updatedEmps,
                notifications = listOf("${emp.name} ditugaskan menangani ${job.customerName}!") + st.notifications.take(14)
            )
        }
        autosaveNow(syncCloud = false)
    }

    fun assignJobAuto(jobId: String) {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        _gameState.update { st ->
            val job = st.jobs.firstOrNull { it.id == jobId && it.status != JobStatus.COMPLETED } ?: return@update st
            if (job.assignedEmployeeId == null) return@update st
            val prevWorkerId = job.assignedEmployeeId.takeIf { it != "player" }
            st.copy(
                jobs = st.jobs.map {
                    if (it.id == jobId) it.copy(assignedEmployeeId = null, status = JobStatus.PENDING, progress = if (prevWorkerId != null) 0f else it.progress)
                    else it
                },
                employees = st.employees.map {
                    if (it.id == prevWorkerId) it.copy(assignedJobId = null) else it
                },
                notifications = listOf("Tugas ${job.customerName} diset ke Otomatis.") + st.notifications.take(14)
            )
        }
        autosaveNow(syncCloud = false)
    }

    fun assignJobToPlayer(jobId: String) {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        _gameState.update { st ->
            val job = st.jobs.firstOrNull { it.id == jobId && it.status != JobStatus.COMPLETED } ?: return@update st
            val prevWorkerId = job.assignedEmployeeId?.takeIf { it != "player" }
            st.copy(
                jobs = st.jobs.map {
                    if (it.id == jobId) it.copy(assignedEmployeeId = "player", status = JobStatus.IN_PROGRESS, progress = if (prevWorkerId != null) 0f else it.progress)
                    else it
                },
                employees = st.employees.map {
                    if (it.id == prevWorkerId) it.copy(assignedJobId = null) else it
                },
                notifications = listOf("Tugas ${job.customerName} diambil alih oleh kamu.") + st.notifications.take(14)
            )
        }
        autosaveNow(syncCloud = false)
    }

    fun buyOfficeUpgrade() {
        val st = _gameState.value
        val nextLv = OfficeLevel.entries.firstOrNull { it.level == st.officeLevel.level + 1 }
        if (nextLv == null) {
            postBanner("Kantor sudah mencapai level maksimal (Perusahaan ISP Besar)!")
            return
        }
        if (st.balance < nextLv.upgradeCost) {
            postBanner("Butuh ${formatRupiah(nextLv.upgradeCost)} untuk upgrade ke ${nextLv.title}")
            return
        }
        audioManager.playSfx(SoundEffect.MINIGAME_SUCCESS)
        _gameState.update { cur ->
            val nextBal = cur.balance - nextLv.upgradeCost
            val tx = TransactionRecord(nextId("tx_up"), "UPG-LV${nextLv.level}", "office", "Upgrade ${nextLv.title}", "Ekspansi", nextLv.upgradeCost, PaymentMethod.TRANSFER, cur.day, cur.timeFormatted, cur.dateFormatted, "Lunas", true, true, nextBal)
            cur.copy(
                balance = nextBal,
                companyXp = cur.companyXp + 200,
                todayExpenses = cur.todayExpenses + nextLv.upgradeCost,
                officeLevel = nextLv,
                transactions = listOf(tx) + cur.transactions.take(44),
                notifications = listOf("Kantor diupgrade ke ${nextLv.title}!") + cur.notifications.take(14)
            )
        }
        autosaveNow(syncCloud = true)
    }

    fun cycleWallTheme() {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        _gameState.update { it.copy(wallAccentIndex = (it.wallAccentIndex + 1) % 3) }
    }

    fun upgradePcTier() {
        val st = _gameState.value
        if (st.pcTier >= 3) {
            postBanner("Komputer Nayrex OS sudah di Tier Maksimal (Lv.3 Ultrawide Pro)!")
            return
        }
        val nextTier = st.pcTier + 1
        val cost = if (nextTier == 2) 4_200_000L else 8_500_000L
        if (st.balance < cost) {
            postBanner("Butuh ${formatRupiah(cost)} untuk upgrade Komputer Tier $nextTier")
            return
        }
        audioManager.playSfx(SoundEffect.MINIGAME_SUCCESS)
        _gameState.update { cur ->
            val nextBal = cur.balance - cost
            val tx = TransactionRecord(nextId("tx_pc"), "PC-T$nextTier", "pc", "Upgrade Komputer Nayrex OS Lv.$nextTier", "Perangkat", cost, PaymentMethod.TRANSFER, cur.day, cur.timeFormatted, cur.dateFormatted, "Lunas", true, true, nextBal)
            cur.copy(
                balance = nextBal,
                pcTier = nextTier,
                companyXp = cur.companyXp + 90,
                todayExpenses = cur.todayExpenses + cost,
                transactions = listOf(tx) + cur.transactions.take(44),
                notifications = listOf("Komputer Kantor diupgrade ke Tier $nextTier (tampilan 3D diperbarui)!") + cur.notifications.take(14)
            )
        }
        autosaveNow(syncCloud = false)
    }

    private fun furnitureFootprint(f: PlacedFurniture): Pair<Float, Float> {
        val rotated = ((f.rotationDeg % 180) + 180) % 180 == 90
        return if (rotated) f.type.depth to f.type.width else f.type.width to f.type.depth
    }

    private fun furnitureBoundsOverlap(a: PlacedFurniture, b: PlacedFurniture): Boolean {
        val (aw, ad) = furnitureFootprint(a)
        val (bw, bd) = furnitureFootprint(b)
        val gap = 0.08f
        val overlapX = kotlin.math.abs(a.gridX - b.gridX) < (aw + bw) * 0.5f + gap
        val overlapZ = kotlin.math.abs(a.gridZ - b.gridZ) < (ad + bd) * 0.5f + gap
        return overlapX && overlapZ
    }

    private fun findFreeSpotForFurniture(type: FurnitureType, st: GameState): Pair<Float, Float>? {
        val hw = st.officeLevel.halfWidth - type.width * 0.5f - 0.35f
        val hd = st.officeLevel.halfDepth - type.depth * 0.5f - 0.35f
        // Wall-mounted decor items hug the back/north wall cleanly without blocking floor walkways
        if (type.category == FurnitureCategory.WALL_DECOR || type.category == FurnitureCategory.LIGHTING) {
            var x = -hw + 0.6f
            while (x <= hw - 0.6f) {
                val cand = PlacedFurniture("cand", type, x, -st.officeLevel.halfDepth + 0.25f, 0)
                if (st.furniture.none { it.type.category == type.category && furnitureBoundsOverlap(cand, it) }) {
                    return x to (-st.officeLevel.halfDepth + 0.25f)
                }
                x += 0.9f
            }
        }
        var z = -hd + 0.5f
        while (z <= hd - 0.3f) {
            var x = -hw + 0.4f
            while (x <= hw - 0.4f) {
                val cand = PlacedFurniture("cand", type, x, z, 0)
                val hitsWallDecorOnly = { f: PlacedFurniture ->
                    f.type.category == FurnitureCategory.WALL_DECOR || f.type.category == FurnitureCategory.LIGHTING || f.type == FurnitureType.WORKSHOP_RUG
                }
                val overlaps = st.furniture.any { existing ->
                    if (type == FurnitureType.WORKSHOP_RUG || hitsWallDecorOnly(existing)) false
                    else furnitureBoundsOverlap(cand, existing)
                }
                if (!overlaps) return x to z
                x += 0.85f
            }
            z += 0.85f
        }
        return null
    }

    fun buyFurniture(type: FurnitureType) {
        val st = _gameState.value
        if (st.officeLevel.level < type.minOfficeLevel) {
            postBanner("Perlu Kantor Level ${type.minOfficeLevel} untuk membeli ${type.displayName}.")
            return
        }
        if (st.balance < type.cost) {
            postBanner("Saldo tidak cukup (${formatRupiah(type.cost)})")
            return
        }
        val freeSpot = findFreeSpotForFurniture(type, st)
        if (freeSpot == null) {
            postBanner("Ruangan kantor penuh! Upgrade level kantor atau atur ulang perabot.")
            return
        }
        audioManager.playSfx(SoundEffect.CASH_REGISTER)
        val placed = PlacedFurniture(
            id = nextId("furn"),
            type = type,
            gridX = freeSpot.first,
            gridZ = freeSpot.second,
            rotationDeg = 0
        )
        _gameState.update { cur ->
            val nextBal = cur.balance - type.cost
            val tx = TransactionRecord(nextId("tx_fr"), "FURN-${cur.day}", "decor", "Beli ${type.displayName}", "Perabot", type.cost, PaymentMethod.CASH, cur.day, cur.timeFormatted, cur.dateFormatted, "Lunas", true, true, nextBal)
            cur.copy(
                balance = nextBal,
                companyXp = cur.companyXp + 40,
                todayExpenses = cur.todayExpenses + type.cost,
                furniture = cur.furniture + placed,
                transactions = listOf(tx) + cur.transactions.take(44),
                notifications = listOf("${type.displayName} langsung muncul di kantor 2.5D!") + cur.notifications.take(14)
            )
        }
        _selectedFurnitureId.value = placed.id
        autosaveNow(syncCloud = false)
    }

    fun moveOrRotateFurniture(id: String, dx: Float, dz: Float, rotateDelta: Int) {
        val cur = _gameState.value
        val target = cur.furniture.firstOrNull { it.id == id } ?: return
        val nextRot = ((target.rotationDeg + rotateDelta) % 360 + 360) % 360
        val temp = target.copy(rotationDeg = nextRot)
        val (ew, ed) = furnitureFootprint(temp)
        val maxX = (cur.officeLevel.halfWidth - ew * 0.5f - 0.15f).coerceAtLeast(0.5f)
        val maxZ = (cur.officeLevel.halfDepth - ed * 0.5f - 0.15f).coerceAtLeast(0.5f)
        val candidate = temp.copy(
            gridX = (target.gridX + dx).coerceIn(-maxX, maxX),
            gridZ = (target.gridZ + dz).coerceIn(-maxZ, maxZ)
        )
        val isDecorLayer = target.type.category == FurnitureCategory.WALL_DECOR || target.type.category == FurnitureCategory.LIGHTING || target.type == FurnitureType.WORKSHOP_RUG
        val collides = !isDecorLayer && cur.furniture.any { other ->
            other.id != id &&
                other.type.category != FurnitureCategory.WALL_DECOR &&
                other.type.category != FurnitureCategory.LIGHTING &&
                other.type != FurnitureType.WORKSHOP_RUG &&
                furnitureBoundsOverlap(candidate, other)
        }
        if (collides) {
            postBanner("Posisi menabrak perabot lain!")
            return
        }
        _gameState.update { st ->
            st.copy(furniture = st.furniture.map { if (it.id == id) candidate else it })
        }
    }

    fun unlockZone(zone: ServiceZone) {
        val st = _gameState.value
        if (zone in st.unlockedZones) return
        if (st.balance < zone.unlockCost) {
            postBanner("Butuh ${formatRupiah(zone.unlockCost)} untuk membuka area ${zone.displayName}")
            return
        }
        audioManager.playSfx(SoundEffect.MINIGAME_SUCCESS)
        _gameState.update { cur ->
            val nextBal = cur.balance - zone.unlockCost
            val tx = TransactionRecord(nextId("tx_zn"), "AREA-${cur.day}", "zone", "Buka Area ${zone.displayName}", "Ekspansi", zone.unlockCost, PaymentMethod.TRANSFER, cur.day, cur.timeFormatted, cur.dateFormatted, "Lunas", true, true, nextBal)
            cur.copy(
                balance = nextBal,
                companyXp = cur.companyXp + 150,
                todayExpenses = cur.todayExpenses + zone.unlockCost,
                unlockedZones = cur.unlockedZones + zone,
                transactions = listOf(tx) + cur.transactions.take(44),
                notifications = listOf("Area layanan baru dibuka: ${zone.displayName}!") + cur.notifications.take(14)
            )
        }
        autosaveNow(syncCloud = true)
    }

    fun expandBandwidth(addMbps: Int = 250, cost: Long = 6_000_000L) {
        val st = _gameState.value
        if (st.balance < cost) {
            postBanner("Butuh ${formatRupiah(cost)} untuk menambah kapasitas bandwidth.")
            return
        }
        audioManager.playSfx(SoundEffect.MINIGAME_SUCCESS)
        _gameState.update { cur ->
            cur.copy(
                balance = cur.balance - cost,
                todayExpenses = cur.todayExpenses + cost,
                bandwidthCapacityMbps = cur.bandwidthCapacityMbps + addMbps,
                notifications = listOf("Kapasitas OLT bertambah +$addMbps Mbps!") + cur.notifications.take(14)
            )
        }
    }

    fun buyVehicle(vehicle: VehicleType) {
        val st = _gameState.value
        if (st.ownedVehicle.ordinal >= vehicle.ordinal) return
        if (st.balance < vehicle.cost) {
            postBanner("Butuh ${formatRupiah(vehicle.cost)} untuk membeli ${vehicle.displayName}")
            return
        }
        audioManager.playSfx(SoundEffect.CASH_REGISTER)
        _gameState.update { cur ->
            val maxR = vehicle.baseRouterCapacity + cur.vehicleLogistics.cargoUpgradeLevel - 1
            val maxC = vehicle.baseCableCapacity + (cur.vehicleLogistics.cargoUpgradeLevel - 1) * 2
            val loadR = minOf(maxR, cur.inventory.routers)
            val loadC = minOf(maxC, cur.inventory.fiberCables)
            cur.copy(
                balance = cur.balance - vehicle.cost,
                todayExpenses = cur.todayExpenses + vehicle.cost,
                ownedVehicle = vehicle,
                inventory = cur.inventory.copy(
                    routers = (cur.inventory.routers - loadR).coerceAtLeast(0),
                    fiberCables = (cur.inventory.fiberCables - loadC).coerceAtLeast(0)
                ),
                vehicleLogistics = cur.vehicleLogistics.copy(
                    fuelPercent = 100f,
                    loadedRouters = cur.vehicleLogistics.loadedRouters + loadR,
                    loadedCables = cur.vehicleLogistics.loadedCables + loadC
                ),
                notifications = listOf("Kendaraan operasional baru: ${vehicle.displayName} siap beroperasi!") + cur.notifications.take(14)
            )
        }
        autosaveNow(syncCloud = false)
    }

    fun upgradeVehicleSubsystem(subsystem: String) {
        val st = _gameState.value
        if (st.ownedVehicle == VehicleType.FOOT) {
            postBanner("Beli Motor atau Mobil Van Teknisi terlebih dahulu!")
            return
        }
        val vl = st.vehicleLogistics
        val (curLv, label) = when (subsystem) {
            "engine" -> vl.engineUpgradeLevel to "Mesin & Akselerasi"
            "cargo" -> vl.cargoUpgradeLevel to "Bagasi Perangkat"
            else -> vl.fuelTankLevel to "Tangki & Efisiensi BBM"
        }
        if (curLv >= 4) {
            postBanner("Upgrade $label sudah di level maksimal (Lv.4)!")
            return
        }
        val cost = 1_800_000L + curLv * 1_200_000L
        if (st.balance < cost) {
            postBanner("Butuh ${formatRupiah(cost)} untuk upgrade $label Lv.${curLv + 1}")
            return
        }
        audioManager.playSfx(SoundEffect.MINIGAME_SUCCESS)
        _gameState.update { cur ->
            val nextBal = cur.balance - cost
            val nextVl = when (subsystem) {
                "engine" -> cur.vehicleLogistics.copy(engineUpgradeLevel = curLv + 1)
                "cargo" -> cur.vehicleLogistics.copy(cargoUpgradeLevel = curLv + 1)
                else -> cur.vehicleLogistics.copy(fuelTankLevel = curLv + 1, fuelPercent = 100f)
            }
            val tx = TransactionRecord(
                id = nextId("tx_veh"),
                txCode = "VEH-${cur.day}-${Random.nextInt(100, 999)}",
                customerId = "fleet",
                customerName = "Upgrade ${cur.ownedVehicle.displayName}",
                packageName = "$label Lv.${curLv + 1}",
                amount = cost,
                method = PaymentMethod.TRANSFER,
                day = cur.day,
                timeLabel = cur.timeFormatted,
                dateLabel = cur.dateFormatted,
                status = "Lunas",
                isVerified = true,
                isExpense = true,
                runningBalance = nextBal
            )
            cur.copy(
                balance = nextBal,
                todayExpenses = cur.todayExpenses + cost,
                vehicleLogistics = nextVl,
                transactions = listOf(tx) + cur.transactions.take(44),
                notifications = listOf("$label ${cur.ownedVehicle.displayName} naik ke Lv.${curLv + 1}!") + cur.notifications.take(14)
            )
        }
        autosaveNow(syncCloud = false)
    }

    fun refuelVehicle() {
        val st = _gameState.value
        if (st.ownedVehicle == VehicleType.FOOT) return
        val deficit = (100f - st.vehicleLogistics.fuelPercent).coerceAtLeast(0f)
        if (deficit < 2f) {
            postBanner("Tangki BBM ${st.ownedVehicle.displayName} sudah penuh!")
            return
        }
        val liters = st.ownedVehicle.baseFuelTankLiters + (st.vehicleLogistics.fuelTankLevel - 1) * 6
        val cost = ((deficit / 100f) * liters * 11_000L).toLong().coerceAtLeast(15_000L)
        if (st.balance < cost) {
            postBanner("Saldo kurang untuk isi BBM (${formatRupiah(cost)})")
            return
        }
        audioManager.playSfx(SoundEffect.CASH_REGISTER)
        _gameState.update { cur ->
            val nextBal = cur.balance - cost
            val tx = TransactionRecord(
                id = nextId("tx_bbm"),
                txCode = "BBM-${cur.day}-${Random.nextInt(100, 999)}",
                customerId = "fleet",
                customerName = "Isi BBM ${cur.ownedVehicle.displayName}",
                packageName = "Pertamax Armada",
                amount = cost,
                method = PaymentMethod.CASH,
                day = cur.day,
                timeLabel = cur.timeFormatted,
                dateLabel = cur.dateFormatted,
                status = "Lunas",
                isVerified = true,
                isExpense = true,
                runningBalance = nextBal
            )
            cur.copy(
                balance = nextBal,
                todayExpenses = cur.todayExpenses + cost,
                vehicleLogistics = cur.vehicleLogistics.copy(fuelPercent = 100f),
                transactions = listOf(tx) + cur.transactions.take(44),
                notifications = listOf("BBM ${cur.ownedVehicle.displayName} diisi penuh (${formatRupiah(cost)}).") + cur.notifications.take(14)
            )
        }
        autosaveNow(syncCloud = false)
    }

    fun loadVehicleCargo(routersDelta: Int, cablesDelta: Int) {
        val st = _gameState.value
        if (st.ownedVehicle == VehicleType.FOOT) return
        _gameState.update { cur ->
            var invR = cur.inventory.routers
            var invC = cur.inventory.fiberCables
            var vehR = cur.vehicleLogistics.loadedRouters
            var vehC = cur.vehicleLogistics.loadedCables

            if (routersDelta > 0) {
                val add = minOf(routersDelta, invR, (cur.maxVehicleRouterCapacity - vehR).coerceAtLeast(0))
                invR -= add; vehR += add
            } else if (routersDelta < 0) {
                val rem = minOf(-routersDelta, vehR)
                vehR -= rem; invR += rem
            }
            if (cablesDelta > 0) {
                val add = minOf(cablesDelta, invC, (cur.maxVehicleCableCapacity - vehC).coerceAtLeast(0))
                invC -= add; vehC += add
            } else if (cablesDelta < 0) {
                val rem = minOf(-cablesDelta, vehC)
                vehC -= rem; invC += rem
            }
            cur.copy(
                inventory = cur.inventory.copy(routers = invR, fiberCables = invC),
                vehicleLogistics = cur.vehicleLogistics.copy(loadedRouters = vehR, loadedCables = vehC)
            )
        }
    }

    fun syncMaxVehicleCargo() {
        val st = _gameState.value
        loadVehicleCargo(
            routersDelta = (st.maxVehicleRouterCapacity - st.vehicleLogistics.loadedRouters).coerceAtLeast(0),
            cablesDelta = (st.maxVehicleCableCapacity - st.vehicleLogistics.loadedCables).coerceAtLeast(0)
        )
        audioManager.playSfx(SoundEffect.COMPONENT_SNAP)
        postBanner("Kargo ${st.ownedVehicle.displayName} dimuat sesuai kapasitas!")
    }

    fun openBranchOffice() {
        val cost = 40_000_000L
        val st = _gameState.value
        if (st.balance < cost) {
            postBanner("Butuh ${formatRupiah(cost)} untuk membuka kantor cabang baru.")
            return
        }
        audioManager.playSfx(SoundEffect.MINIGAME_SUCCESS)
        _gameState.update { cur ->
            cur.copy(
                balance = cur.balance - cost,
                todayExpenses = cur.todayExpenses + cost,
                branchCount = cur.branchCount + 1,
                reputation = (cur.reputation + 8).coerceIn(0, 100),
                notifications = listOf("Kantor Cabang #${cur.branchCount + 1} Nayrex Network dibuka!") + cur.notifications.take(14)
            )
        }
    }

    fun subscribeAiTier(tier: AiTier) {
        val st = _gameState.value
        if (st.balance < tier.unlockCost) {
            postBanner("Butuh ${formatRupiah(tier.unlockCost)} untuk aktivasi ${tier.displayName}")
            return
        }
        audioManager.playSfx(SoundEffect.MINIGAME_SUCCESS)
        _gameState.update { cur ->
            cur.copy(
                balance = cur.balance - tier.unlockCost,
                todayExpenses = cur.todayExpenses + tier.unlockCost,
                aiTier = tier,
                notifications = listOf("${tier.displayName} aktif! Biaya harian ${formatRupiah(tier.dailySubscriptionCost)}.") + cur.notifications.take(14)
            )
        }
    }

    fun payCompanyBill(billId: String) {
        val st = _gameState.value
        val bill = st.bills.firstOrNull { it.id == billId && !it.isPaid } ?: return
        val total = bill.amount + bill.lateFee
        if (st.balance < total) {
            postBanner("Saldo kurang untuk membayar ${bill.title} (${formatRupiah(total)})")
            return
        }
        audioManager.playSfx(SoundEffect.CASH_REGISTER)
        _gameState.update { cur ->
            val nextBal = cur.balance - total
            val tx = TransactionRecord(nextId("tx_bl"), "BILL-${cur.day}", "internal", bill.title, bill.category, total, PaymentMethod.TRANSFER, cur.day, cur.timeFormatted, cur.dateFormatted, "Lunas", true, true, nextBal)
            cur.copy(
                balance = nextBal,
                todayExpenses = cur.todayExpenses + total,
                monthlyExpenses = cur.monthlyExpenses + total,
                bills = cur.bills.map { if (it.id == billId) it.copy(isPaid = true) else it },
                transactions = listOf(tx) + cur.transactions.take(44)
            )
        }
    }

    fun takeBusinessLoan(amount: Long = 15_000_000L) {
        val st = _gameState.value
        if (st.loan.active) {
            postBanner("Masih ada pinjaman modal yang berjalan.")
            return
        }
        audioManager.playSfx(SoundEffect.CASH_REGISTER)
        val totalRepay = (amount * 1.15).toLong()
        _gameState.update { cur ->
            cur.copy(
                balance = cur.balance + amount,
                loan = LoanAccount(
                    active = true,
                    principalRemaining = totalRepay,
                    dailyInstallment = totalRepay / 10,
                    daysRemaining = 10
                ),
                notifications = listOf("Pinjaman modal ${formatRupiah(amount)} cair! Cicilan 10 hari.") + cur.notifications.take(14)
            )
        }
    }

    fun launchMarketingPromo(pkgId: String, discountPct: Int) {
        val cost = 1_500_000L
        val st = _gameState.value
        if (st.balance < cost) {
            postBanner("Butuh biaya kampanye Rp 1.500.000")
            return
        }
        audioManager.playSfx(SoundEffect.NOTIFICATION)
        _gameState.update { cur ->
            val nextBal = cur.balance - cost
            val tx = TransactionRecord(nextId("tx_mkt"), "MKT-${cur.day}", "promo", "Kampanye Promo Paket", "Marketing", cost, PaymentMethod.TRANSFER, cur.day, cur.timeFormatted, cur.dateFormatted, "Lunas", true, true, nextBal)
            cur.copy(
                balance = nextBal,
                todayExpenses = cur.todayExpenses + cost,
                reputation = (cur.reputation + 4).coerceIn(0, 100),
                packages = cur.packages.map {
                    if (it.id == pkgId) it.copy(promoDiscountPct = discountPct, isAdvertised = true) else it
                },
                transactions = listOf(tx) + cur.transactions.take(44),
                notifications = listOf("Promosi paket diluncurkan! Reputasi & peluang pelanggan baru naik.") + cur.notifications.take(14)
            )
        }
    }

    fun resolveComplaint(complaintId: String) {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        _gameState.update { cur ->
            cur.copy(
                reputation = (cur.reputation + 2).coerceIn(0, 100),
                complaints = cur.complaints.map { if (it.id == complaintId) it.copy(isResolved = true) else it }
            )
        }
    }

    fun askNayrexAi(question: String) {
        if (question.isBlank()) return
        _aiLoading.value = true
        _aiError.value = null
        _aiResponseText.value = ""
        viewModelScope.launch {
            val res = aiService.askAdvisor(question, _gameState.value) { partial ->
                _aiResponseText.value = partial
            }
            _aiLoading.value = false
            res.onSuccess { final ->
                _aiResponseText.value = final
            }.onFailure { err ->
                _aiError.value = err.localizedMessage ?: "Gagal menghubungi Nayrex AI"
            }
        }
    }

    // --- UI, CAMERA, DIALOGUE & SETTINGS ---
    fun openModal(modal: ActiveModal) {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        CrashGuard.recordBreadcrumb("buka ${modal.name}")
        if (modal == ActiveModal.SMARTPHONE) onTutorialObjectTapped("REXME")
        if (modal == ActiveModal.COMPUTER_OS) onTutorialObjectTapped("PC")
        if (modal == ActiveModal.CASHIER) {
            onTutorialObjectTapped("CASHIER")
            _cameraFocusMode.value = CameraFocusMode.CASHIER
        }
        if (modal == ActiveModal.UPGRADE_BOARD) onTutorialObjectTapped("UPGRADE")
        _activePose.value = when (modal) {
            ActiveModal.COMPUTER_OS -> "typing"
            ActiveModal.SMARTPHONE, ActiveModal.INCOMING_CALL -> "phone"
            ActiveModal.CASHIER -> "cashier"
            else -> "idle"
        }
        _activeModal.value = modal
    }

    fun closeModal() {
        CrashGuard.recordBreadcrumb("tutup ${_activeModal.value.name}")
        _activePose.value = "idle"
        _cameraFocusMode.value = CameraFocusMode.DEFAULT
        _activeModal.value = ActiveModal.NONE
    }

    fun selectFurnitureForEdit(id: String?) {
        _selectedFurnitureId.value = id
    }

    private fun persistCameraPrefs() {
        _gameState.update { st ->
            st.copy(
                cameraZoomPref = _cameraZoom.value,
                cameraYawPref = _cameraYaw.value,
                cameraPanXPref = _cameraPanX.value,
                cameraPanZPref = _cameraPanZ.value
            )
        }
    }

    fun rotateCamera() {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        _cameraYaw.update { (it + 90f) % 360f }
        persistCameraPrefs()
    }

    fun panCamera(screenDx: Float, screenDy: Float) {
        val hw = _gameState.value.officeLevel.halfWidth
        val hd = _gameState.value.officeLevel.halfDepth
        val maxPanX = (hw * 0.72f).coerceAtLeast(2.2f)
        val maxPanZ = (hd * 0.72f).coerceAtLeast(2.0f)
        val yawRad = Math.toRadians((45f + _cameraYaw.value).toDouble()).toFloat()
        val scale = 0.0085f / _cameraZoom.value.coerceIn(0.55f, 1.85f)
        val rightX = cos(yawRad)
        val rightZ = -sin(yawRad)
        val fwdX = -sin(yawRad)
        val fwdZ = -cos(yawRad)
        val worldDx = (-screenDx * rightX + screenDy * fwdX) * scale
        val worldDz = (-screenDx * rightZ + screenDy * fwdZ) * scale
        _cameraPanX.update { (it + worldDx).coerceIn(-maxPanX, maxPanX) }
        _cameraPanZ.update { (it + worldDz).coerceIn(-maxPanZ, maxPanZ) }
        persistCameraPrefs()
    }

    fun zoomCameraBy(factor: Float) {
        _cameraZoom.update { (it * factor).coerceIn(0.55f, 1.85f) }
        persistCameraPrefs()
    }

    fun zoomCameraStep(delta: Float) {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        _cameraZoom.update { (it + delta).coerceIn(0.55f, 1.85f) }
        persistCameraPrefs()
    }

    fun resetCameraView() {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        _cameraZoom.value = 1.0f
        _cameraYaw.value = 0f
        _cameraPanX.value = 0f
        _cameraPanZ.value = 0f
        persistCameraPrefs()
    }

    fun cycleZoom() {
        _cameraZoom.update { z ->
            when {
                z < 0.85f -> 1.0f
                z < 1.25f -> 1.42f
                else -> 0.72f
            }
        }
        persistCameraPrefs()
    }

    fun toggleShopOpen() {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        val nextOpen = !_gameState.value.isShopOpen
        _gameState.update { st ->
            st.copy(
                isShopOpen = nextOpen,
                notifications = listOf(
                    if (nextOpen) "Toko BUKA: mulai menerima pelanggan."
                    else "Toko TUTUP: tidak menerima pelanggan baru."
                ) + st.notifications.take(15)
            )
        }
        postBanner(if (nextOpen) "Toko BUKA" else "Toko TUTUP")
    }

    // --- BARGAINING & DITUNGGU / DITINGGAL SERVICE PICKUP ---
    fun startServiceNegotiationForCounterNpc(npcId: String? = null) {
        val target = _npcAgents.value.firstOrNull {
            !it.isNanaySpecial && !it.angryLeaving &&
                (if (npcId != null) it.id == npcId else (it.state == NpcState.INTERACTING || it.queueSlot == 0))
        } ?: run {
            postBanner("Tidak ada pelanggan servis di konter kasir.")
            return
        }
        val base = target.amountDue.coerceAtLeast(180_000L)
        val firstOffer = ((base * 0.82f).toLong() / 5_000L) * 5_000L
        _serviceNegotiation.value = ServiceNegotiationState(
            npcId = target.id,
            jobId = nextId("job_walkin"),
            customerName = target.name,
            deviceSummary = if (target.intentRepair) "Servis Router WiFi • Cek PCB & Kabel" else "Upgrade & Tuning WiFi",
            basePrice = base,
            customerOffer = firstOffer.coerceAtLeast(100_000L),
            playerCounterPrice = base,
            patience = target.patience.coerceIn(35, 100),
            rounds = 0,
            chosenPickupMode = ServicePickupMode.DITUNGGU,
            pickupDaysAhead = 1,
            includeWarranty = false,
            customerMessage = "Mas Derrex, biaya servisnya bisa di ${formatRupiah(firstOffer)} aja nggak?",
            status = BargainStatus.NEGOTIATING
        )
        _activeModal.value = ActiveModal.SERVICE_NEGOTIATION
        audioManager.playSfx(SoundEffect.UI_CLICK)
    }

    fun setNegotiationPickupMode(mode: ServicePickupMode, daysAhead: Int = 1) {
        _serviceNegotiation.update { cur ->
            cur?.copy(
                chosenPickupMode = mode,
                pickupDaysAhead = daysAhead.coerceIn(1, 3)
            )
        }
    }

    fun toggleNegotiationWarranty(enabled: Boolean) {
        _serviceNegotiation.update { cur ->
            cur?.copy(includeWarranty = enabled)
        }
    }

    fun bargainAction(action: String) {
        val cur = _serviceNegotiation.value ?: return
        if (cur.status != BargainStatus.NEGOTIATING) return
        val nextRounds = cur.rounds + 1
        when (action) {
            "ACCEPT_OFFER" -> {
                val agreed = cur.customerOffer
                _serviceNegotiation.value = cur.copy(
                    playerCounterPrice = agreed,
                    rounds = nextRounds,
                    status = BargainStatus.AGREED,
                    customerMessage = "Siap! Deal di ${formatRupiah(agreed)}, terima kasih Mas Derrex!"
                )
            }
            "COUNTER_MID" -> {
                val mid = (((cur.customerOffer + cur.basePrice) / 2L) / 5_000L) * 5_000L
                val pat = (cur.patience - 8).coerceAtLeast(0)
                if (pat <= 0) {
                    _serviceNegotiation.value = cur.copy(patience = 0, status = BargainStatus.WALKED_AWAY, customerMessage = "Wah kelamaan tawar-menawar, saya cari tempat lain aja.")
                } else {
                    _serviceNegotiation.value = cur.copy(
                        customerOffer = mid,
                        playerCounterPrice = mid,
                        patience = pat,
                        rounds = nextRounds,
                        status = BargainStatus.AGREED,
                        customerMessage = "Oke tengah-tengah ${formatRupiah(mid)} ya, sepakat!"
                    )
                }
            }
            "WARRANTY_FULL" -> {
                val bonusPrice = if (cur.includeWarranty) cur.basePrice else (cur.basePrice * 1.05f).toLong()
                val rounded = (bonusPrice / 5_000L) * 5_000L
                val pat = (cur.patience - 5).coerceAtLeast(0)
                _serviceNegotiation.value = cur.copy(
                    customerOffer = rounded,
                    playerCounterPrice = rounded,
                    includeWarranty = true,
                    patience = pat,
                    rounds = nextRounds,
                    status = BargainStatus.AGREED,
                    customerMessage = "Kalau dapat garansi 7 hari, ${formatRupiah(rounded)} saya langsung setuju!"
                )
            }
            "FIRM_HIGH" -> {
                val pat = (cur.patience - 24).coerceAtLeast(0)
                if (pat <= 12 || nextRounds >= 3) {
                    _serviceNegotiation.value = cur.copy(
                        patience = 0,
                        rounds = nextRounds,
                        status = BargainStatus.WALKED_AWAY,
                        customerMessage = "Harga segitu terlalu mahal Mas, maaf saya batal ya."
                    )
                } else {
                    val bumped = (cur.customerOffer + 15_000L).coerceAtMost(cur.basePrice)
                    _serviceNegotiation.value = cur.copy(
                        customerOffer = bumped,
                        playerCounterPrice = cur.basePrice,
                        patience = pat,
                        rounds = nextRounds,
                        customerMessage = "Saya cuma bisa naik ke ${formatRupiah(bumped)}, gimana Mas?"
                    )
                }
            }
        }
        audioManager.playSfx(SoundEffect.UI_CLICK)
    }

    fun confirmNegotiatedService() {
        val neg = _serviceNegotiation.value ?: return
        if (neg.status == BargainStatus.WALKED_AWAY) {
            _npcAgents.update { npcs ->
                npcs.map {
                    if (it.id == neg.npcId) it.copy(state = NpcState.LEAVING, queueSlot = -1, angryLeaving = true, bubbleText = "Batal servis ya.", bubbleTimerTicks = 16)
                    else it
                }
            }
            _gameState.update { st ->
                st.copy(
                    reputation = (st.reputation - 2).coerceIn(0, 100),
                    angryWalkOutsCount = st.angryWalkOutsCount + 1
                )
            }
            _serviceNegotiation.value = null
            _activeModal.value = ActiveModal.NONE
            return
        }

        val finalPrice = if (neg.status == BargainStatus.AGREED) neg.playerCounterPrice else neg.customerOffer
        val stNow = _gameState.value
        val scheduledDay = if (neg.chosenPickupMode == ServicePickupMode.DITINGGAL) stNow.day + neg.pickupDaysAhead else stNow.day
        val newJob = JobOrder(
            id = neg.jobId.ifBlank { nextId("job_neg") },
            customerId = neg.npcId,
            customerName = neg.customerName,
            zone = ServiceZone.PERKAMPUNGAN,
            houseIndex = 0,
            type = JobType.SERVICE_REPAIR,
            packageId = stNow.packages.firstOrNull()?.id ?: "pkg_basic",
            issueSummary = "${neg.deviceSummary} (${neg.chosenPickupMode.badge})",
            minigameSequence = listOf(
                MinigameType.ROUTER_TROUBLESHOOTING,
                MinigameType.CLEANING_DUST,
                MinigameType.PCB_DIAGNOSTIC,
                MinigameType.SOLDERING,
                MinigameType.INTERNET_TESTING
            ),
            requiredRouters = 0,
            requiredCables = 1,
            requiredConnectors = 1,
            rewardFee = finalPrice,
            difficulty = 1,
            deadlineDay = scheduledDay + 1,
            deviceCondition = DeviceCondition.FAULTY_COMPONENT,
            locationType = FieldLocationType.SIMPLE_HOUSE,
            pickupMode = neg.chosenPickupMode,
            pickupScheduledDay = scheduledDay,
            readyForPickup = false,
            initialOfferFee = neg.basePrice,
            agreedPrice = finalPrice,
            bargainCompleted = true,
            bargainWarrantyIncluded = neg.includeWarranty
        )

        _gameState.update { st ->
            st.copy(
                jobs = listOf(newJob) + st.jobs,
                notifications = listOf("Deal servis ${neg.customerName}: ${formatRupiah(finalPrice)} (${neg.chosenPickupMode.badge})!") + st.notifications.take(15)
            )
        }
        _npcAgents.update { npcs ->
            npcs.map {
                if (it.id == neg.npcId) {
                    if (neg.chosenPickupMode == ServicePickupMode.DITINGGAL) {
                        it.copy(
                            state = NpcState.LEAVING,
                            queueSlot = -1,
                            carryingRouter = false,
                            bubbleText = "Titip ya, diambil H+${neg.pickupDaysAhead}!",
                            bubbleTimerTicks = 18
                        )
                    } else {
                        it.copy(
                            state = NpcState.WAITING,
                            queueSlot = -1,
                            linkedJobId = newJob.id,
                            pickupMode = ServicePickupMode.DITUNGGU,
                            carryingRouter = false,
                            bubbleText = "Saya tunggu sambil duduk.",
                            bubbleTimerTicks = 18
                        )
                    }
                } else it
            }
        }
        _serviceNegotiation.value = null
        _activeModal.value = ActiveModal.NONE
        audioManager.playSfx(SoundEffect.CASH_REGISTER)
        postBanner("Order ${neg.customerName} masuk Meja Servis (${neg.chosenPickupMode.badge})!")
    }

    fun dismissServiceNegotiation() {
        _serviceNegotiation.value = null
        _activeModal.value = ActiveModal.NONE
    }

    fun handoverCompletedPickupJob(jobId: String) {
        if (_isProcessingPayment.value) return
        val job = _gameState.value.jobs.firstOrNull { it.id == jobId && it.readyForPickup && it.status != JobStatus.COMPLETED } ?: return
        _isProcessingPayment.value = true
        try {
            val payAmt = job.effectiveFee
            val code = "AMB-${_gameState.value.day}-${(job.id.hashCode().and(0x3FF)).coerceIn(100, 999)}"
            _gameState.update { st ->
                val nextBal = st.balance + payAmt
                val tx = TransactionRecord(
                    id = nextId("tx_pickup"),
                    txCode = code,
                    customerId = job.customerId,
                    customerName = job.customerName,
                    packageName = "Ambil Servis (${if (job.bargainWarrantyIncluded) "Garansi" else "Reguler"})",
                    amount = payAmt,
                    method = PaymentMethod.QRIS,
                    day = st.day,
                    timeLabel = st.timeFormatted,
                    dateLabel = st.dateFormatted,
                    status = "Lunas (Serah Terima)",
                    isVerified = true,
                    isExpense = false,
                    runningBalance = nextBal
                )
                st.copy(
                    balance = nextBal,
                    todayRevenue = st.todayRevenue + payAmt,
                    monthlyRevenue = st.monthlyRevenue + payAmt,
                    todayJobsCompleted = st.todayJobsCompleted + 1,
                    reputation = (st.reputation + 2).coerceIn(0, 100),
                    companyXp = st.companyXp + 45,
                    technicianXp = st.technicianXp + 45,
                    jobs = st.jobs.map { if (it.id == jobId) it.copy(status = JobStatus.COMPLETED, readyForPickup = false) else it },
                    transactions = listOf(tx) + st.transactions.take(44),
                    notifications = listOf("Router ${job.customerName} diserahkan! +${formatRupiah(payAmt)}.") + st.notifications.take(15)
                )
            }
            _lastCustomerRating.value = CustomerRatingSummary(
                customerName = job.customerName,
                ticketCode = "#$code",
                serviceTitle = job.type.label,
                comment = "Wah, nyala lagi! Makasih banyak ya, Mas!",
                stars = 5,
                sentimentLabel = "Puas banget!",
                payoutAmount = payAmt,
                reputationDelta = 2,
                xpDelta = 45,
                portraitSeed = job.customerName.hashCode().and(0xFF),
                isPickupHandover = true
            )
            audioManager.playSfx(SoundEffect.CASH_REGISTER)
            audioManager.playSfx(SoundEffect.PRINTER_RECEIPT)
            _activeModal.value = ActiveModal.CUSTOMER_RATING
            autosaveNow(syncCloud = false)
        } finally {
            _isProcessingPayment.value = false
        }
    }

    // --- DYNAMIC BUSINESS EVENTS (8 EVENTS) ---
    fun buildDynamicEvent(kind: DynamicEventKind, day: Int): PendingBusinessEvent = when (kind) {
        DynamicEventKind.COMPETITOR_PRICE_WAR -> PendingBusinessEvent(
            id = "evt_pw_$day",
            kind = kind,
            title = kind.title,
            description = "Pesaing lokal menurunkan tarif servis & pasang WiFi 20%! Bagaimana respon Nayrex Network?",
            triggeredDay = day,
            choices = listOf(
                EventChoiceOption("LOWER_PRICE", "Turunkan Harga (-15%)", "Tarik banyak pelanggan baru, tapi margin turun 15% selama 3 hari.", 0L),
                EventChoiceOption("BANNER_FIXED", "Pasang Spanduk Harga Tetap", "Harga tetap, pasang spanduk depan kantor & boost reputasi +6.", 250_000L),
                EventChoiceOption("FREE_CONNECTOR", "Bonus Konektor & Garansi", "Harga tetap, bonus +2 konektor per servis, reputasi +4.", 120_000L)
            )
        )
        DynamicEventKind.RAIN_DELIVERY_SERVICE -> PendingBusinessEvent(
            id = "evt_rain_$day",
            kind = kind,
            title = kind.title,
            description = "Hujan deras membuat warga malas keluar rumah. Buka jasa antar-jemput router?",
            triggeredDay = day,
            choices = listOf(
                EventChoiceOption("ENABLE_PICKUP", "Buka Antar-Jemput (-15% Margin)", "Lebih banyak order masuk + biaya antar Rp ${pickupFeeLabel()}, potong margin 15%.", 0L),
                EventChoiceOption("SKIP_RAIN", "Tetap Buka Standar di Kantor", "Margin utuh 100% tanpa biaya operasional tambahan.", 0L)
            )
        )
        DynamicEventKind.SUPPLIER_FLASH_SALE -> PendingBusinessEvent(
            id = "evt_fs_$day",
            kind = kind,
            title = kind.title,
            description = "Supplier menawarkan paket hemat: 4 Router + 6 Kabel Fiber + 10 Konektor diskon 30%!",
            triggeredDay = day,
            choices = listOf(
                EventChoiceOption("BUY_BUNDLE", "Ambil Paket Hemat (-30%)", "Langsung tambah stok kantor & hemat Rp 550.000.", 1_250_000L),
                EventChoiceOption("SKIP_SALE", "Lewati Promo", "Simpan kas untuk keperluan operasional lain.", 0L)
            )
        )
        DynamicEventKind.VIRAL_LOCAL_REVIEW -> PendingBusinessEvent(
            id = "evt_viral_$day",
            kind = kind,
            title = kind.title,
            description = "Postingan pelanggan tentang kecepatan servis Nayrex viral di grup warga!",
            triggeredDay = day,
            choices = listOf(
                EventChoiceOption("BOOST_ADS", "Suntik Iklan Lokal", "Reputasi +8 & peluang order korporat naik.", 300_000L),
                EventChoiceOption("THANK_REPLY", "Balas Ramah Gratis", "Reputasi +4 secara organik tanpa biaya.", 0L)
            )
        )
        DynamicEventKind.FIBER_BACKBONE_SURGE -> PendingBusinessEvent(
            id = "evt_oltsurge_$day",
            kind = kind,
            title = kind.title,
            description = "Trafik OLT pusat melonjak di jam sibuk. Tambah optimasi sementara?",
            triggeredDay = day,
            choices = listOf(
                EventChoiceOption("TEMP_UPGRADE", "Sewa Jalur Cadangan", "Kecepatan stabil, reputasi +5 & kepuasan pelanggan naik.", 400_000L),
                EventChoiceOption("RIDE_OUT", "Biarkan Trafik Normal", "Hemat biaya, risiko reputasi -2.", 0L)
            )
        )
        DynamicEventKind.COMPETITOR_OUTAGE_OPP -> PendingBusinessEvent(
            id = "evt_compout_$day",
            kind = kind,
            title = kind.title,
            description = "Pesaing sebelah mengalami gangguan massal! Banyak warga mencari WiFi alternatif.",
            triggeredDay = day,
            choices = listOf(
                EventChoiceOption("GRAB_CUSTOMERS", "Tampung Pelanggan Baru", "Tambah 1 tiket pemasangan baru & bonus reputasi +5.", 150_000L),
                EventChoiceOption("FOCUS_LOYAL", "Fokus Jaga Pelanggan Lama", "Tidak tambah beban, kepuasan pelanggan tetap aman.", 0L)
            )
        )
        DynamicEventKind.POWER_OUTAGE_GENSET -> PendingBusinessEvent(
            id = "evt_genset_$day",
            kind = kind,
            title = kind.title,
            description = "Listrik wilayah padam sementara! Sewa genset agar toko & meja servis tetap menyala?",
            triggeredDay = day,
            choices = listOf(
                EventChoiceOption("RENT_GENSET", "Sewa Genset Harian", "Operasional tetap 100% aktif, reputasi +4.", 220_000L),
                EventChoiceOption("WAIT_POWER", "Tunggu Listrik Menyala", "Hemat biaya sewa, reputasi -3.", 0L)
            )
        )
        DynamicEventKind.CORPORATE_CONTRACT -> PendingBusinessEvent(
            id = "evt_corp_$day",
            kind = kind,
            title = kind.title,
            description = "Kantor ruko menawarkan kontrak instalasi & maintenance WiFi bernilai besar!",
            triggeredDay = day,
            choices = listOf(
                EventChoiceOption("ACCEPT_CORP", "Terima Kontrak Korporat", "Tambah order prioritas bernilai Rp 1.450.000.", 0L),
                EventChoiceOption("DECLINE_CORP", "Tunda Dulu", "Fokus selesaikan antrian pelanggan harian.", 0L)
            )
        )
    }

    private fun pickupFeeLabel(): String = formatRupiah(_gameState.value.pickupDeliveryFee)

    fun triggerBusinessEvent(kind: DynamicEventKind) {
        val st = _gameState.value
        _gameState.update {
            it.copy(
                eventPolicy = it.eventPolicy.copy(
                    pendingEvent = buildDynamicEvent(kind, st.day)
                )
            )
        }
        _activeModal.value = ActiveModal.EVENT_CHOICE
    }

    fun openPendingEventModal() {
        if (_gameState.value.eventPolicy.pendingEvent != null) {
            audioManager.playSfx(SoundEffect.UI_CLICK)
            _activeModal.value = ActiveModal.EVENT_CHOICE
        }
    }

    fun resolveBusinessEvent(choiceId: String) {
        val evt = _gameState.value.eventPolicy.pendingEvent ?: return
        val opt = evt.choices.firstOrNull { it.id == choiceId } ?: return
        val st = _gameState.value
        if (opt.costRupiah > 0 && st.balance < opt.costRupiah) {
            postBanner("Saldo tidak cukup untuk memilih '${opt.title}' (${formatRupiah(opt.costRupiah)}).")
            return
        }

        _gameState.update { cur ->
            var bal = cur.balance - opt.costRupiah
            var rep = cur.reputation
            var inv = cur.inventory
            var exp = cur.todayExpenses + opt.costRupiah
            var policy = cur.eventPolicy.copy(pendingEvent = null)
            var gensetDay = cur.gensetRentedDay
            var jobs = cur.jobs
            var msg = "Keputusan event: ${opt.title}"

            when (evt.kind) {
                DynamicEventKind.COMPETITOR_PRICE_WAR -> when (choiceId) {
                    "LOWER_PRICE" -> {
                        policy = policy.copy(
                            priceWarEndDay = cur.day + 3,
                            priceWarResponse = "LOWER_PRICE",
                            priceMultiplier = 0.85f,
                            activeEventBadge = "Perang harga • diskon -15%"
                        )
                        rep = (rep + 3).coerceIn(0, 100)
                        msg = "Tarif turun -15% selama 3 hari untuk melawan pesaing!"
                    }
                    "BANNER_FIXED" -> {
                        policy = policy.copy(
                            priceWarEndDay = cur.day + 3,
                            priceWarResponse = "BANNER_FIXED",
                            priceMultiplier = 1.0f,
                            bannerInstalled = true,
                            bannerText = "Perang harga • spanduk terpasang",
                            activeEventBadge = "Perang harga • spanduk terpasang"
                        )
                        rep = (rep + 6).coerceIn(0, 100)
                        msg = "Spanduk resmi terpasang di depan toko! Harga tetap & reputasi +6."
                    }
                    "FREE_CONNECTOR" -> {
                        policy = policy.copy(
                            priceWarEndDay = cur.day + 3,
                            priceWarResponse = "FREE_CONNECTOR",
                            priceMultiplier = 1.0f,
                            activeEventBadge = "Promo konektor gratis"
                        )
                        rep = (rep + 4).coerceIn(0, 100)
                        msg = "Bonus konektor & garansi aktif! Harga tetap & reputasi +4."
                    }
                }
                DynamicEventKind.RAIN_DELIVERY_SERVICE -> when (choiceId) {
                    "ENABLE_PICKUP" -> {
                        policy = policy.copy(
                            rainDeliveryActive = true,
                            rainDeliveryCutPct = 15,
                            activeEventBadge = "Antar-Jemput Hujan (-15%)"
                        )
                        rep = (rep + 4).coerceIn(0, 100)
                        msg = "Jasa Antar-Jemput Hujan aktif! Margin -15%, order meningkat."
                    }
                    else -> {
                        msg = "Toko tetap berjalan standar tanpa antar-jemput."
                    }
                }
                DynamicEventKind.SUPPLIER_FLASH_SALE -> if (choiceId == "BUY_BUNDLE") {
                    inv = inv.copy(
                        routers = inv.routers + 4,
                        fiberCables = inv.fiberCables + 6,
                        connectors = inv.connectors + 10
                    )
                    policy = policy.copy(flashSaleUsedDay = cur.day)
                    msg = "Stok Flash Sale tiba: +4 Router, +6 Kabel, +10 Konektor!"
                }
                DynamicEventKind.VIRAL_LOCAL_REVIEW -> {
                    rep = (rep + if (choiceId == "BOOST_ADS") 8 else 4).coerceIn(0, 100)
                    msg = "Reputasi naik pesat berkat review viral warga!"
                }
                DynamicEventKind.FIBER_BACKBONE_SURGE -> {
                    rep = (rep + if (choiceId == "TEMP_UPGRADE") 5 else -2).coerceIn(0, 100)
                }
                DynamicEventKind.COMPETITOR_OUTAGE_OPP -> if (choiceId == "GRAB_CUSTOMERS") {
                    rep = (rep + 5).coerceIn(0, 100)
                    jobs = listOf(
                        JobOrder(
                            id = nextId("job_opp"),
                            customerId = nextId("cust_opp"),
                            customerName = "Ruko Berkah Jaya",
                            zone = ServiceZone.PERTOKOAN,
                            houseIndex = 0,
                            type = JobType.NEW_INSTALL,
                            packageId = cur.packages.getOrNull(1)?.id ?: "pkg_family",
                            issueSummary = "Pindah ISP dari pesaing yang gangguan.",
                            rewardFee = 580_000L,
                            difficulty = 2,
                            deadlineDay = cur.day + 2
                        )
                    ) + jobs
                }
                DynamicEventKind.POWER_OUTAGE_GENSET -> if (choiceId == "RENT_GENSET") {
                    gensetDay = cur.day
                    rep = (rep + 4).coerceIn(0, 100)
                    policy = policy.copy(activeEventBadge = "Genset Aktif")
                } else {
                    rep = (rep - 3).coerceIn(0, 100)
                }
                DynamicEventKind.CORPORATE_CONTRACT -> if (choiceId == "ACCEPT_CORP") {
                    jobs = listOf(
                        JobOrder(
                            id = nextId("job_corp"),
                            customerId = nextId("cust_corp"),
                            customerName = "PT Maju Bersama",
                            zone = ServiceZone.KAWASAN_BISNIS,
                            houseIndex = 0,
                            type = JobType.NEW_INSTALL,
                            packageId = cur.packages.lastOrNull()?.id ?: "pkg_vip",
                            issueSummary = "Instalasi kontrak WiFi korporat dual-band & monitoring.",
                            rewardFee = 1_450_000L,
                            difficulty = 2,
                            deadlineDay = cur.day + 3
                        )
                    ) + jobs
                }
            }

            val updatedTx = if (opt.costRupiah > 0) {
                listOf(
                    TransactionRecord(
                        id = nextId("tx_evt"),
                        txCode = "EVT-${cur.day}-${Random.nextInt(1000, 9999)}",
                        customerId = "event",
                        customerName = evt.title,
                        packageName = opt.title,
                        amount = opt.costRupiah,
                        method = PaymentMethod.CASH,
                        day = cur.day,
                        timeLabel = cur.timeFormatted,
                        dateLabel = cur.dateFormatted,
                        status = "Selesai",
                        isVerified = true,
                        isExpense = true,
                        runningBalance = bal
                    )
                ) + cur.transactions.take(44)
            } else cur.transactions

            cur.copy(
                balance = bal,
                todayExpenses = exp,
                monthlyExpenses = cur.monthlyExpenses + opt.costRupiah,
                reputation = rep,
                inventory = inv,
                eventPolicy = policy,
                gensetRentedDay = gensetDay,
                jobs = jobs,
                transactions = updatedTx,
                notifications = listOf(msg) + cur.notifications.take(15)
            )
        }
        _activeModal.value = ActiveModal.NONE
        audioManager.playSfx(SoundEffect.MINIGAME_SUCCESS)
        postBanner("Keputusan '${opt.title}' diterapkan!")
        autosaveNow(syncCloud = false)
    }

    fun upgradeWaitingSeats(): Boolean {
        val st = _gameState.value
        if (st.waitingSeatLevel >= 3) {
            postBanner("Kursi tunggu sudah maksimal (5 kursi).")
            return false
        }
        val cost = if (st.waitingSeatLevel == 1) 450_000L else 750_000L
        if (st.balance < cost) {
            postBanner("Saldo kurang! Butuh ${formatRupiah(cost)}.")
            return false
        }
        _gameState.update { cur ->
            val nextLv = (cur.waitingSeatLevel + 1).coerceAtMost(3)
            val nextBal = cur.balance - cost
            val tx = TransactionRecord(
                id = nextId("tx_seat"),
                txCode = "UPG-${cur.day}-${Random.nextInt(1000, 9999)}",
                customerId = "upgrade",
                customerName = "Upgrade Kursi Tunggu",
                packageName = "Level $nextLv (${3 + nextLv - 1} Kursi)",
                amount = cost,
                method = PaymentMethod.CASH,
                day = cur.day,
                timeLabel = cur.timeFormatted,
                dateLabel = cur.dateFormatted,
                status = "Lunas",
                isVerified = true,
                isExpense = true,
                runningBalance = nextBal
            )
            cur.copy(
                balance = nextBal,
                todayExpenses = cur.todayExpenses + cost,
                monthlyExpenses = cur.monthlyExpenses + cost,
                waitingSeatLevel = nextLv,
                transactions = listOf(tx) + cur.transactions.take(44),
                notifications = listOf("Kursi tunggu diupgrade ke Lv.$nextLv (${3 + nextLv - 1} kursi)!") + cur.notifications.take(15)
            )
        }
        audioManager.playSfx(SoundEffect.MINIGAME_SUCCESS)
        postBanner("Kursi tunggu bertambah!")
        return true
    }

    fun setPickupDeliveryFee(fee: Long) {
        _gameState.update { it.copy(pickupDeliveryFee = fee.coerceIn(10_000L, 100_000L)) }
    }

    fun showDialogue(
        speakerName: String,
        speakerRole: String,
        emotion: String,
        text: String,
        isPhoneCall: Boolean = false,
        voiceType: String = "derrex",
        choices: List<DialogueChoice> = emptyList(),
        portraitKey: String = "",
        storyTag: String = ""
    ) {
        val entry = DialogueEntry(speakerName, speakerRole, emotion, text, isPhoneCall, voiceType, choices, portraitKey, storyTag)
        _activeDialogue.value = entry
        audioManager.speakDialogue(text, voiceType)
    }

    fun enqueueDialogueSequence(entries: List<DialogueEntry>) {
        if (entries.isEmpty()) return
        dialogueQueue.clear()
        val first = entries.first()
        for (i in 1 until entries.size) {
            dialogueQueue.addLast(entries[i])
        }
        _activeDialogue.value = first
        audioManager.speakDialogue(first.text, first.voiceType)
    }

    fun selectDialogueChoice(choice: DialogueChoice) {
        val cur = _activeDialogue.value ?: return
        audioManager.playSfx(SoundEffect.UI_CLICK)
        _gameState.update { st ->
            val q = st.nanayQuest
            val tagKey = cur.storyTag.ifBlank { choice.choiceTag.ifBlank { choice.id } }
            val updatedChoices = if (tagKey.isNotBlank()) q.dialogChoices + (tagKey to choice.id) else q.dialogChoices
            val nextAffection = (q.affection + choice.affectionDelta).coerceIn(0, 100)
            val isCh3Coffee = cur.storyTag == "ch3_snacks"
            val updatedEmployees = if (isCh3Coffee) {
                st.employees.map { it.copy(morale = (it.morale + 6).coerceAtMost(100)) }
            } else st.employees
            st.copy(
                fatigue = if (isCh3Coffee) (st.fatigue - 15).coerceAtLeast(0) else st.fatigue,
                employees = updatedEmployees,
                nanayQuest = q.copy(
                    affection = nextAffection,
                    dialogChoices = updatedChoices
                )
            )
        }
        val followText = choice.nextLine.ifBlank { "Terima kasih atas perhatianmu, Derrex!" }
        val responseEntry = cur.copy(
            emotion = choice.nextEmotion,
            text = followText,
            choices = emptyList()
        )
        _activeDialogue.value = responseEntry
        audioManager.speakDialogue(followText, cur.voiceType)
    }

    fun dismissDialogue() {
        audioManager.stopVoice()
        if (dialogueQueue.isNotEmpty()) {
            val next = dialogueQueue.removeFirst()
            _activeDialogue.value = next
            audioManager.speakDialogue(next.text, next.voiceType)
            return
        }
        _activeDialogue.value = null
        val triggerChapter = _gameState.value.nanayQuest.activeChapterTrigger
        if (triggerChapter > 0) {
            finalizeNanayChapterDialogue(triggerChapter)
        } else if (_npcAgents.value.any { it.isNanaySpecial && it.nanayActivity == NanayActivityMode.CHATTING }) {
            val stayPartner = _gameState.value.nanayQuest.highestCompletedChapter >= 5
            _npcAgents.update { list ->
                list.map { npc ->
                    if (npc.isNanaySpecial) {
                        if (stayPartner) {
                            npc.copy(state = NpcState.INTERACTING, nanayActivity = NanayActivityMode.HELPING_OFFICE_ADMIN, isSpeaking = false)
                        } else {
                            npc.copy(state = NpcState.LEAVING, isSpeaking = false)
                        }
                    } else npc
                }
            }
            if (!stayPartner) {
                _gameState.update { it.copy(nanayQuest = it.nanayQuest.copy(isNanayInOffice = false)) }
            }
        }
    }

    // --- SECRET QUEST: NANAY & DERREX ---
    fun isSafeForNanayStoryTrigger(ignoreWindow: Boolean = false): Boolean {
        val st = _gameState.value
        val tut = _tutorialStep.value
        val tutDone = tut == null || tut == TutorialStep.COMPLETED
        val timeOk = ignoreWindow || st.minuteOfDay in (8 * 60 + 25)..(16 * 60 + 15)
        return _sceneMode.value == GameSceneMode.OFFICE_25D &&
            _activeModal.value == ActiveModal.NONE &&
            _activeDialogue.value == null &&
            _lastJobGrade.value == null &&
            !st.showEndOfDayReport &&
            tutDone &&
            timeOk &&
            st.nanayQuest.activeChapterTrigger == 0
    }

    fun tryTriggerScheduledNanayArrival(ignoreMinuteWindow: Boolean = false): Boolean {
        val st = _gameState.value
        val q = st.nanayQuest
        if (!isSafeForNanayStoryTrigger(ignoreMinuteWindow)) return false
        if (nanayVisitedDay == st.day || q.isNanayInOffice) return false
        if (st.day < q.nextVisitScheduledDay) return false
        if (_npcAgents.value.any { it.isNanaySpecial }) return false

        val eligibleChapter = NanayQuestEngine.nextEligibleChapter(st)
        // Only spawn casual visits once Chapter 1 has been discovered
        if (eligibleChapter == 0 && !q.isSecretDiscovered) return false

        val hw = st.officeLevel.halfWidth
        val doorZ = 0.20f
        val act = if (eligibleChapter >= 5 || q.highestCompletedChapter >= 5) {
            NanayActivityMode.HELPING_OFFICE_ADMIN
        } else {
            NanayActivityMode.VISITING_COUNTER
        }
        val nanayAgent = NanayQuestEngine.createNanayAgent(
            hw = hw,
            doorZ = doorZ,
            carryingRouter = eligibleChapter in 1..2,
            outfitVariant = NanayQuestEngine.outfitVariantForState(q, act),
            activity = act
        )
        nanayVisitedDay = st.day
        nanayWaitingCounterTriggered = false
        nanayDerrexWalkPending = false
        _npcAgents.update { it + nanayAgent }
        _gameState.update { cur ->
            cur.copy(nanayQuest = cur.nanayQuest.copy(isNanayInOffice = true))
        }
        _doorOpenAngle.value = 82f
        audioManager.playSfx(SoundEffect.DOOR_CHIME)
        return true
    }

    private fun partnerStationTarget(st: GameState, activity: NanayActivityMode): Triple<Float, Float, Float> {
        val targetType = when (activity) {
            NanayActivityMode.HELPING_OFFICE_ADMIN -> FurnitureType.PC_DESK
            NanayActivityMode.CHECKING_STOCK -> FurnitureType.SUPPLY_RACK
            NanayActivityMode.HELPING_CUSTOMERS -> FurnitureType.CASHIER_COUNTER
            NanayActivityMode.RESTING_IN_OFFICE -> FurnitureType.CUSTOMER_SOFA
            else -> FurnitureType.CASHIER_COUNTER
        }
        val f = st.furniture.firstOrNull { it.type == targetType }
            ?: st.furniture.firstOrNull { it.type == FurnitureType.WAITING_CHAIRS }
            ?: st.furniture.firstOrNull()
            ?: return Triple(0.2f, 0.2f, 180f)
        val rad = Math.toRadians(f.rotationDeg.toDouble()).toFloat()
        return Triple(f.gridX + sin(rad) * 0.85f, f.gridZ + cos(rad) * 0.85f, (f.rotationDeg + 180f) % 360f)
    }

    private fun requestDerrexWalkToCounter(counter: PlacedFurniture?) {
        nanayDerrexWalkPending = true
        val rad = Math.toRadians((counter?.rotationDeg ?: 90).toDouble()).toFloat()
        val approachX = (counter?.gridX ?: -1.35f) + sin(rad) * 0.95f
        val approachZ = (counter?.gridZ ?: 1.35f) + cos(rad) * 0.95f
        val facingYaw = ((counter?.rotationDeg ?: 90) + 180f) % 360f
        _derrexWalkRequests.tryEmit(
            PendingDerrexWalkRequest(
                targetX = approachX,
                targetZ = approachZ,
                facingYaw = facingYaw,
                actionTag = "nanay_counter"
            )
        )
    }

    fun meetNanayInOffice() {
        val st = _gameState.value
        val nanay = _npcAgents.value.firstOrNull { it.isNanaySpecial }
        if (nanay == null || !st.nanayQuest.isNanayInOffice) {
            postBanner("Nanay belum berada di kantor saat ini.")
            return
        }
        val counter = st.furniture.firstOrNull { it.type == FurnitureType.CASHIER_COUNTER }
        requestDerrexWalkToCounter(counter)
    }

    fun onDerrexArrivedAtNanayCounter() {
        if (!nanayDerrexWalkPending && _activeDialogue.value != null) return
        nanayDerrexWalkPending = false
        val st = _gameState.value
        if (!st.nanayQuest.isNanayInOffice) return
        val chapter = NanayQuestEngine.nextEligibleChapter(st)
        val cashierName = st.employees.firstOrNull {
            (it.role == EmployeeRole.CASHIER || it.role == EmployeeRole.ADMIN) && it.assignedJobId == null
        }?.name

        _npcAgents.update { list ->
            list.map { npc ->
                if (npc.isNanaySpecial) {
                    npc.copy(state = NpcState.INTERACTING, nanayActivity = NanayActivityMode.CHATTING, isSpeaking = true)
                } else npc
            }
        }

        if (chapter > 0) {
            _gameState.update { cur ->
                cur.copy(
                    nanayQuest = cur.nanayQuest.copy(
                        activeChapterTrigger = chapter,
                        isSecretDiscovered = true
                    )
                )
            }
            val entries = NanayQuestEngine.buildChapterDialogueSequence(st, chapter, cashierName)
            enqueueDialogueSequence(entries)
        } else {
            val (ctxKey, casualEntries) = NanayQuestEngine.buildCasualVisitDialogue(st)
            _gameState.update { cur ->
                val isAnniv = ctxKey.startsWith("anniversary")
                cur.copy(
                    nanayQuest = cur.nanayQuest.copy(
                        lastSpokenContextKey = ctxKey,
                        meetingsCount = cur.nanayQuest.meetingsCount + 1,
                        affection = (cur.nanayQuest.affection + 2).coerceIn(0, 100),
                        anniversaryDayLastCelebrated = if (isAnniv) cur.day else cur.nanayQuest.anniversaryDayLastCelebrated
                    )
                )
            }
            enqueueDialogueSequence(casualEntries)
        }
    }

    private fun finalizeNanayChapterDialogue(chapter: Int) {
        _gameState.update { st ->
            val q = st.nanayQuest
            val nextMeetings = q.meetingsCount + 1
            val nextCompleted = maxOf(q.highestCompletedChapter, chapter)
            val baseAff = when (chapter) {
                1 -> maxOf(q.affection, 12)
                2 -> maxOf(q.affection, 26)
                3 -> maxOf(q.affection, 48)
                4 -> maxOf(q.affection, 64)
                5 -> maxOf(q.affection, 80)
                else -> q.affection.coerceAtLeast(85)
            }
            val nextStage = when (chapter) {
                1 -> if (q.relationshipStage.ordinal < NanayRelationshipStage.ACQUAINTANCE.ordinal) NanayRelationshipStage.ACQUAINTANCE else q.relationshipStage
                2 -> if (q.relationshipStage.ordinal < NanayRelationshipStage.FRIEND.ordinal) NanayRelationshipStage.FRIEND else q.relationshipStage
                3 -> if (q.relationshipStage.ordinal < NanayRelationshipStage.CLOSE.ordinal) NanayRelationshipStage.CLOSE else q.relationshipStage
                4 -> if (q.relationshipStage.ordinal < NanayRelationshipStage.CRUSH.ordinal) NanayRelationshipStage.CRUSH else q.relationshipStage
                5 -> if (q.relationshipStage.ordinal < NanayRelationshipStage.DATING.ordinal) NanayRelationshipStage.DATING else q.relationshipStage
                else -> q.relationshipStage
            }
            val nextVisit = NanayQuestEngine.scheduleNextChapterDay(st.day, q.scheduleSeed, chapter + 1)
            val nextPrep = if (chapter >= 6 && q.weddingPrepStage == 0) 1 else q.weddingPrepStage

            val extraJobs = if (chapter == 1 && st.jobs.none { it.id == "job_nanay_ch1" }) {
                listOf(
                    JobOrder(
                        id = "job_nanay_ch1",
                        customerId = NanayQuestEngine.NANAY_NPC_ID,
                        customerName = NanayQuestEngine.NANAY_NAME,
                        zone = ServiceZone.PERKAMPUNGAN,
                        houseIndex = 0,
                        type = JobType.SERVICE_REPAIR,
                        packageId = "pkg_family",
                        issueSummary = "Router rumah Nanay sering terputus — cek PCB, solder ulang & kalibrasi antena.",
                        minigameSequence = listOf(
                            MinigameType.ROUTER_TROUBLESHOOTING,
                            MinigameType.CLEANING_DUST,
                            MinigameType.PCB_DIAGNOSTIC,
                            MinigameType.SOLDERING,
                            MinigameType.INTERNET_TESTING
                        ),
                        requiredRouters = 0,
                        requiredCables = 1,
                        requiredConnectors = 1,
                        rewardFee = 320_000L,
                        difficulty = 1,
                        deadlineDay = st.day + 2,
                        deviceCondition = DeviceCondition.FAULTY_COMPONENT,
                        locationType = FieldLocationType.MODERN_HOUSE
                    )
                ) + st.jobs
            } else st.jobs

            val notif = when (chapter) {
                1 -> "Kenalan baru: Nanay menitipkan servis router di Nayrex Network!"
                3 -> "Nanay membawakan kopi hangat & camilan — kelelahan berkurang & moral tim naik!"
                5 -> "Nanay kini ikut membantu operasional harian Nayrex Network saat berkunjung!"
                6 -> "Rencana pernikahan Derrex & Nanay terbuka di menu Kontak Rexme!"
                else -> "Hubungan dengan Nanay semakin akrab (${nextStage.label})."
            }

            st.copy(
                jobs = extraJobs,
                nanayQuest = q.copy(
                    isSecretDiscovered = true,
                    activeChapterTrigger = 0,
                    highestCompletedChapter = nextCompleted,
                    meetingsCount = nextMeetings,
                    affection = baseAff.coerceIn(0, 100),
                    relationshipStage = nextStage,
                    nextVisitScheduledDay = nextVisit,
                    weddingPrepStage = nextPrep
                ),
                notifications = (listOf(notif) + st.notifications).take(16)
            )
        }
        // Let Nanay stay in partner activity if Chapter >= 5, else leave politely after interaction
        val stayInOffice = _gameState.value.nanayQuest.highestCompletedChapter >= 5
        _npcAgents.update { list ->
            list.map { npc ->
                if (npc.isNanaySpecial) {
                    if (stayInOffice) {
                        npc.copy(
                            state = NpcState.INTERACTING,
                            nanayActivity = NanayActivityMode.HELPING_OFFICE_ADMIN,
                            nanayOutfitVariant = "partner",
                            carryingRouter = false,
                            isSpeaking = false
                        )
                    } else {
                        npc.copy(state = NpcState.LEAVING, isSpeaking = false)
                    }
                } else npc
            }
        }
        if (!stayInOffice) {
            _gameState.update { it.copy(nanayQuest = it.nanayQuest.copy(isNanayInOffice = false)) }
        }
        autosaveNow(syncCloud = true)
    }

    fun performNanayAssist(assistType: String): Boolean {
        val st = _gameState.value
        val q = st.nanayQuest
        if (q.highestCompletedChapter < 5 && !q.isMarried) {
            postBanner("Fitur bantuan Nanay terbuka setelah Chapter 5.")
            return false
        }
        when (assistType) {
            "admin" -> {
                if (q.assistAdminDoneToday) {
                    postBanner("Nanay sudah merapikan administrasi & tagihan hari ini.")
                    return false
                }
                val bonus = 140_000L
                _gameState.update { cur ->
                    val updatedCusts = cur.customers.map { c ->
                        if (c.hasUnpaidBill) c.copy(hasUnpaidBill = false, status = CustomerStatus.ACTIVE, lastPaidDay = cur.day) else c
                    }
                    cur.copy(
                        balance = cur.balance + bonus,
                        todayRevenue = cur.todayRevenue + bonus,
                        customers = updatedCusts,
                        nanayQuest = cur.nanayQuest.copy(lastAssistDay = cur.day, assistAdminDoneToday = true),
                        notifications = (listOf("Nanay membantu verifikasi tagihan admin (+${formatRupiah(bonus)}).") + cur.notifications).take(16)
                    )
                }
                postBanner("Nanay membantu merapikan tagihan & pembukuan (+Rp 140.000)!")
                return true
            }
            "stock" -> {
                if (q.assistStockDoneToday) {
                    postBanner("Nanay sudah memeriksa rak stok hari ini.")
                    return false
                }
                _gameState.update { cur ->
                    cur.copy(
                        inventory = cur.inventory.copy(connectors = cur.inventory.connectors + 2),
                        nanayQuest = cur.nanayQuest.copy(lastAssistDay = cur.day, assistStockDoneToday = true),
                        notifications = (listOf("Nanay merapikan rak & menemukan +2 konektor cadangan!") + cur.notifications).take(16)
                    )
                }
                postBanner("Nanay merapikan rak stok & menambah +2 konektor!")
                return true
            }
            else -> {
                if (q.assistCustomerDoneToday) {
                    postBanner("Nanay sudah menyambut pelanggan hari ini.")
                    return false
                }
                _gameState.update { cur ->
                    cur.copy(
                        reputation = (cur.reputation + 2).coerceIn(0, 100),
                        customers = cur.customers.map { it.copy(satisfaction = (it.satisfaction + 3).coerceAtMost(100)) },
                        nanayQuest = cur.nanayQuest.copy(lastAssistDay = cur.day, assistCustomerDoneToday = true),
                        notifications = (listOf("Nanay menyambut tamu konter dengan ramah (+2 Reputasi)!") + cur.notifications).take(16)
                    )
                }
                postBanner("Keramahan Nanay di konter menaikkan reputasi +2!")
                return true
            }
        }
    }

    fun chooseWeddingDate(daysAhead: Int) {
        _gameState.update { st ->
            val chosenDay = st.day + daysAhead.coerceIn(1, 7)
            val q = st.nanayQuest
            val ready = q.weddingVenue.isNotBlank() && q.weddingBudgetPaid && q.weddingInvitesSent.isNotEmpty()
            st.copy(
                nanayQuest = q.copy(
                    weddingPrepStage = if (ready) 2 else maxOf(q.weddingPrepStage, 1),
                    weddingDateDay = chosenDay
                )
            )
        }
    }

    fun chooseWeddingVenue(venue: String) {
        _gameState.update { st ->
            val q = st.nanayQuest
            val ready = q.weddingDateDay > 0 && q.weddingBudgetPaid && q.weddingInvitesSent.isNotEmpty()
            st.copy(
                nanayQuest = q.copy(
                    weddingPrepStage = if (ready) 2 else maxOf(q.weddingPrepStage, 1),
                    weddingVenue = venue
                )
            )
        }
    }

    fun payWeddingBudget(): Boolean {
        val st = _gameState.value
        val q = st.nanayQuest
        if (q.weddingBudgetPaid) return true
        if (st.balance < NanayQuestEngine.WEDDING_BUDGET_COST) {
            postBanner("Saldo kurang untuk biaya resepsi (${formatRupiah(NanayQuestEngine.WEDDING_BUDGET_COST)})")
            return false
        }
        audioManager.playSfx(SoundEffect.CASH_REGISTER)
        _gameState.update { cur ->
            val nextBal = cur.balance - NanayQuestEngine.WEDDING_BUDGET_COST
            val ready = cur.nanayQuest.weddingDateDay > 0 && cur.nanayQuest.weddingVenue.isNotBlank() && cur.nanayQuest.weddingInvitesSent.isNotEmpty()
            val tx = TransactionRecord(
                id = nextId("tx_wed"),
                txCode = "WED-${cur.day}",
                customerId = NanayQuestEngine.NANAY_NPC_ID,
                customerName = "Persiapan Pernikahan Derrex & Nanay",
                packageName = "Acara & Dekorasi",
                amount = NanayQuestEngine.WEDDING_BUDGET_COST,
                method = PaymentMethod.TRANSFER,
                day = cur.day,
                timeLabel = cur.timeFormatted,
                dateLabel = cur.dateFormatted,
                status = "Lunas",
                isVerified = true,
                isExpense = true,
                runningBalance = nextBal
            )
            cur.copy(
                balance = nextBal,
                todayExpenses = cur.todayExpenses + NanayQuestEngine.WEDDING_BUDGET_COST,
                transactions = listOf(tx) + cur.transactions.take(44),
                nanayQuest = cur.nanayQuest.copy(
                    weddingBudgetPaid = true,
                    weddingPrepStage = if (ready) 2 else maxOf(cur.nanayQuest.weddingPrepStage, 1)
                ),
                notifications = (listOf("Anggaran pernikahan dengan Nanay siap!") + cur.notifications).take(16)
            )
        }
        return true
    }

    fun toggleWeddingInvite(target: String) {
        _gameState.update { st ->
            val q = st.nanayQuest
            val updatedInvites = if (target in q.weddingInvitesSent) q.weddingInvitesSent - target else q.weddingInvitesSent + target
            val ready = q.weddingDateDay > 0 && q.weddingVenue.isNotBlank() && q.weddingBudgetPaid && updatedInvites.isNotEmpty()
            st.copy(
                nanayQuest = q.copy(
                    weddingInvitesSent = updatedInvites,
                    weddingPrepStage = if (ready) 2 else maxOf(q.weddingPrepStage, 1)
                )
            )
        }
    }

    fun launchWeddingCeremony(): Boolean {
        val st = _gameState.value
        val q = st.nanayQuest
        if (q.highestCompletedChapter < 5 || q.relationshipStage != NanayRelationshipStage.DATING || q.affection < 80) {
            postBanner("Selesaikan semua syarat Chapter 5 & kedekatan (min 80%) sebelum menikah!")
            return false
        }
        if (q.weddingVenue.isBlank() || !q.weddingBudgetPaid || q.weddingInvitesSent.isEmpty() || q.weddingDateDay <= 0) {
            postBanner("Lengkapi tanggal, lokasi, biaya acara, dan daftar undangan terlebih dahulu!")
            return false
        }
        _npcAgents.update { list ->
            val withoutNanay = list.filterNot { it.isNanaySpecial }
            withoutNanay + NanayQuestEngine.createNanayAgent(
                hw = st.officeLevel.halfWidth,
                doorZ = 0.2f,
                carryingRouter = false,
                outfitVariant = "wedding",
                activity = NanayActivityMode.WEDDING_CEREMONY
            ).copy(x = 0.3f, z = 0.6f, state = NpcState.INTERACTING)
        }
        _gameState.update { cur ->
            cur.copy(nanayQuest = cur.nanayQuest.copy(isNanayInOffice = true))
        }
        audioManager.playSfx(SoundEffect.MINIGAME_SUCCESS)
        _activeModal.value = ActiveModal.WEDDING_CUTSCENE
        return true
    }

    fun completeWeddingCutscene() {
        val st = _gameState.value
        val q = st.nanayQuest
        if (q.highestCompletedChapter < 5 || (!q.weddingBudgetPaid)) {
            postBanner("Persiapan pernikahan belum selesai.")
            return
        }
        audioManager.playSfx(SoundEffect.MINIGAME_SUCCESS)
        _gameState.update { cur ->
            val curQ = cur.nanayQuest
            val unlocked = cur.unlockedAchievementIds.toMutableSet()
            unlocked += "nanay_forever"
            cur.copy(
                reputation = (cur.reputation + 10).coerceIn(0, 100),
                companyXp = cur.companyXp + 300,
                unlockedAchievementIds = unlocked.toList(),
                nanayQuest = curQ.copy(
                    isSecretDiscovered = true,
                    highestCompletedChapter = 6,
                    relationshipStage = NanayRelationshipStage.MARRIED,
                    affection = 100,
                    isMarried = true,
                    marriedDay = cur.day,
                    weddingPrepStage = 3,
                    weddingPhotoUnlocked = true,
                    isNanayInOffice = true,
                    activeChapterTrigger = 0,
                    nextVisitScheduledDay = NanayQuestEngine.scheduleNextChapterDay(cur.day, curQ.scheduleSeed, 7)
                ),
                notifications = (listOf("Selamat! Derrex & Nanay resmi menikah! Foto Kenangan tersimpan di Rexme.") + cur.notifications).take(16)
            )
        }
        _npcAgents.update { list ->
            list.map { npc ->
                if (npc.isNanaySpecial) {
                    npc.copy(nanayActivity = NanayActivityMode.HELPING_OFFICE_ADMIN, nanayOutfitVariant = "partner", isSpeaking = false)
                } else npc
            }
        }
        _activeModal.value = ActiveModal.NONE
        autosaveNow(syncCloud = true)
        postBanner("Pernikahan Derrex & Nanay sah! Nanay kini mendampingi Nayrex Network.")
    }

    fun triggerCustomerPhoneCall() {
        val pending = _gameState.value.jobs.firstOrNull { it.status != JobStatus.COMPLETED }
        if (pending != null) {
            audioManager.playSfx(SoundEffect.PHONE_RING)
            _incomingCallJob.value = pending
            _activePose.value = "phone"
            _activeModal.value = ActiveModal.INCOMING_CALL
            val vType = if (pending.customerName.contains("Ibu") || pending.customerName.contains("Sari")) "customer_female" else "customer_male"
            audioManager.speakDialogue("Halo Mas Derrex, saya ${pending.customerName}. ${pending.issueSummary}", vType)
        } else {
            postBanner("Tidak ada panggilan masuk saat ini.")
        }
    }

    fun updateSettings(newSettings: UserSettings) {
        viewModelScope.launch {
            saveRepository.updateSettings(newSettings)
            postBanner("Pengaturan disimpan.")
        }
    }

    fun openReceipt(tx: TransactionRecord) {
        _selectedReceipt.value = tx
        _activeModal.value = ActiveModal.RECEIPT
    }

    private fun postBanner(msg: String) {
        _statusBanner.value = msg
        viewModelScope.launch {
            delay(3600L)
            if (_statusBanner.value == msg) _statusBanner.value = null
        }
    }

    private suspend fun refreshLocalSaves() {
        _localSaves.value = saveRepository.listLocalSlots()
    }

    private fun autosaveNow(syncCloud: Boolean) {
        viewModelScope.launch {
            val st = _gameState.value
            saveRepository.saveLocal(st)
            _hasLocalSave.value = true
            refreshLocalSaves()
            if (syncCloud && !isGuestLocalMode) {
                saveRepository.syncSaveToCloud("slot_autosave", "Autosave Harian", st)
            }
        }
    }

    fun setAppPaused(paused: Boolean) {
        audioManager.setMusicPaused(paused)
        if (paused) {
            audioManager.stopVoice()
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioManager.release()
    }
}
