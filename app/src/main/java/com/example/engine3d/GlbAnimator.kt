package com.example.engine3d

import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class CharacterAnimState {
    IDLE,
    WALK,
    INTERACTION,
    REPAIR,
    SCREWDRIVER,
    PICK_UP,
    PUT_DOWN
}

data class SkeletonCompatibilityReport(
    val compatible: Boolean,
    val totalTargetBones: Int,
    val matchedBones: Int,
    val missingBones: List<String>,
    val charRestHipsY: Float,
    val clipRestHipsY: Float
)

data class CharacterMaterialInstance(
    val skinR: Float = 0.92f, val skinG: Float = 0.76f, val skinB: Float = 0.62f,
    val hairR: Float = 0.14f, val hairG: Float = 0.11f, val hairB: Float = 0.12f,
    val shirtR: Float = 0.12f, val shirtG: Float = 0.42f, val shirtB: Float = 0.78f,
    val pantsR: Float = 0.16f, val pantsG: Float = 0.22f, val pantsB: Float = 0.34f,
    val shoeR: Float = 0.18f, val shoeG: Float = 0.20f, val shoeB: Float = 0.26f
) {
    fun colorFor(zone: BodyPartZone): Triple<Float, Float, Float> = when (zone) {
        BodyPartZone.HEAD_FACE, BodyPartZone.FOREARM_SKIN, BodyPartZone.HAND_SKIN -> Triple(skinR, skinG, skinB)
        BodyPartZone.HEAD_HAIR -> Triple(hairR, hairG, hairB)
        BodyPartZone.TORSO_SHIRT -> Triple(shirtR, shirtG, shirtB)
        BodyPartZone.PANTS -> Triple(pantsR, pantsG, pantsB)
        BodyPartZone.SHOES -> Triple(shoeR, shoeG, shoeB)
    }

    fun roughnessFor(zone: BodyPartZone): Float = when (zone) {
        BodyPartZone.SHOES -> 0.42f
        BodyPartZone.HEAD_HAIR -> 0.58f
        BodyPartZone.HEAD_FACE, BodyPartZone.FOREARM_SKIN, BodyPartZone.HAND_SKIN -> 0.66f
        BodyPartZone.TORSO_SHIRT, BodyPartZone.PANTS -> 0.74f
    }
}

/**
 * Pure-Kotlin Skeletal Retargeter, Crossfade Animator & CPU Linear-Blend Skinning engine
 * tailored for OpenGL ES 2.0 on Mali/Adreno without hitting GPU uniform limits.
 */
object GlbAnimator {

    private val workLocalT = FloatArray(3)
    private val workLocalR = FloatArray(4)
    private val workLocalS = FloatArray(3)
    private val tmpMat = FloatArray(16)
    private val tmpQ1 = FloatArray(4)
    private val tmpQ2 = FloatArray(4)
    private val tmpQBlend = FloatArray(4)

    fun checkSkeletonCompatibility(
        charModel: GlbModelData,
        animModel: GlbModelData
    ): SkeletonCompatibilityReport {
        val charSkin = charModel.skin
        val animSkin = animModel.skin
        if (charSkin == null || animSkin == null) {
            return SkeletonCompatibilityReport(false, 0, 0, listOf("missing_skin"), 1f, 1f)
        }
        val animBoneSet = animSkin.jointNames.toHashSet()
        val missing = charSkin.jointNames.filter { it !in animBoneSet }
        val charHipsY = charModel.nodes.firstOrNull { it.name == "HipsCtrl" }?.translation?.getOrElse(1) { 1.72f } ?: 1.72f
        val animHipsY = animModel.nodes.firstOrNull { it.name == "HipsCtrl" }?.translation?.getOrElse(1) { 1.56f } ?: 1.56f
        return SkeletonCompatibilityReport(
            compatible = missing.isEmpty(),
            totalTargetBones = charSkin.jointNames.size,
            matchedBones = charSkin.jointNames.size - missing.size,
            missingBones = missing,
            charRestHipsY = charHipsY,
            clipRestHipsY = animHipsY
        )
    }

    /**
     * Reusable skinned scratch state so per-frame CPU skinning performs zero GC heap allocations.
     */
    class SkinnedPoseScratch(maxNodes: Int, maxVerts: Int, maxJoints: Int) {
        var localMatrices = Array(maxNodes.coerceAtLeast(64)) { FloatArray(16) }
            private set
        var worldMatrices = Array(maxNodes.coerceAtLeast(64)) { FloatArray(16) }
            private set
        var worldQuats = Array(maxNodes.coerceAtLeast(64)) { floatArrayOf(0f, 0f, 0f, 1f) }
            private set
        var skinMatrices = FloatArray(maxJoints.coerceAtLeast(64) * 16)
            private set
        var outFloats = FloatArray(maxVerts.coerceAtLeast(2048) * 8)
            private set
        var outBuffer: FloatBuffer = ByteBuffer.allocateDirect(outFloats.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            private set
        val zoneSlices = ArrayList<ZoneSlice>(8)

        fun ensureNodeCapacity(nodeCount: Int, jointCount: Int) {
            if (localMatrices.size < nodeCount) {
                localMatrices = Array(nodeCount) { FloatArray(16) }
                worldMatrices = Array(nodeCount) { FloatArray(16) }
                worldQuats = Array(nodeCount) { floatArrayOf(0f, 0f, 0f, 1f) }
            }
            if (skinMatrices.size < jointCount * 16) {
                skinMatrices = FloatArray(jointCount * 16)
            }
        }

        fun ensureVertexCapacity(vertexCount: Int) {
            val needed = vertexCount * 8
            if (outFloats.size < needed) {
                outFloats = FloatArray(needed)
                outBuffer = ByteBuffer.allocateDirect(needed * 4)
                    .order(ByteOrder.nativeOrder())
                    .asFloatBuffer()
            }
        }
    }

    data class ZoneSlice(
        val zone: BodyPartZone,
        val startVertex: Int,
        val vertexCount: Int
    )

    private val cachedSortedTriangles = mutableMapOf<String, SortedCharacterGeometry>()

    class SortedCharacterGeometry(
        val vertexCount: Int,
        val restPos: FloatArray,
        val restNorm: FloatArray,
        val uvs: FloatArray,
        val joints: IntArray,
        val weights: FloatArray,
        val slices: List<ZoneSlice>
    )

    fun getOrBuildSortedCharacter(charModel: GlbModelData): SortedCharacterGeometry? {
        cachedSortedTriangles[charModel.assetKey]?.let { return it }
        val sm = charModel.subMeshes.firstOrNull { it.isSkinned } ?: return null
        val rp = sm.restPositions ?: return null
        val rn = sm.restNormals ?: return null
        val uv = sm.texCoords ?: return null
        val ji = sm.jointIndices ?: return null
        val jw = sm.jointWeights ?: return null
        val bz = sm.bodyZones ?: return null

        val triCount = sm.vertexCount / 3
        val byZone = BodyPartZone.entries.associateWith { mutableListOf<Int>() }
        for (t in 0 until triCount) {
            val z0 = bz[t * 3]
            val z1 = bz[t * 3 + 1]
            val z2 = bz[t * 3 + 2]
            val chosen = when {
                z0 == BodyPartZone.TORSO_SHIRT || z1 == BodyPartZone.TORSO_SHIRT || z2 == BodyPartZone.TORSO_SHIRT -> BodyPartZone.TORSO_SHIRT
                z0 == z1 -> z0
                z1 == z2 -> z1
                else -> z0
            }
            byZone[chosen]?.add(t)
        }

        val outPos = FloatArray(sm.vertexCount * 3)
        val outNorm = FloatArray(sm.vertexCount * 3)
        val outUv = FloatArray(sm.vertexCount * 2)
        val outJoints = IntArray(sm.vertexCount * 4)
        val outWeights = FloatArray(sm.vertexCount * 4)
        val slices = mutableListOf<ZoneSlice>()

        var writeVert = 0
        for (zone in BodyPartZone.entries) {
            val tris = byZone[zone] ?: continue
            if (tris.isEmpty()) continue
            val startVert = writeVert
            for (t in tris) {
                for (k in 0..2) {
                    val srcV = t * 3 + k
                    val dstV = writeVert++
                    outPos[dstV * 3] = rp[srcV * 3]
                    outPos[dstV * 3 + 1] = rp[srcV * 3 + 1]
                    outPos[dstV * 3 + 2] = rp[srcV * 3 + 2]
                    outNorm[dstV * 3] = rn[srcV * 3]
                    outNorm[dstV * 3 + 1] = rn[srcV * 3 + 1]
                    outNorm[dstV * 3 + 2] = rn[srcV * 3 + 2]
                    outUv[dstV * 2] = uv[srcV * 2]
                    outUv[dstV * 2 + 1] = uv[srcV * 2 + 1]
                    for (c in 0..3) {
                        outJoints[dstV * 4 + c] = ji[srcV * 4 + c]
                        outWeights[dstV * 4 + c] = jw[srcV * 4 + c]
                    }
                }
            }
            slices += ZoneSlice(zone, startVert, writeVert - startVert)
        }

        val built = SortedCharacterGeometry(
            vertexCount = writeVert,
            restPos = outPos,
            restNorm = outNorm,
            uvs = outUv,
            joints = outJoints,
            weights = outWeights,
            slices = slices
        )
        cachedSortedTriangles[charModel.assetKey] = built
        return built
    }

    /**
     * Evaluates retargeted Idle + Walk crossfaded skeleton + procedural pose overrides on [charModel],
     * updates bone world matrices in [scratch], and performs linear-blend vertex skinning.
     */
    fun evaluateAndSkinCharacter(
        charModel: GlbModelData,
        idleClip: GlbAnimationClip?,
        walkClip: GlbAnimationClip?,
        idleSourceNodes: List<GlbNodeDef>?,
        walkSourceNodes: List<GlbNodeDef>?,
        animTimeSec: Float,
        walkSpeedFactor: Float, // 0 = Idle, 1 = Walk (smooth crossfade!)
        pose: String,
        isSpeaking: Boolean,
        scratch: SkinnedPoseScratch
    ): SortedCharacterGeometry? {
        val sorted = getOrBuildSortedCharacter(charModel) ?: return null
        val skin = charModel.skin ?: return null
        val nodes = charModel.nodes
        scratch.ensureNodeCapacity(nodes.size, skin.jointNodeIndices.size)
        scratch.ensureVertexCapacity(sorted.vertexCount)
        val blendWalk = walkSpeedFactor.coerceIn(0f, 1f)

        val idleTime = if (idleClip != null && idleClip.durationSec > 0.01f) animTimeSec % idleClip.durationSec else 0f
        val walkTime = if (walkClip != null && walkClip.durationSec > 0.01f) (animTimeSec * 1.15f) % walkClip.durationSec else 0f

        val idleMap = idleClip?.channelsByNodeName
        val walkMap = walkClip?.channelsByNodeName
        val idleRestByName = idleSourceNodes?.associateBy { it.name }
        val walkRestByName = walkSourceNodes?.associateBy { it.name }

        val armSwingWave = sin(animTimeSec * 6.5f)
        val sitting = pose == "typing" || pose == "seated"
        val repairing = pose == "repairing"
        val carrying = pose == "carrying"
        val onPhone = pose == "phone"
        val climbing = pose == "climbing"
        val picking = pose == "pickup" || pose == "putdown"
        val sweeping = pose == "sweeping"
        val cleaningDesk = pose == "cleaning_desk"
        val inspectRack = pose == "inspect_rack"
        val cashier = pose == "cashier"

        val identity = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
        val identityQuat = floatArrayOf(0f, 0f, 0f, 1f)

        fun evalNodeTopDown(idx: Int, parentMat: FloatArray, parentWorldQ: FloatArray) {
            if (idx !in nodes.indices) return
            val n = nodes[idx]
            workLocalT[0] = n.translation[0]
            workLocalT[1] = n.translation[1]
            workLocalT[2] = n.translation[2]
            workLocalR[0] = n.rotation[0]
            workLocalR[1] = n.rotation[1]
            workLocalR[2] = n.rotation[2]
            workLocalR[3] = n.rotation[3]
            workLocalS[0] = n.scale[0]
            workLocalS[1] = n.scale[1]
            workLocalS[2] = n.scale[2]

            if (n.name != "Armature" && n.name != "character-large") {
                val idleRot = sampleRotationChannel(idleMap?.get(n.name), idleTime, n.rotation)
                val walkRot = sampleRotationChannel(walkMap?.get(n.name), walkTime, idleRot)
                val lockArmsForTask = carrying || repairing || onPhone || cashier || cleaningDesk || inspectRack || sweeping
                val isUpperLimbBone = n.name.startsWith("LeftShoulder") || n.name.startsWith("RightShoulder") ||
                    n.name.startsWith("LeftArm") || n.name.startsWith("RightArm") ||
                    n.name.startsWith("LeftForeArm") || n.name.startsWith("RightForeArm") ||
                    n.name.startsWith("LeftHand") || n.name.startsWith("RightHand")
                if (lockArmsForTask && isUpperLimbBone) {
                    System.arraycopy(idleRot, 0, workLocalR, 0, 4)
                } else {
                    slerpQuat(idleRot, walkRot, blendWalk, workLocalR)
                }

                if (n.name == "HipsCtrl" || n.name == "Hips") {
                    val iRestY = idleRestByName?.get(n.name)?.translation?.get(1) ?: n.translation[1]
                    val wRestY = walkRestByName?.get(n.name)?.translation?.get(1) ?: iRestY
                    val iY = sampleTranslationY(idleMap?.get(n.name), idleTime, iRestY) - iRestY
                    val wY = sampleTranslationY(walkMap?.get(n.name), walkTime, wRestY) - wRestY
                    val deltaY = (iY * (1f - blendWalk) + wY * blendWalk).coerceIn(-0.25f, 0.25f)
                    workLocalT[1] = n.translation[1] + deltaY
                    if (sitting) workLocalT[1] -= 0.34f
                }

                applyPoseBoneOverlay(
                    boneName = n.name,
                    localQuat = workLocalR,
                    parentWorldQuat = parentWorldQ,
                    sitting = sitting,
                    repairing = repairing,
                    carrying = carrying,
                    onPhone = onPhone,
                    climbing = climbing,
                    picking = picking,
                    sweeping = sweeping,
                    cleaningDesk = cleaningDesk,
                    inspectRack = inspectRack,
                    cashier = cashier,
                    isSpeaking = isSpeaking,
                    wave = armSwingWave,
                    animTime = animTimeSec
                )

                GlbLoader.composeTrsMatrix(workLocalT, workLocalR, workLocalS, scratch.localMatrices[idx])
                mulQuats(parentWorldQ, workLocalR, scratch.worldQuats[idx])
            } else {
                System.arraycopy(n.localMatrix, 0, scratch.localMatrices[idx], 0, 16)
                mulQuats(parentWorldQ, n.rotation, scratch.worldQuats[idx])
            }

            Matrix.multiplyMM(scratch.worldMatrices[idx], 0, parentMat, 0, scratch.localMatrices[idx], 0)
            for (c in n.children) {
                evalNodeTopDown(c, scratch.worldMatrices[idx], scratch.worldQuats[idx])
            }
        }
        for (r in charModel.rootNodes) evalNodeTopDown(r, identity, identityQuat)

        // Joint skinning matrices = worldMatrix[jointNode] * inverseBindMatrix[j]
        val ibm = skin.inverseBindMatrices
        for (j in skin.jointNodeIndices.indices) {
            val jNode = skin.jointNodeIndices[j]
            Matrix.multiplyMM(scratch.skinMatrices, j * 16, scratch.worldMatrices[jNode], 0, ibm, j * 16)
        }

        // Linear-blend vertex skinning for positions & normals
        skinVerticesCpu(sorted, scratch)
        return sorted
    }

    /**
     * Evaluates hand_lowpoly.glb animation (or smooth finger grip curl) & skins vertices into [scratch].
     */
    fun evaluateAndSkinHand(
        handModel: GlbModelData,
        gripCurl: Float,
        animPhaseNorm: Float, // 0..1 normalized Action clip fallback
        toolSpinDeg: Float,
        scratch: SkinnedPoseScratch
    ): Pair<GlbSubMesh, FloatArray>? {
        val sm = handModel.subMeshes.firstOrNull { it.isSkinned } ?: return null
        val skin = handModel.skin ?: return null
        val clip = handModel.animations.firstOrNull()
        val nodes = handModel.nodes
        scratch.ensureNodeCapacity(nodes.size, skin.jointNodeIndices.size)
        scratch.ensureVertexCapacity(sm.vertexCount)
        val clipMap = clip?.channelsByNodeIndex
        val sampleT = if (clip != null && clip.durationSec > 0.01f) {
            (animPhaseNorm.coerceIn(0f, 1f)) * clip.durationSec
        } else 0f

        for (i in nodes.indices) {
            val n = nodes[i]
            if (clip != null && clipMap != null && clipMap.containsKey(i)) {
                val rClip = sampleRotationChannel(clipMap[i], sampleT, n.rotation)
                // Blend rest rotation with clip finger curl by gripCurl weight
                slerpQuat(n.rotation, rClip, gripCurl.coerceIn(0f, 1f), workLocalR)
                workLocalT[0] = n.translation[0]; workLocalT[1] = n.translation[1]; workLocalT[2] = n.translation[2]
                workLocalS[0] = n.scale[0]; workLocalS[1] = n.scale[1]; workLocalS[2] = n.scale[2]
                // Wrist spin when turning screwdriver!
                if (i == skin.jointNodeIndices.getOrNull(1) && toolSpinDeg != 0f) {
                    mulAxisAngleQuat(workLocalR, 0f, 1f, 0f, (toolSpinDeg % 45f) * 0.45f)
                }
                GlbLoader.composeTrsMatrix(workLocalT, workLocalR, workLocalS, scratch.localMatrices[i])
            } else {
                System.arraycopy(n.localMatrix, 0, scratch.localMatrices[i], 0, 16)
            }
        }

        val identity = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
        fun evalWorld(idx: Int, parentMat: FloatArray) {
            if (idx !in nodes.indices) return
            Matrix.multiplyMM(scratch.worldMatrices[idx], 0, parentMat, 0, scratch.localMatrices[idx], 0)
            for (c in nodes[idx].children) evalWorld(c, scratch.worldMatrices[idx])
        }
        for (r in handModel.rootNodes) evalWorld(r, identity)

        val ibm = skin.inverseBindMatrices
        for (j in skin.jointNodeIndices.indices) {
            val jNode = skin.jointNodeIndices[j]
            Matrix.multiplyMM(scratch.skinMatrices, j * 16, scratch.worldMatrices[jNode], 0, ibm, j * 16)
        }

        val rp = sm.restPositions ?: return null
        val rn = sm.restNormals ?: return null
        val uv = sm.texCoords ?: return null
        val ji = sm.jointIndices ?: return null
        val jw = sm.jointWeights ?: return null
        val vCount = sm.vertexCount
        val out = scratch.outFloats
        val smat = scratch.skinMatrices

        for (v in 0 until vCount) {
            val px = rp[v * 3]; val py = rp[v * 3 + 1]; val pz = rp[v * 3 + 2]
            val nx = rn[v * 3]; val ny = rn[v * 3 + 1]; val nz = rn[v * 3 + 2]
            var ox = 0f; var oy = 0f; var oz = 0f
            var onx = 0f; var ony = 0f; var onz = 0f

            for (k in 0..3) {
                val w = jw[v * 4 + k]
                if (w <= 1e-4f) continue
                val mOff = ji[v * 4 + k].coerceIn(0, skin.jointNodeIndices.lastIndex) * 16
                ox += w * (smat[mOff] * px + smat[mOff + 4] * py + smat[mOff + 8] * pz + smat[mOff + 12])
                oy += w * (smat[mOff + 1] * px + smat[mOff + 5] * py + smat[mOff + 9] * pz + smat[mOff + 13])
                oz += w * (smat[mOff + 2] * px + smat[mOff + 6] * py + smat[mOff + 10] * pz + smat[mOff + 14])

                onx += w * (smat[mOff] * nx + smat[mOff + 4] * ny + smat[mOff + 8] * nz)
                ony += w * (smat[mOff + 1] * nx + smat[mOff + 5] * ny + smat[mOff + 9] * nz)
                onz += w * (smat[mOff + 2] * nx + smat[mOff + 6] * ny + smat[mOff + 10] * nz)
            }
            val nLen = sqrt(onx * onx + ony * ony + onz * onz).coerceAtLeast(1e-5f)
            val o = v * 8
            out[o] = ox; out[o + 1] = oy; out[o + 2] = oz
            out[o + 3] = onx / nLen; out[o + 4] = ony / nLen; out[o + 5] = onz / nLen
            out[o + 6] = uv[v * 2]; out[o + 7] = uv[v * 2 + 1]
        }
        scratch.outBuffer.position(0)
        scratch.outBuffer.put(out, 0, vCount * 8)
        scratch.outBuffer.position(0)

        // Return palm world matrix (Bone_1) for attaching screwdriver.glb cleanly
        val palmNode = skin.jointNodeIndices.getOrElse(1) { 0 }
        return sm to scratch.worldMatrices[palmNode]
    }

    fun getBoneWorldMatrix(charModel: GlbModelData, scratch: SkinnedPoseScratch, boneName: String): FloatArray? {
        val node = charModel.nodes.firstOrNull { it.name == boneName } ?: return null
        return scratch.worldMatrices.getOrNull(node.index)
    }

    private fun skinVerticesCpu(sorted: SortedCharacterGeometry, scratch: SkinnedPoseScratch) {
        val rp = sorted.restPos
        val rn = sorted.restNorm
        val uv = sorted.uvs
        val ji = sorted.joints
        val jw = sorted.weights
        val smat = scratch.skinMatrices
        val out = scratch.outFloats
        val vCount = sorted.vertexCount
        val maxJ = (smat.size / 16) - 1

        for (v in 0 until vCount) {
            val px = rp[v * 3]; val py = rp[v * 3 + 1]; val pz = rp[v * 3 + 2]
            val nx = rn[v * 3]; val ny = rn[v * 3 + 1]; val nz = rn[v * 3 + 2]
            var ox = 0f; var oy = 0f; var oz = 0f
            var onx = 0f; var ony = 0f; var onz = 0f

            for (k in 0..3) {
                val w = jw[v * 4 + k]
                if (w <= 1e-4f) continue
                val mOff = ji[v * 4 + k].coerceIn(0, maxJ) * 16
                ox += w * (smat[mOff] * px + smat[mOff + 4] * py + smat[mOff + 8] * pz + smat[mOff + 12])
                oy += w * (smat[mOff + 1] * px + smat[mOff + 5] * py + smat[mOff + 9] * pz + smat[mOff + 13])
                oz += w * (smat[mOff + 2] * px + smat[mOff + 6] * py + smat[mOff + 10] * pz + smat[mOff + 14])

                onx += w * (smat[mOff] * nx + smat[mOff + 4] * ny + smat[mOff + 8] * nz)
                ony += w * (smat[mOff + 1] * nx + smat[mOff + 5] * ny + smat[mOff + 9] * nz)
                onz += w * (smat[mOff + 2] * nx + smat[mOff + 6] * ny + smat[mOff + 10] * nz)
            }
            val nLen = sqrt(onx * onx + ony * ony + onz * onz).coerceAtLeast(1e-5f)
            val o = v * 8
            out[o] = ox; out[o + 1] = oy; out[o + 2] = oz
            out[o + 3] = onx / nLen; out[o + 4] = ony / nLen; out[o + 5] = onz / nLen
            out[o + 6] = uv[v * 2]; out[o + 7] = uv[v * 2 + 1]
        }

        scratch.outBuffer.position(0)
        scratch.outBuffer.put(out, 0, vCount * 8)
        scratch.outBuffer.position(0)
    }

    private fun applyPoseBoneOverlay(
        boneName: String,
        localQuat: FloatArray,
        parentWorldQuat: FloatArray,
        sitting: Boolean,
        repairing: Boolean,
        carrying: Boolean,
        onPhone: Boolean,
        climbing: Boolean,
        picking: Boolean,
        sweeping: Boolean,
        cleaningDesk: Boolean,
        inspectRack: Boolean,
        cashier: Boolean,
        isSpeaking: Boolean,
        wave: Float,
        animTime: Float
    ) {
        when (boneName) {
            "Head" -> {
                if (isSpeaking) applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, sin(animTime * 6.5f) * 9f)
                if (repairing || cleaningDesk) applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, 16f)
                if (inspectRack) applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 0f, 1f, 0f, sin(animTime * 2.2f) * 16f)
            }
            "Spine", "Spine1" -> {
                if (sweeping || cleaningDesk) {
                    applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, 10f)
                    if (sweeping) applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 0f, 1f, 0f, sin(animTime * 4.2f) * 12f)
                }
            }
            "LeftUpLeg", "RightUpLeg" -> if (sitting) {
                applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -78f)
            } else if (climbing) {
                val sign = if (boneName.startsWith("Left")) 1f else -1f
                applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -36f + sign * wave * 28f)
            }
            "LeftLeg", "RightLeg" -> if (sitting) {
                applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, 78f)
            }
            "RightArm" -> when {
                climbing -> applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -108f + wave * 24f)
                onPhone -> applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -82f)
                carrying -> {
                    applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -46f)
                    applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 0f, 1f, 0f, 14f)
                }
                repairing -> applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -56f + sin(animTime * 6f) * 12f)
                sweeping -> {
                    applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -44f + sin(animTime * 4.2f) * 14f)
                    applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 0f, 1f, 0f, -22f)
                }
                cleaningDesk -> {
                    applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -54f + sin(animTime * 5.2f) * 14f)
                    applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 0f, 1f, 0f, sin(animTime * 5.2f) * 18f)
                }
                inspectRack -> applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -68f + sin(animTime * 2.5f) * 8f)
                cashier -> applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -38f + sin(animTime * 3.8f) * 10f)
                picking -> applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -68f)
                sitting -> applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -48f)
                isSpeaking -> applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -26f + sin(animTime * 5.2f) * 14f)
            }
            "LeftArm" -> when {
                climbing -> applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -108f - wave * 24f)
                carrying -> {
                    applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -46f)
                    applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 0f, 1f, 0f, -14f)
                }
                repairing -> applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -48f - sin(animTime * 6f) * 8f)
                sweeping -> {
                    applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -36f + sin(animTime * 4.2f) * 10f)
                    applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 0f, 1f, 0f, 22f)
                }
                cashier -> applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -34f)
                sitting -> applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -48f)
            }
            "RightForeArm", "LeftForeArm" -> when {
                climbing -> applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -32f)
                onPhone && boneName == "RightForeArm" -> applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -54f)
                carrying -> {
                    val inwardYaw = if (boneName == "RightForeArm") 10f else -10f
                    applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -44f)
                    applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 0f, 1f, 0f, inwardYaw)
                }
                repairing || sitting || picking || sweeping || cleaningDesk || inspectRack || cashier ->
                    applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, -32f)
            }
            "LeftHandIndex1", "RightHandIndex1", "LeftHandThumb1", "RightHandThumb1" -> if (carrying) {
                applyWorldSpaceAxisAngle(localQuat, parentWorldQuat, 1f, 0f, 0f, 24f)
            }
        }
    }

    private fun applyWorldSpaceAxisAngle(
        localQuat: FloatArray,
        parentWorldQuat: FloatArray,
        ax: Float,
        ay: Float,
        az: Float,
        deg: Float
    ) {
        val half = Math.toRadians(deg * 0.5).toFloat()
        val s = sin(half)
        val dqX = ax * s; val dqY = ay * s; val dqZ = az * s; val dqW = cos(half)
        // worldRot = parentWorld * local
        val w0 = parentWorldQuat[3] * localQuat[0] + parentWorldQuat[0] * localQuat[3] + parentWorldQuat[1] * localQuat[2] - parentWorldQuat[2] * localQuat[1]
        val w1 = parentWorldQuat[3] * localQuat[1] - parentWorldQuat[0] * localQuat[2] + parentWorldQuat[1] * localQuat[3] + parentWorldQuat[2] * localQuat[0]
        val w2 = parentWorldQuat[3] * localQuat[2] + parentWorldQuat[0] * localQuat[1] - parentWorldQuat[1] * localQuat[0] + parentWorldQuat[2] * localQuat[3]
        val w3 = parentWorldQuat[3] * localQuat[3] - parentWorldQuat[0] * localQuat[0] - parentWorldQuat[1] * localQuat[1] - parentWorldQuat[2] * localQuat[2]
        // targetWorld = delta * worldRot
        val t0 = dqW * w0 + dqX * w3 + dqY * w2 - dqZ * w1
        val t1 = dqW * w1 - dqX * w2 + dqY * w3 + dqZ * w0
        val t2 = dqW * w2 + dqX * w1 - dqY * w0 + dqZ * w3
        val t3 = dqW * w3 - dqX * w0 - dqY * w1 - dqZ * w2
        // newLocal = conj(parentWorld) * targetWorld
        val pCx = -parentWorldQuat[0]; val pCy = -parentWorldQuat[1]; val pCz = -parentWorldQuat[2]; val pCw = parentWorldQuat[3]
        localQuat[0] = pCw * t0 + pCx * t3 + pCy * t2 - pCz * t1
        localQuat[1] = pCw * t1 - pCx * t2 + pCy * t3 + pCz * t0
        localQuat[2] = pCw * t2 + pCx * t1 - pCy * t0 + pCz * t3
        localQuat[3] = pCw * t3 - pCx * t0 - pCy * t1 - pCz * t2
        normalizeQuat(localQuat)
    }

    private fun mulQuats(a: FloatArray, b: FloatArray, out: FloatArray) {
        val x = a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1]
        val y = a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0]
        val z = a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3]
        val w = a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]
        out[0] = x; out[1] = y; out[2] = z; out[3] = w
        normalizeQuat(out)
    }

    private fun sampleRotationChannel(channels: List<GlbAnimChannel>?, t: Float, fallback: FloatArray): FloatArray {
        val ch = channels?.firstOrNull { it.path == GlbAnimPath.ROTATION } ?: return fallback
        val times = ch.sampler.inputTimes
        val vals = ch.sampler.outputValues
        if (times.isEmpty() || vals.size < 4) return fallback
        if (times.size == 1 || t <= times[0]) {
            return floatArrayOf(vals[0], vals[1], vals[2], vals[3])
        }
        val lastIdx = times.lastIndex
        if (t >= times[lastIdx]) {
            return floatArrayOf(vals[lastIdx * 4], vals[lastIdx * 4 + 1], vals[lastIdx * 4 + 2], vals[lastIdx * 4 + 3])
        }
        // Linear/binary scan over sorted keyframes
        var lo = 0
        var hi = lastIdx
        while (lo + 1 < hi) {
            val mid = (lo + hi) ushr 1
            if (times[mid] <= t) lo = mid else hi = mid
        }
        if (ch.sampler.isStep) {
            return floatArrayOf(vals[lo * 4], vals[lo * 4 + 1], vals[lo * 4 + 2], vals[lo * 4 + 3])
        }
        val span = (times[hi] - times[lo]).coerceAtLeast(1e-5f)
        val alpha = ((t - times[lo]) / span).coerceIn(0f, 1f)
        tmpQ1[0] = vals[lo * 4]; tmpQ1[1] = vals[lo * 4 + 1]; tmpQ1[2] = vals[lo * 4 + 2]; tmpQ1[3] = vals[lo * 4 + 3]
        tmpQ2[0] = vals[hi * 4]; tmpQ2[1] = vals[hi * 4 + 1]; tmpQ2[2] = vals[hi * 4 + 2]; tmpQ2[3] = vals[hi * 4 + 3]
        val out = FloatArray(4)
        slerpQuat(tmpQ1, tmpQ2, alpha, out)
        return out
    }

    private fun sampleTranslationY(channels: List<GlbAnimChannel>?, t: Float, fallbackY: Float): Float {
        val ch = channels?.firstOrNull { it.path == GlbAnimPath.TRANSLATION } ?: return fallbackY
        val times = ch.sampler.inputTimes
        val vals = ch.sampler.outputValues
        if (times.isEmpty() || vals.size < 3) return fallbackY
        if (t <= times[0]) return vals[1]
        val lastIdx = times.lastIndex
        if (t >= times[lastIdx]) return vals[lastIdx * 3 + 1]
        var lo = 0
        var hi = lastIdx
        while (lo + 1 < hi) {
            val mid = (lo + hi) ushr 1
            if (times[mid] <= t) lo = mid else hi = mid
        }
        val span = (times[hi] - times[lo]).coerceAtLeast(1e-5f)
        val alpha = ((t - times[lo]) / span).coerceIn(0f, 1f)
        return vals[lo * 3 + 1] + (vals[hi * 3 + 1] - vals[lo * 3 + 1]) * alpha
    }

    fun slerpQuat(a: FloatArray, b: FloatArray, t: Float, out: FloatArray) {
        var bx = b[0]; var by = b[1]; var bz = b[2]; var bw = b[3]
        var dot = a[0] * bx + a[1] * by + a[2] * bz + a[3] * bw
        if (dot < 0f) {
            dot = -dot
            bx = -bx; by = -by; bz = -bz; bw = -bw
        }
        if (dot > 0.9995f) {
            out[0] = a[0] + t * (bx - a[0])
            out[1] = a[1] + t * (by - a[1])
            out[2] = a[2] + t * (bz - a[2])
            out[3] = a[3] + t * (bw - a[3])
            normalizeQuat(out)
            return
        }
        val theta0 = acos(dot.coerceIn(-1f, 1f))
        val sinTheta0 = sin(theta0).coerceAtLeast(1e-5f)
        val theta = theta0 * t
        val sinTheta = sin(theta)
        val s0 = cos(theta) - dot * sinTheta / sinTheta0
        val s1 = sinTheta / sinTheta0
        out[0] = s0 * a[0] + s1 * bx
        out[1] = s0 * a[1] + s1 * by
        out[2] = s0 * a[2] + s1 * bz
        out[3] = s0 * a[3] + s1 * bw
        normalizeQuat(out)
    }

    private fun mulAxisAngleQuat(q: FloatArray, ax: Float, ay: Float, az: Float, deg: Float) {
        val half = Math.toRadians(deg * 0.5).toFloat()
        val s = sin(half)
        val qx = ax * s; val qy = ay * s; val qz = az * s; val qw = cos(half)
        val rx = q[3] * qx + q[0] * qw + q[1] * qz - q[2] * qy
        val ry = q[3] * qy - q[0] * qz + q[1] * qw + q[2] * qx
        val rz = q[3] * qz + q[0] * qy - q[1] * qx + q[2] * qw
        val rw = q[3] * qw - q[0] * qx - q[1] * qy - q[2] * qz
        q[0] = rx; q[1] = ry; q[2] = rz; q[3] = rw
        normalizeQuat(q)
    }

    private fun normalizeQuat(q: FloatArray) {
        val l = sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3]).coerceAtLeast(1e-6f)
        q[0] /= l; q[1] /= l; q[2] /= l; q[3] /= l
    }
}
