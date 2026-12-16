package com.example.engine3d

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.model.*
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.sin

class UpgradePreviewRenderer : GLSurfaceView.Renderer {

    @Volatile
    var target: UpgradePreviewTarget? = null

    @Volatile
    var compareOldVsNew: Boolean = false

    @Volatile
    var userYaw: Float = 28f

    @Volatile
    var userPitch: Float = 24f

    @Volatile
    var userZoom: Float = 1.0f

    @Volatile
    var pcTier: Int = 1

    private val shader = GlShaderProgram()
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private var animTime = 0f
    private var lastTimeNs = System.nanoTime()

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
        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, w, h)
        Matrix.perspectiveM(projMatrix, 0, 28f, w.toFloat() / h.toFloat(), 0.2f, 80f)
    }

    override fun onDrawFrame(gl: GL10?) {
        if (shader.program == 0) return
        val now = System.nanoTime()
        val dt = ((now - lastTimeNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.05f)
        lastTimeNs = now
        animTime += dt

        GLES20.glClearColor(0.09f, 0.12f, 0.18f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(shader.program)
        GLES20.glUniform3f(shader.uAmbientHandle, 0.52f, 0.55f, 0.60f)
        GLES20.glUniform3f(shader.uLightDirHandle, 0.55f, 0.85f, 0.42f)

        val item = target
        val baseDist = when (item?.kind) {
            PreviewKind.OFFICE_LEVEL -> 12.5f
            PreviewKind.VEHICLE -> 5.0f
            PreviewKind.HARDWARE_DEVICE -> 3.6f
            else -> 4.8f
        }
        val dist = baseDist / userZoom.coerceIn(0.6f, 1.8f)
        val pitchRad = Math.toRadians(userPitch.coerceIn(10f, 65f).toDouble())
        val yawRad = Math.toRadians((userYaw + animTime * 14f).toDouble())

        val camX = (Math.sin(yawRad) * Math.cos(pitchRad) * dist).toFloat()
        val camY = (Math.sin(pitchRad) * dist + 0.8f).toFloat()
        val camZ = (Math.cos(yawRad) * Math.cos(pitchRad) * dist).toFloat()

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, 0f, 0.65f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(shader.vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        shader.setEnvironmentState(camX, camY, camZ, wetness = 0f, lightning = 0f)

        // Turntable studio pedestal
        shader.drawMesh(MeshLibrary.unitCylinder, 0f, -0.06f, 0f, 2.8f, 0.12f, 2.8f, 0f, 0.18f, 0.23f, 0.32f, tex = TexId.BRUSHED_METAL, metallic = 0.65f)
        shader.drawMesh(MeshLibrary.unitCylinder, 0f, 0.01f, 0f, 2.55f, 0.02f, 2.55f, 0f, 0.08f, 0.72f, 0.96f, 0.8f, 0.28f)

        if (item == null) {
            Model3dDrawer.drawHardwareDevice3D(shader, "ROUTER", animTime = animTime)
            return
        }

        when (item.kind) {
            PreviewKind.FURNITURE -> {
                val fType = item.furnitureType ?: FurnitureType.PC_DESK
                if (compareOldVsNew) {
                    Model3dDrawer.drawFurniture3D(shader, fType, -1.1f, 0f, 0f, animTime, selected = false, pcTier = 1, drawShadow = false)
                    Model3dDrawer.drawFurniture3D(shader, fType, 1.1f, 0f, 0f, animTime, selected = true, pcTier = 3, drawShadow = false)
                } else {
                    Model3dDrawer.drawFurniture3D(shader, fType, 0f, 0f, 0f, animTime, selected = true, pcTier = pcTier.coerceAtLeast(2), drawShadow = false)
                }
            }
            PreviewKind.OFFICE_LEVEL -> {
                val lv = item.officeLevel ?: OfficeLevel.LEVEL_2
                val pulse = 0.08f * sin(animTime * 2f)
                Model3dDrawer.drawOfficeRoom3D(shader, lv, wallAccentIndex = 0, includeSidewalk = false, animTime = animTime)
                Model3dDrawer.drawFurniture3D(shader, FurnitureType.PC_DESK, -1.7f, -1.6f + pulse * 0.2f, 0f, animTime, pcTier = 2)
                Model3dDrawer.drawFurniture3D(shader, FurnitureType.REPAIR_BENCH, 1.8f, -1.5f, 0f, animTime)
                Model3dDrawer.drawFurniture3D(shader, FurnitureType.CASHIER_COUNTER, -1.8f, 0.9f, 90f, animTime)
            }
            PreviewKind.VEHICLE -> {
                val veh = item.vehicleType ?: VehicleType.TECH_VAN
                if (compareOldVsNew) {
                    Model3dDrawer.drawVehicle3D(shader, VehicleType.MOTORBIKE, -1.2f, 0f, 0f)
                    Model3dDrawer.drawVehicle3D(shader, VehicleType.TECH_VAN, 1.2f, 0f, 0f)
                } else {
                    Model3dDrawer.drawVehicle3D(shader, veh, 0f, 0f, 0f)
                }
            }
            PreviewKind.HARDWARE_DEVICE -> {
                if (compareOldVsNew) {
                    Model3dDrawer.drawHardwareDevice3D(shader, item.hardwareName, tx = -0.95f, coverOpen = false, signalQuality = 0.55f, animTime = animTime, scale = 0.85f)
                    Model3dDrawer.drawHardwareDevice3D(shader, item.hardwareName, tx = 0.95f, coverOpen = true, signalQuality = 0.98f, animTime = animTime, scale = 0.95f)
                } else {
                    Model3dDrawer.drawHardwareDevice3D(shader, item.hardwareName, coverOpen = (sin(animTime * 0.9f) > 0.1f), signalQuality = 0.95f, animTime = animTime, scale = 1.15f)
                }
            }
        }
    }
}
