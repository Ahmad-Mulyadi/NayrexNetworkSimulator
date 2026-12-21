package com.example.engine3d

import kotlin.math.sqrt

enum class LodTier {
    HIGH,
    MEDIUM,
    LOW
}

data class Asset3dDescriptor(
    val id: String,
    val displayName: String,
    val category: String,
    val license: String = "CC0 / Nayrex Studio Procedural Asset",
    val boundRadius: Float = 0.6f,
    val lod0: MeshBuffer,
    val lod1: MeshBuffer = lod0,
    val lod2: MeshBuffer = lod1
)

/**
 * Centralized HD Low Poly 3D Asset Registry & Android Performance Manager.
 * Handles reusable mesh lookups, license metadata, distance-based LOD switching,
 * frustum distance culling, and bounding metrics.
 */
object Asset3dManager {

    private val registry: Map<String, Asset3dDescriptor> by lazy {
        listOf(
            Asset3dDescriptor(
                id = "router_shell",
                displayName = "Router WiFi 6 Dual-Band Shell",
                category = "Networking",
                boundRadius = 0.75f,
                lod0 = MeshLibrary.meshRouterSculptedShell,
                lod1 = MeshLibrary.unitBeveledBox,
                lod2 = MeshLibrary.unitCube
            ),
            Asset3dDescriptor(
                id = "sma_antenna",
                displayName = "SMA Dipole Antenna",
                category = "Networking",
                boundRadius = 0.35f,
                lod0 = MeshLibrary.meshSmaAntenna,
                lod1 = MeshLibrary.meshLimbTapered,
                lod2 = MeshLibrary.unitCube
            ),
            Asset3dDescriptor(
                id = "heatsink_finned",
                displayName = "Aluminum Finned Heatsink",
                category = "PCB Component",
                boundRadius = 0.25f,
                lod0 = MeshLibrary.meshHeatsinkFinned,
                lod1 = MeshLibrary.unitBeveledBox
            ),
            Asset3dDescriptor(
                id = "chair_sculpted",
                displayName = "Office / Waiting Chair",
                category = "Furniture",
                boundRadius = 0.55f,
                lod0 = MeshLibrary.meshChairSculpted,
                lod1 = MeshLibrary.unitBeveledBox
            ),
            Asset3dDescriptor(
                id = "sofa_plush",
                displayName = "VIP Lounge Sofa",
                category = "Furniture",
                boundRadius = 1.0f,
                lod0 = MeshLibrary.meshSofaPlush,
                lod1 = MeshLibrary.unitBeveledBox
            ),
            Asset3dDescriptor(
                id = "tree_canopy",
                displayName = "Low Poly Neighborhood Tree",
                category = "Environment",
                boundRadius = 1.3f,
                lod0 = MeshLibrary.meshTreeCanopy,
                lod1 = MeshLibrary.unitSphere,
                lod2 = MeshLibrary.unitBeveledBox
            ),
            Asset3dDescriptor(
                id = "car_sedan",
                displayName = "Neighborhood Sedan",
                category = "Environment",
                boundRadius = 1.2f,
                lod0 = MeshLibrary.meshCarSedan,
                lod1 = MeshLibrary.unitBeveledBox
            ),
            Asset3dDescriptor(
                id = "ladder_frame",
                displayName = "Technician Safety Ladder",
                category = "Field Gear",
                boundRadius = 1.6f,
                lod0 = MeshLibrary.meshLadderFrame,
                lod1 = MeshLibrary.unitCube
            ),
            Asset3dDescriptor(
                id = "catenary_cable",
                displayName = "Dropcore / Overhead Spline Cable",
                category = "Networking",
                boundRadius = 1.5f,
                lod0 = MeshLibrary.meshCatenaryCable,
                lod1 = MeshLibrary.unitCube
            ),
            Asset3dDescriptor(
                id = "human_head",
                displayName = "Humanoid Sculpted Head",
                category = "Character",
                boundRadius = 0.25f,
                lod0 = MeshLibrary.meshHumanHead,
                lod1 = MeshLibrary.unitSphere
            ),
            Asset3dDescriptor(
                id = "human_torso",
                displayName = "Humanoid Torso",
                category = "Character",
                boundRadius = 0.35f,
                lod0 = MeshLibrary.meshHumanTorso,
                lod1 = MeshLibrary.unitRoundedBox,
                lod2 = MeshLibrary.unitBeveledBox
            ),
            Asset3dDescriptor(
                id = "human_limb",
                displayName = "Humanoid Tapered Limb",
                category = "Character",
                boundRadius = 0.35f,
                lod0 = MeshLibrary.meshLimbTapered,
                lod1 = MeshLibrary.unitCylinder
            )
        ).associateBy { it.id }
    }

    fun prewarmAll() {
        registry.values
        MeshLibrary.meshChairSculpted
        MeshLibrary.meshSofaPlush
        MeshLibrary.meshTreeCanopy
        MeshLibrary.meshCarSedan
        MeshLibrary.meshSmaAntenna
        MeshLibrary.meshHeatsinkFinned
        MeshLibrary.meshLadderFrame
        MeshLibrary.meshCatenaryCable
        MeshLibrary.meshLeafCluster
        MeshLibrary.meshHairHijab
        MeshLibrary.meshCapVisor
    }

    fun computeLod(
        graphicsQuality: Int,
        worldX: Float,
        worldZ: Float,
        camX: Float,
        camZ: Float
    ): LodTier {
        val dx = worldX - camX
        val dz = worldZ - camZ
        val dist = sqrt(dx * dx + dz * dz)
        return when {
            graphicsQuality <= 0 -> if (dist > 34f) LodTier.LOW else LodTier.MEDIUM
            graphicsQuality == 1 -> if (dist > 46f) LodTier.LOW else if (dist > 28f) LodTier.MEDIUM else LodTier.HIGH
            graphicsQuality == 2 -> if (dist > 54f) LodTier.MEDIUM else LodTier.HIGH
            else -> LodTier.HIGH
        }
    }

    fun getMesh(id: String, lod: LodTier = LodTier.HIGH): MeshBuffer {
        val desc = registry[id] ?: return MeshLibrary.unitBeveledBox
        return when (lod) {
            LodTier.HIGH -> desc.lod0
            LodTier.MEDIUM -> desc.lod1
            LodTier.LOW -> desc.lod2
        }
    }

    fun shouldCullExterior(
        graphicsQuality: Int,
        worldX: Float,
        worldZ: Float,
        @Suppress("UNUSED_PARAMETER") camX: Float,
        @Suppress("UNUSED_PARAMETER") camZ: Float
    ): Boolean {
        // Measure from the workshop neighborhood center (0, 0) rather than camera position
        // so pulling the camera back to max zoom-out never hides exterior houses, poles, trees, or traffic.
        val maxWorldRadius = when (graphicsQuality) {
            0 -> 42f
            1 -> 52f
            2 -> 64f
            else -> 80f
        }
        return worldX * worldX + worldZ * worldZ > maxWorldRadius * maxWorldRadius
    }
}
