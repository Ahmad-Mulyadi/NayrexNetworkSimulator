package com.example.engine3d

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.model.*
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class RenderSceneSnapshot(
    val sceneMode: GameSceneMode = GameSceneMode.MAIN_MENU,
    val officeLevel: OfficeLevel = OfficeLevel.LEVEL_1,
    val pcTier: Int = 1,
    val wallAccentIndex: Int = 0,
    val furniture: List<PlacedFurniture> = defaultLevel1Furniture(),
    val employees: List<Employee> = emptyList(),
    val customersCount: Int = 2,
    val minuteOfDay: Int = 8 * 60,
    val weather: WeatherType = WeatherType.SUNNY,
    val activeOutageZone: ServiceZone? = null,
    val vehicle: VehicleType = VehicleType.FOOT,
    val fieldTargetHouseIndex: Int = 0,
    val fieldZone: ServiceZone = ServiceZone.PERKAMPUNGAN,
    val fieldLocationType: FieldLocationType = FieldLocationType.SIMPLE_HOUSE,
    val deviceCondition: DeviceCondition = DeviceCondition.NORMAL,
    val activeMinigame: MinigameType? = null,
    val repairSignalQuality: Float = 0.5f,
    val repairCoverOpen: Boolean = false,
    val repairLedFault: Boolean = false,
    val repairWorkState: RepairWorkState = RepairWorkState(),
    val npcAgents: List<NpcCustomerAgent> = emptyList(),
    val doorOpenAngle: Float = 0f,
    val cameraFocusMode: CameraFocusMode = CameraFocusMode.DEFAULT,
    val lightningFlash: Float = 0f,
    val cameraYawOffset: Float = 0f,
    val cameraZoom: Float = 1.0f,
    val cameraPanX: Float = 0f,
    val cameraPanZ: Float = 0f,
    val cctvMode: Boolean = false,
    val graphicsQuality: Int = 2,
    val targetFps: Int = 60,
    val activePose: String = "idle",
    val selectedStationId: String? = null,
    val effectiveVehicleSpeedBoost: Float = 1.0f,
    val vehicleCargoLevel: Int = 1,
    val bannerInstalled: Boolean = false,
    val waitingRoutersCount: Int = 0,
    val waitingSeatLevel: Int = 1,
    val isShopOpen: Boolean = true
)

data class NpcHeadProjection(
    val npcId: String,
    val normX: Float,
    val normY: Float
)

class NayrexGlRenderer : GLSurfaceView.Renderer {

    @Volatile
    var snapshot: RenderSceneSnapshot = RenderSceneSnapshot()

    @Volatile
    var projectedNpcHeads: Map<String, NpcHeadProjection> = emptyMap()

    @Volatile
    var playerX: Float = 0f

    @Volatile
    var playerZ: Float = 0.6f

    @Volatile
    var playerYaw: Float = 180f

    @Volatile
    private var walkTargetX: Float? = null

    @Volatile
    private var walkTargetZ: Float? = null

    @Volatile
    private var walkTargetYaw: Float = 180f

    @Volatile
    private var pendingArrivalCallback: (() -> Unit)? = null

    @Volatile
    var isWalkingAuto: Boolean = false

    @Volatile
    var surfaceWidth: Int = 1280

    @Volatile
    var surfaceHeight: Int = 720

    private val shader = GlShaderProgram()
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val invVpMatrix = FloatArray(16)
    private val vpLock = Any()
    private val safeVpSnapshot = FloatArray(16)

    private var lastTimeNs = System.nanoTime()
    private var animTime = 0f
    private var walkPhase = 0f
    private var playerWalkBlend = 0f
    private var animatedDoorAngle = 0f
    private val charScratch = GlbAnimator.SkinnedPoseScratch(maxNodes = 64, maxVerts = 2048, maxJoints = 64)

    private var camX = 14.5f
    private var camY = 14.2f
    private var camZ = 14.5f
    private var camLookX = -0.35f
    private var camLookY = 0.42f
    private var camLookZ = 0.25f

    private var lastSceneMode: GameSceneMode = GameSceneMode.MAIN_MENU

    private class NpcVisualState(
        var x: Float,
        var z: Float,
        var yaw: Float,
        var walkPhase: Float,
        var talkBlend: Float,
        var walkBlend: Float = 0f
    )

    private val npcVisualMap = mutableMapOf<String, NpcVisualState>()
    private val empVisualMap = mutableMapOf<String, NpcVisualState>()

    private fun shortestAngleDelta(fromDeg: Float, toDeg: Float): Float {
        var diff = ((toDeg - fromDeg) % 360f + 540f) % 360f - 180f
        if (diff < -180f) diff += 360f
        return diff
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        try {
            shader.init(hiResScale = if (snapshot.graphicsQuality >= 2) 2 else 1)
            if (GlbAssetRegistry.isInitialized()) GlbAssetRegistry.prewarmCoreModels()
        } catch (_: Throwable) {
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
        val ratio = surfaceWidth.toFloat() / surfaceHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 16.0f, ratio, 0.5f, 320f)
    }

    fun resetPlayerForScene(mode: GameSceneMode) {
        walkTargetX = null
        walkTargetZ = null
        pendingArrivalCallback = null
        isWalkingAuto = false
        when (mode) {
            GameSceneMode.OFFICE_25D -> {
                playerX = -0.2f
                playerZ = 0.6f
                playerYaw = 180f
            }
            GameSceneMode.FIELD_3D -> {
                playerX = -6.5f
                playerZ = 1.6f
                playerYaw = 90f
            }
            else -> Unit
        }
    }

    fun walkToStation(
        targetX: Float,
        targetZ: Float,
        facingYaw: Float = 180f,
        onArrived: () -> Unit
    ) {
        val dx = targetX - playerX
        val dz = targetZ - playerZ
        val dist = sqrt(dx * dx + dz * dz)
        if (dist < 0.45f) {
            playerYaw = facingYaw
            isWalkingAuto = false
            onArrived()
            return
        }
        walkTargetX = targetX
        walkTargetZ = targetZ
        walkTargetYaw = facingYaw
        pendingArrivalCallback = onArrived
        isWalkingAuto = true
    }

    fun pickStationAtScreenTap(screenX: Float, screenY: Float): String? {
        val s = snapshot
        if (s.sceneMode != GameSceneMode.OFFICE_25D && s.sceneMode != GameSceneMode.FIELD_3D) return null

        val ndcX = (2f * screenX / surfaceWidth) - 1f
        val ndcY = 1f - (2f * screenY / surfaceHeight)

        val vpCopy = FloatArray(16)
        synchronized(vpLock) {
            System.arraycopy(safeVpSnapshot, 0, vpCopy, 0, 16)
        }
        if (!Matrix.invertM(invVpMatrix, 0, vpCopy, 0)) return null

        val nearWorld = FloatArray(4)
        val farWorld = FloatArray(4)
        Matrix.multiplyMV(nearWorld, 0, invVpMatrix, 0, floatArrayOf(ndcX, ndcY, -1f, 1f), 0)
        Matrix.multiplyMV(farWorld, 0, invVpMatrix, 0, floatArrayOf(ndcX, ndcY, 1f, 1f), 0)
        if (abs(nearWorld[3]) < 1e-5f || abs(farWorld[3]) < 1e-5f) return null

        for (i in 0..2) {
            nearWorld[i] /= nearWorld[3]
            farWorld[i] /= farWorld[3]
        }

        val dirY = farWorld[1] - nearWorld[1]
        if (abs(dirY) < 1e-4f) return null
        val t = (0.65f - nearWorld[1]) / dirY
        if (t <= 0f) return null

        val hitX = nearWorld[0] + (farWorld[0] - nearWorld[0]) * t
        val hitZ = nearWorld[2] + (farWorld[2] - nearWorld[2]) * t

        if (s.sceneMode == GameSceneMode.OFFICE_25D) {
            var bestId: String? = null
            var bestDist = 1.65f
            for (f in s.furniture) {
                val dx = hitX - f.gridX
                val dz = hitZ - f.gridZ
                val d = sqrt(dx * dx + dz * dz)
                if (d < bestDist) {
                    bestDist = d
                    bestId = "furn:${f.type.name}"
                }
            }
            val nanay = s.npcAgents.firstOrNull { it.isNanaySpecial }
            if (nanay != null) {
                val ndx = hitX - nanay.x
                val ndz = hitZ - nanay.z
                val nDist = sqrt(ndx * ndx + ndz * ndz)
                if (nDist < 1.25f && nDist <= bestDist) {
                    return "nanay:meet"
                }
            }
            val doorX = -s.officeLevel.halfWidth + 0.5f
            val doorZ = 0.2f
            val doorDist = sqrt((hitX - doorX) * (hitX - doorX) + (hitZ - doorZ) * (hitZ - doorZ))
            if (doorDist < 1.55f && doorDist < bestDist) {
                return "door:field"
            }
            return bestId
        } else {
            val targetX = -4.5f + (s.fieldTargetHouseIndex % 3) * 4.5f
            val targetZ = -3.2f
            val houseDist = sqrt((hitX - targetX) * (hitX - targetX) + (hitZ - targetZ) * (hitZ - targetZ))
            if (houseDist < 2.6f) return "field:customer_house"

            val vanDist = sqrt((hitX + 6.5f) * (hitX + 6.5f) + (hitZ - 1.6f) * (hitZ - 1.6f))
            if (vanDist < 2.2f) return "field:return_office"
            return null
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        if (shader.program == 0) return
        val s = snapshot
        if (s.targetFps <= 30) {
            try {
                Thread.sleep(16L)
            } catch (_: InterruptedException) {
            }
        }
        val now = System.nanoTime()
        val dt = ((now - lastTimeNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.05f)
        lastTimeNs = now
        animTime += dt

        if (s.sceneMode != lastSceneMode) {
            resetPlayerForScene(s.sceneMode)
            lastSceneMode = s.sceneMode
        }

        animatedDoorAngle += (s.doorOpenAngle - animatedDoorAngle) * (dt * 7.5f).coerceIn(0f, 1f)
        updateAutoWalk(s, dt)
        updateCamera(s, dt)
        applySkyAndLighting(s)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(shader.program)
        val envWetness = if (s.sceneMode == GameSceneMode.REPAIR_3D) 0f else s.weather.rainIntensity
        val envLightning = if (s.sceneMode == GameSceneMode.REPAIR_3D) 0f else s.lightningFlash
        shader.setEnvironmentState(camX, camY, camZ, envWetness, envLightning)

        when (s.sceneMode) {
            GameSceneMode.MAIN_MENU -> renderMainMenuOffice(s)
            GameSceneMode.OFFICE_25D -> renderOffice25D(s)
            GameSceneMode.FIELD_3D -> renderField3D(s)
            GameSceneMode.REPAIR_3D -> renderRepairWorkbench3D(s)
        }
    }

    private fun avoidOfficeObstacles(s: RenderSceneSnapshot, curX: Float, curZ: Float, nx: Float, nz: Float): Pair<Float, Float> {
        var rx = nx
        var rz = nz
        for (f in s.furniture) {
            if (f.type.category == FurnitureCategory.WALL_DECOR ||
                f.type.category == FurnitureCategory.LIGHTING ||
                f.type == FurnitureType.WORKSHOP_RUG
            ) continue
            val halfW = f.type.width * 0.5f + 0.34f
            val halfD = f.type.depth * 0.5f + 0.34f
            val dx = curX - f.gridX
            val dz = curZ - f.gridZ
            if (abs(dx) < halfW && abs(dz) < halfD) {
                if (abs(dx / halfW) > abs(dz / halfD)) {
                    rx += if (dx >= 0f) 0.45f else -0.45f
                } else {
                    rz += if (dz >= 0f) 0.45f else -0.45f
                }
            }
        }
        val len = sqrt(rx * rx + rz * rz).coerceAtLeast(1e-4f)
        return (rx / len) to (rz / len)
    }

    private fun updateAutoWalk(s: RenderSceneSnapshot, dt: Float) {
        val tx = walkTargetX
        val tz = walkTargetZ
        if (tx == null || tz == null) {
            walkPhase = 0f
            playerWalkBlend = (playerWalkBlend - dt * 8f).coerceAtLeast(0f)
            isWalkingAuto = false
            return
        }

        val dx = tx - playerX
        val dz = tz - playerZ
        val dist = sqrt(dx * dx + dz * dz)
        val baseSpeed = if (s.sceneMode == GameSceneMode.FIELD_3D) {
            4.2f * s.effectiveVehicleSpeedBoost * s.weather.movementMultiplier
        } else {
            3.3f
        }
        // Smooth acceleration & deceleration near arrival
        val easeFactor = (dist / 0.85f).coerceIn(0.45f, 1.0f)
        val speed = baseSpeed * easeFactor

        if (dist <= speed * dt + 0.12f) {
            playerX = tx
            playerZ = tz
            playerYaw += shortestAngleDelta(playerYaw, walkTargetYaw) * 0.65f
            playerYaw = walkTargetYaw
            walkTargetX = null
            walkTargetZ = null
            walkPhase = 0f
            playerWalkBlend = (playerWalkBlend - dt * 8f).coerceAtLeast(0f)
            isWalkingAuto = false
            val cb = pendingArrivalCallback
            pendingArrivalCallback = null
            cb?.invoke()
        } else {
            val rawNx = dx / dist
            val rawNz = dz / dist
            val (nx, nz) = if (s.sceneMode == GameSceneMode.OFFICE_25D && dist > 0.65f) {
                avoidOfficeObstacles(s, playerX, playerZ, rawNx, rawNz)
            } else {
                rawNx to rawNz
            }
            playerX += nx * speed * dt
            playerZ += nz * speed * dt
            val targetHeading = Math.toDegrees(atan2(nx.toDouble(), nz.toDouble())).toFloat()
            playerYaw += shortestAngleDelta(playerYaw, targetHeading) * (dt * 12f).coerceIn(0.15f, 1f)
            walkPhase += dt * speed * 3.8f
            playerWalkBlend = (playerWalkBlend + dt * 7f).coerceIn(0f, 1f)
            isWalkingAuto = true
        }
    }

    private fun updateCamera(s: RenderSceneSnapshot, dt: Float) {
        val lerp = (dt * 7.5f).coerceIn(0.06f, 0.40f)
        val zoom = s.cameraZoom.coerceIn(0.55f, 1.85f)
        val distScale = 1f / zoom
        val panX = s.cameraPanX.coerceIn(-6.5f, 6.5f)
        val panZ = s.cameraPanZ.coerceIn(-6.5f, 6.5f)
        var targetX = 11.2f
        var targetY = 9.0f
        var targetZ = 11.2f
        var lx = 0f
        var ly = 0.7f
        var lz = 0f

        when (s.sceneMode) {
            GameSceneMode.MAIN_MENU -> {
                val sway = sin(animTime * 0.25f) * 0.75f
                val dist = (21.5f + s.officeLevel.level * 1.8f)
                val yaw = Math.toRadians(45.0).toFloat()
                targetX = sin(yaw) * dist + sway
                targetY = dist * 0.72f
                targetZ = cos(yaw) * dist - sway * 0.5f
                lx = -1.65f; ly = 0.45f; lz = 0.2f
            }
            GameSceneMode.OFFICE_25D -> {
                if (s.cctvMode) {
                    targetX = -s.officeLevel.halfWidth + 0.6f + panX * 0.4f
                    targetY = 10.8f * distScale
                    targetZ = -s.officeLevel.halfDepth + 0.6f + panZ * 0.4f
                    lx = 0.4f + panX * 0.4f; ly = 0.45f; lz = 0.4f + panZ * 0.4f
                } else {
                    when (s.cameraFocusMode) {
                        CameraFocusMode.DOOR -> {
                            targetX = -s.officeLevel.halfWidth + 6.4f
                            targetY = 6.2f
                            targetZ = 6.0f
                            lx = -s.officeLevel.halfWidth + 0.2f; ly = 0.9f; lz = 0.25f
                        }
                        CameraFocusMode.CASHIER -> {
                            targetX = 5.4f
                            targetY = 6.6f
                            targetZ = 7.0f
                            lx = -1.8f; ly = 0.75f; lz = 0.7f
                        }
                        CameraFocusMode.WORKBENCH -> {
                            targetX = 8.4f
                            targetY = 6.4f
                            targetZ = 5.8f
                            lx = 2.0f; ly = 0.8f; lz = -1.2f
                        }
                        CameraFocusMode.DEFAULT -> {
                            val yaw = Math.toRadians((45f + s.cameraYawOffset).toDouble()).toFloat()
                            val dist = (22.6f + s.officeLevel.level * 2.1f) * distScale
                            lx = -0.35f + panX
                            ly = 0.42f
                            lz = 0.25f + panZ
                            targetX = lx + sin(yaw) * dist
                            targetY = dist * 0.72f
                            targetZ = lz + cos(yaw) * dist
                        }
                    }
                }
            }
            GameSceneMode.FIELD_3D -> {
                val yaw = Math.toRadians((28f + s.cameraYawOffset).toDouble()).toFloat()
                val dist = 17.6f * distScale
                lx = playerX * 0.65f + panX
                ly = 0.85f
                lz = -1.2f + panZ
                targetX = lx + sin(yaw) * dist
                targetY = 11.2f * distScale
                targetZ = lz + cos(yaw) * dist
            }
            GameSceneMode.REPAIR_3D -> {
                val sway = sin(animTime * 0.45f) * 0.10f
                val closeOffset = if (s.activeMinigame == MinigameType.CONNECTOR_CRIMP) -0.95f else 0f
                val orbitYaw = Math.toRadians(s.repairWorkState.workbenchYaw.coerceIn(-75f, 75f).toDouble())
                val orbitPitch = Math.toRadians((38f + s.repairWorkState.workbenchPitch.coerceIn(-22f, 22f)).toDouble())
                val radius = 6.6f + closeOffset
                targetX = (sin(orbitYaw) * cos(orbitPitch) * radius).toFloat() + sway
                targetY = ((sin(orbitPitch) * radius).toFloat() + 0.35f).coerceIn(2.0f, 6.2f)
                targetZ = (cos(orbitYaw) * cos(orbitPitch) * radius).toFloat()
                lx = 0f; ly = 0.18f; lz = 0.08f
            }
        }

        camX += (targetX - camX) * lerp
        camY += (targetY - camY) * lerp
        camZ += (targetZ - camZ) * lerp
        camLookX += (lx - camLookX) * lerp
        camLookY += (ly - camLookY) * lerp
        camLookZ += (lz - camLookZ) * lerp

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, camLookX, camLookY, camLookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(shader.vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        synchronized(vpLock) {
            System.arraycopy(shader.vpMatrix, 0, safeVpSnapshot, 0, 16)
        }
    }

    private fun applySkyAndLighting(s: RenderSceneSnapshot) {
        val hour = s.minuteOfDay / 60f
        val isNight = hour >= 18f || hour < 6f
        val isDusk = (hour in 16.5f..18.5f) || (hour in 5.5f..7.0f)
        val flashBoost = if (s.sceneMode == GameSceneMode.REPAIR_3D) 0f else s.lightningFlash * 0.36f

        val bgR: Float; val bgG: Float; val bgB: Float
        val ambR: Float; val ambG: Float; val ambB: Float
        when {
            s.sceneMode == GameSceneMode.REPAIR_3D -> {
                bgR = 0.08f; bgG = 0.11f; bgB = 0.17f
                ambR = 0.48f; ambG = 0.54f; ambB = 0.60f
            }
            s.weather == WeatherType.STORM -> {
                bgR = (0.18f + flashBoost * 0.55f).coerceAtMost(0.75f)
                bgG = (0.21f + flashBoost * 0.62f).coerceAtMost(0.82f)
                bgB = (0.28f + flashBoost * 0.72f).coerceAtMost(0.95f)
                ambR = (0.38f + flashBoost * 0.8f).coerceAtMost(0.92f)
                ambG = (0.41f + flashBoost * 0.85f).coerceAtMost(0.95f)
                ambB = (0.48f + flashBoost * 0.9f).coerceAtMost(1.0f)
            }
            s.weather == WeatherType.RAINY -> {
                bgR = 0.23f; bgG = 0.26f; bgB = 0.33f
                ambR = 0.44f; ambG = 0.47f; ambB = 0.53f
            }
            s.weather == WeatherType.CLOUDY -> {
                bgR = 0.26f; bgG = 0.29f; bgB = 0.36f
                ambR = 0.48f; ambG = 0.50f; ambB = 0.55f
            }
            isNight -> {
                bgR = 0.14f; bgG = 0.17f; bgB = 0.25f
                ambR = 0.38f; ambG = 0.42f; ambB = 0.50f
            }
            isDusk -> {
                bgR = 0.25f; bgG = 0.25f; bgB = 0.32f
                ambR = 0.50f; ambG = 0.48f; ambB = 0.46f
            }
            else -> {
                bgR = 0.28f; bgG = 0.32f; bgB = 0.40f
                ambR = 0.52f; ambG = 0.54f; ambB = 0.56f
            }
        }
        GLES20.glClearColor(bgR, bgG, bgB, 1f)
        GLES20.glUseProgram(shader.program)
        GLES20.glUniform3f(shader.uAmbientHandle, ambR, ambG, ambB)
        GLES20.glUniform3f(shader.uLightDirHandle, 0.56f, 0.84f, 0.36f)
    }

    private fun renderMainMenuOffice(s: RenderSceneSnapshot) {
        val level = if (s.officeLevel.level < 3) OfficeLevel.LEVEL_3 else s.officeLevel
        Model3dDrawer.drawOfficeRoom3D(shader, level, s.wallAccentIndex, animTime = animTime, weather = s.weather, minuteOfDay = s.minuteOfDay)
        Model3dDrawer.drawExteriorNeighborhood3D(shader, level.halfWidth, level.halfDepth, animTime, s.minuteOfDay, s.weather, s.graphicsQuality, camX, camZ)
        for (f in s.furniture) {
            Model3dDrawer.drawFurniture3D(shader, f.type, f.gridX, f.gridZ, f.rotationDeg.toFloat(), animTime, false, s.pcTier, graphicsQuality = s.graphicsQuality, camX = camX, camZ = camZ, minuteOfDay = s.minuteOfDay)
        }
        drawCharacter(x = -1.7f, z = -1.0f, yaw = 180f, walk = 0f, pose = "typing", shirtR = 0.14f, shirtG = 0.36f, shirtB = 0.72f, isUniform = true, hasCap = true)
        drawCharacter(x = 2.1f, z = -0.9f, yaw = 180f, walk = 0f, pose = "repairing", shirtR = 0.18f, shirtG = 0.62f, shirtB = 0.44f, isUniform = true, variantSeed = 1)
        drawCharacter(x = -1.4f, z = 0.9f, yaw = 270f, walk = 0f, pose = "idle", shirtR = 0.74f, shirtG = 0.48f, shirtB = 0.24f, variantSeed = 2, outfitStyle = NpcOutfitStyle.BATIK_ID, isSpeaking = true)
    }

    private fun renderOffice25D(s: RenderSceneSnapshot) {
        Model3dDrawer.drawOfficeRoom3D(
            shader = shader,
            level = s.officeLevel,
            wallAccentIndex = s.wallAccentIndex,
            includeSidewalk = true,
            doorOpenAngle = animatedDoorAngle,
            animTime = animTime,
            weather = s.weather,
            minuteOfDay = s.minuteOfDay,
            bannerInstalled = s.bannerInstalled,
            waitingRoutersCount = s.waitingRoutersCount,
            isShopOpen = s.isShopOpen
        )
        Model3dDrawer.drawExteriorNeighborhood3D(
            shader = shader,
            hw = s.officeLevel.halfWidth,
            hd = s.officeLevel.halfDepth,
            animTime = animTime,
            minuteOfDay = s.minuteOfDay,
            weather = s.weather,
            graphicsQuality = s.graphicsQuality,
            camX = camX,
            camZ = camZ
        )

        for (f in s.furniture) {
            val isSel = s.selectedStationId == "furn:${f.type.name}"
            Model3dDrawer.drawFurniture3D(
                shader = shader,
                type = f.type,
                x = f.gridX,
                z = f.gridZ,
                rot = f.rotationDeg.toFloat(),
                animTime = animTime,
                selected = isSel,
                pcTier = s.pcTier,
                graphicsQuality = s.graphicsQuality,
                camX = camX,
                camZ = camZ,
                minuteOfDay = s.minuteOfDay,
                waitingSeatLevel = s.waitingSeatLevel
            )
        }

        val pose = if (isWalkingAuto) "idle" else s.activePose
        val playerLod = Asset3dManager.computeLod(s.graphicsQuality, playerX, playerZ, camX, camZ)
        drawCharacter(
            x = playerX,
            z = playerZ,
            yaw = playerYaw,
            walk = walkPhase,
            pose = pose,
            shirtR = 0.10f,
            shirtG = 0.38f,
            shirtB = 0.76f,
            isUniform = true,
            hasCap = true,
            lod = playerLod,
            walkBlend = playerWalkBlend
        )

        val counterFurn = s.furniture.firstOrNull { it.type == FurnitureType.CASHIER_COUNTER }
        val rackFurn = s.furniture.firstOrNull { it.type == FurnitureType.SUPPLY_RACK }
        val hasCounterQueue = s.npcAgents.any { it.state == NpcState.INTERACTING || it.state == NpcState.WAITING || it.state == NpcState.TRANSACTION }

        // Customer's router placed cleanly on the cashier counter top while interacting / checking out
        val counterRouterNpc = s.npcAgents.firstOrNull {
            it.carryingRouter && it.queueSlot == 0 && (it.state == NpcState.INTERACTING || it.state == NpcState.TRANSACTION)
        } ?: s.npcAgents.firstOrNull {
            it.carryingRouter && (it.state == NpcState.INTERACTING || it.state == NpcState.TRANSACTION)
        }
        if (counterFurn != null && counterRouterNpc != null) {
            val radC = Math.toRadians(counterFurn.rotationDeg.toDouble()).toFloat()
            val cosC = cos(radC)
            val sinC = sin(radC)
            val lx = -0.34f
            val lz = -0.16f
            val rx = counterFurn.gridX + lx * cosC + lz * sinC
            val rz = counterFurn.gridZ - lx * sinC + lz * cosC
            val deskRouter = GlbAssetRegistry.getRouterClosedModel()
            if (deskRouter != null) {
                val rs = 0.36f / deskRouter.sizeX
                shader.drawGlbModel(deskRouter, rx, 1.132f, rz, rs, rs, rs, rotY = counterFurn.rotationDeg.toFloat() + 180f)
            } else {
                shader.drawMesh(MeshLibrary.meshRouterSculptedShell, rx, 1.18f, rz, 0.34f, 0.10f, 0.24f, counterFurn.rotationDeg.toFloat(), 0.16f, 0.22f, 0.30f, tex = TexId.PLASTIC_ROUGH)
            }
        }

        val benchStations = s.furniture.filter {
            it.type == FurnitureType.REPAIR_BENCH || it.type == FurnitureType.TECH_DESK || it.type == FurnitureType.PC_DESK
        }
        val activeEmpIds = s.employees.map { it.id }.toSet()
        empVisualMap.keys.retainAll(activeEmpIds)

        var occupiedBenchCount = 0
        s.employees.forEachIndexed { idx, emp ->
            var targetX = emp.deskX
            var targetZ = emp.deskZ
            var targetYaw = 180f
            var targetPose = "typing"
            val isCashierStaff = emp.role == EmployeeRole.CASHIER || emp.role == EmployeeRole.ADMIN

            if (emp.assignedJobId != null) {
                // Assigned employees remain ALWAYS visible and walk to their own free workbench/tech desk slot!
                val bench = benchStations.getOrNull(occupiedBenchCount % benchStations.size.coerceAtLeast(1))
                occupiedBenchCount++
                if (bench != null) {
                    val radB = Math.toRadians(bench.rotationDeg.toDouble()).toFloat()
                    val sideOffset = ((idx % 2) - 0.5f) * 0.42f
                    targetX = (bench.gridX + sin(radB) * 0.76f + cos(radB) * sideOffset)
                        .coerceIn(-s.officeLevel.halfWidth + 0.7f, s.officeLevel.halfWidth - 0.7f)
                    targetZ = (bench.gridZ + cos(radB) * 0.76f - sin(radB) * sideOffset)
                        .coerceIn(-s.officeLevel.halfDepth + 0.7f, s.officeLevel.halfDepth - 0.7f)
                    targetYaw = (bench.rotationDeg + 180f) % 360f
                }
                targetPose = if (emp.role == EmployeeRole.INSTALL_TECH || emp.role == EmployeeRole.SERVICE_TECH) "repairing" else "typing"
            } else if (isCashierStaff && counterFurn != null) {
                val radC = Math.toRadians(counterFurn.rotationDeg.toDouble()).toFloat()
                targetX = counterFurn.gridX + sin(radC) * 0.78f
                targetZ = counterFurn.gridZ + cos(radC) * 0.78f
                targetYaw = (counterFurn.rotationDeg + 180f) % 360f
                targetPose = if (hasCounterQueue) "cashier" else "cleaning_desk"
            } else {
                // Natural varied idle schedule with real walking targets (never teleporting)
                val activityIndex = ((animTime + idx * 4.7f) / 10.0f).toInt() % 4
                when (activityIndex) {
                    0 -> {
                        val sweepPhase = sin(animTime * 0.70f + idx * 1.4f)
                        targetX = (0.25f + (idx % 2) * 0.9f + sweepPhase * 0.65f)
                            .coerceIn(-s.officeLevel.halfWidth + 0.9f, s.officeLevel.halfWidth - 0.9f)
                        targetZ = (0.85f + cos(animTime * 0.55f + idx) * 0.55f)
                            .coerceIn(-s.officeLevel.halfDepth + 0.9f, s.officeLevel.halfDepth - 0.9f)
                        targetYaw = if (sweepPhase >= 0f) 90f else 270f
                        targetPose = "sweeping"
                    }
                    1 if rackFurn != null -> {
                        val radR = Math.toRadians(rackFurn.rotationDeg.toDouble()).toFloat()
                        targetX = rackFurn.gridX + sin(radR) * 0.76f + (idx % 2 - 0.5f) * 0.36f
                        targetZ = rackFurn.gridZ + cos(radR) * 0.76f
                        targetYaw = (rackFurn.rotationDeg + 180f) % 360f
                        targetPose = "inspect_rack"
                    }
                    2 if benchStations.isNotEmpty() -> {
                        val bench = benchStations[idx % benchStations.size]
                        val radB = Math.toRadians(bench.rotationDeg.toDouble()).toFloat()
                        targetX = bench.gridX + sin(radB) * 0.76f
                        targetZ = bench.gridZ + cos(radB) * 0.76f
                        targetYaw = (bench.rotationDeg + 180f) % 360f
                        targetPose = "cleaning_desk"
                    }
                    else -> {
                        // Brief rest / inspecting waiting room area
                        targetX = (-s.officeLevel.halfWidth + 1.9f + (idx % 2) * 0.75f)
                            .coerceIn(-s.officeLevel.halfWidth + 0.8f, s.officeLevel.halfWidth - 0.8f)
                        targetZ = (1.65f + (idx % 3) * 0.35f)
                            .coerceIn(-s.officeLevel.halfDepth + 0.8f, s.officeLevel.halfDepth - 0.8f)
                        targetYaw = 155f
                        targetPose = "idle"
                    }
                }
            }

            // Smoothly interpolate employee position & yaw so transitions between tasks always WALK visibly
            val vis = empVisualMap.getOrPut(emp.id) {
                NpcVisualState(targetX, targetZ, targetYaw, 0f, 0f, 0f)
            }
            val dx = targetX - vis.x
            val dz = targetZ - vis.z
            val dist = sqrt(dx * dx + dz * dz)
            val smoothDt = (1f / s.targetFps.coerceIn(30, 60)).coerceAtLeast(0.016f)
            val maxStep = smoothDt * 2.15f
            if (dist > 0.08f) {
                val moveRatio = (maxStep / dist).coerceAtMost(1f)
                vis.x += dx * moveRatio
                vis.z += dz * moveRatio
                val moveYaw = Math.toDegrees(kotlin.math.atan2(dx.toDouble(), dz.toDouble())).toFloat()
                vis.yaw += shortestAngleDelta(vis.yaw, moveYaw) * (smoothDt * 8f).coerceAtMost(1f)
                vis.walkPhase += smoothDt * 6.8f
                vis.walkBlend = (vis.walkBlend + smoothDt * 5f).coerceAtMost(1f)
            } else {
                vis.x = targetX
                vis.z = targetZ
                vis.yaw += shortestAngleDelta(vis.yaw, targetYaw) * (smoothDt * 7f).coerceAtMost(1f)
                vis.walkBlend = (vis.walkBlend - smoothDt * 5f).coerceAtLeast(0f)
            }
            val activePoseNow = if (dist > 0.32f && targetPose != "sweeping") "idle" else targetPose
            val eLod = Asset3dManager.computeLod(s.graphicsQuality, vis.x, vis.z, camX, camZ)
            drawCharacter(
                x = vis.x,
                z = vis.z,
                yaw = vis.yaw,
                walk = if (vis.walkBlend > 0.05f) vis.walkPhase else 0f,
                pose = activePoseNow,
                shirtR = 0.16f,
                shirtG = 0.64f,
                shirtB = 0.46f,
                isUniform = true,
                variantSeed = idx + 1,
                lod = eLod,
                walkBlend = vis.walkBlend
            )
        }

        val shirtPalette = listOf(
            Triple(0.78f, 0.48f, 0.22f),
            Triple(0.56f, 0.28f, 0.34f),
            Triple(0.24f, 0.56f, 0.68f),
            Triple(0.68f, 0.60f, 0.26f),
            Triple(0.46f, 0.36f, 0.66f)
        )
        val activeIds = s.npcAgents.map { it.id }.toSet()
        npcVisualMap.keys.retainAll(activeIds)

        val headProjections = mutableMapOf<String, NpcHeadProjection>()
        val clipVec = FloatArray(4)

        s.npcAgents.forEach { npc ->
            val vis = npcVisualMap.getOrPut(npc.id) {
                NpcVisualState(npc.x, npc.z, npc.yaw, npc.walkPhase, if (npc.isSpeaking) 1f else 0f, 0f)
            }
            val moveDx = npc.x - vis.x
            val moveDz = npc.z - vis.z
            val moveDist = sqrt(moveDx * moveDx + moveDz * moveDz)
            val smoothDt = (1f / s.targetFps.coerceIn(30, 60)).coerceAtLeast(0.016f)
            val lerpAlpha = (smoothDt * 4.5f).coerceIn(0.06f, 0.28f)
            vis.x += moveDx * lerpAlpha
            vis.z += moveDz * lerpAlpha
            vis.yaw += shortestAngleDelta(vis.yaw, npc.yaw) * (lerpAlpha * 1.4f).coerceAtMost(1f)
            if (moveDist > 0.035f) {
                vis.walkPhase += smoothDt * 7.2f
            } else {
                vis.walkPhase = 0f
            }
            val targetWalk = if (moveDist > 0.035f) 1f else 0f
            vis.walkBlend += (targetWalk - vis.walkBlend) * lerpAlpha
            val targetTalk = if (npc.isSpeaking) 1f else 0f
            vis.talkBlend += (targetTalk - vis.talkBlend) * lerpAlpha

            // Project NPC head world coordinate -> normalized screen coordinates (tightly over actual character head)
            val headH = if (npc.state == NpcState.WAITING && vis.walkBlend <= 0.35f) 1.16f else 1.48f
            Matrix.multiplyMV(clipVec, 0, shader.vpMatrix, 0, floatArrayOf(vis.x, headH * npc.heightFactor, vis.z, 1f), 0)
            if (clipVec[3] > 0.05f) {
                val nx = ((clipVec[0] / clipVec[3]) * 0.5f + 0.5f)
                val ny = (1f - ((clipVec[1] / clipVec[3]) * 0.5f + 0.5f))
                if (nx in -0.1f..1.1f && ny in -0.1f..1.1f) {
                    headProjections[npc.id] = NpcHeadProjection(npc.id, nx, ny)
                }
            }

            val col = when {
                npc.isNanaySpecial && npc.nanayOutfitVariant == "wedding" -> Triple(0.97f, 0.95f, 0.94f)
                npc.isNanaySpecial && npc.nanayOutfitVariant == "partner" -> Triple(0.80f, 0.44f, 0.54f)
                npc.isNanaySpecial -> Triple(0.76f, 0.50f, 0.70f)
                else -> shirtPalette[npc.shirtIndex.mod(shirtPalette.size)]
            }
            val atCounterDesk = npc.state == NpcState.INTERACTING || npc.state == NpcState.TRANSACTION
            val npcPose = when {
                npc.isNanaySpecial && npc.nanayActivity == NanayActivityMode.WAITING_SEATED -> "seated"
                npc.isNanaySpecial && npc.nanayActivity == NanayActivityMode.HELPING_OFFICE_ADMIN -> "typing"
                npc.isNanaySpecial && npc.nanayActivity == NanayActivityMode.CHECKING_STOCK -> "inspect_rack"
                npc.isNanaySpecial && npc.nanayActivity == NanayActivityMode.HELPING_CUSTOMERS -> "cashier"
                npc.isNanaySpecial && npc.nanayActivity == NanayActivityMode.RESTING_IN_OFFICE -> "seated"
                npc.state == NpcState.WAITING && vis.walkBlend <= 0.35f -> "seated"
                npc.state == NpcState.WAITING -> if (npc.carryingRouter) "carrying" else "idle"
                atCounterDesk -> if (npc.state == NpcState.TRANSACTION) "phone" else "idle"
                npc.carryingRouter -> "carrying"
                else -> "idle"
            }
            val npcLod = Asset3dManager.computeLod(s.graphicsQuality, vis.x, vis.z, camX, camZ)
            drawCharacter(
                x = vis.x,
                z = vis.z,
                yaw = vis.yaw,
                walk = vis.walkPhase,
                pose = npcPose,
                shirtR = col.first,
                shirtG = col.second,
                shirtB = col.third,
                isFemale = npc.isFemale,
                variantSeed = npc.shirtIndex + npc.hairIndex,
                outfitStyle = npc.outfitStyle,
                ageGroup = npc.ageGroup,
                heightFactor = npc.heightFactor,
                isSpeaking = vis.talkBlend > 0.35f,
                lod = npcLod,
                walkBlend = vis.walkBlend,
                isNanaySpecial = npc.isNanaySpecial,
                nanayVariant = npc.nanayOutfitVariant,
                isCourier = npc.isCourier
            )
            if (npc.isNanaySpecial && npc.nanayActivity == NanayActivityMode.WEDDING_CEREMONY) {
                shader.drawMesh(MeshLibrary.unitCylinder, vis.x - 0.85f, 1.05f, vis.z - 0.55f, 0.12f, 2.1f, 0.12f, 0f, 0.96f, 0.88f, 0.68f)
                shader.drawMesh(MeshLibrary.unitCylinder, vis.x + 0.85f, 1.05f, vis.z - 0.55f, 0.12f, 2.1f, 0.12f, 0f, 0.96f, 0.88f, 0.68f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, vis.x, 2.12f, vis.z - 0.55f, 1.90f, 0.22f, 0.24f, 0f, 0.96f, 0.58f, 0.72f, emissive = 0.25f)
            }
        }
        projectedNpcHeads = headProjections

        // Exterior neighborhood pedestrians strolling past the glass window/door
        if (s.graphicsQuality >= 1) {
            val pedZ = -9.5f + ((animTime * 1.35f) % 19f)
            val pedX = -s.officeLevel.halfWidth - 2.35f
            if (!Asset3dManager.shouldCullExterior(s.graphicsQuality, pedX, pedZ, camX, camZ)) {
                val pLod = Asset3dManager.computeLod(s.graphicsQuality, pedX, pedZ, camX, camZ)
                drawCharacter(
                    x = pedX,
                    z = pedZ,
                    yaw = 0f,
                    walk = animTime * 4.5f,
                    pose = "idle",
                    shirtR = 0.82f,
                    shirtG = 0.56f,
                    shirtB = 0.28f,
                    isFemale = true,
                    outfitStyle = NpcOutfitStyle.HIJAB_CASUAL,
                    lod = pLod,
                    walkBlend = 1f
                )
            }
        }

        // Exterior rain streaks outside workshop door/window
        if (s.weather.rainIntensity > 0.3f) {
            val dropCount = when (s.graphicsQuality) {
                0 -> 10
                1 -> 18
                2 -> 28
                else -> 40
            }
            val tilt = if (s.weather == WeatherType.STORM) 14f else 4f
            for (i in 0 until dropCount) {
                val rx = -s.officeLevel.halfWidth - 0.35f - ((i * 1.13f) % 2.4f)
                val rz = ((i * 1.67f) % 5.4f) - 2.6f
                val ry = 4.2f - ((animTime * (8f + s.weather.rainIntensity * 4f) + i * 0.35f) % 4.2f)
                shader.drawMesh(MeshLibrary.unitCube, rx, ry, rz, 0.022f, 0.42f, 0.022f, 0f, 0.68f, 0.86f, 1.0f, 0.62f, rotZ = tilt)
            }
        }
    }

    private fun drawCharacterPart(
        mesh: MeshBuffer,
        cx: Float, cy: Float, cz: Float, yaw: Float,
        lx: Float, ly: Float, lz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        rotX: Float = 0f,
        rotZ: Float = 0f,
        emissive: Float = 0f,
        tex: TexId = TexId.NONE
    ) {
        Matrix.setIdentityM(shader.modelMatrix, 0)
        Matrix.translateM(shader.modelMatrix, 0, cx, cy, cz)
        Matrix.rotateM(shader.modelMatrix, 0, yaw, 0f, 1f, 0f)
        Matrix.translateM(shader.modelMatrix, 0, lx, ly, lz)
        if (rotX != 0f) Matrix.rotateM(shader.modelMatrix, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(shader.modelMatrix, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(shader.modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(shader.mvpMatrix, 0, shader.vpMatrix, 0, shader.modelMatrix, 0)

        GLES20.glUniformMatrix4fv(shader.uMvpHandle, 1, false, shader.mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelHandle, 1, false, shader.modelMatrix, 0)
        GLES20.glUniform4f(shader.uColorHandle, r, g, b, 1f)
        GLES20.glUniform1f(shader.uEmissiveHandle, emissive)
        if (tex != TexId.NONE) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, shader.textures.getHandle(tex))
            GLES20.glUniform1i(shader.uTexSamplerHandle, 0)
            GLES20.glUniform1f(shader.uUseTexHandle, 1f)
            GLES20.glUniform2f(shader.uTexTileHandle, 1f, 1f)
        } else {
            GLES20.glUniform1f(shader.uUseTexHandle, 0f)
        }

        val buf = mesh.buffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(shader.aPosHandle)
        GLES20.glVertexAttribPointer(shader.aPosHandle, 3, GLES20.GL_FLOAT, false, MeshLibrary.STRIDE_BYTES, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(shader.aNormalHandle)
        GLES20.glVertexAttribPointer(shader.aNormalHandle, 3, GLES20.GL_FLOAT, false, MeshLibrary.STRIDE_BYTES, buf)

        buf.position(6)
        GLES20.glEnableVertexAttribArray(shader.aTexCoordHandle)
        GLES20.glVertexAttribPointer(shader.aTexCoordHandle, 2, GLES20.GL_FLOAT, false, MeshLibrary.STRIDE_BYTES, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun drawCharacter(
        x: Float,
        z: Float,
        yaw: Float,
        walk: Float,
        pose: String,
        shirtR: Float,
        shirtG: Float,
        shirtB: Float,
        isFemale: Boolean = false,
        isUniform: Boolean = false,
        variantSeed: Int = 0,
        outfitStyle: NpcOutfitStyle = NpcOutfitStyle.CASUAL,
        ageGroup: NpcAgeGroup = NpcAgeGroup.ADULT,
        heightFactor: Float = 1.0f,
        isSpeaking: Boolean = false,
        hasCap: Boolean = false,
        lod: LodTier = LodTier.HIGH,
        elevationY: Float = 0f,
        walkBlend: Float = if (walk > 0.01f) 1f else 0f,
        isNanaySpecial: Boolean = false,
        nanayVariant: String = "casual",
        isCourier: Boolean = false
    ) {
        val sitting = pose == "typing"
        val repairing = pose == "repairing"
        val onPhone = pose == "phone"
        val carrying = pose == "carrying"
        val climbing = pose == "climbing"

        if (elevationY < 0.1f) {
            shader.drawMesh(MeshLibrary.unitCylinder, x, 0.018f, z, 0.58f, 0.018f, 0.58f, 0f, 0.05f, 0.07f, 0.11f, 0.34f)
        }

        val baseHeight = if (isFemale) 0.95f else ageGroup.heightScale
        val heightScale = (baseHeight * heightFactor).coerceIn(0.90f, 1.08f)
        val skinToneFactor = when (variantSeed % 3) {
            1 -> 0.92f
            2 -> 0.96f
            else -> 1.0f
        }
        val skinR = 0.94f * skinToneFactor
        val skinG = 0.78f * skinToneFactor
        val skinB = 0.64f * skinToneFactor
        val isSenior = ageGroup == NpcAgeGroup.SENIOR
        val hairR = if (isNanaySpecial) 0.28f else if (isSenior) 0.72f else if (variantSeed % 4 == 2) 0.24f else 0.12f
        val hairG = if (isNanaySpecial) 0.16f else if (isSenior) 0.72f else if (variantSeed % 4 == 2) 0.16f else 0.10f
        val hairB = if (isNanaySpecial) 0.11f else if (isSenior) 0.75f else if (variantSeed % 4 == 2) 0.12f else 0.11f
        val pantsR = if (isNanaySpecial && nanayVariant == "wedding") 0.96f else if (isUniform) 0.14f else 0.18f
        val pantsG = if (isNanaySpecial && nanayVariant == "wedding") 0.94f else if (isUniform) 0.19f else 0.24f
        val pantsB = if (isNanaySpecial && nanayVariant == "wedding") 0.92f else if (isUniform) 0.28f else 0.36f
        val effectiveShirtR = if (outfitStyle == NpcOutfitStyle.SENIOR_JACKET && !isUniform) 0.24f else shirtR
        val effectiveShirtG = if (outfitStyle == NpcOutfitStyle.SENIOR_JACKET && !isUniform) 0.28f else shirtG
        val effectiveShirtB = if (outfitStyle == NpcOutfitStyle.SENIOR_JACKET && !isUniform) 0.34f else shirtB

        val glbChar = GlbAssetRegistry.getCharacterModel()
        if (glbChar != null) {
            val charScale = 0.52f * heightScale
            val phaseOffset = (variantSeed * 0.43f)
            val matInstance = CharacterMaterialInstance(
                skinR = skinR, skinG = skinG, skinB = skinB,
                hairR = hairR, hairG = hairG, hairB = hairB,
                shirtR = effectiveShirtR, shirtG = effectiveShirtG, shirtB = effectiveShirtB,
                pantsR = pantsR, pantsG = pantsG, pantsB = pantsB,
                shoeR = 0.16f, shoeG = 0.20f, shoeB = 0.26f
            )
            val drew = Model3dDrawer.drawGlbCharacter3D(
                shader = shader,
                x = x,
                y = elevationY,
                z = z,
                yaw = yaw,
                animTime = animTime + phaseOffset,
                walkBlend = walkBlend,
                pose = pose,
                matInstance = matInstance,
                scale = charScale,
                isSpeaking = isSpeaking,
                scratch = charScratch
            )
            if (drew) {
                val headMat = GlbAnimator.getBoneWorldMatrix(glbChar, charScratch, "Head")
                val yawRad = Math.toRadians(yaw.toDouble()).toFloat()
                val hxLocal = headMat?.getOrNull(12) ?: 0f
                val hyLocal = headMat?.getOrNull(13) ?: 2.57f
                val hzLocal = headMat?.getOrNull(14) ?: 0.046f
                val headWx = x + (hxLocal * cos(yawRad) + hzLocal * sin(yawRad)) * charScale
                val headWy = elevationY + hyLocal * charScale
                val headWz = z + (-hxLocal * sin(yawRad) + hzLocal * cos(yawRad)) * charScale

                if (isNanaySpecial) {
                    // Long flowing chestnut hair silhouette & warm ribbon/floral crown
                    val backX = headWx - sin(yawRad) * 0.09f
                    val backZ = headWz - cos(yawRad) * 0.09f
                    shader.drawMesh(MeshLibrary.meshLimbTapered, backX, headWy - 0.12f * heightScale, backZ, 0.24f, 0.42f, 0.16f, yaw, 0.26f, 0.15f, 0.10f)
                    shader.drawMesh(MeshLibrary.unitSphere, headWx, headWy + 0.12f * heightScale, headWz, 0.28f, 0.16f, 0.28f, yaw, 0.28f, 0.16f, 0.11f)
                    if (nanayVariant == "wedding") {
                        shader.drawMesh(MeshLibrary.unitTorus, headWx, headWy + 0.16f * heightScale, headWz, 0.22f, 0.045f, 0.22f, yaw, 0.98f, 0.86f, 0.46f, emissive = 0.2f)
                        shader.drawMesh(MeshLibrary.unitBeveledBox, backX, headWy - 0.18f * heightScale, backZ, 0.36f, 0.52f, 0.06f, yaw, 0.96f, 0.96f, 0.99f, emissive = 0.08f)
                    } else {
                        shader.drawMesh(MeshLibrary.unitSphere, backX, headWy + 0.02f * heightScale, backZ, 0.09f, 0.05f, 0.09f, yaw, 0.92f, 0.44f, 0.58f)
                    }
                } else if (isFemale && outfitStyle == NpcOutfitStyle.HIJAB_CASUAL) {
                    shader.drawMesh(
                        MeshLibrary.meshHairHijab,
                        headWx, headWy + 0.14f * heightScale, headWz,
                        0.34f, 0.40f, 0.35f, yaw,
                        (shirtR * 0.7f + 0.25f).coerceAtMost(1f),
                        (shirtG * 0.7f + 0.25f).coerceAtMost(1f),
                        (shirtB * 0.7f + 0.25f).coerceAtMost(1f),
                        tex = TexId.FABRIC_WEAVE
                    )
                } else if (hasCap) {
                    shader.drawMesh(
                        MeshLibrary.meshCapVisor,
                        headWx + sin(yawRad) * 0.02f,
                        headWy + 0.22f * heightScale,
                        headWz + cos(yawRad) * 0.02f,
                        0.33f, 0.25f, 0.35f, yaw,
                        0.08f, 0.48f, 0.88f,
                        tex = TexId.FABRIC_WEAVE
                    )
                }

                if (carrying) {
                    val lhMat = GlbAnimator.getBoneWorldMatrix(glbChar, charScratch, "LeftHand")
                    val rhMat = GlbAnimator.getBoneWorldMatrix(glbChar, charScratch, "RightHand")
                    val lIdxMat = GlbAnimator.getBoneWorldMatrix(glbChar, charScratch, "LeftHandIndex1")
                    val rIdxMat = GlbAnimator.getBoneWorldMatrix(glbChar, charScratch, "RightHandIndex1")
                    val lPalmX = if (lhMat != null && lIdxMat != null) (lhMat[12] + lIdxMat[12]) * 0.5f else (lhMat?.getOrNull(12) ?: 0.24f)
                    val lPalmY = if (lhMat != null && lIdxMat != null) (lhMat[13] + lIdxMat[13]) * 0.5f else (lhMat?.getOrNull(13) ?: 1.85f)
                    val lPalmZ = if (lhMat != null && lIdxMat != null) (lhMat[14] + lIdxMat[14]) * 0.5f else (lhMat?.getOrNull(14) ?: 0.62f)
                    val rPalmX = if (rhMat != null && rIdxMat != null) (rhMat[12] + rIdxMat[12]) * 0.5f else (rhMat?.getOrNull(12) ?: -0.24f)
                    val rPalmY = if (rhMat != null && rIdxMat != null) (rhMat[13] + rIdxMat[13]) * 0.5f else (rhMat?.getOrNull(13) ?: 1.85f)
                    val rPalmZ = if (rhMat != null && rIdxMat != null) (rhMat[14] + rIdxMat[14]) * 0.5f else (rhMat?.getOrNull(14) ?: 0.62f)

                    val midLx = (lPalmX + rPalmX) * 0.5f
                    val midLy = (lPalmY + rPalmY) * 0.5f
                    val midLz = (lPalmZ + rPalmZ) * 0.5f
                    val handSpanWorld = kotlin.math.hypot(
                        (lPalmX - rPalmX) * charScale,
                        (lPalmZ - rPalmZ) * charScale
                    ).coerceIn(0.28f, 0.42f)

                    val carryX = x + (midLx * cos(yawRad) + midLz * sin(yawRad)) * charScale
                    val carryY = elevationY + (midLy * charScale - 0.028f)
                    val carryZ = z + (-midLx * sin(yawRad) + midLz * cos(yawRad)) * charScale

                    if (isCourier) {
                        // Corrugated cardboard delivery parcel with packing tape & label sticker
                        drawCharacterPart(MeshLibrary.unitBeveledBox, carryX, carryY + 0.08f, carryZ, yaw, 0f, 0f, 0f, 0.36f, 0.28f, 0.30f, 0.78f, 0.58f, 0.36f, tex = TexId.WOOD_WARM)
                        drawCharacterPart(MeshLibrary.unitCube, carryX, carryY + 0.225f, carryZ, yaw, 0f, 0f, 0f, 0.37f, 0.02f, 0.08f, 0.90f, 0.84f, 0.68f)
                        drawCharacterPart(MeshLibrary.unitCube, carryX, carryY + 0.09f, carryZ, yaw, 0f, 0f, 0.155f, 0.14f, 0.10f, 0.015f, 0.95f, 0.96f, 0.98f)
                        drawCharacterPart(MeshLibrary.unitCube, carryX, carryY + 0.09f, carryZ, yaw, 0f, 0f, -0.155f, 0.37f, 0.05f, 0.015f, 0.94f, 0.72f, 0.18f)
                    } else {
                        val carriedRouter = GlbAssetRegistry.getRouterClosedModel()
                        if (carriedRouter != null) {
                            val targetWidth = (handSpanWorld + 0.06f).coerceIn(0.32f, 0.40f)
                            val rs = targetWidth / carriedRouter.sizeX
                            shader.drawGlbModel(carriedRouter, carryX, carryY, carryZ, rs, rs, rs, rotY = yaw + 180f)
                        } else {
                            drawCharacterPart(Asset3dManager.getMesh("router_shell", lod), carryX, carryY + 0.05f, carryZ, yaw, 0f, 0f, 0f, 0.36f, 0.12f, 0.24f, 0.14f, 0.68f, 0.92f, emissive = 0.22f, tex = TexId.PLASTIC_ROUGH)
                        }
                    }
                } else if (pose == "sweeping") {
                    // Rigidly joined broom: compute ferrule collar & bristle head directly along the tilted handle axis
                    val broomSweep = sin(animTime * 4.2f) * 0.14f
                    val handleLen = 1.08f
                    val tiltDeg = -22f
                    val tiltRad = Math.toRadians(tiltDeg.toDouble()).toFloat()
                    val cx = 0.12f + broomSweep
                    val cy = 0.60f * heightScale
                    val cz = 0.42f
                    val bottomY = cy - (handleLen * 0.5f) * cos(tiltRad)
                    val bottomZ = cz + (handleLen * 0.5f) * sin(tiltRad)
                    drawCharacterPart(MeshLibrary.unitCylinder, x, elevationY, z, yaw, cx, cy, cz, 0.042f, handleLen, 0.042f, 0.68f, 0.48f, 0.26f, rotX = tiltDeg, tex = TexId.WOOD_WARM)
                    // Metallic ferrule collar joining handle tip to bristle head
                    drawCharacterPart(MeshLibrary.unitCylinder, x, elevationY, z, yaw, cx, bottomY + 0.03f, bottomZ, 0.068f, 0.065f, 0.056f, 0.72f, 0.76f, 0.80f, rotX = tiltDeg, tex = TexId.BRUSHED_METAL)
                    // Bristle head anchored flush under the collar
                    drawCharacterPart(MeshLibrary.unitBeveledBox, x, elevationY, z, yaw, cx, bottomY - 0.04f, bottomZ + 0.01f, 0.28f, 0.14f, 0.085f, 0.90f, 0.76f, 0.30f, rotX = tiltDeg * 0.35f, tex = TexId.FABRIC_WEAVE)
                } else if (pose == "cleaning_desk") {
                    val wipeMove = sin(animTime * 5.2f) * 0.14f
                    drawCharacterPart(MeshLibrary.unitBeveledBox, x, elevationY, z, yaw, 0.18f + wipeMove, 0.86f * heightScale, 0.38f, 0.16f, 0.04f, 0.16f, 0.24f, 0.78f, 0.96f, tex = TexId.FABRIC_WEAVE)
                }
                return
            }
        }

        val stride = sin(walk)
        val legSwing = stride * 24f
        val breathe = sin(animTime * 2.4f + x) * 0.011f
        val talkNod = if (isSpeaking) sin(animTime * 7.5f) * 8f else 0f
        val talkGesture = if (isSpeaking) sin(animTime * 5.2f) * 18f else 0f
        val walkBob = abs(stride) * 0.025f
        val yOff = elevationY + (if (sitting) -0.22f else 0f) + walkBob + breathe

        val legAngleL = when {
            sitting -> -82f
            climbing -> -25f + stride * 34f
            else -> legSwing
        }
        val legAngleR = when {
            sitting -> -82f
            climbing -> -25f - stride * 34f
            else -> -legSwing
        }
        val hipY = 0.62f * heightScale
        val torsoMesh = Asset3dManager.getMesh("human_torso", lod)
        val headMesh = Asset3dManager.getMesh("human_head", lod)
        val limbMesh = Asset3dManager.getMesh("human_limb", lod)

        drawCharacterPart(MeshLibrary.unitRoundedBox, x, yOff, z, yaw, 0f, hipY + 0.02f, 0f, 0.35f, 0.20f, 0.24f, pantsR, pantsG, pantsB, tex = TexId.FABRIC_WEAVE)

        val lToeZ = 0.05f + sin(Math.toRadians(legAngleL.toDouble())).toFloat() * 0.22f
        val rToeZ = 0.05f + sin(Math.toRadians(legAngleR.toDouble())).toFloat() * 0.22f
        drawCharacterPart(limbMesh, x, yOff, z, yaw, -0.095f, 0.34f * heightScale, 0f, 0.20f, 0.58f * heightScale, 0.20f, pantsR, pantsG, pantsB, rotX = legAngleL, tex = TexId.FABRIC_WEAVE)
        drawCharacterPart(MeshLibrary.meshShoeSculpted, x, yOff, z, yaw, -0.095f, 0.07f, lToeZ, 0.14f, 0.10f, 0.25f, 0.16f, 0.20f, 0.26f)
        drawCharacterPart(MeshLibrary.meshShoeSculpted, x, yOff, z, yaw, -0.095f, 0.042f, lToeZ, 0.145f, 0.038f, 0.255f, 0.92f, 0.94f, 0.96f)

        drawCharacterPart(limbMesh, x, yOff, z, yaw, 0.095f, 0.34f * heightScale, 0f, 0.20f, 0.58f * heightScale, 0.20f, pantsR, pantsG, pantsB, rotX = legAngleR, tex = TexId.FABRIC_WEAVE)
        drawCharacterPart(MeshLibrary.meshShoeSculpted, x, yOff, z, yaw, 0.095f, 0.07f, rToeZ, 0.14f, 0.10f, 0.25f, 0.16f, 0.20f, 0.26f)
        drawCharacterPart(MeshLibrary.meshShoeSculpted, x, yOff, z, yaw, 0.095f, 0.042f, rToeZ, 0.145f, 0.038f, 0.255f, 0.92f, 0.94f, 0.96f)

        // Belt & Buckle
        drawCharacterPart(MeshLibrary.unitCylinder, x, yOff, z, yaw, 0f, 0.67f * heightScale, 0f, 0.35f, 0.055f, 0.24f, 0.12f, 0.10f, 0.10f)
        drawCharacterPart(MeshLibrary.unitCube, x, yOff, z, yaw, 0f, 0.67f * heightScale, 0.12f, 0.07f, 0.045f, 0.025f, 0.88f, 0.72f, 0.22f)

        // Diverse Indonesian Outfit Textures & Proportions
        val torsoW = if (isFemale) 0.39f else 0.44f
        val torsoTex = when {
            isUniform -> TexId.UNIFORM_NAYREX
            outfitStyle == NpcOutfitStyle.BATIK_ID -> TexId.BATIK_PATTERN
            outfitStyle == NpcOutfitStyle.CASUAL -> TexId.CASUAL_STRIPE
            else -> TexId.FABRIC_WEAVE
        }
        val tR = when {
            isUniform -> (0.78f + shirtR * 0.22f)
            outfitStyle == NpcOutfitStyle.BATIK_ID -> 0.96f
            else -> shirtR
        }
        val tG = when {
            isUniform -> (0.78f + shirtG * 0.22f)
            outfitStyle == NpcOutfitStyle.BATIK_ID -> 0.92f
            else -> shirtG
        }
        val tB = when {
            isUniform -> (0.78f + shirtB * 0.22f)
            outfitStyle == NpcOutfitStyle.BATIK_ID -> 0.88f
            else -> shirtB
        }
        drawCharacterPart(torsoMesh, x, yOff, z, yaw, 0f, 0.96f * heightScale, 0f, torsoW, 0.58f * heightScale, 0.34f, tR, tG, tB, tex = torsoTex)
        if (outfitStyle == NpcOutfitStyle.SENIOR_JACKET && !isUniform) {
            drawCharacterPart(torsoMesh, x, yOff, z, yaw, 0f, 0.98f * heightScale, -0.02f, torsoW + 0.03f, 0.52f * heightScale, 0.30f, 0.24f, 0.28f, 0.34f, tex = TexId.FABRIC_WEAVE)
        }
        drawCharacterPart(MeshLibrary.unitCylinder, x, yOff, z, yaw, 0f, 1.22f * heightScale, 0f, 0.19f, 0.06f, 0.18f, (shirtR + 0.14f).coerceAtMost(1f), (shirtG + 0.16f).coerceAtMost(1f), (shirtB + 0.16f).coerceAtMost(1f))

        val repairWave = if (repairing) sin(animTime * 6f) * 14f else 0f
        val rightArmRot = when {
            climbing -> -135f + stride * 28f
            onPhone -> -118f
            carrying -> -56f
            repairing -> -64f + repairWave
            sitting -> -52f
            isSpeaking -> -32f + talkGesture
            else -> -legSwing
        }
        val leftArmRot = when {
            climbing -> -135f - stride * 28f
            carrying -> -56f
            repairing -> -54f - repairWave * 0.5f
            sitting -> -52f
            else -> legSwing
        }

        // Tapered Sculpted Arms & Anatomical Palms
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, -0.235f, 1.15f * heightScale, 0f, 0.14f, 0.14f, 0.14f, shirtR, shirtG, shirtB)
        drawCharacterPart(limbMesh, x, yOff, z, yaw, -0.255f, 0.96f * heightScale, 0.03f, 0.16f, 0.44f * heightScale, 0.16f, shirtR * 0.92f, shirtG * 0.92f, shirtB * 0.92f, rotX = leftArmRot, rotZ = 6f, tex = TexId.FABRIC_WEAVE)
        drawCharacterPart(MeshLibrary.meshPalmAnatomical, x, yOff, z, yaw, -0.265f, (0.73f + if (leftArmRot < -30f) 0.18f else 0f) * heightScale, 0.04f + (if (leftArmRot < -30f) 0.22f else 0f), 0.11f, 0.09f, 0.13f, skinR, skinG, skinB, rotX = leftArmRot * 0.4f, tex = TexId.SKIN_TONE)

        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, 0.235f, 1.15f * heightScale, 0f, 0.14f, 0.14f, 0.14f, shirtR, shirtG, shirtB)
        drawCharacterPart(limbMesh, x, yOff, z, yaw, 0.255f, 0.96f * heightScale, 0.03f, 0.16f, 0.44f * heightScale, 0.16f, shirtR * 0.92f, shirtG * 0.92f, shirtB * 0.92f, rotX = rightArmRot, rotZ = -6f, tex = TexId.FABRIC_WEAVE)
        drawCharacterPart(MeshLibrary.meshPalmAnatomical, x, yOff, z, yaw, 0.265f, (0.73f + if (rightArmRot < -30f) 0.20f else 0f) * heightScale, 0.04f + (if (rightArmRot < -30f) 0.22f else 0f), 0.11f, 0.09f, 0.13f, skinR, skinG, skinB, rotX = rightArmRot * 0.4f, tex = TexId.SKIN_TONE)

        // Sculpted Neck, Jawlined Cranium Head & Facial Feature Texture (with expressive talking nod)
        drawCharacterPart(limbMesh, x, yOff, z, yaw, 0f, 1.27f * heightScale, 0f, 0.14f, 0.12f, 0.14f, skinR * 0.95f, skinG * 0.95f, skinB * 0.95f, tex = TexId.SKIN_TONE)
        drawCharacterPart(headMesh, x, yOff, z, yaw, 0f, 1.44f * heightScale, 0f, 0.30f, 0.34f, 0.31f, skinToneFactor, skinToneFactor, skinToneFactor, rotX = talkNod, tex = TexId.HUMAN_FACE)
        // Ears
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, -0.14f, 1.43f * heightScale, -0.01f, 0.048f, 0.072f, 0.048f, skinR * 0.92f, skinG * 0.90f, skinB * 0.88f)
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, 0.14f, 1.43f * heightScale, -0.01f, 0.048f, 0.072f, 0.048f, skinR * 0.92f, skinG * 0.90f, skinB * 0.88f)

        // Sculpted Hair, Hijab or Nayrex Cap
        if (isFemale && outfitStyle == NpcOutfitStyle.HIJAB_CASUAL) {
            drawCharacterPart(MeshLibrary.meshHairHijab, x, yOff, z, yaw, 0f, 1.45f * heightScale, -0.01f, 0.35f, 0.42f, 0.36f, (shirtR * 0.7f + 0.25f).coerceAtMost(1f), (shirtG * 0.7f + 0.25f).coerceAtMost(1f), (shirtB * 0.7f + 0.25f).coerceAtMost(1f), tex = TexId.FABRIC_WEAVE)
        } else {
            drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, 0f, 1.50f * heightScale, -0.028f, 0.305f, 0.22f, 0.305f, hairR, hairG, hairB)
            if (isFemale) {
                drawCharacterPart(limbMesh, x, yOff, z, yaw, 0f, 1.38f * heightScale, -0.14f, 0.24f, 0.34f, 0.16f, hairR, hairG, hairB)
            } else if (hasCap) {
                drawCharacterPart(MeshLibrary.meshCapVisor, x, yOff, z, yaw, 0f, 1.56f * heightScale, 0.02f, 0.34f, 0.26f, 0.36f, 0.08f, 0.48f, 0.88f, tex = TexId.FABRIC_WEAVE)
            } else {
                drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, 0f, 1.55f * heightScale, 0.055f, 0.22f, 0.11f, 0.18f, hairR + 0.02f, hairG + 0.02f, hairB + 0.02f)
            }
        }

        if (carrying) {
            drawCharacterPart(Asset3dManager.getMesh("router_shell", lod), x, yOff, z, yaw, 0f, 0.94f * heightScale, 0.32f, 0.38f, 0.14f, 0.26f, 0.14f, 0.68f, 0.92f, emissive = 0.22f, tex = TexId.PLASTIC_ROUGH)
        }
    }

    private fun renderField3D(s: RenderSceneSnapshot) {
        // Ground grass & wet asphalt street
        shader.drawMesh(MeshLibrary.unitCube, 0f, -0.15f, 0f, 34f, 0.3f, 22f, 0f, 0.22f, 0.42f, 0.24f, roughness = 0.88f)
        shader.drawMesh(MeshLibrary.unitCube, 0f, 0.01f, 1.6f, 34f, 0.04f, 3.4f, 0f, 0.85f, 0.85f, 0.85f, tex = TexId.ASPHALT, tileU = 12f, tileV = 2f, roughness = 0.72f)
        if (s.weather.rainIntensity > 0.3f) {
            shader.drawMesh(MeshLibrary.unitCylinder, -2.8f, 0.035f, 1.5f, 1.6f, 0.012f, 0.95f, 0f, 0.38f, 0.52f, 0.68f, 0.76f, roughness = 0.06f, metallic = 0.35f)
            shader.drawMesh(MeshLibrary.unitCylinder, 2.4f, 0.035f, 1.9f, 1.3f, 0.012f, 0.85f, 0f, 0.38f, 0.52f, 0.68f, 0.76f, roughness = 0.06f, metallic = 0.35f)
        }
        for (rx in -12..12 step 3) {
            shader.drawMesh(MeshLibrary.unitCube, rx.toFloat(), 0.035f, 1.6f, 1.3f, 0.01f, 0.12f, 0f, 0.95f, 0.85f, 0.25f)
        }
        shader.drawMesh(MeshLibrary.unitCube, 0f, 0.03f, -0.6f, 34f, 0.06f, 1.1f, 0f, 0.76f, 0.78f, 0.80f, tex = TexId.FLOOR_TILE, tileU = 14f, tileV = 1f)

        // ISP Fiber Utility Poles, Textured ODP Distribution Boxes & Curved Catenary Overhead Cables
        val poleLod = Asset3dManager.computeLod(s.graphicsQuality, 0f, -0.2f, camX, camZ)
        for (px in -9..9 step 6) {
            shader.drawMesh(MeshLibrary.unitCylinder, px.toFloat(), 2.2f, -0.2f, 0.18f, 4.4f, 0.18f, 0f, 0.38f, 0.38f, 0.42f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
            shader.drawMesh(MeshLibrary.unitCube, px.toFloat(), 4.1f, -0.2f, 0.9f, 0.12f, 0.12f, 0f, 0.48f, 0.50f, 0.54f)
            val isOutageHere = s.activeOutageZone == s.fieldZone
            shader.drawMesh(MeshLibrary.unitBeveledBox, px.toFloat(), 2.8f, -0.06f, 0.30f, 0.40f, 0.18f, 0f, 0.94f, 0.96f, 0.98f, tex = TexId.ODP_BOX_LABEL)
            shader.drawMesh(MeshLibrary.unitSphere, px.toFloat(), 2.88f, 0.05f, 0.07f, 0.07f, 0.04f, 0f, if (isOutageHere) 0.98f else 0.12f, if (isOutageHere) 0.18f else 0.92f, 0.22f, emissive = 0.85f)
            if (px < 9) {
                Model3dDrawer.drawCatenarySpan3D(shader, px.toFloat(), 4.05f, -0.2f, (px + 6).toFloat(), 4.05f, -0.2f, 0.045f, 0.08f, 0.10f, 0.14f, lod = poleLod)
            }
        }

        // Distinct 3D Building Styles per FieldLocationType
        val locTypes = listOf(
            s.fieldLocationType,
            FieldLocationType.entries[(s.fieldLocationType.ordinal + 1) % FieldLocationType.entries.size],
            FieldLocationType.entries[(s.fieldLocationType.ordinal + 2) % FieldLocationType.entries.size]
        )
        val activeHouseIdx = s.fieldTargetHouseIndex % 3
        val targetHx = -4.5f + activeHouseIdx * 4.5f
        val targetHz = -4.0f
        val nearestPoleX = if (targetHx < -1.5f) -3f else if (targetHx > 1.5f) 3f else 0f

        for (i in 0 until 3) {
            val hx = -4.5f + i * 4.5f
            val hz = -4.0f
            val isTarget = (i == activeHouseIdx)
            val bType = if (isTarget) s.fieldLocationType else locTypes[i]
            drawFieldBuilding3D(bType, hx, hz, s.minuteOfDay)

            if (isTarget) {
                val pulse = 0.5f + 0.4f * sin(animTime * 4f)
                val beaconR = if (s.activeOutageZone == s.fieldZone) 0.98f else 0.96f
                val beaconG = if (s.activeOutageZone == s.fieldZone) 0.24f else 0.76f
                shader.drawMesh(MeshLibrary.unitCylinder, hx, 0.05f, hz + 1.95f, 1.2f, 0.06f, 1.2f, 0f, beaconR, beaconG, 0.14f, 0.85f, pulse)
                drawCharacter(x = hx + 0.65f, z = hz + 1.85f, yaw = 0f, walk = 0f, pose = "idle", shirtR = 0.86f, shirtG = 0.48f, shirtB = 0.22f, variantSeed = i, outfitStyle = NpcOutfitStyle.BATIK_ID, isSpeaking = true)

                // Customer Drop Box Socket on wall + Technician Safety Ladder + Tool Bag
                shader.drawMesh(MeshLibrary.unitBeveledBox, hx - 0.68f, 1.22f, hz + 1.44f, 0.22f, 0.28f, 0.12f, 0f, 0.92f, 0.95f, 0.98f, tex = TexId.ODP_BOX_LABEL)
                shader.drawMesh(Asset3dManager.getMesh("ladder_frame", poleLod), nearestPoleX + 0.45f, 1.45f, -0.52f, 0.62f, 2.95f, 0.20f, 0f, 0.86f, 0.72f, 0.20f, rotX = -16f, tex = TexId.BRUSHED_METAL, metallic = 0.8f)
                // Technician Tool Bag on sidewalk
                shader.drawMesh(MeshLibrary.unitBeveledBox, hx - 1.15f, 0.18f, -0.55f, 0.44f, 0.28f, 0.28f, 15f, 0.10f, 0.44f, 0.82f, tex = TexId.FABRIC_WEAVE)

                // Dynamic Interactive Catenary Fiber Dropcore Spline Connections
                val conns = s.repairWorkState.fieldConnections
                val cGlow = 0.35f + 0.35f * sin(animTime * 4f)
                if ("odp_pole" in conns) {
                    Model3dDrawer.drawCatenarySpan3D(shader, nearestPoleX, 2.85f, -0.06f, nearestPoleX, 4.02f, -0.2f, 0.055f, 0.10f, 0.88f, 0.98f, emissive = 0.35f, lod = poleLod)
                }
                if ("pole_clamp" in conns) {
                    Model3dDrawer.drawCatenarySpan3D(shader, nearestPoleX, 4.02f, -0.2f, targetHx - 1.0f, 2.55f, targetHz + 1.38f, 0.055f, 0.12f, 0.94f, 0.52f, emissive = 0.35f, lod = poleLod)
                } else {
                    shader.drawMesh(MeshLibrary.unitTorus, targetHx - 1.0f, 2.55f, targetHz + 1.40f, 0.24f, 0.06f, 0.24f, 0f, 0.10f, 0.85f, 1.0f, 0.9f, cGlow)
                }
                if ("clamp_house" in conns) {
                    Model3dDrawer.drawCatenarySpan3D(shader, targetHx - 1.0f, 2.55f, targetHz + 1.38f, targetHx - 0.68f, 1.22f, targetHz + 1.44f, 0.05f, 0.96f, 0.82f, 0.18f, emissive = 0.35f, lod = poleLod)
                }
            }
        }

        // Low-Poly Trees along neighborhood field road
        for (tx in listOf(-8.2f, 8.2f)) {
            val tLod = Asset3dManager.computeLod(s.graphicsQuality, tx, -4.4f, camX, camZ)
            shader.drawMesh(MeshLibrary.unitCylinder, tx, 0.75f, -4.4f, 0.26f, 1.5f, 0.26f, 0f, 0.48f, 0.30f, 0.18f, tex = TexId.WOOD_WARM)
            shader.drawMesh(Asset3dManager.getMesh("tree_canopy", tLod), tx, 1.95f, -4.4f, 1.65f, 1.55f, 1.65f, (animTime * 4f) % 360f, 0.90f, 0.96f, 0.88f, tex = TexId.TREE_FOLIAGE)
        }

        Model3dDrawer.drawVehicle3D(shader, s.vehicle, -6.5f, 0.02f, 1.6f, cargoUpgradeLevel = s.vehicleCargoLevel)
        val climbElev = s.repairWorkState.ladderElevation.coerceIn(0f, 1f)
        val derrexX = if (climbElev > 0.05f) nearestPoleX + 0.45f else playerX
        val derrexZ = if (climbElev > 0.05f) -0.45f - climbElev * 0.25f else playerZ
        val derrexPose = if (climbElev > 0.05f) "climbing" else if (s.activePose == "phone") "phone" else "carrying"
        drawCharacter(
            x = derrexX,
            z = derrexZ,
            yaw = if (climbElev > 0.05f) 180f else playerYaw,
            walk = if (climbElev > 0.05f) animTime * 5.2f else walkPhase,
            pose = derrexPose,
            shirtR = 0.10f,
            shirtG = 0.38f,
            shirtB = 0.76f,
            isUniform = true,
            hasCap = true,
            elevationY = climbElev * 1.95f,
            walkBlend = if (climbElev > 0.05f) 1f else playerWalkBlend
        )

        // Heavy Rain & Storm Lightning Streaks scaled by Graphics Quality (0..3)
        if (s.weather.rainIntensity > 0.3f) {
            val dropCount = when (s.graphicsQuality) {
                0 -> 14
                1 -> 26
                2 -> 42
                else -> 64
            }
            val speedMult = if (s.weather == WeatherType.STORM) 12.5f else 8.5f
            val windTilt = if (s.weather == WeatherType.STORM) 16f else 5f
            for (i in 0 until dropCount) {
                val rx = ((i * 1.73f) % 18f) - 9f
                val rz = ((i * 2.41f) % 12f) - 6f
                val ry = 5.4f - ((animTime * speedMult + i * 0.31f) % 5.4f)
                shader.drawMesh(MeshLibrary.unitCube, rx, ry, rz, 0.025f, 0.52f, 0.025f, 0f, 0.68f, 0.86f, 1.0f, 0.68f, rotZ = windTilt)
            }
        }
    }

    private fun drawFieldBuilding3D(type: FieldLocationType, hx: Float, hz: Float, minuteOfDay: Int) {
        val winGlow = if (minuteOfDay >= 18 * 60) 0.72f else 0.22f
        val (wr, wg, wb) = type.wallTintRgb
        val (rr, rg, rb) = type.roofTintRgb
        when (type) {
            FieldLocationType.SIMPLE_HOUSE -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, hx, 1.25f, hz, 3.1f, 2.5f, 2.7f, 0f, wr, wg, wb, tex = TexId.BRICK_WALL, tileU = 2f, tileV = 2f)
                shader.drawMesh(MeshLibrary.unitPrism, hx, 3.0f, hz, 3.45f, 1.15f, 3.05f, 0f, rr, rg, rb)
                shader.drawMesh(MeshLibrary.unitCube, hx, 0.82f, hz + 1.38f, 0.74f, 1.60f, 0.06f, 0f, 0.54f, 0.36f, 0.22f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitCube, hx - 0.85f, 1.40f, hz + 1.38f, 0.60f, 0.60f, 0.06f, 0f, 0.95f, 0.85f, 0.55f, 1f, winGlow)
                shader.drawMesh(MeshLibrary.unitCube, hx + 0.85f, 1.40f, hz + 1.38f, 0.60f, 0.60f, 0.06f, 0f, 0.95f, 0.85f, 0.55f, 1f, winGlow)
            }
            FieldLocationType.MODERN_HOUSE -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, hx - 0.35f, 1.45f, hz, 2.5f, 2.9f, 2.8f, 0f, wr, wg, wb, tex = TexId.PLASTIC_ROUGH)
                shader.drawMesh(MeshLibrary.unitBeveledBox, hx + 0.95f, 1.0f, hz + 0.2f, 1.2f, 2.0f, 2.4f, 0f, 0.72f, 0.76f, 0.82f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, hx, 2.95f, hz, 3.65f, 0.24f, 3.25f, 0f, rr, rg, rb, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitCube, hx - 0.45f, 1.85f, hz + 1.42f, 1.4f, 0.9f, 0.06f, 0f, 0.68f, 0.90f, 1.0f, 0.9f, winGlow)
                shader.drawMesh(MeshLibrary.unitCube, hx + 0.85f, 0.85f, hz + 1.42f, 0.72f, 1.65f, 0.06f, 0f, 0.32f, 0.26f, 0.22f, tex = TexId.WOOD_WARM)
            }
            FieldLocationType.WARUNG_SHOP -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, hx, 1.2f, hz, 3.2f, 2.4f, 2.6f, 0f, wr, wg, wb, tex = TexId.BRICK_WALL, tileU = 2f, tileV = 1.5f)
                shader.drawMesh(MeshLibrary.unitPrism, hx, 2.8f, hz, 3.55f, 0.95f, 2.95f, 0f, rr, rg, rb)
                // Striped Green-Yellow Warung Canopy Awning + Open Front Serving Counter
                shader.drawMesh(MeshLibrary.unitBeveledBox, hx, 1.92f, hz + 1.55f, 3.1f, 0.14f, 0.95f, 0f, 0.16f, 0.66f, 0.42f, rotX = 18f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, hx - 0.35f, 0.65f, hz + 1.38f, 1.65f, 0.75f, 0.35f, 0f, 0.78f, 0.54f, 0.30f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitCube, hx + 0.95f, 0.85f, hz + 1.35f, 0.68f, 1.62f, 0.06f, 0f, 0.45f, 0.32f, 0.22f, tex = TexId.WOOD_WARM)
            }
            FieldLocationType.CAFE_MINIMARKET -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, hx, 1.45f, hz, 3.4f, 2.9f, 2.8f, 0f, wr, wg, wb, tex = TexId.FLOOR_TILE, tileU = 2f, tileV = 2f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, hx, 2.95f, hz, 3.65f, 0.38f, 3.15f, 0f, rr, rg, rb)
                // Glowing Signboard + Glass Cafe Facade + Outdoor Table
                shader.drawMesh(MeshLibrary.unitBeveledBox, hx, 2.55f, hz + 1.48f, 2.4f, 0.36f, 0.14f, 0f, 0.08f, 0.82f, 0.98f, 1f, 0.55f, tex = TexId.DECALS_ISP)
                shader.drawMesh(MeshLibrary.unitCube, hx - 0.55f, 1.15f, hz + 1.42f, 1.55f, 1.50f, 0.06f, 0f, 0.64f, 0.88f, 0.98f, 0.75f, winGlow)
                shader.drawMesh(MeshLibrary.unitCylinder, hx + 0.95f, 0.40f, hz + 1.75f, 0.55f, 0.06f, 0.55f, 0f, 0.88f, 0.88f, 0.90f)
                shader.drawMesh(MeshLibrary.unitCylinder, hx + 0.95f, 0.20f, hz + 1.75f, 0.08f, 0.40f, 0.08f, 0f, 0.22f, 0.24f, 0.28f)
            }
            FieldLocationType.SMALL_OFFICE -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, hx, 1.95f, hz, 3.3f, 3.9f, 2.9f, 0f, wr, wg, wb, tex = TexId.FLOOR_TILE, tileU = 2f, tileV = 3f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, hx, 3.98f, hz, 3.55f, 0.28f, 3.15f, 0f, rr, rg, rb, tex = TexId.BRUSHED_METAL, metallic = 0.65f)
                shader.drawMesh(MeshLibrary.unitCube, hx, 1.35f, hz + 1.47f, 2.4f, 0.75f, 0.06f, 0f, 0.58f, 0.84f, 0.98f, 0.85f, winGlow)
                shader.drawMesh(MeshLibrary.unitCube, hx, 2.85f, hz + 1.47f, 2.4f, 0.75f, 0.06f, 0f, 0.58f, 0.84f, 0.98f, 0.85f, winGlow)
                // Rooftop Microwave Relay Dish
                shader.drawMesh(MeshLibrary.unitCylinder, hx + 0.85f, 4.35f, hz, 0.08f, 0.55f, 0.08f, 0f, 0.80f, 0.84f, 0.88f, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitSphere, hx + 0.85f, 4.60f, hz + 0.12f, 0.38f, 0.38f, 0.14f, 0f, 0.92f, 0.94f, 0.98f)
            }
        }
    }

    private fun renderRepairWorkbench3D(s: RenderSceneSnapshot) {
        // Textured Warm Wooden Workbench + Grid ESD Mat + Tools
        shader.drawMesh(MeshLibrary.unitCube, 0f, -0.05f, 0f, 4.8f, 0.12f, 3.1f, 0f, 0.84f, 0.68f, 0.48f, tex = TexId.WOOD_WARM, tileU = 3f, tileV = 2f, roughness = 0.58f)
        shader.drawMesh(MeshLibrary.unitCube, 0f, 0.02f, 0f, 2.7f, 0.025f, 1.75f, 0f, 0.94f, 0.98f, 0.94f, tex = TexId.ESD_MAT, tileU = 3f, tileV = 2f, roughness = 0.48f)

        // Detailed Organizer Tray (with resting screwdriver.glb & spare lowpoly_resistor.glb) + Functional 3D Digital Multimeter & Solder Station props
        shader.drawMesh(MeshLibrary.unitBeveledBox, -1.72f, 0.08f, 0.30f, 0.46f, 0.10f, 0.56f, 12f, 0.16f, 0.46f, 0.88f, tex = TexId.PLASTIC_ROUGH)
        if (s.repairWorkState.activeTool != WorkbenchTool.OBENG) {
            GlbAssetRegistry.getScrewdriverModel()?.let { restScrew ->
                val ss = 0.082f
                shader.drawGlbModel(restScrew, -1.68f, 0.15f, 0.32f, ss, ss, ss, rotY = 22f, rotX = 90f)
            }
        }
        GlbAssetRegistry.getResistorModel()?.let { spareRes ->
            val rs = 0.036f
            shader.drawGlbModel(spareRes, -1.80f, 0.145f, 0.16f, rs, rs, rs, rotY = 14f)
            shader.drawGlbModel(spareRes, -1.76f, 0.145f, 0.24f, rs, rs, rs, rotY = 80f)
        }
        Model3dDrawer.drawMultimeter3D(shader, s.repairWorkState, tx = 1.46f, ty = 0.14f, tz = -0.18f, rotY = -20f)
        shader.drawMesh(MeshLibrary.unitBeveledBox, 1.75f, 0.08f, 0.44f, 0.50f, 0.14f, 0.52f, -8f, 0.82f, 0.22f, 0.20f, tex = TexId.PLASTIC_ROUGH)

        // Dynamic Hardware Model selected by active Minigame!
        val deviceKind = when (s.activeMinigame) {
            MinigameType.CONNECTOR_CRIMP -> "CABLE_ZOOM"
            MinigameType.NETWORK_CONFIG, MinigameType.INTERNET_TESTING -> "LAPTOP"
            MinigameType.CABLE_TEST, MinigameType.FIBER_MAINTENANCE -> "CABLE_TESTER"
            MinigameType.CABLE_CONNECTION -> "ONT"
            else -> "ROUTER"
        }
        val spin = sin(animTime * 0.45f) * 7f
        val showOpen = s.activeMinigame == MinigameType.ROUTER_ASSEMBLY ||
            s.activeMinigame == MinigameType.CLEANING_DUST ||
            s.activeMinigame == MinigameType.PCB_DIAGNOSTIC ||
            s.activeMinigame == MinigameType.COMPONENT_REPLACE ||
            s.activeMinigame == MinigameType.SOLDERING ||
            s.activeMinigame == MinigameType.MULTIMETER_QUIZ ||
            s.repairCoverOpen ||
            s.repairWorkState.lidRemoved

        Model3dDrawer.drawHardwareDevice3D(
            shader = shader,
            deviceKind = deviceKind,
            tx = 0f,
            ty = 0.18f,
            tz = 0f,
            rotY = spin,
            coverOpen = showOpen,
            signalQuality = s.repairSignalQuality,
            faultLed = s.repairLedFault,
            animTime = animTime,
            scale = if (deviceKind == "CABLE_ZOOM") 1.18f else 1.05f,
            repairWork = s.repairWorkState,
            deviceCondition = s.deviceCondition
        )

        if (deviceKind == "ROUTER" || deviceKind == "ONT") {
            Model3dDrawer.drawHardwareDevice3D(
                shader = shader,
                deviceKind = "CABLE_TESTER",
                tx = -1.24f,
                ty = 0.06f,
                tz = -0.34f,
                rotY = 18f,
                animTime = animTime,
                scale = 0.56f
            )
        }

        // Soldering smoke puffs during SOLDERING minigame
        if (s.activeMinigame == MinigameType.SOLDERING || s.repairWorkState.activeTool == WorkbenchTool.SOLDER) {
            for (p in 0 until 4) {
                val py = 0.34f + ((animTime * 0.55f + p * 0.25f) % 0.65f)
                val px = 0.16f + sin(animTime * 3f + p) * 0.06f
                val alpha = (0.45f - (py - 0.34f) * 0.6f).coerceIn(0.05f, 0.45f)
                shader.drawMesh(MeshLibrary.unitSphere, px, py, 0.06f, 0.10f, 0.09f, 0.10f, 0f, 0.88f, 0.92f, 0.96f, alpha)
            }
        }

        // Right-Hand-Only 3D Technician Hand (Low Poly Right Hand GLB + Nayrex sleeve) & Active Precision Tool over ESD Mat
        val handBobX = sin(animTime * 2.4f) * 0.045f
        val handBobY = abs(sin(animTime * 4.8f)) * 0.020f
        val activeTool = s.repairWorkState.activeTool
        val selectedBolt = s.repairWorkState.screws.getOrNull(s.repairWorkState.selectedScrewIndex)
        val screwTracking = s.activeMinigame == MinigameType.ROUTER_TROUBLESHOOTING &&
            activeTool == WorkbenchTool.OBENG &&
            selectedBolt != null && !selectedBolt.removed &&
            !s.repairWorkState.lidRemoved
        val selectedComp = s.repairWorkState.components.firstOrNull {
            it.id == s.repairWorkState.selectedComponentId || it.id == s.repairWorkState.measuredTargetId
        }
        val compTracking = selectedComp != null && (
            s.activeMinigame == MinigameType.PCB_DIAGNOSTIC ||
                s.activeMinigame == MinigameType.MULTIMETER_QUIZ ||
                s.activeMinigame == MinigameType.COMPONENT_REPLACE ||
                s.activeMinigame == MinigameType.SOLDERING
            )
        val rightX = when {
            screwTracking -> selectedBolt.localX * 1.05f + 0.08f
            compTracking -> selectedComp.localX * 1.05f + 0.10f
            activeTool == WorkbenchTool.CRIMPING -> 0.16f + handBobX * 0.6f
            else -> 0.28f + handBobX
        }
        val rightY = when {
            screwTracking -> 0.50f - selectedBolt.turnProgress * 0.045f
            compTracking -> 0.40f + handBobY * 0.5f
            activeTool == WorkbenchTool.CRIMPING -> 0.38f + handBobY * 0.5f
            else -> 0.34f + handBobY
        }
        val rightZ = when {
            screwTracking -> selectedBolt.localZ * 1.05f + 0.26f
            compTracking -> selectedComp.localZ * 1.05f + 0.30f
            activeTool == WorkbenchTool.CRIMPING -> 0.42f
            else -> 0.48f
        }
        val toolSpin = if (screwTracking) selectedBolt.turnProgress * 720f else 0f

        Model3dDrawer.drawRiggedHand3D(
            shader = shader,
            isRightHand = true,
            baseX = rightX,
            baseY = rightY,
            baseZ = rightZ,
            yaw = if (screwTracking) -4f else -10f,
            gripCurl = 0.92f,
            tool = activeTool,
            animTime = animTime,
            toolSpinDeg = toolSpin,
            shirtR = 0.10f,
            shirtG = 0.38f,
            shirtB = 0.76f
        )
    }
}
