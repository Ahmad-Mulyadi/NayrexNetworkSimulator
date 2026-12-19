package com.example.engine3d

import android.content.Context
import android.util.Log
import java.util.concurrent.ConcurrentHashMap

enum class GlbIntegrationStatus {
    PENDING,
    INTEGRATED,
    NOT_USED_INTENTIONALLY,
    FALLBACK_ONLY
}

data class GlbAssetEntry(
    val fileName: String,
    val assetPath: String,
    val role: String,
    val targetGameObject: String,
    val status: GlbIntegrationStatus
)

/**
 * Centralized GLB Repository Scanner, Parsed Asset Cache & Integration Audit Registry.
 * Loads all 10 .glb models from `assets/models/` cleanly without duplicating geometry.
 */
object GlbAssetRegistry {

    private const val TAG = "NayrexGlbRegistry"
    private const val MODELS_DIR = "models"

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var discoveredFiles: List<String> = emptyList()

    private val rawCache = ConcurrentHashMap<String, GlbLoader.ParsedGlbRaw>()
    private val modelCache = ConcurrentHashMap<String, GlbModelData>()
    private val missingWarned = ConcurrentHashMap.newKeySet<String>()

    val mappingTable: List<GlbAssetEntry> = listOf(
        GlbAssetEntry("hand_lowpoly.glb", "models/hand_lowpoly.glb", "Rigged technician hand + Action animation", "3D Workbench Fallback Hand", GlbIntegrationStatus.INTEGRATED),
        GlbAssetEntry("Low Poly Right Hand by Raziq Brown - cl8ax5B13cp.glb", "models/Low Poly Right Hand by Raziq Brown - cl8ax5B13cp.glb", "Low-poly right hand + Nayrex sleeve for Servis Mode", "3D Workbench Right Hand Only", GlbIntegrationStatus.INTEGRATED),
        GlbAssetEntry("screwdriver.glb", "models/screwdriver.glb", "Main 3D precision screwdriver", "Screwdriver Tool / Hand Socket / Screw Minigame", GlbIntegrationStatus.INTEGRATED),
        GlbAssetEntry("lowpoly_resistor.glb", "models/lowpoly_resistor.glb", "3D axial resistor (6 color-band/lead parts)", "PCB Resistors (R04, R11) & Component Replace", GlbIntegrationStatus.INTEGRATED),
        GlbAssetEntry("router_with_antennas.glb", "models/router_with_antennas.glb", "Main 3D WiFi router + 1024px texture", "Workbench Router, Showcase, Preview, Field & Carried", GlbIntegrationStatus.INTEGRATED),
        GlbAssetEntry("character-large.glb", "models/character-large.glb", "Base skinned character rig (45 bones)", "Derrex, Employees, Customers & Pedestrians", GlbIntegrationStatus.INTEGRATED),
        GlbAssetEntry("idle.glb", "models/idle.glb", "Idle skeletal animation clip", "Idle State & Crossfade Animation", GlbIntegrationStatus.INTEGRATED),
        GlbAssetEntry("walk.glb", "models/walk.glb", "Walk skeletal animation clip", "Walk State & Crossfade Animation", GlbIntegrationStatus.INTEGRATED),
        GlbAssetEntry("circiut_kit.glb", "models/circiut_kit.glb", "PCB board + SoC + capacitors + connectors + wires", "Router Internal PCB & Electronic Parts", GlbIntegrationStatus.INTEGRATED),
        GlbAssetEntry("free_pack_-_boxes.glb", "models/free_pack_-_boxes.glb", "10 cardboard shipping/storage boxes + Boxesz_M tex", "Workshop Supply Rack, Floor Stacks & Sidewalk Boxes", GlbIntegrationStatus.INTEGRATED),
        GlbAssetEntry("60s_office_props.glb", "models/60s_office_props.glb", "Desks, swivel chairs, cabinets, terminal, mug, art", "Office Furniture & Workshop Props", GlbIntegrationStatus.INTEGRATED),
        GlbAssetEntry("kipas_angin.glb", "models/kipas_angin.glb", "Standing fan body + spinning rotor blades", "Workshop Standing Fan & Service Bay Fan", GlbIntegrationStatus.INTEGRATED),
        GlbAssetEntry("kursi_bakso.glb", "models/kursi_bakso.glb", "Indonesian plastic customer waiting stool", "Customer Waiting Chairs", GlbIntegrationStatus.INTEGRATED),
        GlbAssetEntry("water_dispenser.glb", "models/water_dispenser.glb", "Floor water dispenser with 19L galon", "Workshop Water Dispenser Between Rack & Bench", GlbIntegrationStatus.INTEGRATED),
        GlbAssetEntry("corkboard.glb", "models/corkboard.glb", "Pinned corkboard with notes, map & photos", "Workshop Notice Board & Promo Board", GlbIntegrationStatus.INTEGRATED),
        GlbAssetEntry("low_poly_vehicle_mini_pack_7.glb", "models/low_poly_vehicle_mini_pack_7.glb", "Multi-vehicle exterior traffic pack split per node", "Exterior Street Passing Vehicles", GlbIntegrationStatus.INTEGRATED),
        GlbAssetEntry("classic_wallschool_clock_black_and_white..glb", "models/classic_wallschool_clock_black_and_white..glb", "Classic round analog wall clock dial", "In-Game Wall Clock Synced to Clock Time", GlbIntegrationStatus.INTEGRATED),
        GlbAssetEntry("motherboard.glb", "models/motherboard.glb", "Detailed PCB motherboard with RAM, CPU fan & WiFi antennas", "Workshop Spare Motherboard Prop", GlbIntegrationStatus.INTEGRATED)
    )

    val exteriorVehicleNodeNames: List<String> = listOf(
        "van.001", "van.003", "van.007", "van.012", "van.025", "van.026"
    )

    private val fanBladeSubMeshes = setOf(
        "Cylinder.003_Material.002_0",
        "Cylinder.004_Material.002_0",
        "Cylinder.005_Material.002_0",
        "Cylinder.006_Material.004_0"
    )

    private val wallClockBodySubMeshes = setOf(
        "Cercle_Material_0",
        "Cercle.001__0",
        "Cube.004_Material_0"
    )

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
            discoveredFiles = try {
                appContext!!.assets.list(MODELS_DIR)?.filter { it.endsWith(".glb", ignoreCase = true) }?.sorted() ?: emptyList()
            } catch (t: Throwable) {
                Log.w(TAG, "Failed scanning assets/$MODELS_DIR: ${t.message}")
                emptyList()
            }
            Log.i(TAG, "Discovered ${discoveredFiles.size} GLB assets in assets/$MODELS_DIR: $discoveredFiles")
        }
    }

    fun getDiscoveredFiles(): List<String> = discoveredFiles

    fun isInitialized(): Boolean = appContext != null

    fun prewarmCoreModels() {
        getCharacterModel()
        getIdleAnimModel()
        getWalkAnimModel()
        getRouterClosedModel()
        getRouterInternalCradleModel()
        getRouterTopCoverModel()
        getResistorModel()
        getScrewdriverModel()
        getHandModel()
        getRepairRightHandModel()
        getPcbBoardModel()
        getPcbCapacitorModel()
        getPcbIcModel()
        getPcbConnectorModel()
        getFanBodyModel()
        getFanBladesModel()
        getBaksoChairModel()
        getWaterDispenserModel()
        getCorkboardModel()
        getWallClockBodyModel()
        getMotherboardModel()
        exteriorVehicleNodeNames.indices.forEach { getVehiclePackModel(it) }
    }

    private fun getRaw(fileName: String): GlbLoader.ParsedGlbRaw? {
        rawCache[fileName]?.let { return it }
        val ctx = appContext ?: return null
        return try {
            ctx.assets.open("$MODELS_DIR/$fileName").use { stream ->
                val raw = GlbLoader.readRaw(fileName, stream)
                rawCache[fileName] = raw
                raw
            }
        } catch (t: Throwable) {
            if (missingWarned.add(fileName)) {
                Log.e(TAG, "Failed loading GLB '$fileName': ${t.message}")
            }
            null
        }
    }

    private fun getOrBuild(
        cacheKey: String,
        fileName: String,
        rootNodeFilter: String? = null,
        excludedSubMeshes: Set<String> = emptySet(),
        includedSubMeshes: Set<String>? = null,
        centerXZ: Boolean = false,
        zeroBottomY: Boolean = false,
        decodeImages: Boolean = true,
        maxImageDim: Int = 1024
    ): GlbModelData? {
        modelCache[cacheKey]?.let { return it }
        val raw = getRaw(fileName) ?: return null
        val built = GlbLoader.buildModel(
            raw = raw,
            rootNodeFilter = rootNodeFilter,
            excludedSubMeshes = excludedSubMeshes,
            includedSubMeshes = includedSubMeshes,
            bakeWorldTransform = true,
            centerXZ = centerXZ,
            zeroBottomY = zeroBottomY,
            decodeImages = decodeImages,
            maxImageDim = maxImageDim
        )
        modelCache[cacheKey] = built
        return built
    }

    fun getCharacterModel(): GlbModelData? = getOrBuild(
        cacheKey = "char_base",
        fileName = "character-large.glb",
        decodeImages = false
    )

    fun getIdleAnimModel(): GlbModelData? = getOrBuild(
        cacheKey = "anim_idle",
        fileName = "idle.glb",
        decodeImages = false
    )

    fun getWalkAnimModel(): GlbModelData? = getOrBuild(
        cacheKey = "anim_walk",
        fileName = "walk.glb",
        decodeImages = false
    )

    fun getSkeletonCompatibility(): SkeletonCompatibilityReport? {
        val c = getCharacterModel() ?: return null
        val idle = getIdleAnimModel() ?: return null
        return GlbAnimator.checkSkeletonCompatibility(c, idle)
    }

    fun getHandModel(): GlbModelData? = getOrBuild(
        cacheKey = "hand_lowpoly",
        fileName = "hand_lowpoly.glb",
        decodeImages = false
    )

    fun getRepairRightHandModel(): GlbModelData? = getOrBuild(
        cacheKey = "repair_right_hand",
        fileName = "Low Poly Right Hand by Raziq Brown - cl8ax5B13cp.glb",
        centerXZ = true,
        zeroBottomY = true,
        decodeImages = false
    )

    fun getScrewdriverModel(): GlbModelData? = getOrBuild(
        cacheKey = "screwdriver",
        fileName = "screwdriver.glb",
        centerXZ = true,
        zeroBottomY = false,
        decodeImages = false
    )

    fun getResistorModel(): GlbModelData? = getOrBuild(
        cacheKey = "lowpoly_resistor",
        fileName = "lowpoly_resistor.glb",
        centerXZ = true,
        zeroBottomY = true,
        decodeImages = false
    )

    fun getRouterClosedModel(): GlbModelData? = getOrBuild(
        cacheKey = "router_full",
        fileName = "router_with_antennas.glb",
        centerXZ = true,
        zeroBottomY = true,
        decodeImages = true,
        maxImageDim = 1024
    )

    fun getRouterInternalCradleModel(): GlbModelData? = getOrBuild(
        cacheKey = "router_cradle",
        fileName = "router_with_antennas.glb",
        excludedSubMeshes = setOf("Object_5"),
        centerXZ = false,
        zeroBottomY = false,
        decodeImages = true,
        maxImageDim = 1024
    )

    fun getRouterTopCoverModel(): GlbModelData? = getOrBuild(
        cacheKey = "router_cover",
        fileName = "router_with_antennas.glb",
        includedSubMeshes = setOf("Object_5"),
        centerXZ = true,
        zeroBottomY = true,
        decodeImages = true,
        maxImageDim = 1024
    )

    // --- Extracted PCB & Components from circiut_kit.glb ---
    fun getPcbBoardModel(): GlbModelData? = getOrBuild(
        cacheKey = "circuit_pcb_board",
        fileName = "circiut_kit.glb",
        rootNodeFilter = "Cube_19",
        centerXZ = true,
        zeroBottomY = true,
        decodeImages = true,
        maxImageDim = 512
    )

    fun getPcbCapacitorModel(): GlbModelData? = getOrBuild(
        cacheKey = "circuit_cap",
        fileName = "circiut_kit.glb",
        rootNodeFilter = "Cylinder.002_8",
        centerXZ = true,
        zeroBottomY = true,
        decodeImages = true,
        maxImageDim = 512
    )

    fun getPcbIcModel(): GlbModelData? = getOrBuild(
        cacheKey = "circuit_ic",
        fileName = "circiut_kit.glb",
        rootNodeFilter = "Cube.005_15",
        centerXZ = true,
        zeroBottomY = true,
        decodeImages = true,
        maxImageDim = 512
    )

    fun getPcbConnectorModel(): GlbModelData? = getOrBuild(
        cacheKey = "circuit_conn",
        fileName = "circiut_kit.glb",
        rootNodeFilter = "Cube.016_11",
        centerXZ = true,
        zeroBottomY = true,
        decodeImages = true,
        maxImageDim = 512
    )

    fun getPcbTerminalStripModel(): GlbModelData? = getOrBuild(
        cacheKey = "circuit_terminal",
        fileName = "circiut_kit.glb",
        rootNodeFilter = "Cube.015_12",
        centerXZ = true,
        zeroBottomY = true,
        decodeImages = true,
        maxImageDim = 512
    )

    fun getPcbJumperWireModel(): GlbModelData? = getOrBuild(
        cacheKey = "circuit_wire",
        fileName = "circiut_kit.glb",
        rootNodeFilter = "NurbsPath_4",
        centerXZ = true,
        zeroBottomY = true,
        decodeImages = true,
        maxImageDim = 512
    )

    // --- Extracted Cardboard Boxes from free_pack_-_boxes.glb ---
    fun getBoxModel(variantIndex: Int): GlbModelData? {
        val idx = (variantIndex.mod(10)) + 1
        val numStr = idx.toString().padStart(2, '0')
        return getOrBuild(
            cacheKey = "box_$numStr",
            fileName = "free_pack_-_boxes.glb",
            rootNodeFilter = "SM_Boxes_$numStr",
            centerXZ = true,
            zeroBottomY = true,
            decodeImages = true,
            maxImageDim = 512
        )
    }

    // --- Extracted Props from 60s_office_props.glb ---
    fun getOfficeProp(nodeName: String): GlbModelData? = getOrBuild(
        cacheKey = "office60_$nodeName",
        fileName = "60s_office_props.glb",
        rootNodeFilter = nodeName,
        centerXZ = true,
        zeroBottomY = true,
        decodeImages = true,
        maxImageDim = 512
    )

    // --- Kipas Angin (body + separately animated rotor blades) ---
    fun getFanBodyModel(): GlbModelData? = getOrBuild(
        cacheKey = "kipas_angin_body",
        fileName = "kipas_angin.glb",
        excludedSubMeshes = fanBladeSubMeshes,
        centerXZ = true,
        zeroBottomY = true,
        decodeImages = false
    )

    fun getFanBladesModel(): GlbModelData? = getOrBuild(
        cacheKey = "kipas_angin_blades",
        fileName = "kipas_angin.glb",
        includedSubMeshes = fanBladeSubMeshes,
        centerXZ = false,
        zeroBottomY = false,
        decodeImages = false
    )

    // --- Kursi Bakso (Customer waiting stool) ---
    fun getBaksoChairModel(): GlbModelData? = getOrBuild(
        cacheKey = "kursi_bakso",
        fileName = "kursi_bakso.glb",
        centerXZ = true,
        zeroBottomY = true,
        decodeImages = true,
        maxImageDim = 512
    )

    // --- Water Dispenser (between supply rack & repair bench) ---
    fun getWaterDispenserModel(): GlbModelData? = getOrBuild(
        cacheKey = "water_dispenser",
        fileName = "water_dispenser.glb",
        centerXZ = true,
        zeroBottomY = true,
        decodeImages = true,
        maxImageDim = 512
    )

    // --- Corkboard (Workshop notice / promo board) ---
    fun getCorkboardModel(): GlbModelData? = getOrBuild(
        cacheKey = "corkboard",
        fileName = "corkboard.glb",
        centerXZ = true,
        zeroBottomY = true,
        decodeImages = true,
        maxImageDim = 512
    )

    // --- Classic Wall Clock body (without baked hands so hands sync with in-game time) ---
    fun getWallClockBodyModel(): GlbModelData? = getOrBuild(
        cacheKey = "classic_wall_clock_body",
        fileName = "classic_wallschool_clock_black_and_white..glb",
        includedSubMeshes = wallClockBodySubMeshes,
        centerXZ = true,
        zeroBottomY = false,
        decodeImages = false
    )

    // --- Detailed Motherboard prop ---
    fun getMotherboardModel(): GlbModelData? = getOrBuild(
        cacheKey = "motherboard",
        fileName = "motherboard.glb",
        centerXZ = true,
        zeroBottomY = true,
        decodeImages = true,
        maxImageDim = 512
    )

    // --- Exterior Vehicle Pack split individually per vehicle node ---
    fun getVehiclePackModel(variantIndex: Int): GlbModelData? {
        val nodeName = exteriorVehicleNodeNames[variantIndex.mod(exteriorVehicleNodeNames.size)]
        return getOrBuild(
            cacheKey = "veh_pack_$nodeName",
            fileName = "low_poly_vehicle_mini_pack_7.glb",
            rootNodeFilter = nodeName,
            centerXZ = true,
            zeroBottomY = true,
            decodeImages = true,
            maxImageDim = 512
        )
    }

    fun getVehiclePackModelByNode(nodeName: String): GlbModelData? = getOrBuild(
        cacheKey = "veh_pack_$nodeName",
        fileName = "low_poly_vehicle_mini_pack_7.glb",
        rootNodeFilter = nodeName,
        centerXZ = true,
        zeroBottomY = true,
        decodeImages = true,
        maxImageDim = 512
    )

    fun clearGpuIndependentCache() {
        modelCache.clear()
        rawCache.clear()
    }
}
