package com.example.engine3d

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.Matrix
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class BodyPartZone {
    HEAD_FACE,
    HEAD_HAIR,
    TORSO_SHIRT,
    FOREARM_SKIN,
    HAND_SKIN,
    PANTS,
    SHOES
}

data class GlbMaterial(
    val name: String,
    val baseColor: FloatArray = floatArrayOf(1f, 1f, 1f, 1f),
    val metallic: Float = 0.0f,
    val roughness: Float = 0.6f,
    val emissive: FloatArray = floatArrayOf(0f, 0f, 0f),
    val baseColorImageIndex: Int = -1,
    val normalImageIndex: Int = -1,
    val metallicRoughnessImageIndex: Int = -1,
    val doubleSided: Boolean = false
)

data class GlbImageAsset(
    val idKey: String,
    val mimeType: String,
    val bitmap: Bitmap?
)

data class GlbSubMesh(
    val name: String,
    val material: GlbMaterial,
    val interleavedBuffer: FloatBuffer, // 8 floats per vert: pos(3), normal(3), uv(2)
    val vertexCount: Int,
    // Skinned support arrays (null if static)
    val restPositions: FloatArray? = null,
    val restNormals: FloatArray? = null,
    val texCoords: FloatArray? = null,
    val jointIndices: IntArray? = null, // 4 per vertex
    val jointWeights: FloatArray? = null, // 4 per vertex
    val bodyZones: Array<BodyPartZone>? = null,
    val minBounds: FloatArray = floatArrayOf(0f, 0f, 0f),
    val maxBounds: FloatArray = floatArrayOf(0f, 0f, 0f)
) {
    val isSkinned: Boolean get() = restPositions != null && jointIndices != null && jointWeights != null
}

data class GlbNodeDef(
    val index: Int,
    val name: String,
    val parentIndex: Int,
    val children: IntArray,
    val meshIndex: Int,
    val skinIndex: Int,
    val hasMatrix: Boolean,
    val localMatrix: FloatArray,
    val translation: FloatArray,
    val rotation: FloatArray, // quat x,y,z,w
    val scale: FloatArray
)

data class GlbSkinDef(
    val name: String,
    val jointNodeIndices: IntArray,
    val jointNames: List<String>,
    val inverseBindMatrices: FloatArray // 16 * jointCount
)

enum class GlbAnimPath {
    TRANSLATION, ROTATION, SCALE, WEIGHTS
}

data class GlbAnimSampler(
    val inputTimes: FloatArray,
    val outputValues: FloatArray,
    val numComponents: Int,
    val isStep: Boolean
)

data class GlbAnimChannel(
    val targetNode: Int,
    val targetNodeName: String,
    val path: GlbAnimPath,
    val sampler: GlbAnimSampler
)

data class GlbAnimationClip(
    val name: String,
    val durationSec: Float,
    val channels: List<GlbAnimChannel>
) {
    val channelsByNodeName: Map<String, List<GlbAnimChannel>> by lazy {
        channels.groupBy { it.targetNodeName }
    }
    val channelsByNodeIndex: Map<Int, List<GlbAnimChannel>> by lazy {
        channels.groupBy { it.targetNode }
    }
}

data class GlbModelData(
    val assetKey: String,
    val subMeshes: List<GlbSubMesh>,
    val images: List<GlbImageAsset>,
    val nodes: List<GlbNodeDef>,
    val rootNodes: IntArray,
    val skin: GlbSkinDef?,
    val animations: List<GlbAnimationClip>,
    val boundsMin: FloatArray,
    val boundsMax: FloatArray
) {
    val sizeX: Float get() = (boundsMax[0] - boundsMin[0]).coerceAtLeast(1e-4f)
    val sizeY: Float get() = (boundsMax[1] - boundsMin[1]).coerceAtLeast(1e-4f)
    val sizeZ: Float get() = (boundsMax[2] - boundsMin[2]).coerceAtLeast(1e-4f)

    fun findAnimation(preferredName: String): GlbAnimationClip? {
        return animations.firstOrNull {
            it.name.equals(preferredName, ignoreCase = true) && it.durationSec > 0.01f
        } ?: animations.firstOrNull {
            !it.name.contains("Targeting", ignoreCase = true) && it.durationSec > 0.01f
        } ?: animations.lastOrNull()
    }
}

object GlbLoader {

    private const val GLB_MAGIC = 0x46546C67 // "glTF"
    private const val CHUNK_JSON = 0x4E4F534A
    private const val CHUNK_BIN = 0x004E4942

    data class ParsedGlbRaw(
        val assetKey: String,
        val json: JSONObject,
        val bin: ByteArray
    )

    fun readRaw(assetKey: String, stream: InputStream): ParsedGlbRaw {
        val bytes = stream.use { it.readBytes() }
        if (bytes.size < 20) error("Invalid GLB '$assetKey': file too small (${bytes.size})")
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = bb.int
        val version = bb.int
        val totalLen = bb.int
        if (magic != GLB_MAGIC || version != 2) {
            error("Unsupported GLB header in '$assetKey': magic=$magic ver=$version len=$totalLen")
        }

        var jsonText: String? = null
        var binChunk: ByteArray = ByteArray(0)
        while (bb.remaining() >= 8) {
            val chunkLen = bb.int
            val chunkType = bb.int
            if (chunkLen < 0 || chunkLen > bb.remaining()) break
            val payload = ByteArray(chunkLen)
            bb.get(payload)
            when (chunkType) {
                CHUNK_JSON -> jsonText = String(payload, Charsets.UTF_8)
                CHUNK_BIN -> binChunk = payload
            }
        }
        val jStr = jsonText ?: error("Missing JSON chunk in GLB '$assetKey'")
        return ParsedGlbRaw(assetKey, JSONObject(jStr), binChunk)
    }

    fun buildModel(
        raw: ParsedGlbRaw,
        rootNodeFilter: String? = null,
        excludedSubMeshes: Set<String> = emptySet(),
        includedSubMeshes: Set<String>? = null,
        bakeWorldTransform: Boolean = true,
        centerXZ: Boolean = false,
        zeroBottomY: Boolean = false,
        decodeImages: Boolean = true,
        maxImageDim: Int = 1024
    ): GlbModelData {
        val json = raw.json
        val bin = raw.bin

        val nodes = parseNodes(json)
        val rootIndices = parseRootNodeIndices(json, nodes)
        val images = if (decodeImages) parseImages(raw.assetKey, json, bin, maxImageDim) else emptyList()
        val materials = parseMaterials(json)
        val skin = parseFirstSkin(json, bin, nodes)
        val animations = parseAnimations(json, bin, nodes)

        // Filter which root node hierarchy to traverse (supports subtree prop extraction)
        val startNodes: List<Int> = if (rootNodeFilter != null) {
            val match = nodes.firstOrNull { it.name.equals(rootNodeFilter, ignoreCase = true) }
                ?: nodes.firstOrNull { it.name.startsWith(rootNodeFilter, ignoreCase = true) }
            if (match != null) listOf(match.index) else emptyList()
        } else {
            rootIndices.toList()
        }

        // Precompute world matrices for all nodes starting from GLB roots
        val worldMatrices = Array(nodes.size) { FloatArray(16).apply { Matrix.setIdentityM(this, 0) } }
        fun computeWorld(nodeIdx: Int, parentMat: FloatArray) {
            if (nodeIdx !in nodes.indices) return
            val n = nodes[nodeIdx]
            Matrix.multiplyMM(worldMatrices[nodeIdx], 0, parentMat, 0, n.localMatrix, 0)
            for (c in n.children) computeWorld(c, worldMatrices[nodeIdx])
        }
        val identity = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
        for (r in rootIndices) computeWorld(r, identity)

        val collectedNodes = mutableListOf<Int>()
        fun collectSubtree(nodeIdx: Int) {
            if (nodeIdx !in nodes.indices) return
            collectedNodes += nodeIdx
            for (c in nodes[nodeIdx].children) collectSubtree(c)
        }
        startNodes.forEach { collectSubtree(it) }

        val rawMeshesJson = json.optJSONArray("meshes") ?: JSONArray()
        val tempSubMeshes = mutableListOf<GlbSubMesh>()
        var globalMinX = Float.POSITIVE_INFINITY
        var globalMinY = Float.POSITIVE_INFINITY
        var globalMinZ = Float.POSITIVE_INFINITY
        var globalMaxX = Float.NEGATIVE_INFINITY
        var globalMaxY = Float.NEGATIVE_INFINITY
        var globalMaxZ = Float.NEGATIVE_INFINITY

        val normalMat3 = FloatArray(9)

        for (nodeIdx in collectedNodes) {
            val node = nodes[nodeIdx]
            if (node.meshIndex !in 0 until rawMeshesJson.length()) continue
            if (node.name in excludedSubMeshes) continue
            if (includedSubMeshes != null && node.name !in includedSubMeshes) continue

            val meshObj = rawMeshesJson.getJSONObject(node.meshIndex)
            val meshName = node.name.ifBlank { meshObj.optString("name", "mesh_${node.meshIndex}") }
            val prims = meshObj.optJSONArray("primitives") ?: continue
            val isSkinnedNode = (node.skinIndex >= 0 && skin != null)
            val worldM = if (bakeWorldTransform && !isSkinnedNode) worldMatrices[nodeIdx] else identity

            invertTransposeUpper3x3(worldM, normalMat3)

            for (pi in 0 until prims.length()) {
                val prim = prims.getJSONObject(pi)
                val mode = prim.optInt("mode", 4) // 4 = TRIANGLES
                if (mode != 4) continue
                val attrs = prim.optJSONObject("attributes") ?: continue
                val posAcc = attrs.optInt("POSITION", -1)
                if (posAcc < 0) continue

                val posData = readFloatAccessor(json, bin, posAcc, 3)
                val vertCount = posData.size / 3
                if (vertCount == 0) continue

                val normAcc = attrs.optInt("NORMAL", -1)
                val normData = if (normAcc >= 0) readFloatAccessor(json, bin, normAcc, 3) else null
                val uvAcc = attrs.optInt("TEXCOORD_0", -1)
                val uvData = if (uvAcc >= 0) readFloatAccessor(json, bin, uvAcc, 2) else null

                val jointsAcc = attrs.optInt("JOINTS_0", -1)
                val weightsAcc = attrs.optInt("WEIGHTS_0", -1)
                val hasSkinAttrs = isSkinnedNode && jointsAcc >= 0 && weightsAcc >= 0
                val jointData = if (hasSkinAttrs) readInt4Accessor(json, bin, jointsAcc) else null
                val weightData = if (hasSkinAttrs) readFloatAccessor(json, bin, weightsAcc, 4) else null

                val indicesAcc = prim.optInt("indices", -1)
                val triIndices: IntArray = if (indicesAcc >= 0) {
                    readIndicesAccessor(json, bin, indicesAcc)
                } else {
                    IntArray(vertCount) { it }
                }
                if (triIndices.isEmpty()) continue

                val matIdx = prim.optInt("material", -1)
                val material = if (matIdx in materials.indices) materials[matIdx] else GlbMaterial("default")

                // Unroll triangles into vertex arrays for clean OpenGL ES 2.0 glDrawArrays
                val outVertCount = triIndices.size
                val restPos = FloatArray(outVertCount * 3)
                val restNorm = FloatArray(outVertCount * 3)
                val outUv = FloatArray(outVertCount * 2)
                val outJoints = if (hasSkinAttrs) IntArray(outVertCount * 4) else null
                val outWeights = if (hasSkinAttrs) FloatArray(outVertCount * 4) else null
                val outZones = if (hasSkinAttrs && skin != null) Array(outVertCount) { BodyPartZone.TORSO_SHIRT } else null

                var sMinX = Float.POSITIVE_INFINITY
                var sMinY = Float.POSITIVE_INFINITY
                var sMinZ = Float.POSITIVE_INFINITY
                var sMaxX = Float.NEGATIVE_INFINITY
                var sMaxY = Float.NEGATIVE_INFINITY
                var sMaxZ = Float.NEGATIVE_INFINITY

                for (i in 0 until outVertCount) {
                    val v = triIndices[i].coerceIn(0, vertCount - 1)
                    val px = posData[v * 3]
                    val py = posData[v * 3 + 1]
                    val pz = posData[v * 3 + 2]

                    val wx = worldM[0] * px + worldM[4] * py + worldM[8] * pz + worldM[12]
                    val wy = worldM[1] * px + worldM[5] * py + worldM[9] * pz + worldM[13]
                    val wz = worldM[2] * px + worldM[6] * py + worldM[10] * pz + worldM[14]

                    restPos[i * 3] = wx
                    restPos[i * 3 + 1] = wy
                    restPos[i * 3 + 2] = wz

                    if (wx < sMinX) sMinX = wx; if (wx > sMaxX) sMaxX = wx
                    if (wy < sMinY) sMinY = wy; if (wy > sMaxY) sMaxY = wy
                    if (wz < sMinZ) sMinZ = wz; if (wz > sMaxZ) sMaxZ = wz
                    if (wx < globalMinX) globalMinX = wx; if (wx > globalMaxX) globalMaxX = wx
                    if (wy < globalMinY) globalMinY = wy; if (wy > globalMaxY) globalMaxY = wy
                    if (wz < globalMinZ) globalMinZ = wz; if (wz > globalMaxZ) globalMaxZ = wz

                    if (normData != null && v * 3 + 2 < normData.size) {
                        val nx = normData[v * 3]
                        val ny = normData[v * 3 + 1]
                        val nz = normData[v * 3 + 2]
                        val wnx = normalMat3[0] * nx + normalMat3[3] * ny + normalMat3[6] * nz
                        val wny = normalMat3[1] * nx + normalMat3[4] * ny + normalMat3[7] * nz
                        val wnz = normalMat3[2] * nx + normalMat3[5] * ny + normalMat3[8] * nz
                        val nLen = sqrt(wnx * wnx + wny * wny + wnz * wnz).coerceAtLeast(1e-5f)
                        restNorm[i * 3] = wnx / nLen
                        restNorm[i * 3 + 1] = wny / nLen
                        restNorm[i * 3 + 2] = wnz / nLen
                    } else {
                        restNorm[i * 3] = 0f
                        restNorm[i * 3 + 1] = 1f
                        restNorm[i * 3 + 2] = 0f
                    }

                    if (uvData != null && v * 2 + 1 < uvData.size) {
                        outUv[i * 2] = uvData[v * 2]
                        outUv[i * 2 + 1] = uvData[v * 2 + 1]
                    } else {
                        outUv[i * 2] = 0f
                        outUv[i * 2 + 1] = 0f
                    }

                    if (hasSkinAttrs && jointData != null && weightData != null && outJoints != null && outWeights != null) {
                        val j0 = jointData[v * 4]; val j1 = jointData[v * 4 + 1]
                        val j2 = jointData[v * 4 + 2]; val j3 = jointData[v * 4 + 3]
                        var w0 = weightData[v * 4]; var w1 = weightData[v * 4 + 1]
                        var w2 = weightData[v * 4 + 2]; var w3 = weightData[v * 4 + 3]
                        val wSum = (w0 + w1 + w2 + w3).let { if (it > 1e-5f) it else 1f }
                        w0 /= wSum; w1 /= wSum; w2 /= wSum; w3 /= wSum
                        outJoints[i * 4] = j0; outJoints[i * 4 + 1] = j1
                        outJoints[i * 4 + 2] = j2; outJoints[i * 4 + 3] = j3
                        outWeights[i * 4] = w0; outWeights[i * 4 + 1] = w1
                        outWeights[i * 4 + 2] = w2; outWeights[i * 4 + 3] = w3

                        if (outZones != null && skin != null) {
                            // Find dominant joint name for material zone assignment
                            var domJ = j0; var domW = w0
                            if (w1 > domW) { domW = w1; domJ = j1 }
                            if (w2 > domW) { domW = w2; domJ = j2 }
                            if (w3 > domW) { domJ = j3 }
                            val boneName = skin.jointNames.getOrElse(domJ) { "" }
                            outZones[i] = classifyBoneZone(boneName, wy, wz)
                        }
                    }
                }

                // Compute flat face normals only if GLB primitive omitted NORMAL
                if (normData == null) {
                    var idx = 0
                    while (idx + 2 < outVertCount) {
                        val ax = restPos[idx * 3]; val ay = restPos[idx * 3 + 1]; val az = restPos[idx * 3 + 2]
                        val bx = restPos[(idx + 1) * 3]; val by = restPos[(idx + 1) * 3 + 1]; val bz = restPos[(idx + 1) * 3 + 2]
                        val cx = restPos[(idx + 2) * 3]; val cy = restPos[(idx + 2) * 3 + 1]; val cz = restPos[(idx + 2) * 3 + 2]
                        val ux = bx - ax; val uy = by - ay; val uz = bz - az
                        val vx = cx - ax; val vy = cy - ay; val vz = cz - az
                        var fnx = uy * vz - uz * vy
                        var fny = uz * vx - ux * vz
                        var fnz = ux * vy - uy * vx
                        val fl = sqrt(fnx * fnx + fny * fny + fnz * fnz).coerceAtLeast(1e-5f)
                        fnx /= fl; fny /= fl; fnz /= fl
                        for (k in 0..2) {
                            restNorm[(idx + k) * 3] = fnx
                            restNorm[(idx + k) * 3 + 1] = fny
                            restNorm[(idx + k) * 3 + 2] = fnz
                        }
                        idx += 3
                    }
                }

                val buf = allocateInterleaved(outVertCount, restPos, restNorm, outUv)
                tempSubMeshes += GlbSubMesh(
                    name = if (prims.length() > 1) "${meshName}_p$pi" else meshName,
                    material = material,
                    interleavedBuffer = buf,
                    vertexCount = outVertCount,
                    restPositions = if (hasSkinAttrs) restPos else null,
                    restNormals = if (hasSkinAttrs) restNorm else null,
                    texCoords = if (hasSkinAttrs) outUv else null,
                    jointIndices = outJoints,
                    jointWeights = outWeights,
                    bodyZones = outZones,
                    minBounds = floatArrayOf(sMinX, sMinY, sMinZ),
                    maxBounds = floatArrayOf(sMaxX, sMaxY, sMaxZ)
                )
            }
        }

        if (tempSubMeshes.isEmpty() || !globalMinX.isFinite()) {
            return GlbModelData(
                assetKey = raw.assetKey,
                subMeshes = emptyList(),
                images = images,
                nodes = nodes,
                rootNodes = rootIndices,
                skin = skin,
                animations = animations,
                boundsMin = floatArrayOf(0f, 0f, 0f),
                boundsMax = floatArrayOf(0f, 0f, 0f)
            )
        }

        val shiftX = if (centerXZ) -(globalMinX + globalMaxX) * 0.5f else 0f
        val shiftY = if (zeroBottomY) -globalMinY else 0f
        val shiftZ = if (centerXZ) -(globalMinZ + globalMaxZ) * 0.5f else 0f

        val finalSubMeshes = if (shiftX != 0f || shiftY != 0f || shiftZ != 0f) {
            tempSubMeshes.map { sm ->
                val arr = FloatArray(sm.vertexCount * 8)
                sm.interleavedBuffer.position(0)
                sm.interleavedBuffer.get(arr)
                for (i in 0 until sm.vertexCount) {
                    arr[i * 8] += shiftX
                    arr[i * 8 + 1] += shiftY
                    arr[i * 8 + 2] += shiftZ
                    sm.restPositions?.let { rp ->
                        rp[i * 3] += shiftX
                        rp[i * 3 + 1] += shiftY
                        rp[i * 3 + 2] += shiftZ
                    }
                }
                val newBuf = ByteBuffer.allocateDirect(arr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
                newBuf.put(arr).position(0)
                sm.copy(
                    interleavedBuffer = newBuf,
                    minBounds = floatArrayOf(sm.minBounds[0] + shiftX, sm.minBounds[1] + shiftY, sm.minBounds[2] + shiftZ),
                    maxBounds = floatArrayOf(sm.maxBounds[0] + shiftX, sm.maxBounds[1] + shiftY, sm.maxBounds[2] + shiftZ)
                )
            }
        } else {
            tempSubMeshes
        }

        return GlbModelData(
            assetKey = raw.assetKey,
            subMeshes = finalSubMeshes,
            images = images,
            nodes = nodes,
            rootNodes = rootIndices,
            skin = skin,
            animations = animations,
            boundsMin = floatArrayOf(globalMinX + shiftX, globalMinY + shiftY, globalMinZ + shiftZ),
            boundsMax = floatArrayOf(globalMaxX + shiftX, globalMaxY + shiftY, globalMaxZ + shiftZ)
        )
    }

    private fun classifyBoneZone(boneName: String, restY: Float, restZ: Float): BodyPartZone {
        val b = boneName.lowercase()
        return when {
            "foot" in b || "toe" in b -> BodyPartZone.SHOES
            "upleg" in b || "leg" in b || b == "hips" || "hipsctrl" in b -> BodyPartZone.PANTS
            "hand" in b -> BodyPartZone.HAND_SKIN
            "forearm" in b -> BodyPartZone.FOREARM_SKIN
            "head" in b || "neck" in b -> {
                // Character-large rest head spans roughly y ~ 2.45..3.09; top cap & back crown is hair
                if (restY > 2.84f || (restY > 2.58f && restZ < -0.06f)) {
                    BodyPartZone.HEAD_HAIR
                } else {
                    BodyPartZone.HEAD_FACE
                }
            }
            else -> BodyPartZone.TORSO_SHIRT
        }
    }

    private fun allocateInterleaved(
        vertCount: Int,
        pos: FloatArray,
        norm: FloatArray,
        uv: FloatArray
    ): FloatBuffer {
        val buf = ByteBuffer.allocateDirect(vertCount * 8 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (i in 0 until vertCount) {
            buf.put(pos[i * 3])
            buf.put(pos[i * 3 + 1])
            buf.put(pos[i * 3 + 2])
            buf.put(norm[i * 3])
            buf.put(norm[i * 3 + 1])
            buf.put(norm[i * 3 + 2])
            buf.put(uv[i * 2])
            buf.put(uv[i * 2 + 1])
        }
        buf.position(0)
        return buf
    }

    private fun parseRootNodeIndices(json: JSONObject, nodes: List<GlbNodeDef>): IntArray {
        val scenes = json.optJSONArray("scenes")
        val sceneIdx = json.optInt("scene", 0)
        if (scenes != null && sceneIdx in 0 until scenes.length()) {
            val arr = scenes.getJSONObject(sceneIdx).optJSONArray("nodes")
            if (arr != null && arr.length() > 0) {
                return IntArray(arr.length()) { arr.getInt(it) }
            }
        }
        return nodes.filter { it.parentIndex == -1 }.map { it.index }.toIntArray()
    }

    private fun parseNodes(json: JSONObject): List<GlbNodeDef> {
        val arr = json.optJSONArray("nodes") ?: return emptyList()
        val count = arr.length()
        val parentMap = IntArray(count) { -1 }
        for (i in 0 until count) {
            val cArr = arr.getJSONObject(i).optJSONArray("children") ?: continue
            for (k in 0 until cArr.length()) {
                val childIdx = cArr.getInt(k)
                if (childIdx in 0 until count) parentMap[childIdx] = i
            }
        }
        val list = ArrayList<GlbNodeDef>(count)
        for (i in 0 until count) {
            val obj = arr.getJSONObject(i)
            val cArr = obj.optJSONArray("children")
            val children = if (cArr != null) IntArray(cArr.length()) { cArr.getInt(it) } else IntArray(0)
            val mArr = obj.optJSONArray("matrix")
            val localM = FloatArray(16)
            val t = FloatArray(3) { 0f }
            val r = floatArrayOf(0f, 0f, 0f, 1f)
            val s = floatArrayOf(1f, 1f, 1f)
            val hasM = mArr != null && mArr.length() == 16
            if (hasM) {
                for (k in 0 until 16) localM[k] = mArr.getDouble(k).toFloat()
            } else {
                obj.optJSONArray("translation")?.let {
                    for (k in 0..2) t[k] = it.getDouble(k).toFloat()
                }
                obj.optJSONArray("rotation")?.let {
                    for (k in 0..3) r[k] = it.getDouble(k).toFloat()
                }
                obj.optJSONArray("scale")?.let {
                    for (k in 0..2) s[k] = it.getDouble(k).toFloat()
                }
                composeTrsMatrix(t, r, s, localM)
            }
            list += GlbNodeDef(
                index = i,
                name = obj.optString("name", "node_$i"),
                parentIndex = parentMap[i],
                children = children,
                meshIndex = obj.optInt("mesh", -1),
                skinIndex = obj.optInt("skin", -1),
                hasMatrix = hasM,
                localMatrix = localM,
                translation = t,
                rotation = r,
                scale = s
            )
        }
        return list
    }

    private fun parseImages(assetKey: String, json: JSONObject, bin: ByteArray, maxDim: Int): List<GlbImageAsset> {
        val imgs = json.optJSONArray("images") ?: return emptyList()
        val bvArr = json.optJSONArray("bufferViews") ?: return emptyList()
        val list = ArrayList<GlbImageAsset>(imgs.length())
        for (i in 0 until imgs.length()) {
            val imgObj = imgs.getJSONObject(i)
            val mime = imgObj.optString("mimeType", "image/png")
            val bvIdx = imgObj.optInt("bufferView", -1)
            val bmp = if (bvIdx in 0 until bvArr.length()) {
                val bv = bvArr.getJSONObject(bvIdx)
                val off = bv.optInt("byteOffset", 0)
                val len = bv.optInt("byteLength", 0)
                if (off >= 0 && off + len <= bin.size && len > 0) {
                    decodeScaledBitmap(bin, off, len, maxDim)
                } else null
            } else null
            list += GlbImageAsset(idKey = "${assetKey}_img_$i", mimeType = mime, bitmap = bmp)
        }
        return list
    }

    private fun decodeScaledBitmap(data: ByteArray, offset: Int, length: Int, maxDim: Int): Bitmap? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(data, offset, length, boundsOpts)
            var sample = 1
            val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
            if (maxSide > maxDim) {
                while ((maxSide / sample) > maxDim) sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(data, offset, length, decodeOpts)
        } catch (_: Throwable) {
            null
        }
    }

    private fun parseMaterials(json: JSONObject): List<GlbMaterial> {
        val mats = json.optJSONArray("materials") ?: return emptyList()
        val textures = json.optJSONArray("textures") ?: JSONArray()
        fun textureToImageIdx(texIdx: Int): Int {
            if (texIdx !in 0 until textures.length()) return -1
            return textures.getJSONObject(texIdx).optInt("source", -1)
        }
        val list = ArrayList<GlbMaterial>(mats.length())
        for (i in 0 until mats.length()) {
            val m = mats.getJSONObject(i)
            val pbr = m.optJSONObject("pbrMetallicRoughness")
            val bcArr = pbr?.optJSONArray("baseColorFactor")
            val bc = floatArrayOf(1f, 1f, 1f, 1f)
            if (bcArr != null && bcArr.length() >= 3) {
                bc[0] = bcArr.getDouble(0).toFloat()
                bc[1] = bcArr.getDouble(1).toFloat()
                bc[2] = bcArr.getDouble(2).toFloat()
                bc[3] = if (bcArr.length() > 3) bcArr.getDouble(3).toFloat() else 1f
            }
            val metallic = pbr?.optDouble("metallicFactor", 0.0)?.toFloat() ?: 0f
            val roughness = pbr?.optDouble("roughnessFactor", 0.65)?.toFloat() ?: 0.65f
            val bcTex = pbr?.optJSONObject("baseColorTexture")?.optInt("index", -1) ?: -1
            val mrTex = pbr?.optJSONObject("metallicRoughnessTexture")?.optInt("index", -1) ?: -1
            val normTex = m.optJSONObject("normalTexture")?.optInt("index", -1) ?: -1
            val emArr = m.optJSONArray("emissiveFactor")
            val em = floatArrayOf(0f, 0f, 0f)
            if (emArr != null && emArr.length() >= 3) {
                for (k in 0..2) em[k] = emArr.getDouble(k).toFloat()
            }
            list += GlbMaterial(
                name = m.optString("name", "mat_$i"),
                baseColor = bc,
                metallic = metallic,
                roughness = roughness,
                emissive = em,
                baseColorImageIndex = textureToImageIdx(bcTex),
                normalImageIndex = textureToImageIdx(normTex),
                metallicRoughnessImageIndex = textureToImageIdx(mrTex),
                doubleSided = m.optBoolean("doubleSided", false)
            )
        }
        return list
    }

    private fun parseFirstSkin(json: JSONObject, bin: ByteArray, nodes: List<GlbNodeDef>): GlbSkinDef? {
        val skins = json.optJSONArray("skins") ?: return null
        if (skins.length() == 0) return null
        val sObj = skins.getJSONObject(0)
        val jArr = sObj.optJSONArray("joints") ?: return null
        val joints = IntArray(jArr.length()) { jArr.getInt(it) }
        val jointNames = joints.map { jIdx -> nodes.getOrNull(jIdx)?.name ?: "joint_$jIdx" }
        val ibmIdx = sObj.optInt("inverseBindMatrices", -1)
        val ibm = if (ibmIdx >= 0) {
            readFloatAccessor(json, bin, ibmIdx, 16)
        } else {
            FloatArray(joints.size * 16).apply {
                for (j in joints.indices) Matrix.setIdentityM(this, j * 16)
            }
        }
        return GlbSkinDef(
            name = sObj.optString("name", "Armature"),
            jointNodeIndices = joints,
            jointNames = jointNames,
            inverseBindMatrices = ibm
        )
    }

    private fun parseAnimations(json: JSONObject, bin: ByteArray, nodes: List<GlbNodeDef>): List<GlbAnimationClip> {
        val anims = json.optJSONArray("animations") ?: return emptyList()
        val list = ArrayList<GlbAnimationClip>(anims.length())
        for (aIdx in 0 until anims.length()) {
            val aObj = anims.getJSONObject(aIdx)
            val samplersArr = aObj.optJSONArray("samplers") ?: continue
            val channelsArr = aObj.optJSONArray("channels") ?: continue

            val parsedSamplers = ArrayList<GlbAnimSampler>(samplersArr.length())
            var maxDur = 0.05f
            for (si in 0 until samplersArr.length()) {
                val sObj = samplersArr.getJSONObject(si)
                val inIdx = sObj.getInt("input")
                val outIdx = sObj.getInt("output")
                val interp = sObj.optString("interpolation", "LINEAR")
                val times = readFloatAccessor(json, bin, inIdx, 1)
                val numComp = accessorNumComponents(json.getJSONArray("accessors").getJSONObject(outIdx).getString("type"))
                val values = readFloatAccessor(json, bin, outIdx, numComp)
                if (times.isNotEmpty() && times.last() > maxDur) maxDur = times.last()
                parsedSamplers += GlbAnimSampler(
                    inputTimes = times,
                    outputValues = values,
                    numComponents = numComp,
                    isStep = interp == "STEP"
                )
            }

            val channels = ArrayList<GlbAnimChannel>(channelsArr.length())
            for (ci in 0 until channelsArr.length()) {
                val cObj = channelsArr.getJSONObject(ci)
                val target = cObj.optJSONObject("target") ?: continue
                val nodeIdx = target.optInt("node", -1)
                if (nodeIdx !in nodes.indices) continue
                val pathStr = target.optString("path", "")
                val path = when (pathStr) {
                    "translation" -> GlbAnimPath.TRANSLATION
                    "rotation" -> GlbAnimPath.ROTATION
                    "scale" -> GlbAnimPath.SCALE
                    else -> continue
                }
                val sIdx = cObj.optInt("sampler", -1)
                if (sIdx !in parsedSamplers.indices) continue
                channels += GlbAnimChannel(
                    targetNode = nodeIdx,
                    targetNodeName = nodes[nodeIdx].name,
                    path = path,
                    sampler = parsedSamplers[sIdx]
                )
            }

            list += GlbAnimationClip(
                name = aObj.optString("name", "clip_$aIdx"),
                durationSec = maxDur,
                channels = channels
            )
        }
        return list
    }

    private fun accessorNumComponents(type: String): Int = when (type) {
        "SCALAR" -> 1
        "VEC2" -> 2
        "VEC3" -> 3
        "VEC4" -> 4
        "MAT4" -> 16
        else -> 1
    }

    private fun readFloatAccessor(json: JSONObject, bin: ByteArray, accIdx: Int, expectedComp: Int): FloatArray {
        val acc = json.getJSONArray("accessors").getJSONObject(accIdx)
        val count = acc.getInt("count")
        val compType = acc.getInt("componentType")
        val normalized = acc.optBoolean("normalized", false)
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx < 0) return FloatArray(count * expectedComp)
        val bv = json.getJSONArray("bufferViews").getJSONObject(bvIdx)
        val baseOff = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val compSize = when (compType) {
            5120, 5121 -> 1
            5122, 5123 -> 2
            else -> 4
        }
        val stride = bv.optInt("byteStride", expectedComp * compSize).coerceAtLeast(expectedComp * compSize)
        val out = FloatArray(count * expectedComp)
        val bb = ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until count) {
            val rowOff = baseOff + i * stride
            for (c in 0 until expectedComp) {
                val p = rowOff + c * compSize
                out[i * expectedComp + c] = when (compType) {
                    5126 -> bb.getFloat(p)
                    5121 -> { // UNSIGNED_BYTE
                        val v = bb.get(p).toInt() and 0xFF
                        if (normalized) v / 255f else v.toFloat()
                    }
                    5120 -> { // BYTE
                        val v = bb.get(p).toInt()
                        if (normalized) max(-1f, v / 127f) else v.toFloat()
                    }
                    5123 -> { // UNSIGNED_SHORT
                        val v = bb.getShort(p).toInt() and 0xFFFF
                        if (normalized) v / 65535f else v.toFloat()
                    }
                    5122 -> { // SHORT
                        val v = bb.getShort(p).toInt()
                        if (normalized) max(-1f, v / 32767f) else v.toFloat()
                    }
                    else -> bb.getFloat(p)
                }
            }
        }
        return out
    }

    private fun readInt4Accessor(json: JSONObject, bin: ByteArray, accIdx: Int): IntArray {
        val acc = json.getJSONArray("accessors").getJSONObject(accIdx)
        val count = acc.getInt("count")
        val compType = acc.getInt("componentType")
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx < 0) return IntArray(count * 4)
        val bv = json.getJSONArray("bufferViews").getJSONObject(bvIdx)
        val baseOff = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val compSize = when (compType) {
            5120, 5121 -> 1
            5122, 5123 -> 2
            else -> 4
        }
        val stride = bv.optInt("byteStride", 4 * compSize).coerceAtLeast(4 * compSize)
        val out = IntArray(count * 4)
        val bb = ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until count) {
            val rowOff = baseOff + i * stride
            for (c in 0 until 4) {
                val p = rowOff + c * compSize
                out[i * 4 + c] = when (compType) {
                    5121 -> bb.get(p).toInt() and 0xFF
                    5123 -> bb.getShort(p).toInt() and 0xFFFF
                    5125 -> bb.getInt(p)
                    else -> bb.getShort(p).toInt() and 0xFFFF
                }
            }
        }
        return out
    }

    private fun readIndicesAccessor(json: JSONObject, bin: ByteArray, accIdx: Int): IntArray {
        val acc = json.getJSONArray("accessors").getJSONObject(accIdx)
        val count = acc.getInt("count")
        val compType = acc.getInt("componentType")
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx < 0) return IntArray(0)
        val bv = json.getJSONArray("bufferViews").getJSONObject(bvIdx)
        val baseOff = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val bb = ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN)
        val out = IntArray(count)
        for (i in 0 until count) {
            out[i] = when (compType) {
                5121 -> bb.get(baseOff + i).toInt() and 0xFF
                5123 -> bb.getShort(baseOff + i * 2).toInt() and 0xFFFF
                5125 -> bb.getInt(baseOff + i * 4)
                else -> bb.getShort(baseOff + i * 2).toInt() and 0xFFFF
            }
        }
        return out
    }

    fun composeTrsMatrix(t: FloatArray, q: FloatArray, s: FloatArray, out: FloatArray) {
        val x = q[0]; val y = q[1]; val z = q[2]; val w = q[3]
        val x2 = x + x; val y2 = y + y; val z2 = z + z
        val xx = x * x2; val xy = x * y2; val xz = x * z2
        val yy = y * y2; val yz = y * z2; val zz = z * z2
        val wx = w * x2; val wy = w * y2; val wz = w * z2

        out[0] = (1f - (yy + zz)) * s[0]
        out[1] = (xy + wz) * s[0]
        out[2] = (xz - wy) * s[0]
        out[3] = 0f

        out[4] = (xy - wz) * s[1]
        out[5] = (1f - (xx + zz)) * s[1]
        out[6] = (yz + wx) * s[1]
        out[7] = 0f

        out[8] = (xz + wy) * s[2]
        out[9] = (yz - wx) * s[2]
        out[10] = (1f - (xx + yy)) * s[2]
        out[11] = 0f

        out[12] = t[0]
        out[13] = t[1]
        out[14] = t[2]
        out[15] = 1f
    }

    private fun invertTransposeUpper3x3(m: FloatArray, out3: FloatArray) {
        val a00 = m[0]; val a01 = m[4]; val a02 = m[8]
        val a10 = m[1]; val a11 = m[5]; val a12 = m[9]
        val a20 = m[2]; val a21 = m[6]; val a22 = m[10]
        val det = a00 * (a11 * a22 - a12 * a21) -
            a01 * (a10 * a22 - a12 * a20) +
            a02 * (a10 * a21 - a11 * a20)
        if (abs(det) < 1e-8f) {
            out3[0] = 1f; out3[1] = 0f; out3[2] = 0f
            out3[3] = 0f; out3[4] = 1f; out3[5] = 0f
            out3[6] = 0f; out3[7] = 0f; out3[8] = 1f
            return
        }
        val inv = 1f / det
        // Inverse-transpose stored column-major for 3x3
        out3[0] = (a11 * a22 - a12 * a21) * inv
        out3[3] = (a02 * a21 - a01 * a22) * inv
        out3[6] = (a01 * a12 - a02 * a11) * inv

        out3[1] = (a12 * a20 - a10 * a22) * inv
        out3[4] = (a00 * a22 - a02 * a20) * inv
        out3[7] = (a02 * a10 - a00 * a12) * inv

        out3[2] = (a10 * a21 - a11 * a20) * inv
        out3[5] = (a01 * a20 - a00 * a21) * inv
        out3[8] = (a00 * a11 - a01 * a10) * inv
    }
}
