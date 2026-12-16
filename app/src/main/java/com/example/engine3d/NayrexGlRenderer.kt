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
    val vehicle: VehicleType = VehicleType.FOOT,
    val fieldTargetHouseIndex: Int = 0,
    val fieldZone: ServiceZone = ServiceZone.PERKAMPUNGAN,
    val activeMinigame: MinigameType? = null,
    val repairSignalQuality: Float = 0.5f,
    val repairCoverOpen: Boolean = false,
    val repairLedFault: Boolean = false,
    val cameraYawOffset: Float = 0f,
    val cameraZoom: Float = 1.0f,
    val cctvMode: Boolean = false,
    val graphicsQuality: Int = 2,
    val targetFps: Int = 60,
    val activePose: String = "idle",
    val selectedStationId: String? = null
)

class NayrexGlRenderer : GLSurfaceView.Renderer {

    @Volatile
    var snapshot: RenderSceneSnapshot = RenderSceneSnapshot()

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

    private var camX = 14.5f
    private var camY = 14.2f
    private var camZ = 14.5f
    private var camLookX = -0.35f
    private var camLookY = 0.42f
    private var camLookZ = 0.25f

    private var lastSceneMode: GameSceneMode = GameSceneMode.MAIN_MENU

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        try {
            shader.init()
        } catch (_: Throwable) {
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
        val ratio = surfaceWidth.toFloat() / surfaceHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 16.0f, ratio, 0.5f, 180f)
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

        updateAutoWalk(s, dt)
        updateCamera(s, dt)
        applySkyAndLighting(s)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(shader.program)

        when (s.sceneMode) {
            GameSceneMode.MAIN_MENU -> renderMainMenuOffice(s)
            GameSceneMode.OFFICE_25D -> renderOffice25D(s)
            GameSceneMode.FIELD_3D -> renderField3D(s)
            GameSceneMode.REPAIR_3D -> renderRepairWorkbench3D(s)
        }
    }

    private fun updateAutoWalk(s: RenderSceneSnapshot, dt: Float) {
        val tx = walkTargetX
        val tz = walkTargetZ
        if (tx == null || tz == null) {
            walkPhase = 0f
            isWalkingAuto = false
            return
        }

        val dx = tx - playerX
        val dz = tz - playerZ
        val dist = sqrt(dx * dx + dz * dz)
        val speed = if (s.sceneMode == GameSceneMode.FIELD_3D) {
            4.2f * s.vehicle.travelSpeedBoost * (if (s.weather == WeatherType.RAINY) 0.85f else 1.0f)
        } else {
            3.3f
        }

        if (dist <= speed * dt + 0.08f) {
            playerX = tx
            playerZ = tz
            playerYaw = walkTargetYaw
            walkTargetX = null
            walkTargetZ = null
            walkPhase = 0f
            isWalkingAuto = false
            val cb = pendingArrivalCallback
            pendingArrivalCallback = null
            cb?.invoke()
        } else {
            val nx = dx / dist
            val nz = dz / dist
            playerX += nx * speed * dt
            playerZ += nz * speed * dt
            playerYaw = Math.toDegrees(atan2(nx.toDouble(), nz.toDouble())).toFloat()
            walkPhase += dt * speed * 3.8f
            isWalkingAuto = true
        }
    }

    private fun updateCamera(s: RenderSceneSnapshot, dt: Float) {
        val lerp = (dt * 6.0f).coerceIn(0.05f, 0.35f)
        val zoom = s.cameraZoom.coerceIn(0.72f, 1.38f)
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
                    targetX = -s.officeLevel.halfWidth + 0.6f
                    targetY = 10.8f
                    targetZ = -s.officeLevel.halfDepth + 0.6f
                    lx = 0.4f; ly = 0.45f; lz = 0.4f
                } else {
                    // Match crisp 45-degree 2.5D dimetric camera height & rotation
                    val yaw = Math.toRadians((45f + s.cameraYawOffset).toDouble()).toFloat()
                    val dist = (22.6f + s.officeLevel.level * 2.1f) * zoom
                    targetX = sin(yaw) * dist
                    targetY = dist * 0.72f
                    targetZ = cos(yaw) * dist
                    lx = -0.35f; ly = 0.42f; lz = 0.25f
                }
            }
            GameSceneMode.FIELD_3D -> {
                val yaw = Math.toRadians((28f + s.cameraYawOffset).toDouble()).toFloat()
                val dist = 17.6f * zoom
                targetX = playerX * 0.55f + sin(yaw) * dist
                targetY = 11.2f * zoom
                targetZ = playerZ * 0.55f + cos(yaw) * dist
                lx = playerX * 0.65f; ly = 0.85f; lz = -1.2f
            }
            GameSceneMode.REPAIR_3D -> {
                val sway = sin(animTime * 0.45f) * 0.16f
                targetX = sway
                targetY = 4.35f
                targetZ = 5.45f
                lx = 0f; ly = 0.16f; lz = 0.12f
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

        val bgR: Float; val bgG: Float; val bgB: Float
        val ambR: Float; val ambG: Float; val ambB: Float
        when {
            s.sceneMode == GameSceneMode.REPAIR_3D -> {
                bgR = 0.08f; bgG = 0.11f; bgB = 0.17f
                ambR = 0.46f; ambG = 0.52f; ambB = 0.58f
            }
            s.weather == WeatherType.RAINY -> {
                bgR = 0.09f; bgG = 0.12f; bgB = 0.18f
                ambR = 0.38f; ambG = 0.42f; ambB = 0.48f
            }
            isNight -> {
                bgR = 0.07f; bgG = 0.09f; bgB = 0.14f
                ambR = 0.34f; ambG = 0.38f; ambB = 0.48f
            }
            isDusk -> {
                bgR = 0.12f; bgG = 0.13f; bgB = 0.19f
                ambR = 0.46f; ambG = 0.44f; ambB = 0.44f
            }
            else -> {
                bgR = 0.106f; bgG = 0.129f; bgB = 0.180f
                ambR = 0.48f; ambG = 0.50f; ambB = 0.54f
            }
        }
        GLES20.glClearColor(bgR, bgG, bgB, 1f)
        GLES20.glUseProgram(shader.program)
        GLES20.glUniform3f(shader.uAmbientHandle, ambR, ambG, ambB)
        GLES20.glUniform3f(shader.uLightDirHandle, 0.52f, 0.86f, 0.38f)
    }

    private fun renderMainMenuOffice(s: RenderSceneSnapshot) {
        val level = if (s.officeLevel.level < 3) OfficeLevel.LEVEL_3 else s.officeLevel
        Model3dDrawer.drawOfficeRoom3D(shader, level, s.wallAccentIndex)
        for (f in s.furniture) {
            Model3dDrawer.drawFurniture3D(shader, f.type, f.gridX, f.gridZ, f.rotationDeg.toFloat(), animTime, false, s.pcTier)
        }
        drawCharacter(x = -1.7f, z = -1.0f, yaw = 180f, walk = 0f, pose = "typing", shirtR = 0.14f, shirtG = 0.36f, shirtB = 0.72f)
        drawCharacter(x = 2.1f, z = -0.9f, yaw = 180f, walk = 0f, pose = "repairing", shirtR = 0.18f, shirtG = 0.62f, shirtB = 0.44f)
        drawCharacter(x = -1.4f, z = 0.9f, yaw = 270f, walk = 0f, pose = "idle", shirtR = 0.74f, shirtG = 0.48f, shirtB = 0.24f)
    }

    private fun renderOffice25D(s: RenderSceneSnapshot) {
        Model3dDrawer.drawOfficeRoom3D(shader, s.officeLevel, s.wallAccentIndex)
        for (f in s.furniture) {
            val isSel = s.selectedStationId == "furn:${f.type.name}"
            Model3dDrawer.drawFurniture3D(shader, f.type, f.gridX, f.gridZ, f.rotationDeg.toFloat(), animTime, isSel, s.pcTier)
        }

        val pose = if (isWalkingAuto) "idle" else s.activePose
        drawCharacter(x = playerX, z = playerZ, yaw = playerYaw, walk = walkPhase, pose = pose, shirtR = 0.10f, shirtG = 0.38f, shirtB = 0.76f)

        s.employees.forEachIndexed { idx, emp ->
            val bob = sin(animTime * 2.2f + idx) * 0.04f
            if (emp.assignedJobId == null) {
                val ePose = if (emp.role == EmployeeRole.SERVICE_TECH || emp.role == EmployeeRole.INSTALL_TECH) "repairing" else "typing"
                drawCharacter(x = emp.deskX, z = emp.deskZ + bob, yaw = 180f, walk = 0f, pose = ePose, shirtR = 0.16f, shirtG = 0.64f, shirtB = 0.46f)
            }
        }

        if (s.customersCount > 0) {
            drawCharacter(x = -1.35f, z = 0.85f, yaw = 270f, walk = 0f, pose = "idle", shirtR = 0.76f, shirtG = 0.50f, shirtB = 0.26f)
            if (s.customersCount > 1) {
                drawCharacter(x = -2.45f, z = 2.45f, yaw = 90f, walk = 0f, pose = "typing", shirtR = 0.56f, shirtG = 0.28f, shirtB = 0.30f)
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
        shirtB: Float
    ) {
        val sitting = pose == "typing"
        val repairing = pose == "repairing"
        val onPhone = pose == "phone"
        val carrying = pose == "carrying"

        val stride = sin(walk)
        val legSwing = stride * 24f
        val breathe = sin(animTime * 2.4f + x) * 0.012f
        val walkBob = abs(stride) * 0.025f
        val yOff = (if (sitting) -0.22f else 0f) + walkBob + breathe

        shader.drawMesh(MeshLibrary.unitCylinder, x, 0.018f, z, 0.58f, 0.018f, 0.58f, 0f, 0.05f, 0.07f, 0.11f, 0.34f)

        val legAngleL = if (sitting) -82f else legSwing
        val legAngleR = if (sitting) -82f else -legSwing
        val hipY = 0.62f
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, 0f, hipY + 0.02f, 0f, 0.36f, 0.22f, 0.25f, 0.18f, 0.24f, 0.36f, tex = TexId.FABRIC_WEAVE)

        drawCharacterPart(MeshLibrary.unitCapsule, x, yOff, z, yaw, -0.095f, 0.34f, 0f, 0.15f, 0.58f, 0.16f, 0.18f, 0.24f, 0.36f, rotX = legAngleL, tex = TexId.FABRIC_WEAVE)
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, -0.095f, 0.07f, 0.04f + sin(Math.toRadians(legAngleL.toDouble())).toFloat() * 0.22f, 0.14f, 0.10f, 0.22f, 0.18f, 0.20f, 0.25f)
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, -0.095f, 0.04f, 0.04f + sin(Math.toRadians(legAngleL.toDouble())).toFloat() * 0.22f, 0.145f, 0.04f, 0.225f, 0.92f, 0.94f, 0.96f)

        drawCharacterPart(MeshLibrary.unitCapsule, x, yOff, z, yaw, 0.095f, 0.34f, 0f, 0.15f, 0.58f, 0.16f, 0.18f, 0.24f, 0.36f, rotX = legAngleR, tex = TexId.FABRIC_WEAVE)
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, 0.095f, 0.07f, 0.04f + sin(Math.toRadians(legAngleR.toDouble())).toFloat() * 0.22f, 0.14f, 0.10f, 0.22f, 0.18f, 0.20f, 0.25f)
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, 0.095f, 0.04f, 0.04f + sin(Math.toRadians(legAngleR.toDouble())).toFloat() * 0.22f, 0.145f, 0.04f, 0.225f, 0.92f, 0.94f, 0.96f)

        drawCharacterPart(MeshLibrary.unitCylinder, x, yOff, z, yaw, 0f, 0.67f, 0f, 0.35f, 0.06f, 0.24f, 0.12f, 0.10f, 0.10f)
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, 0f, 0.67f, 0.115f, 0.07f, 0.05f, 0.03f, 0.88f, 0.72f, 0.22f)

        drawCharacterPart(MeshLibrary.unitRoundedBox, x, yOff, z, yaw, 0f, 0.96f, 0f, 0.44f, 0.58f, 0.28f, shirtR, shirtG, shirtB, tex = TexId.FABRIC_WEAVE)
        drawCharacterPart(MeshLibrary.unitCylinder, x, yOff, z, yaw, 0f, 1.21f, 0f, 0.20f, 0.07f, 0.19f, (shirtR + 0.14f).coerceAtMost(1f), (shirtG + 0.16f).coerceAtMost(1f), (shirtB + 0.16f).coerceAtMost(1f))
        drawCharacterPart(MeshLibrary.unitCube, x, yOff, z, yaw, 0.10f, 1.02f, 0.135f, 0.08f, 0.10f, 0.02f, 0.96f, 0.98f, 1.0f, emissive = 0.20f)

        val skinR = 0.93f; val skinG = 0.76f; val skinB = 0.62f
        val repairWave = if (repairing) sin(animTime * 6f) * 14f else 0f
        val rightArmRot = when {
            onPhone -> -118f
            carrying -> -56f
            repairing -> -64f + repairWave
            sitting -> -52f
            else -> -legSwing
        }
        val leftArmRot = when {
            carrying -> -56f
            repairing -> -54f - repairWave * 0.5f
            sitting -> -52f
            else -> legSwing
        }

        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, -0.24f, 1.15f, 0f, 0.15f, 0.15f, 0.15f, shirtR, shirtG, shirtB)
        drawCharacterPart(MeshLibrary.unitCapsule, x, yOff, z, yaw, -0.26f, 0.96f, 0.03f, 0.13f, 0.44f, 0.13f, shirtR * 0.92f, shirtG * 0.92f, shirtB * 0.92f, rotX = leftArmRot, rotZ = 6f, tex = TexId.FABRIC_WEAVE)
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, -0.27f, 0.73f + (if (leftArmRot < -30f) 0.18f else 0f), 0.04f + (if (leftArmRot < -30f) 0.22f else 0f), 0.11f, 0.11f, 0.11f, skinR, skinG, skinB)

        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, 0.24f, 1.15f, 0f, 0.15f, 0.15f, 0.15f, shirtR, shirtG, shirtB)
        drawCharacterPart(MeshLibrary.unitCapsule, x, yOff, z, yaw, 0.26f, 0.96f, 0.03f, 0.13f, 0.44f, 0.13f, shirtR * 0.92f, shirtG * 0.92f, shirtB * 0.92f, rotX = rightArmRot, rotZ = -6f, tex = TexId.FABRIC_WEAVE)
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, 0.27f, 0.73f + (if (rightArmRot < -30f) 0.20f else 0f), 0.04f + (if (rightArmRot < -30f) 0.22f else 0f), 0.11f, 0.11f, 0.11f, skinR, skinG, skinB)

        drawCharacterPart(MeshLibrary.unitCylinder, x, yOff, z, yaw, 0f, 1.27f, 0f, 0.12f, 0.11f, 0.12f, skinR * 0.94f, skinG * 0.94f, skinB * 0.94f)
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, 0f, 1.43f, 0f, 0.29f, 0.33f, 0.29f, skinR, skinG, skinB)
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, -0.145f, 1.42f, -0.01f, 0.055f, 0.08f, 0.055f, skinR * 0.92f, skinG * 0.90f, skinB * 0.88f)
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, 0.145f, 1.42f, -0.01f, 0.055f, 0.08f, 0.055f, skinR * 0.92f, skinG * 0.90f, skinB * 0.88f)
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, 0f, 1.41f, 0.148f, 0.045f, 0.05f, 0.045f, skinR * 0.94f, skinG * 0.88f, skinB * 0.84f)
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, -0.055f, 1.44f, 0.132f, 0.036f, 0.042f, 0.03f, 0.10f, 0.12f, 0.16f)
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, 0.055f, 1.44f, 0.132f, 0.036f, 0.042f, 0.03f, 0.10f, 0.12f, 0.16f)
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, 0f, 1.49f, -0.025f, 0.315f, 0.24f, 0.315f, 0.14f, 0.11f, 0.12f)
        drawCharacterPart(MeshLibrary.unitSphere, x, yOff, z, yaw, 0f, 1.54f, 0.06f, 0.22f, 0.12f, 0.18f, 0.16f, 0.12f, 0.14f)

        if (carrying) {
            drawCharacterPart(MeshLibrary.unitCapsule, x, yOff, z, yaw, 0f, 0.96f, 0.34f, 0.34f, 0.15f, 0.26f, 0.06f, 0.72f, 0.95f, emissive = 0.22f)
        }
    }

    private fun renderField3D(s: RenderSceneSnapshot) {
        shader.drawMesh(MeshLibrary.unitCube, 0f, -0.15f, 0f, 34f, 0.3f, 22f, 0f, 0.24f, 0.44f, 0.26f)
        shader.drawMesh(MeshLibrary.unitCube, 0f, 0.01f, 1.6f, 34f, 0.04f, 3.4f, 0f, 0.85f, 0.85f, 0.85f, tex = TexId.ASPHALT, tileU = 12f, tileV = 2f)
        for (rx in -12..12 step 3) {
            shader.drawMesh(MeshLibrary.unitCube, rx.toFloat(), 0.035f, 1.6f, 1.3f, 0.01f, 0.12f, 0f, 0.95f, 0.85f, 0.25f)
        }
        shader.drawMesh(MeshLibrary.unitCube, 0f, 0.03f, -0.6f, 34f, 0.06f, 1.1f, 0f, 0.76f, 0.78f, 0.80f, tex = TexId.FLOOR_TILE, tileU = 14f, tileV = 1f)

        for (px in -9..9 step 6) {
            shader.drawMesh(MeshLibrary.unitCylinder, px.toFloat(), 2.2f, -0.2f, 0.18f, 4.4f, 0.18f, 0f, 0.38f, 0.38f, 0.42f, tex = TexId.BRUSHED_METAL)
            shader.drawMesh(MeshLibrary.unitCube, px.toFloat(), 4.1f, -0.2f, 0.9f, 0.12f, 0.12f, 0f, 0.48f, 0.50f, 0.54f)
            shader.drawMesh(MeshLibrary.unitCube, px.toFloat(), 2.8f, -0.08f, 0.24f, 0.32f, 0.14f, 0f, 0.90f, 0.92f, 0.95f)
            if (px < 9) {
                shader.drawMesh(MeshLibrary.unitCube, px + 3f, 4.05f, -0.2f, 6.0f, 0.03f, 0.03f, 0f, 0.08f, 0.10f, 0.14f)
            }
        }

        val isShop = s.fieldZone == ServiceZone.PERTOKOAN || s.fieldZone == ServiceZone.KAWASAN_BISNIS
        for (i in 0 until 3) {
            val hx = -4.5f + i * 4.5f
            val hz = -4.0f
            val isTarget = (i == s.fieldTargetHouseIndex % 3)
            val wallR = if (isShop) 0.78f else if (i == 0) 0.90f else if (i == 1) 0.86f else 0.80f
            val wallG = if (isShop) 0.80f else 0.86f
            val wallB = if (isShop) 0.85f else 0.78f

            shader.drawMesh(MeshLibrary.unitCube, hx, 1.35f, hz, 3.2f, 2.7f, 2.8f, 0f, wallR, wallG, wallB, tex = if (isShop) TexId.FLOOR_TILE else TexId.BRICK_WALL, tileU = 2f, tileV = 2f)
            val roofR = if (isShop) 0.18f else 0.68f
            val roofG = if (isShop) 0.38f else 0.26f
            val roofB = if (isShop) 0.66f else 0.20f
            shader.drawMesh(MeshLibrary.unitCube, hx, 2.95f, hz, 3.55f, 0.55f, 3.15f, 0f, roofR, roofG, roofB)
            shader.drawMesh(MeshLibrary.unitCube, hx, 0.85f, hz + 1.42f, 0.75f, 1.65f, 0.06f, 0f, 0.56f, 0.38f, 0.24f, tex = TexId.WOOD_WARM)
            val winGlow = if (s.minuteOfDay >= 18 * 60) 0.65f else 0.2f
            shader.drawMesh(MeshLibrary.unitCube, hx - 0.9f, 1.45f, hz + 1.42f, 0.65f, 0.65f, 0.06f, 0f, 0.95f, 0.85f, 0.55f, 1f, winGlow)
            shader.drawMesh(MeshLibrary.unitCube, hx + 0.9f, 1.45f, hz + 1.42f, 0.65f, 0.65f, 0.06f, 0f, 0.95f, 0.85f, 0.55f, 1f, winGlow)

            if (isTarget) {
                val pulse = 0.5f + 0.4f * sin(animTime * 4f)
                shader.drawMesh(MeshLibrary.unitCylinder, hx, 0.05f, hz + 1.95f, 1.2f, 0.06f, 1.2f, 0f, 0.96f, 0.76f, 0.14f, 0.85f, pulse)
                drawCharacter(x = hx + 0.55f, z = hz + 1.85f, yaw = 0f, walk = 0f, pose = "idle", shirtR = 0.86f, shirtG = 0.48f, shirtB = 0.22f)
            }
        }

        Model3dDrawer.drawVehicle3D(shader, s.vehicle, -6.5f, 0.02f, 1.6f)
        drawCharacter(x = playerX, z = playerZ, yaw = playerYaw, walk = walkPhase, pose = if (s.activePose == "phone") "phone" else "carrying", shirtR = 0.10f, shirtG = 0.38f, shirtB = 0.76f)

        if (s.weather == WeatherType.RAINY) {
            val dropCount = if (s.graphicsQuality == 0) 12 else 28
            for (i in 0 until dropCount) {
                val rx = ((i * 1.73f) % 16f) - 8f
                val rz = ((i * 2.41f) % 10f) - 5f
                val ry = 5.0f - ((animTime * 8f + i * 0.4f) % 5.0f)
                shader.drawMesh(MeshLibrary.unitCube, rx, ry, rz, 0.025f, 0.45f, 0.025f, 0f, 0.65f, 0.85f, 1.0f, 0.65f)
            }
        }
    }

    private fun renderRepairWorkbench3D(s: RenderSceneSnapshot) {
        // Textured Warm Wooden Workbench + Grid ESD Mat + Tools
        shader.drawMesh(MeshLibrary.unitCube, 0f, -0.05f, 0f, 4.6f, 0.12f, 3.0f, 0f, 0.84f, 0.68f, 0.48f, tex = TexId.WOOD_WARM, tileU = 3f, tileV = 2f)
        shader.drawMesh(MeshLibrary.unitCube, 0f, 0.02f, 0f, 2.7f, 0.025f, 1.75f, 0f, 0.94f, 0.98f, 0.94f, tex = TexId.ESD_MAT, tileU = 3f, tileV = 2f)

        // Detailed Screwdriver + Blue Organizer Tray + Cable Tester side prop
        shader.drawMesh(MeshLibrary.unitCube, -1.72f, 0.08f, 0.30f, 0.46f, 0.10f, 0.56f, 12f, 0.16f, 0.46f, 0.88f)
        shader.drawMesh(MeshLibrary.unitCapsule, 1.56f, 0.06f, 0.42f, 0.10f, 0.34f, 0.10f, 25f, 0.92f, 0.24f, 0.18f, rotX = 90f)
        shader.drawMesh(MeshLibrary.unitCylinder, 1.72f, 0.06f, 0.72f, 0.03f, 0.32f, 0.03f, 25f, 0.82f, 0.84f, 0.88f, rotX = 90f, tex = TexId.BRUSHED_METAL)

        // Dynamic Hardware Model selected by active Minigame!
        val deviceKind = when (s.activeMinigame) {
            MinigameType.NETWORK_CONFIG -> "LAPTOP"
            MinigameType.INTERNET_TESTING -> "LAPTOP"
            MinigameType.DEVICE_DIAGNOSIS -> "CABLE_TESTER"
            MinigameType.CABLE_CONNECTION -> "ONT"
            else -> "ROUTER"
        }
        val spin = sin(animTime * 0.45f) * 8f
        val showOpen = s.activeMinigame == MinigameType.ROUTER_ASSEMBLY ||
            s.activeMinigame == MinigameType.ROUTER_TROUBLESHOOTING ||
            s.repairCoverOpen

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
            scale = 1.05f
        )

        // Side Cable Tester & Red Toolbox Tray during repair/install stages
        shader.drawMesh(MeshLibrary.unitCube, 1.75f, 0.08f, -0.05f, 0.58f, 0.18f, 0.88f, -8f, 0.82f, 0.22f, 0.20f)
        if (deviceKind == "ROUTER" || deviceKind == "ONT") {
            Model3dDrawer.drawHardwareDevice3D(
                shader = shader,
                deviceKind = "CABLE_TESTER",
                tx = -1.18f,
                ty = 0.06f,
                tz = -0.30f,
                rotY = 18f,
                animTime = animTime,
                scale = 0.58f
            )
        }

        // Animated 3D Technician Hands & Active Precision Tool over ESD Mat
        val handBobX = sin(animTime * 2.6f) * 0.08f
        val handBobY = abs(sin(animTime * 5.2f)) * 0.03f
        val skinR = 0.88f; val skinG = 0.70f; val skinB = 0.56f
        // Right working hand + forearm
        shader.drawMesh(MeshLibrary.unitCapsule, 0.42f + handBobX, 0.34f + handBobY, 0.72f, 0.22f, 0.44f, 0.24f, -22f, skinR, skinG, skinB, rotX = 68f)
        shader.drawMesh(MeshLibrary.unitSphere, 0.24f + handBobX, 0.38f + handBobY, 0.42f, 0.20f, 0.16f, 0.22f, -20f, skinR, skinG, skinB)
        when (s.activeMinigame) {
            MinigameType.DEVICE_DIAGNOSIS, MinigameType.SIGNAL_CALIBRATION -> {
                // Dual Multimeter / Optical Probes (Left black probe + Right red probe)
                shader.drawMesh(MeshLibrary.unitCapsule, -0.44f - handBobX * 0.5f, 0.33f + handBobY, 0.70f, 0.21f, 0.42f, 0.22f, 22f, skinR, skinG, skinB, rotX = 68f)
                shader.drawMesh(MeshLibrary.unitSphere, -0.26f - handBobX * 0.5f, 0.37f + handBobY, 0.42f, 0.19f, 0.15f, 0.21f, 20f, skinR, skinG, skinB)
                shader.drawMesh(MeshLibrary.unitCylinder, 0.18f + handBobX, 0.34f + handBobY, 0.24f, 0.045f, 0.36f, 0.045f, -24f, 0.86f, 0.18f, 0.18f, rotX = 56f)
                shader.drawMesh(MeshLibrary.unitCylinder, -0.20f - handBobX * 0.5f, 0.34f + handBobY, 0.24f, 0.045f, 0.36f, 0.045f, 24f, 0.14f, 0.16f, 0.20f, rotX = 56f)
            }
            MinigameType.ROUTER_TROUBLESHOOTING, MinigameType.CABLE_CONNECTION -> {
                // Precision Fiber Splicer / Soldering Iron with cyan glow tip
                shader.drawMesh(MeshLibrary.unitCylinder, 0.16f + handBobX, 0.36f + handBobY, 0.24f, 0.055f, 0.40f, 0.055f, -26f, 0.12f, 0.65f, 0.92f, rotX = 52f)
                shader.drawMesh(MeshLibrary.unitSphere, 0.04f + handBobX, 0.28f + handBobY, 0.09f, 0.04f, 0.04f, 0.04f, 0f, 0.22f, 0.92f, 1.0f, emissive = 0.85f)
            }
            else -> {
                // Precision Amber Screwdriver (Obeng Presisi)
                shader.drawMesh(MeshLibrary.unitCapsule, 0.17f + handBobX, 0.40f + handBobY, 0.29f, 0.065f, 0.22f, 0.065f, -22f, 0.94f, 0.64f, 0.14f, rotX = 52f)
                shader.drawMesh(MeshLibrary.unitCylinder, 0.10f + handBobX, 0.31f + handBobY, 0.16f, 0.025f, 0.26f, 0.025f, -22f, 0.85f, 0.88f, 0.92f, rotX = 52f, tex = TexId.BRUSHED_METAL)
            }
        }
    }
}
