package com.example

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.ai.NayrexAiService
import com.example.audio.VoiceAndAudioManager
import com.example.data.SaveRepository
import com.example.engine3d.NayrexGlRenderer
import com.example.model.*
import com.example.viewmodel.ActiveModal
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.NanayQuestEngine
import com.example.viewmodel.PendingDerrexWalkRequest
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NanayQuestTest {

    private lateinit var context: Context
    private lateinit var saveRepo: SaveRepository
    private lateinit var audioManager: VoiceAndAudioManager
    private lateinit var vm: GameViewModel

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        val auth = FirebaseAuth.getInstance()
        saveRepo = SaveRepository(context, db, auth)
        audioManager = VoiceAndAudioManager(context)
        vm = GameViewModel(
            saveRepository = saveRepo,
            aiService = NayrexAiService(),
            audioManager = audioManager,
            currentUserId = ""
        )
        vm.setAppPaused(true)
        vm.setSimSpeed(0)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @After
    fun tearDown() {
        audioManager.release()
    }

    private fun startFreshSaveAndSkipTutorial(slotId: String = "slot_test_1") {
        vm.startNewGame(slotId = slotId, difficultyLabel = "Normal", startTutorial = false)
        vm.dismissDialogue()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun injectStateForNanayTest(transform: (GameState) -> GameState) {
        val current = vm.gameState.value
        val modified = transform(current)
        val json = saveRepo.serializeState(modified)
        val slot = com.example.data.LocalSaveSlot(
            id = "slot_injected",
            slotName = "Injected",
            companyName = modified.companyName,
            day = modified.day.toLong(),
            balance = modified.balance,
            activeCustomers = modified.activeCustomersCount,
            updatedAtMillis = System.currentTimeMillis(),
            stateJson = json
        )
        vm.loadLocalSlot(slot)
        vm.setSimSpeed(0)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `1 and 2 - new save schedules chapter 1 on random day within valid bounds across saves`() {
        val scheduledDays = mutableSetOf<Int>()
        for (i in 1..6) {
            val q = NanayQuestEngine.initNanayScheduleForNewSave(seed = 10000L * i + i * 733L)
            assertTrue(
                "Scheduled day ${q.chapter1ScheduledDay} out of bounds",
                q.chapter1ScheduledDay in NanayQuestEngine.MIN_FIRST_CHAPTER_DAY..NanayQuestEngine.MAX_FIRST_CHAPTER_DAY
            )
            assertFalse("Secret quest must stay hidden initially", q.isSecretDiscovered)
            assertEquals(NanayRelationshipStage.STRANGER, q.relationshipStage)
            scheduledDays += q.chapter1ScheduledDay
        }
        assertTrue("Different seeds should produce varied random trigger days", scheduledDays.size > 1)
    }

    @Test
    fun `3 - schedule and nanay state persist across serialize reload without resetting`() {
        val orig = GameState(
            day = 18,
            nanayQuest = NanayQuestState(
                scheduleSeed = 987654L,
                chapter1ScheduledDay = 24,
                nextVisitScheduledDay = 24,
                highestCompletedChapter = 2,
                relationshipStage = NanayRelationshipStage.FRIEND,
                affection = 32,
                meetingsCount = 2,
                isSecretDiscovered = true
            )
        )
        val json = saveRepo.serializeState(orig)
        val restored = saveRepo.deserializeState(json)
        assertNotNull(restored)
        assertEquals(24, restored!!.nanayQuest.chapter1ScheduledDay)
        assertEquals(987654L, restored.nanayQuest.scheduleSeed)
        assertEquals(2, restored.nanayQuest.highestCompletedChapter)
        assertEquals(NanayRelationshipStage.FRIEND, restored.nanayQuest.relationshipStage)
        assertEquals(32, restored.nanayQuest.affection)
        assertTrue(restored.nanayQuest.isSecretDiscovered)

        // Ensure schedule initializer preserves existing valid schedule on reload
        val ensured = NanayQuestEngine.ensureScheduleInitialized(restored, fallbackSeed = 11111L)
        assertEquals(24, ensured.chapter1ScheduledDay)
        assertEquals(987654L, ensured.scheduleSeed)
    }

    @Test
    fun `4 and 5 - persistent Nanay NPC identity and outside door entrance`() {
        startFreshSaveAndSkipTutorial()
        val scheduledDay = vm.gameState.value.nanayQuest.chapter1ScheduledDay

        injectStateForNanayTest { st ->
            st.copy(day = scheduledDay, minuteOfDay = 9 * 60)
        }

        val triggered = vm.tryTriggerScheduledNanayArrival()
        assertTrue("Nanay should arrive on scheduled Chapter 1 day", triggered)
        val nanay = vm.npcAgents.value.firstOrNull { it.isNanaySpecial }
        assertNotNull(nanay)
        assertEquals(NanayQuestEngine.NANAY_NPC_ID, nanay!!.id)
        assertEquals("Nanay", nanay.name)
        assertTrue(nanay.isFemale)
        assertEquals(NpcAgeGroup.ADULT, nanay.ageGroup)
        assertEquals(NpcState.ARRIVING, nanay.state)
        assertTrue("Nanay should spawn outside the entrance door", nanay.x < -vm.gameState.value.officeLevel.halfWidth)

        // Generic random NPCs must never impersonate Nanay
        val genericNpcs = vm.npcAgents.value.filter { !it.isNanaySpecial }
        assertTrue(genericNpcs.none { it.name == "Nanay" || it.id == NanayQuestEngine.NANAY_NPC_ID })
    }

    @Test
    fun `6 and 7 - cashier present greets Nanay and requests smooth Derrex walk without teleport`() {
        startFreshSaveAndSkipTutorial()
        val scheduledDay = vm.gameState.value.nanayQuest.chapter1ScheduledDay
        val cashier = Employee(
            id = "emp_kasir_1",
            name = "Mbak Rina",
            role = EmployeeRole.CASHIER,
            weeklySalary = 450_000L,
            skill = 82,
            speed = 80
        )
        injectStateForNanayTest { st ->
            st.copy(
                day = scheduledDay,
                minuteOfDay = 9 * 60 + 15,
                employees = listOf(cashier)
            )
        }

        val receivedWalks = mutableListOf<PendingDerrexWalkRequest>()
        val collectScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate)
        val collectJob = collectScope.launch {
            vm.derrexWalkRequests.collect { receivedWalks += it }
        }

        assertTrue(vm.tryTriggerScheduledNanayArrival())
        // Tick until Nanay enters, reaches counter, and interacts (Cashier calls Derrex + Nanay moves to seat)
        var walkRequested = false
        for (tick in 0..80) {
            vm.tickNpcCustomerAgents()
            shadowOf(Looper.getMainLooper()).idle()
            val nanay = vm.npcAgents.value.firstOrNull { it.isNanaySpecial }
            if (nanay != null && (nanay.nanayActivity == NanayActivityMode.WAITING_SEATED || nanay.state == NpcState.WAITING)) {
                walkRequested = true
                break
            }
        }
        collectJob.cancel()
        assertTrue("With Cashier on duty, Nanay should sit politely at waiting area", walkRequested)
        assertTrue("Derrex walk request to nanay_counter must be emitted", receivedWalks.any { it.actionTag == "nanay_counter" })
        assertTrue(vm.gameState.value.notifications.any { it.contains("Kak Nanay") && it.contains("Mbak Rina") })

        // Verify smooth walk on NayrexGlRenderer (never teleports immediately when far away)
        val renderer = NayrexGlRenderer()
        var callbackFired = false
        renderer.walkToStation(-1.35f, 1.35f, 180f) { callbackFired = true }
        assertTrue("Renderer must enter smooth auto-walk rather than teleporting", renderer.isWalkingAuto)
        assertFalse("Arrival callback must wait until Derrex actually walks to station", callbackFired)
    }

    @Test
    fun `8 - casual visit dialogues adapt to context and do not repeat immediately`() {
        val base = GameState(
            day = 30,
            minuteOfDay = 9 * 60,
            weather = WeatherType.STORM,
            inventory = InventoryState(routers = 0, fiberCables = 0, connectors = 5, modems = 1),
            nanayQuest = NanayQuestState(
                isSecretDiscovered = true,
                highestCompletedChapter = 3,
                relationshipStage = NanayRelationshipStage.CLOSE,
                affection = 50
            )
        )
        val (key1, entries1) = NanayQuestEngine.buildCasualVisitDialogue(base)
        assertTrue(entries1.isNotEmpty())
        val (key2, entries2) = NanayQuestEngine.buildCasualVisitDialogue(
            base.copy(nanayQuest = base.nanayQuest.copy(lastSpokenContextKey = key1))
        )
        assertTrue(entries2.isNotEmpty())
        assertNotEquals("Consecutive casual visits must pick a different dialogue context", key1, key2)
    }

    @Test
    fun `9 and 10 - branching choices update affection cleanly and chapter preconditions prevent skipping`() {
        val blockedCh4 = GameState(
            nanayQuest = NanayQuestState(
                isSecretDiscovered = true,
                highestCompletedChapter = 1,
                relationshipStage = NanayRelationshipStage.ACQUAINTANCE,
                affection = 15,
                meetingsCount = 1
            )
        )
        assertFalse("Cannot skip straight to Chapter 4", NanayQuestEngine.canStartChapter(blockedCh4, 4))
        assertFalse("Cannot skip straight to Chapter 6", NanayQuestEngine.canStartChapter(blockedCh4, 6))
        assertTrue("Chapter 2 is next eligible", NanayQuestEngine.canStartChapter(blockedCh4, 2))

        // Run Chapter 1 dialogue + choice flow
        startFreshSaveAndSkipTutorial()
        val ch1Day = vm.gameState.value.nanayQuest.chapter1ScheduledDay
        injectStateForNanayTest { it.copy(day = ch1Day, minuteOfDay = 10 * 60) }
        assertTrue(vm.tryTriggerScheduledNanayArrival())
        vm.meetNanayInOffice()
        vm.onDerrexArrivedAtNanayCounter()
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(vm.gameState.value.nanayQuest.isSecretDiscovered)
        assertNotNull(vm.activeDialogue.value)
        // Advance past greeting to choice node
        while (vm.activeDialogue.value != null && vm.activeDialogue.value!!.choices.isEmpty()) {
            vm.dismissDialogue()
        }
        val choiceEntry = vm.activeDialogue.value
        assertNotNull(choiceEntry)
        assertTrue(choiceEntry!!.choices.isNotEmpty())
        val picked = choiceEntry.choices.first()
        vm.selectDialogueChoice(picked)
        assertEquals(picked.id, vm.gameState.value.nanayQuest.dialogChoices[choiceEntry.storyTag])
        assertTrue(vm.gameState.value.nanayQuest.affection >= picked.affectionDelta)
        vm.dismissDialogue()
        assertEquals(1, vm.gameState.value.nanayQuest.highestCompletedChapter)
        assertEquals(NanayRelationshipStage.ACQUAINTANCE, vm.gameState.value.nanayQuest.relationshipStage)
    }

    @Test
    fun `11 - chapter 5 partner assists grant balanced daily bonuses without replacing hired employees`() {
        startFreshSaveAndSkipTutorial()
        val emp = Employee("emp_t1", "Budi Teknisi", EmployeeRole.INSTALL_TECH, 500_000L, 80, 80)
        injectStateForNanayTest { st ->
            st.copy(
                day = 40,
                employees = listOf(emp),
                customers = listOf(
                    Customer(
                        id = "c1",
                        name = "Pak Eko",
                        zone = ServiceZone.PERKAMPUNGAN,
                        houseIndex = 0,
                        packageId = "pkg_family",
                        monthlyFee = 180_000L,
                        hasUnpaidBill = true
                    )
                ),
                nanayQuest = st.nanayQuest.copy(
                    isSecretDiscovered = true,
                    highestCompletedChapter = 5,
                    relationshipStage = NanayRelationshipStage.DATING,
                    affection = 82
                )
            )
        }
        val balBefore = vm.gameState.value.balance
        val connBefore = vm.gameState.value.inventory.connectors
        val repBefore = vm.gameState.value.reputation

        assertTrue(vm.performNanayAssist("admin"))
        assertFalse("Admin assist only once per day", vm.performNanayAssist("admin"))
        assertTrue(vm.performNanayAssist("stock"))
        assertTrue(vm.performNanayAssist("customer"))

        val after = vm.gameState.value
        assertEquals(balBefore + 140_000L, after.balance)
        assertEquals(connBefore + 2, after.inventory.connectors)
        assertEquals(repBefore + 2, after.reputation)
        assertEquals("Partner assists must not delete or replace hired staff", 1, after.employees.size)
        assertFalse(after.customers.first().hasUnpaidBill)
    }

    @Test
    fun `12 13 and 14 - wedding prep ceremony marriage persistence and post-marriage anniversary`() {
        startFreshSaveAndSkipTutorial()
        injectStateForNanayTest { st ->
            st.copy(
                day = 52,
                balance = 12_000_000L,
                officeLevel = OfficeLevel.LEVEL_2,
                reputation = 75,
                nanayQuest = st.nanayQuest.copy(
                    isSecretDiscovered = true,
                    highestCompletedChapter = 5,
                    relationshipStage = NanayRelationshipStage.DATING,
                    affection = 88,
                    meetingsCount = 7
                )
            )
        }

        vm.chooseWeddingDate(daysAhead = 1)
        vm.chooseWeddingVenue(NanayQuestEngine.weddingVenueOptions.first())
        assertTrue(vm.payWeddingBudget())
        vm.toggleWeddingInvite(NanayQuestEngine.weddingInviteTargets.first())

        assertTrue(vm.launchWeddingCeremony())
        assertEquals(ActiveModal.WEDDING_CUTSCENE, vm.activeModal.value)
        vm.completeWeddingCutscene()

        val marriedState = vm.gameState.value
        assertEquals(ActiveModal.NONE, vm.activeModal.value)
        assertTrue(marriedState.nanayQuest.isMarried)
        assertEquals(NanayRelationshipStage.MARRIED, marriedState.nanayQuest.relationshipStage)
        assertTrue(marriedState.nanayQuest.weddingPhotoUnlocked)
        assertEquals(52, marriedState.nanayQuest.marriedDay)

        // Persist across save reload
        val json = saveRepo.serializeState(marriedState)
        val reloaded = saveRepo.deserializeState(json)!!
        assertTrue(reloaded.nanayQuest.isMarried)
        assertEquals(52, reloaded.nanayQuest.marriedDay)
        assertEquals(NanayRelationshipStage.MARRIED, reloaded.nanayQuest.relationshipStage)

        // Post-marriage monthly anniversary (Day 52 + 30 = Day 82)
        val annivState = reloaded.copy(day = 82, minuteOfDay = 10 * 60)
        val (annivKey, annivDialogue) = NanayQuestEngine.buildCasualVisitDialogue(annivState)
        assertTrue(annivKey.startsWith("anniversary_"))
        assertTrue(annivDialogue.first().text.contains("hari jadi pernikahan"))
    }

    @Test
    fun `15 - normal NPC customer queue and regular cashier transactions stay unaffected`() {
        startFreshSaveAndSkipTutorial()
        val cashier = Employee("emp_kasir", "Sari Kasir", EmployeeRole.CASHIER, 450_000L, 85, 85)
        injectStateForNanayTest { st ->
            st.copy(
                day = 3, // Well before Nanay arrives
                minuteOfDay = 10 * 60,
                employees = listOf(cashier)
            )
        }
        val balBefore = vm.gameState.value.balance
        // Tick simulation until at least one regular NPC finishes transaction & pays
        var txOccurred = false
        for (tick in 0..180) {
            vm.tickNpcCustomerAgents()
            if (vm.gameState.value.balance > balBefore) {
                txOccurred = true
                break
            }
        }
        assertTrue("Regular customer queue at cashier should complete transactions normally", txOccurred)
        assertFalse("Secret quest remains hidden during early regular gameplay", vm.gameState.value.nanayQuest.isSecretDiscovered)
    }
}
