package com.example.engine3d

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.GameState
import com.example.model.VehicleLogisticsState
import com.example.model.VehicleType
import com.example.model.WeatherType
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GlbAssetIntegrationTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        GlbAssetRegistry.init(context)
    }

    @Test
    fun `all 18 glb assets exist and are mapped cleanly`() {
        val discovered = GlbAssetRegistry.getDiscoveredFiles()
        val expected = GlbAssetRegistry.mappingTable.map { it.fileName }.sorted()
        assertEquals(18, discovered.size)
        assertEquals(expected, discovered)
        assertTrue(GlbAssetRegistry.mappingTable.all { it.status == GlbIntegrationStatus.INTEGRATED })
    }

    @Test
    fun `character skeleton matches non-tpose idle walk carrying and skins symmetrically`() {
        val charModel = GlbAssetRegistry.getCharacterModel()
        val idleModel = GlbAssetRegistry.getIdleAnimModel()
        val walkModel = GlbAssetRegistry.getWalkAnimModel()
        assertNotNull(charModel)
        assertNotNull(idleModel)
        assertNotNull(walkModel)

        val idleClip = idleModel!!.findAnimation("Idle")
        val walkClip = walkModel!!.findAnimation("Walk")
        assertNotNull(idleClip)
        assertNotNull(walkClip)
        assertNotEquals("0.Targeting Pose", idleClip!!.name)
        assertNotEquals("0.Targeting Pose", walkClip!!.name)
        assertTrue("Idle clip must animate over >0.05s", idleClip.durationSec > 0.05f)
        assertTrue("Walk clip must animate over >0.05s", walkClip.durationSec > 0.05f)

        val reportIdle = GlbAnimator.checkSkeletonCompatibility(charModel!!, idleModel)
        val reportWalk = GlbAnimator.checkSkeletonCompatibility(charModel, walkModel)
        assertTrue("Idle skeleton mismatch: ${reportIdle.missingBones}", reportIdle.compatible)
        assertTrue("Walk skeleton mismatch: ${reportWalk.missingBones}", reportWalk.compatible)
        assertEquals(45, reportIdle.matchedBones)
        assertEquals(45, reportWalk.matchedBones)

        val scratch = GlbAnimator.SkinnedPoseScratch(maxNodes = 64, maxVerts = 2048, maxJoints = 64)
        for (pose in listOf("idle", "typing", "carrying", "sweeping", "inspect_rack")) {
            val blend = when (pose) {
                "idle" -> 0.5f
                "carrying" -> 1.0f // Must lock arms forward onto carried router even while walking at full speed
                else -> 0f
            }
            val sorted = GlbAnimator.evaluateAndSkinCharacter(
                charModel = charModel,
                idleClip = idleClip,
                walkClip = walkClip,
                idleSourceNodes = idleModel.nodes,
                walkSourceNodes = walkModel.nodes,
                animTimeSec = 0.65f,
                walkSpeedFactor = blend,
                pose = pose,
                isSpeaking = true,
                scratch = scratch
            )
            assertNotNull(sorted)
            assertTrue(sorted!!.vertexCount > 0)
            for (i in 0 until sorted.vertexCount * 8) {
                assertTrue("Non-finite vertex float at $i", scratch.outFloats[i].isFinite())
            }
            assertNotNull(GlbAnimator.getBoneWorldMatrix(charModel, scratch, "Head"))

            if (pose == "typing" || pose == "carrying") {
                val leftHand = GlbAnimator.getBoneWorldMatrix(charModel, scratch, "LeftHand")!!
                val rightHand = GlbAnimator.getBoneWorldMatrix(charModel, scratch, "RightHand")!!
                // Both hands must be raised forward (+Z) and symmetric in height (Y), never swinging in walk/T-pose
                assertTrue("LeftHand should reach forward in $pose, z=${leftHand[14]}", leftHand[14] > 0.1f)
                assertTrue("RightHand should reach forward in $pose, z=${rightHand[14]}", rightHand[14] > 0.1f)
                assertTrue("Hands should be at comparable height in $pose", abs(leftHand[13] - rightHand[13]) < 0.25f)
                if (pose == "carrying") {
                    val handSpanX = abs(leftHand[12] - rightHand[12])
                    assertTrue("Carrying hand span should cradle router cleanly: $handSpanX", handSpanX in 0.05f..0.95f)
                }
            }
        }
    }

    @Test
    fun `hand tool router pcb resistor boxes new workshop props and split vehicles fit cleanly`() {
        val hand = GlbAssetRegistry.getHandModel()
        assertNotNull(hand)
        val handScratch = GlbAnimator.SkinnedPoseScratch(maxNodes = 40, maxVerts = 2048, maxJoints = 32)
        val handEval = GlbAnimator.evaluateAndSkinHand(hand!!, gripCurl = 0.9f, animPhaseNorm = 0.4f, toolSpinDeg = 120f, scratch = handScratch)
        assertNotNull(handEval)
        assertTrue(handEval!!.first.vertexCount > 0)

        val rightRepairHand = GlbAssetRegistry.getRepairRightHandModel()
        assertNotNull(rightRepairHand)
        assertTrue((rightRepairHand?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)

        assertTrue((GlbAssetRegistry.getScrewdriverModel()?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)
        val resModel = GlbAssetRegistry.getResistorModel()
        assertTrue((resModel?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)
        assertTrue((GlbAssetRegistry.getRouterClosedModel()?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)
        assertTrue((GlbAssetRegistry.getRouterInternalCradleModel()?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)
        assertTrue((GlbAssetRegistry.getRouterTopCoverModel()?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)

        val pcbBoard = GlbAssetRegistry.getPcbBoardModel()
        val pcbCap = GlbAssetRegistry.getPcbCapacitorModel()
        val pcbIc = GlbAssetRegistry.getPcbIcModel()
        val pcbConn = GlbAssetRegistry.getPcbConnectorModel()
        assertTrue((pcbBoard?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)
        assertTrue((pcbCap?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)
        assertTrue((pcbIc?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)
        assertTrue((pcbConn?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)
        assertTrue((GlbAssetRegistry.getPcbTerminalStripModel()?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)
        assertTrue((GlbAssetRegistry.getPcbJumperWireModel()?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)

        // Disassembled PCB parts must fit proportionally inside the router housing
        val capS = Model3dDrawer.fitGlbBoxScale(pcbCap!!, 0.080f, 0.128f, 0.080f)
        val resS = Model3dDrawer.fitGlbBoxScale(resModel!!, 0.135f, 0.028f, 0.028f)
        val icS = Model3dDrawer.fitGlbBoxScale(pcbIc!!, 0.20f, 0.044f, 0.125f)
        val connS = Model3dDrawer.fitGlbBoxScale(pcbConn!!, 0.105f, 0.062f, 0.115f)
        assertTrue("Capacitor height oversized: ${pcbCap.sizeY * capS}", pcbCap.sizeY * capS <= 0.13f)
        assertTrue("Resistor length oversized: ${resModel.sizeX * resS}", resModel.sizeX * resS <= 0.14f)
        assertTrue("IC width oversized: ${pcbIc.sizeX * icS}", pcbIc.sizeX * icS <= 0.21f)
        assertTrue("Connector width oversized: ${pcbConn.sizeZ * connS}", pcbConn.sizeZ * connS <= 0.12f)

        // New workshop props & wall clock
        assertTrue((GlbAssetRegistry.getFanBodyModel()?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)
        assertTrue((GlbAssetRegistry.getFanBladesModel()?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)
        assertTrue((GlbAssetRegistry.getBaksoChairModel()?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)
        assertTrue((GlbAssetRegistry.getWaterDispenserModel()?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)
        assertTrue((GlbAssetRegistry.getCorkboardModel()?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)
        assertTrue((GlbAssetRegistry.getWallClockBodyModel()?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)
        assertTrue((GlbAssetRegistry.getMotherboardModel()?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)

        // Split vehicles from low_poly_vehicle_mini_pack_7.glb must each be single isolated vehicles, never the merged grid
        for (i in GlbAssetRegistry.exteriorVehicleNodeNames.indices) {
            val veh = GlbAssetRegistry.getVehiclePackModel(i)
            assertNotNull("Missing split vehicle $i", veh)
            assertTrue("Empty split vehicle $i", (veh!!.subMeshes.sumOf { it.vertexCount }) > 0)
            assertTrue("Vehicle $i looks merged in X (${veh.sizeX})", veh.sizeX < 5.0f)
            assertTrue("Vehicle $i looks merged in Z (${veh.sizeZ})", veh.sizeZ < 9.0f)
            val vs = Model3dDrawer.fitGlbBoxScale(veh, 1.05f, 1.08f, 2.15f)
            assertTrue(veh.sizeX * vs <= 1.06f)
            assertTrue(veh.sizeZ * vs <= 2.16f)
        }

        for (i in 0 until 10) {
            val box = GlbAssetRegistry.getBoxModel(i)
            assertNotNull("Missing box variant $i", box)
            assertTrue("Empty box variant $i", (box!!.subMeshes.sumOf { it.vertexCount }) > 0)
            val s = Model3dDrawer.fitGlbBoxScale(box, 0.44f, 0.32f, 0.34f)
            assertTrue("Box $i scaled X exceeds rack shelf", box.sizeX * s <= 0.441f)
            assertTrue("Box $i scaled Y exceeds rack shelf", box.sizeY * s <= 0.321f)
            assertTrue("Box $i scaled Z exceeds rack shelf", box.sizeZ * s <= 0.341f)
        }
        for (prop in listOf("Cube.020", "Cube.016", "Cube.021", "Cube.004", "Cube.022", "Cube.023", "Cube.007", "Cylinder", "Cylinder.006", "Cube.11647")) {
            assertTrue("Missing office prop $prop", (GlbAssetRegistry.getOfficeProp(prop)?.subMeshes?.sumOf { it.vertexCount } ?: 0) > 0)
        }
    }

    @Test
    fun `vehicle logistics calculations and legacy json save deserialization stay valid`() {
        val state = GameState(
            ownedVehicle = VehicleType.TECH_VAN,
            weather = WeatherType.RAINY,
            vehicleLogistics = VehicleLogisticsState(
                engineUpgradeLevel = 3,
                cargoUpgradeLevel = 2,
                fuelTankLevel = 2,
                fuelPercent = 80f,
                loadedRouters = 3,
                loadedCables = 5
            )
        )
        val footState = GameState(ownedVehicle = VehicleType.FOOT, weather = WeatherType.RAINY)
        assertTrue(state.maxVehicleRouterCapacity > VehicleType.TECH_VAN.baseRouterCapacity)
        assertTrue(state.maxVehicleCableCapacity > VehicleType.TECH_VAN.baseCableCapacity)
        assertTrue(state.effectiveVehicleSpeedBoost > VehicleType.TECH_VAN.travelSpeedBoost)
        assertTrue(state.estimatedFieldTravelMinutes < footState.estimatedFieldTravelMinutes)

        // Legacy minimal save JSON missing newer fields must deserialize without crashing
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(GameState::class.java)
        val legacy = adapter.fromJson("""{"day":3,"balance":8500000}""")
        assertNotNull(legacy)
        assertEquals(3, legacy!!.day)
        assertEquals(8_500_000L, legacy.balance)
        assertEquals(VehicleType.FOOT, legacy.ownedVehicle)
        assertEquals(100f, legacy.vehicleLogistics.fuelPercent, 0.01f)
    }
}

