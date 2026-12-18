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
    INCOMING_CALL
}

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
    private val _cctvMode = MutableStateFlow(false)
    val cctvMode: StateFlow<Boolean> = _cctvMode.asStateFlow()

    private val _repairSignalQuality = MutableStateFlow(0.45f)
    private val _repairCoverOpen = MutableStateFlow(false)
    private val _repairLedFault = MutableStateFlow(false)
    private val _repairWorkState = MutableStateFlow(RepairWorkState())
    val repairWorkState: StateFlow<RepairWorkState> = _repairWorkState.asStateFlow()

    private val _npcAgents = MutableStateFlow(defaultInitialNpcs())
    val npcAgents: StateFlow<List<NpcCustomerAgent>> = _npcAgents.asStateFlow()

    private val _doorOpenAngle = MutableStateFlow(0f)
    private val _cameraFocusMode = MutableStateFlow(CameraFocusMode.DEFAULT)
    private val _lightningFlash = MutableStateFlow(0f)
    private var weatherTickCounter = 0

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

    private data class LiveWorkshopState(
        val rws: RepairWorkState,
        val npcs: List<NpcCustomerAgent>,
        val doorAng: Float,
        val camFocus: CameraFocusMode,
        val flash: Float
    )

    val renderSnapshot: StateFlow<RenderSceneSnapshot> = combine(
        baseRenderCombine,
        liveWorkshopCombine
    ) { arr, live ->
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
            cctvMode = cctv,
            graphicsQuality = sett.graphicsQuality,
            targetFps = sett.targetFps,
            activePose = pose,
            selectedStationId = selStation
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
                    3 -> 320L
                    2 -> 640L
                    else -> 1250L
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
                    advanceTimeTick()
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
            x = -1.45f,
            z = 0.82f,
            yaw = 270f,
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
            x = -2.42f,
            z = 2.45f,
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

    private fun advanceTimeTick() {
        weatherTickCounter++
        tickNpcCustomerAgents()
        val lightningHit = _gameState.value.weather == WeatherType.STORM && Random.nextFloat() < 0.08f
        if (lightningHit) {
            _lightningFlash.value = 1.0f
            audioManager.playSfx(SoundEffect.THUNDER)
            viewModelScope.launch {
                delay(180L)
                _lightningFlash.value = 0f
            }
        }

        _gameState.update { st ->
            val nextMin = st.minuteOfDay + 3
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
            if (weatherTickCounter % 18 == 0 && Random.nextFloat() < 0.42f) {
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

            // Staff progression slowed by harsh weather
            val weatherEff = nextWeather.efficiencyMultiplier
            for (i in updatedEmployees.indices) {
                val emp = updatedEmployees[i]
                val jobId = emp.assignedJobId ?: continue
                val jIdx = updatedJobs.indexOfFirst { it.id == jobId && it.status != JobStatus.COMPLETED }
                if (jIdx >= 0) {
                    val job = updatedJobs[jIdx]
                    val stepProgress = (emp.speed / 100f) * 0.14f * (emp.morale / 85f) * weatherEff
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
                lastClosingSummary = summary
            )
        }
    }

    private data class NpcProfileSeed(
        val name: String,
        val isFemale: Boolean,
        val outfit: NpcOutfitStyle,
        val age: NpcAgeGroup,
        val heightFactor: Float
    )

    private fun tickNpcCustomerAgents() {
        val hw = _gameState.value.officeLevel.halfWidth
        val doorX = -hw + 0.05f
        val doorZ = 0.20f
        val prevDoorOpen = _doorOpenAngle.value > 5f
        var doorNeedsOpen = false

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

        // Spawn arriving customer occasionally if fewer than 3 inside
        if (list.size < 3 && _gameState.value.minuteOfDay < 16 * 60 + 40 && Random.nextFloat() < 0.24f) {
            val seed = visitorSeeds.random()
            val amt = listOf(185_000L, 250_000L, 295_000L).random()
            list += NpcCustomerAgent(
                id = nextId("npc"),
                name = seed.name,
                isFemale = seed.isFemale,
                shirtIndex = Random.nextInt(0, 5),
                hairIndex = Random.nextInt(0, 3),
                state = NpcState.ARRIVING,
                x = -hw - 1.45f,
                z = doorZ,
                yaw = 90f,
                carryingRouter = Random.nextFloat() < 0.55f,
                paymentMethod = if (Random.nextFloat() < 0.55f) PaymentMethod.QRIS else PaymentMethod.CASH,
                amountDue = amt,
                intentRepair = Random.nextFloat() < 0.5f,
                outfitStyle = seed.outfit,
                ageGroup = seed.age,
                heightFactor = seed.heightFactor,
                isSpeaking = false
            )
        }

        val iterator = list.listIterator()
        while (iterator.hasNext()) {
            val npc = iterator.next()
            when (npc.state) {
                NpcState.ARRIVING -> {
                    val nx = (npc.x + 0.45f).coerceAtMost(doorX - 0.12f)
                    if (nx >= doorX - 0.35f) {
                        doorNeedsOpen = true
                        iterator.set(npc.copy(x = doorX + 0.12f, z = doorZ, yaw = 90f, walkPhase = npc.walkPhase + 1.4f, state = NpcState.ENTERING, isSpeaking = false))
                    } else {
                        iterator.set(npc.copy(x = nx, z = doorZ, yaw = 90f, walkPhase = npc.walkPhase + 1.4f, isSpeaking = false))
                    }
                }
                NpcState.ENTERING -> {
                    doorNeedsOpen = true
                    val nextX = npc.x + 0.48f
                    if (nextX >= -hw + 1.35f) {
                        val counterFree = list.none { it.id != npc.id && (it.state == NpcState.INTERACTING || it.state == NpcState.TRANSACTION) }
                        if (counterFree) {
                            iterator.set(npc.copy(x = -1.42f, z = 0.82f, yaw = 270f, state = NpcState.INTERACTING, waitTicks = 0, isSpeaking = true))
                        } else {
                            val waitSlot = list.count { it.id != npc.id && it.state == NpcState.WAITING }
                            val seatZ = (2.15f + waitSlot * 0.55f).coerceAtMost(2.95f)
                            iterator.set(npc.copy(x = -2.42f, z = seatZ, yaw = 90f, state = NpcState.WAITING, waitTicks = 0, isSpeaking = false))
                        }
                    } else {
                        iterator.set(npc.copy(x = nextX, z = 0.48f, yaw = 72f, walkPhase = npc.walkPhase + 1.4f, isSpeaking = false))
                    }
                }
                NpcState.WAITING -> {
                    val counterFree = list.none { it.id != npc.id && (it.state == NpcState.INTERACTING || it.state == NpcState.TRANSACTION) }
                    if (counterFree && npc.waitTicks >= 2) {
                        iterator.set(npc.copy(x = -1.42f, z = 0.82f, yaw = 270f, state = NpcState.INTERACTING, waitTicks = 0, isSpeaking = true))
                    } else {
                        iterator.set(npc.copy(waitTicks = npc.waitTicks + 1, isSpeaking = false))
                    }
                }
                NpcState.INTERACTING -> {
                    if (npc.waitTicks == 1) {
                        val line = if (npc.intentRepair) {
                            "Permisi Mas Derrex, saya ${npc.name}, mau servis router ini dan bayar tagihan."
                        } else {
                            "Halo kasir Nayrex! Saya ${npc.name}, mau bayar langganan WiFi bulan ini."
                        }
                        postBanner("${npc.name} di Konter Kasir: $line")
                        if (_sceneMode.value == GameSceneMode.OFFICE_25D &&
                            _activeModal.value == ActiveModal.NONE &&
                            _activeDialogue.value == null &&
                            _lastJobGrade.value == null &&
                            !_gameState.value.showEndOfDayReport
                        ) {
                            audioManager.speakDialogue(line, if (npc.isFemale) "customer_female" else "customer_male")
                        }
                    }
                    if (npc.waitTicks >= 4) {
                        iterator.set(npc.copy(state = NpcState.TRANSACTION, waitTicks = 0, isSpeaking = false))
                    } else {
                        iterator.set(npc.copy(waitTicks = npc.waitTicks + 1, isSpeaking = true))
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
                    if (npc.waitTicks >= 2) {
                        iterator.set(npc.copy(state = NpcState.LEAVING, carryingRouter = false, z = doorZ, yaw = 270f, waitTicks = 0, isSpeaking = false))
                    } else {
                        iterator.set(npc.copy(waitTicks = npc.waitTicks + 1, isSpeaking = false))
                    }
                }
                NpcState.LEAVING -> {
                    val nx = npc.x - 0.52f
                    if (nx <= doorX + 0.65f && nx >= doorX - 0.65f) {
                        doorNeedsOpen = true
                    }
                    if (nx < -hw - 1.55f) {
                        iterator.remove()
                    } else {
                        iterator.set(npc.copy(x = nx, z = doorZ, yaw = 270f, walkPhase = npc.walkPhase + 1.5f, isSpeaking = false))
                    }
                }
            }
        }
        if (doorNeedsOpen && !prevDoorOpen) {
            audioManager.playSfx(SoundEffect.DOOR_CHIME)
        }
        _npcAgents.value = list
        _doorOpenAngle.value = if (doorNeedsOpen) 82f else 0f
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

    private fun buildRepairWorkStateForJob(job: JobOrder?): RepairWorkState {
        val variant = when (job?.packageId) {
            "pkg_vip", "pkg_pro" -> RouterVariant.MESH_SIX_ANTENNA
            "pkg_family" -> RouterVariant.QUAD_ANTENNA
            else -> RouterVariant.DUAL_ANTENNA
        }
        val needsCleaning = job?.deviceCondition == DeviceCondition.DIRTY || job?.deviceCondition == DeviceCondition.FAULTY_COMPONENT
        val hasFault = job?.deviceCondition == DeviceCondition.FAULTY_COMPONENT
        return RepairWorkState(
            activeTool = WorkbenchTool.OBENG,
            routerVariant = variant,
            screws = defaultRouterScrews(),
            components = defaultPcbComponents(damagedId = if (hasFault) "cmp_cap" else ""),
            dustCleaned = !needsCleaning
        )
    }

    fun selectScrewBolt(index: Int) {
        _repairWorkState.update { st ->
            if (index !in st.screws.indices) st else st.copy(selectedScrewIndex = index)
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

        if (stationId == "door:field") {
            val doorX = -_gameState.value.officeLevel.halfWidth + 0.9f
            renderer.walkToStation(doorX, 0.2f, 270f) {
                viewModelScope.launch {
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
                val pending = _gameState.value.jobs.firstOrNull { it.status != JobStatus.COMPLETED && it.assignedEmployeeId == null }
                if (pending != null) {
                    if (pending.type == JobType.SERVICE_REPAIR) {
                        startOfficeBenchRepair(pending)
                    } else {
                        startFieldJob(pending)
                    }
                } else {
                    postBanner("Meja Servis siap! Belum ada orderan servis/pemasangan menunggu.")
                }
            }
            FurnitureType.CASHIER_COUNTER -> {
                onTutorialObjectTapped("CASHIER")
                _activePose.value = "cashier"
                _activeModal.value = ActiveModal.CASHIER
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
        startTutorial: Boolean = true
    ) {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        val startBalance = when (difficultyLabel) {
            "Santai" -> 15_000_000L
            "Sulit" -> 6_500_000L
            else -> 10_000_000L
        }
        val fresh = GameState(
            balance = startBalance,
            openingBalanceToday = startBalance,
            activeSlotId = slotId,
            difficultyLabel = difficultyLabel,
            tutorialCompleted = !startTutorial
        )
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
                _gameState.value = loaded
                _fieldSession.value = null
                _activeModal.value = ActiveModal.NONE
                _lastJobGrade.value = null
                _activePose.value = "idle"
                _sceneMode.value = GameSceneMode.OFFICE_25D
                if (!loaded.tutorialCompleted && settings.value.showTutorialHints) {
                    beginTutorialSequence()
                }
                postBanner("Save lokal dimuat: Hari ke-${loaded.day}")
            } else {
                startNewGame()
            }
        }
    }

    fun loadLocalSlot(slot: LocalSaveSlot) {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        val parsed = saveRepository.deserializeState(slot.stateJson)
        if (parsed != null) {
            _gameState.value = parsed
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
            _gameState.value = parsed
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
        val inv = _gameState.value.inventory
        if (!isLearn && (inv.routers < job.requiredRouters || inv.fiberCables < job.requiredCables || inv.connectors < job.requiredConnectors)) {
            postBanner("Stok material kurang! Butuh ${job.requiredRouters} router, ${job.requiredCables} kabel, ${job.requiredConnectors} konektor.")
            return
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
        postBanner("Tiba di ${job.zone.displayName} — Tap rumah pelanggan yang bercahaya!")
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

        val baseFee = if (fs.isLearnMode) 0L else job.rewardFee
        val tipBonus = if (fs.isLearnMode) 0L else (job.rewardFee * tMult).toLong().coerceAtLeast(0L)
        val penaltyCut = if (!fs.isLearnMode && tMult < 0) (job.rewardFee * tMult).toLong() else 0L
        val totalPay = (baseFee + tipBonus + penaltyCut).coerceAtLeast(0L)
        val xpGain = if (fs.isLearnMode) 25 else when (gradeStr) {
            "S" -> 85; "A" -> 60; "B" -> 40; "C" -> 20; else -> 10
        }

        if (!fs.isLearnMode) {
            _gameState.update { st ->
                val updatedInv = st.inventory.copy(
                    routers = (st.inventory.routers - job.requiredRouters).coerceAtLeast(0),
                    fiberCables = (st.inventory.fiberCables - job.requiredCables).coerceAtLeast(0),
                    connectors = (st.inventory.connectors - job.requiredConnectors).coerceAtLeast(0)
                )
                val updatedJobs = st.jobs.map {
                    if (it.id == job.id) it.copy(status = JobStatus.COMPLETED, progress = 1f) else it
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

                val nextBalance = st.balance + totalPay
                val tx = TransactionRecord(
                    id = nextId("tx"),
                    txCode = "NRX-${st.day}-${Random.nextInt(1000, 9999)}",
                    customerId = job.customerId,
                    customerName = job.customerName,
                    packageName = "${pkg.name} (Nilai $gradeStr)",
                    amount = totalPay,
                    method = PaymentMethod.CASH,
                    day = st.day,
                    timeLabel = st.timeFormatted,
                    dateLabel = st.dateFormatted,
                    status = "Lunas",
                    isVerified = true,
                    isExpense = false,
                    runningBalance = nextBalance
                )

                val prevStats = st.technicianStats
                val newStats = prevStats.copy(
                    totalServices = prevStats.totalServices + if (job.type == JobType.SERVICE_REPAIR) 1 else 0,
                    totalInstalls = prevStats.totalInstalls + if (job.type != JobType.SERVICE_REPAIR) 1 else 0,
                    perfectCount = prevStats.perfectCount + if (gradeStr == "S") 1 else 0,
                    completedCount = prevStats.completedCount + 1,
                    ratingSum = prevStats.ratingSum + avgScore,
                    customersServed = prevStats.customersServed + 1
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

                val baseNotif = "Pekerjaan ${job.customerName} ($gradeStr • $avgScore%). Dibayar ${formatRupiah(totalPay)}."
                val extraNotif = if (dailyJustClaimed) listOf("Tantangan Harian selesai! Bonus +Rp 250.000!") else emptyList()

                st.copy(
                    balance = finalBalance,
                    companyXp = st.companyXp + xpGain + challengeXp,
                    technicianXp = st.technicianXp + xpGain + challengeXp,
                    technicianStats = newStats,
                    todayRevenue = st.todayRevenue + totalPay + challengeBonus,
                    monthlyRevenue = st.monthlyRevenue + totalPay + challengeBonus,
                    todayJobsCompleted = st.todayJobsCompleted + 1,
                    reputation = (st.reputation + rDelta).coerceIn(0, 100),
                    fatigue = (st.fatigue + 10).coerceIn(0, 100),
                    inventory = updatedInv,
                    jobs = updatedJobs,
                    customers = updatedCustomers,
                    transactions = listOf(tx) + st.transactions,
                    notifications = (extraNotif + baseNotif + st.notifications).take(15),
                    dailyChallengeProgress = newDailyProg,
                    dailyChallengeClaimed = st.dailyChallengeClaimed || dailyJustClaimed,
                    weeklyJobsCompleted = newWeeklyProg,
                    loyalCustomersCount = newLoyalCount,
                    unlockedAchievementIds = unlocked.toList()
                )
            }
            _selectedReceipt.value = _gameState.value.transactions.firstOrNull()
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

            // Process Arriving Supplier Shipments
            var nextInv = st.inventory
            val stillInTransit = mutableListOf<StockShipment>()
            for (ship in st.pendingShipments) {
                if (nextDay >= ship.arrivalDay) {
                    nextInv = nextInv.copy(
                        routers = nextInv.routers + ship.routers,
                        fiberCables = nextInv.fiberCables + ship.cables,
                        connectors = nextInv.connectors + ship.connectors,
                        modems = nextInv.modems + ship.modems
                    )
                    newNotifs.add("Kiriman stok dari ${ship.supplierName} tiba di kantor!")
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
                loyalCustomersCount = updatedCustomers.count { it.satisfaction >= 90 }
            )
        }
        autosaveNow(syncCloud = true)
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
        audioManager.playSfx(SoundEffect.CASH_REGISTER)
        var createdTx: TransactionRecord? = null
        _gameState.update { st ->
            val cust = st.customers.firstOrNull { it.id == customerId } ?: return@update st
            val pkgName = st.packages.firstOrNull { it.id == cust.packageId }?.name ?: "Nayrex Fiber"
            val nextBal = st.balance + cust.monthlyFee
            val tx = TransactionRecord(
                id = nextId("tx"),
                txCode = "KSR-${st.day}-${Random.nextInt(1000, 9999)}",
                customerId = cust.id,
                customerName = cust.name,
                packageName = pkgName,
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
                customers = st.customers.map {
                    if (it.id == customerId) it.copy(status = CustomerStatus.ACTIVE, hasUnpaidBill = false, lastPaidDay = st.day) else it
                },
                transactions = listOf(tx) + st.transactions.take(44)
            )
        }
        if (createdTx != null) {
            _selectedReceipt.value = createdTx
            _activeModal.value = ActiveModal.RECEIPT
        }
        autosaveNow(syncCloud = false)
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
            val emp = st.employees.firstOrNull { it.id == employeeId } ?: return@update st
            if (emp.assignedJobId != null) {
                postBanner("${emp.name} sedang mengerjakan tugas lain.")
                return@update st
            }
            st.copy(
                jobs = st.jobs.map { if (it.id == jobId) it.copy(assignedEmployeeId = employeeId, status = JobStatus.IN_PROGRESS) else it },
                employees = st.employees.map { if (it.id == employeeId) it.copy(assignedJobId = jobId) else it },
                notifications = listOf("${emp.name} ditugaskan menangani pesanan!") + st.notifications.take(14)
            )
        }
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
            cur.copy(
                balance = cur.balance - vehicle.cost,
                todayExpenses = cur.todayExpenses + vehicle.cost,
                ownedVehicle = vehicle,
                notifications = listOf("Kendaraan operasional baru: ${vehicle.displayName}!") + cur.notifications.take(14)
            )
        }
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

    fun rotateCamera() {
        audioManager.playSfx(SoundEffect.UI_CLICK)
        _cameraYaw.update { (it + 90f) % 360f }
    }

    fun cycleZoom() {
        _cameraZoom.update { z ->
            when {
                z < 0.85f -> 1.0f
                z < 1.2f -> 1.28f
                else -> 0.78f
            }
        }
    }

    fun showDialogue(
        speakerName: String,
        speakerRole: String,
        emotion: String,
        text: String,
        isPhoneCall: Boolean = false,
        voiceType: String = "derrex"
    ) {
        _activeDialogue.value = DialogueEntry(speakerName, speakerRole, emotion, text, isPhoneCall, voiceType)
        audioManager.speakDialogue(text, voiceType)
    }

    fun dismissDialogue() {
        audioManager.stopVoice()
        _activeDialogue.value = null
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
