package com.example.engine3d

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.model.*
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class GlShaderProgram {
    var program = 0
    var uMvpHandle = 0
    var uModelHandle = 0
    var uColorHandle = 0
    var uLightDirHandle = 0
    var uAmbientHandle = 0
    var uEmissiveHandle = 0
    var uUseTexHandle = 0
    var uTexTileHandle = 0
    var uTexSamplerHandle = 0
    var aPosHandle = 0
    var aNormalHandle = 0
    var aTexCoordHandle = 0

    val modelMatrix = FloatArray(16)
    val mvpMatrix = FloatArray(16)
    val vpMatrix = FloatArray(16)

    val textures = TextureLibrary()

    private val vertexShader = """
        uniform mat4 uMVP;
        uniform mat4 uModel;
        attribute vec3 aPos;
        attribute vec3 aNormal;
        attribute vec2 aTexCoord;
        varying vec3 vNormal;
        varying vec3 vWorldPos;
        varying vec2 vTexCoord;
        void main() {
            vec4 world = uModel * vec4(aPos, 1.0);
            vWorldPos = world.xyz;
            vNormal = normalize(mat3(uModel) * aNormal);
            vTexCoord = aTexCoord;
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """.trimIndent()

    private val fragmentShader = """
        precision mediump float;
        uniform vec4 uColor;
        uniform vec3 uLightDir;
        uniform vec3 uAmbient;
        uniform float uEmissive;
        uniform float uUseTex;
        uniform vec2 uTexTile;
        uniform sampler2D uTexSampler;
        varying vec3 vNormal;
        varying vec3 vWorldPos;
        varying vec2 vTexCoord;
        void main() {
            vec3 N = normalize(vNormal);
            vec3 L = normalize(uLightDir);
            float diff = max(dot(N, L), 0.0);
            float hemi = 0.5 + 0.5 * N.y;
            float rim = pow(1.0 - max(dot(N, normalize(vec3(0.45, 0.72, 0.52))), 0.0), 3.0) * 0.14;
            vec3 texRgb = texture2D(uTexSampler, vTexCoord * uTexTile).rgb;
            vec3 baseColor = mix(uColor.rgb, uColor.rgb * texRgb, uUseTex);
            float wallAo = 1.0;
            if (vWorldPos.y < 0.35 && (vWorldPos.z < -2.2 || vWorldPos.x < -2.8)) {
                wallAo = 0.88;
            }
            vec3 lit = baseColor * (uAmbient + vec3(0.72) * diff + vec3(0.16) * hemi) * wallAo;
            lit += baseColor * uEmissive + vec3(rim);
            gl_FragColor = vec4(clamp(lit, 0.0, 1.0), uColor.a);
        }
    """.trimIndent()

    fun init() {
        program = MeshLibrary.createProgram(vertexShader, fragmentShader)
        uMvpHandle = GLES20.glGetUniformLocation(program, "uMVP")
        uModelHandle = GLES20.glGetUniformLocation(program, "uModel")
        uColorHandle = GLES20.glGetUniformLocation(program, "uColor")
        uLightDirHandle = GLES20.glGetUniformLocation(program, "uLightDir")
        uAmbientHandle = GLES20.glGetUniformLocation(program, "uAmbient")
        uEmissiveHandle = GLES20.glGetUniformLocation(program, "uEmissive")
        uUseTexHandle = GLES20.glGetUniformLocation(program, "uUseTex")
        uTexTileHandle = GLES20.glGetUniformLocation(program, "uTexTile")
        uTexSamplerHandle = GLES20.glGetUniformLocation(program, "uTexSampler")
        aPosHandle = GLES20.glGetAttribLocation(program, "aPos")
        aNormalHandle = GLES20.glGetAttribLocation(program, "aNormal")
        aTexCoordHandle = GLES20.glGetAttribLocation(program, "aTexCoord")

        MeshLibrary.unitCube
        MeshLibrary.unitCylinder
        MeshLibrary.unitPlane
        MeshLibrary.unitSphere
        MeshLibrary.unitCapsule
        MeshLibrary.unitRoundedBox
        textures.initAll()
    }

    fun drawMesh(
        mesh: MeshBuffer,
        tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float, sz: Float,
        rotY: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        emissive: Float = 0f,
        rotX: Float = 0f,
        rotZ: Float = 0f,
        tex: TexId = TexId.NONE,
        tileU: Float = 1f,
        tileV: Float = 1f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(uMvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModelHandle, 1, false, modelMatrix, 0)
        GLES20.glUniform4f(uColorHandle, r, g, b, a)
        GLES20.glUniform1f(uEmissiveHandle, emissive)

        if (tex != TexId.NONE) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.getHandle(tex))
            GLES20.glUniform1i(uTexSamplerHandle, 0)
            GLES20.glUniform1f(uUseTexHandle, 1f)
            GLES20.glUniform2f(uTexTileHandle, tileU, tileV)
        } else {
            GLES20.glUniform1f(uUseTexHandle, 0f)
            GLES20.glUniform2f(uTexTileHandle, 1f, 1f)
        }

        val buf = mesh.buffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPosHandle)
        GLES20.glVertexAttribPointer(aPosHandle, 3, GLES20.GL_FLOAT, false, MeshLibrary.STRIDE_BYTES, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNormalHandle)
        GLES20.glVertexAttribPointer(aNormalHandle, 3, GLES20.GL_FLOAT, false, MeshLibrary.STRIDE_BYTES, buf)

        buf.position(6)
        GLES20.glEnableVertexAttribArray(aTexCoordHandle)
        GLES20.glVertexAttribPointer(aTexCoordHandle, 2, GLES20.GL_FLOAT, false, MeshLibrary.STRIDE_BYTES, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }
}

object Model3dDrawer {

    fun drawOfficeRoom3D(
        shader: GlShaderProgram,
        level: OfficeLevel,
        wallAccentIndex: Int,
        includeSidewalk: Boolean = true
    ) {
        val hw = level.halfWidth
        val hd = level.halfDepth
        val w = hw * 2f
        val d = hd * 2f

        // Thick 3D floating diorama pedestal slab underneath
        shader.drawMesh(MeshLibrary.unitCube, 0f, -0.22f, 0f, w + 0.34f, 0.44f, d + 0.34f, 0f, 0.22f, 0.26f, 0.34f, tex = TexId.BRUSHED_METAL)
        // Main textured indoor floor tile grid
        shader.drawMesh(MeshLibrary.unitCube, 0f, -0.02f, 0f, w, 0.06f, d, 0f, 0.84f, 0.85f, 0.84f, tex = TexId.FLOOR_TILE, tileU = w * 0.55f, tileV = d * 0.55f)

        if (includeSidewalk) {
            shader.drawMesh(MeshLibrary.unitCube, -hw - 0.95f, -0.14f, 0.2f, 1.75f, 0.28f, 3.8f, 0f, 0.72f, 0.72f, 0.70f, tex = TexId.FLOOR_TILE, tileU = 1.5f, tileV = 3f)
            shader.drawMesh(MeshLibrary.unitCube, -hw - 1.35f, 0.01f, 0.2f, 0.28f, 0.02f, 3.6f, 0f, 0.94f, 0.80f, 0.22f)
            shader.drawMesh(MeshLibrary.unitCube, -hw + 0.55f, 0.015f, 0.2f, 0.75f, 0.02f, 1.05f, 0f, 0.62f, 0.26f, 0.24f, tex = TexId.FABRIC_WEAVE, tileU = 2f, tileV = 2f)
        }

        // Cozy dark cables along workshop floor
        shader.drawMesh(MeshLibrary.unitCube, 1.2f, 0.02f, -0.35f, 2.2f, 0.02f, 0.05f, 18f, 0.12f, 0.14f, 0.18f)
        shader.drawMesh(MeshLibrary.unitCube, 2.0f, 0.02f, 0.45f, 1.8f, 0.02f, 0.05f, -24f, 0.12f, 0.14f, 0.18f)

        val wallR = when (wallAccentIndex % 3) { 1 -> 0.88f; 2 -> 0.54f; else -> 0.72f }
        val wallG = when (wallAccentIndex % 3) { 1 -> 0.85f; 2 -> 0.66f; else -> 0.75f }
        val wallB = when (wallAccentIndex % 3) { 1 -> 0.78f; 2 -> 0.72f; else -> 0.79f }

        // Left Cutaway Wall (-X) with glass entry door & window
        shader.drawMesh(MeshLibrary.unitCube, -hw, 1.45f, 0f, 0.18f, 2.9f, d, 0f, wallR, wallG, wallB)
        shader.drawMesh(MeshLibrary.unitCube, -hw + 0.04f, 1.12f, 0.2f, 0.20f, 2.1f, 1.15f, 0f, 0.88f, 0.91f, 0.95f, tex = TexId.BRUSHED_METAL)
        shader.drawMesh(MeshLibrary.unitCube, -hw + 0.06f, 1.35f, 0.2f, 0.22f, 1.15f, 0.75f, 0f, 0.45f, 0.72f, 0.88f, 0.75f)
        shader.drawMesh(MeshLibrary.unitCube, -hw + 0.05f, 1.65f, -1.35f, 0.20f, 1.1f, 1.45f, 0f, 0.52f, 0.78f, 0.92f, 0.65f)
        shader.drawMesh(MeshLibrary.unitCube, -hw + 0.12f, 1.75f, -1.35f, 0.04f, 0.24f, 0.95f, 0f, 0.08f, 0.78f, 1.0f, 1f, 0.75f)

        // Back Wall (-Z): Left office + Right textured red-brick workshop
        val leftSpan = w * 0.58f
        val rightSpan = w - leftSpan
        shader.drawMesh(MeshLibrary.unitCube, -hw + leftSpan * 0.5f, 1.45f, -hd, leftSpan, 2.9f, 0.18f, 0f, wallR, wallG, wallB)
        shader.drawMesh(MeshLibrary.unitCube, hw - rightSpan * 0.5f, 1.45f, -hd, rightSpan, 2.9f, 0.18f, 0f, 0.92f, 0.92f, 0.92f, tex = TexId.BRICK_WALL, tileU = 2.5f, tileV = 2.0f)

        // AC wall unit + Dark Chalkboard/Schedule board
        shader.drawMesh(MeshLibrary.unitCube, -hw + 1.4f, 2.52f, -hd + 0.18f, 1.15f, 0.28f, 0.22f, 0f, 0.94f, 0.95f, 0.96f, tex = TexId.BRUSHED_METAL)
        shader.drawMesh(MeshLibrary.unitCube, -0.8f, 1.85f, -hd + 0.11f, 1.85f, 0.95f, 0.05f, 0f, 0.14f, 0.22f, 0.20f)
        // Workshop Pegboard + hanging tools
        shader.drawMesh(MeshLibrary.unitCube, hw - 1.5f, 1.78f, -hd + 0.12f, 1.85f, 0.88f, 0.05f, 0f, 0.90f, 0.90f, 0.88f)
        shader.drawMesh(MeshLibrary.unitCube, hw - 1.8f, 1.82f, -hd + 0.16f, 0.35f, 0.35f, 0.04f, 0f, 0.82f, 0.22f, 0.20f)
        shader.drawMesh(MeshLibrary.unitCube, hw - 1.2f, 1.80f, -hd + 0.16f, 0.45f, 0.28f, 0.04f, 0f, 0.18f, 0.52f, 0.85f)

        if (level.level >= 4) {
            shader.drawMesh(MeshLibrary.unitCube, hw - 2.6f, 1.35f, -hd + 2.2f, 0.08f, 2.7f, 3.6f, 0f, 0.32f, 0.78f, 0.96f, 0.35f, 0.15f)
        }
    }

    /**
     * Unified textured furniture drawing routine used identically in the 2.5D office AND the 3D Upgrade Preview!
     */
    fun drawFurniture3D(
        shader: GlShaderProgram,
        type: FurnitureType,
        x: Float,
        z: Float,
        rot: Float,
        animTime: Float,
        selected: Boolean = false,
        pcTier: Int = 1,
        drawShadow: Boolean = true
    ) {
        if (drawShadow) {
            if (selected) {
                val pulse = 0.5f + 0.4f * sin(animTime * 5f)
                shader.drawMesh(MeshLibrary.unitCylinder, x, 0.025f, z, type.width * 1.22f, 0.02f, type.depth * 1.22f, 0f, 0.96f, 0.76f, 0.14f, 0.85f, pulse)
            } else {
                shader.drawMesh(MeshLibrary.unitCylinder, x, 0.018f, z, type.width * 0.95f, 0.02f, type.depth * 0.95f, rot, 0.08f, 0.10f, 0.14f, 0.32f)
            }
        }

        when (type) {
            FurnitureType.PC_DESK, FurnitureType.TECH_DESK, FurnitureType.MANAGER_DESK -> {
                val isManager = type == FurnitureType.MANAGER_DESK
                val tier = if (type == FurnitureType.PC_DESK) pcTier.coerceIn(1, 3) else 1
                val woodR = if (isManager) 0.58f else 0.82f
                val woodG = if (isManager) 0.40f else 0.68f
                val woodB = if (isManager) 0.28f else 0.50f
                // Desk Top & Steel Legs
                shader.drawMesh(MeshLibrary.unitCube, x, 0.74f, z, type.width, 0.08f, type.depth, rot, woodR, woodG, woodB, tex = TexId.WOOD_WARM, tileU = 2f, tileV = 1f)
                shader.drawMesh(MeshLibrary.unitCube, x - type.width * 0.42f, 0.36f, z, 0.08f, 0.72f, type.depth * 0.85f, rot, 0.24f, 0.28f, 0.34f, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitCube, x + type.width * 0.42f, 0.36f, z, 0.08f, 0.72f, type.depth * 0.85f, rot, 0.24f, 0.28f, 0.34f, tex = TexId.BRUSHED_METAL)

                // Monitor Tier 1 = Single, Tier 2 = Dual Monitor, Tier 3 = Ultrawide + RGB Rig
                if (tier == 1) {
                    shader.drawMesh(MeshLibrary.unitCylinder, x, 0.82f, z - 0.14f, 0.18f, 0.08f, 0.16f, rot, 0.2f, 0.22f, 0.28f)
                    shader.drawMesh(MeshLibrary.unitCube, x, 1.04f, z - 0.14f, 0.62f, 0.40f, 0.05f, rot, 0.12f, 0.15f, 0.20f)
                    shader.drawMesh(MeshLibrary.unitCube, x, 1.04f, z - 0.105f, 0.56f, 0.32f, 0.02f, rot, 0.92f, 0.96f, 1.0f, 1f, 0.48f, tex = TexId.SCREEN_GLOW)
                } else if (tier == 2) {
                    shader.drawMesh(MeshLibrary.unitCube, x - 0.24f, 1.05f, z - 0.14f, 0.52f, 0.36f, 0.05f, rot + 8f, 0.12f, 0.15f, 0.20f)
                    shader.drawMesh(MeshLibrary.unitCube, x - 0.24f, 1.05f, z - 0.105f, 0.46f, 0.30f, 0.02f, rot + 8f, 0.90f, 0.96f, 1.0f, 1f, 0.52f, tex = TexId.SCREEN_GLOW)
                    shader.drawMesh(MeshLibrary.unitCube, x + 0.24f, 1.05f, z - 0.14f, 0.52f, 0.36f, 0.05f, rot - 8f, 0.12f, 0.15f, 0.20f)
                    shader.drawMesh(MeshLibrary.unitCube, x + 0.24f, 1.05f, z - 0.105f, 0.46f, 0.30f, 0.02f, rot - 8f, 0.90f, 0.96f, 1.0f, 1f, 0.52f, tex = TexId.SCREEN_GLOW)
                } else {
                    shader.drawMesh(MeshLibrary.unitCube, x, 1.07f, z - 0.14f, 1.05f, 0.42f, 0.06f, rot, 0.10f, 0.14f, 0.20f)
                    shader.drawMesh(MeshLibrary.unitCube, x, 1.07f, z - 0.10f, 0.96f, 0.34f, 0.02f, rot, 0.94f, 0.98f, 1.0f, 1f, 0.62f, tex = TexId.SCREEN_GLOW)
                }
                // Keyboard + Mouse + CPU Tower
                shader.drawMesh(MeshLibrary.unitCube, x - 0.06f, 0.80f, z + 0.12f, 0.42f, 0.03f, 0.15f, rot, 0.18f, 0.20f, 0.24f)
                shader.drawMesh(MeshLibrary.unitCapsule, x + 0.25f, 0.80f, z + 0.12f, 0.08f, 0.04f, 0.12f, rot, 0.22f, 0.24f, 0.30f)
                shader.drawMesh(MeshLibrary.unitCube, x + 0.52f, 0.96f, z - 0.06f, 0.22f, 0.40f, 0.38f, rot, 0.16f, 0.19f, 0.26f, tex = TexId.SERVER_RACK)
                if (tier >= 2) {
                    val rgb = 0.4f + 0.5f * abs(sin(animTime * 2.5f))
                    shader.drawMesh(MeshLibrary.unitCube, x + 0.52f, 0.96f, z + 0.14f, 0.04f, 0.32f, 0.02f, rot, 0.12f, 0.86f, 1.0f, 1f, rgb)
                }
                // Ergonomic Chair
                shader.drawMesh(MeshLibrary.unitRoundedBox, x, 0.46f, z + 0.52f, 0.48f, 0.10f, 0.46f, rot, 0.18f, 0.26f, 0.40f, tex = TexId.FABRIC_WEAVE)
                shader.drawMesh(MeshLibrary.unitRoundedBox, x, 0.82f, z + 0.72f, 0.44f, 0.58f, 0.10f, rot, 0.16f, 0.44f, 0.80f, tex = TexId.FABRIC_WEAVE)
            }
            FurnitureType.REPAIR_BENCH -> {
                // Warm Wooden Bench + ESD Mat Grid + Bench Tools + ONT Router under repair
                shader.drawMesh(MeshLibrary.unitCube, x, 0.76f, z, type.width, 0.09f, type.depth, rot, 0.84f, 0.68f, 0.48f, tex = TexId.WOOD_WARM, tileU = 2f, tileV = 1f)
                shader.drawMesh(MeshLibrary.unitCube, x - type.width * 0.42f, 0.38f, z, 0.10f, 0.76f, type.depth * 0.85f, rot, 0.68f, 0.50f, 0.32f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitCube, x + type.width * 0.42f, 0.38f, z, 0.10f, 0.76f, type.depth * 0.85f, rot, 0.68f, 0.50f, 0.32f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitCube, x, 0.815f, z, type.width * 0.58f, 0.02f, type.depth * 0.64f, rot, 0.90f, 0.96f, 0.90f, tex = TexId.ESD_MAT, tileU = 2f, tileV = 2f)
                // Router + Antenna + Soldering Box + Screwdriver
                shader.drawMesh(MeshLibrary.unitCube, x, 0.87f, z, 0.36f, 0.08f, 0.24f, rot, 0.14f, 0.18f, 0.26f)
                shader.drawMesh(MeshLibrary.unitCylinder, x - 0.12f, 0.98f, z - 0.08f, 0.03f, 0.18f, 0.03f, rot, 0.1f, 0.12f, 0.16f)
                shader.drawMesh(MeshLibrary.unitCylinder, x + 0.12f, 0.98f, z - 0.08f, 0.03f, 0.18f, 0.03f, rot, 0.1f, 0.12f, 0.16f)
                shader.drawMesh(MeshLibrary.unitCube, x + 0.50f, 0.86f, z, 0.26f, 0.08f, 0.32f, rot, 0.16f, 0.48f, 0.88f)
                shader.drawMesh(MeshLibrary.unitCylinder, x - 0.52f, 0.84f, z + 0.12f, 0.04f, 0.24f, 0.04f, rot, 0.90f, 0.24f, 0.20f, rotX = 90f)
                shader.drawMesh(MeshLibrary.unitCylinder, x, 0.46f, z + 0.62f, 0.38f, 0.08f, 0.38f, 0f, 0.24f, 0.26f, 0.32f)
                shader.drawMesh(MeshLibrary.unitCylinder, x, 0.23f, z + 0.62f, 0.08f, 0.44f, 0.08f, 0f, 0.18f, 0.20f, 0.24f, tex = TexId.BRUSHED_METAL)
            }
            FurnitureType.SUPPLY_RACK -> {
                // Brushed Metal Open Frame Rack + Shelved Routers, Fiber Coils & Boxes
                shader.drawMesh(MeshLibrary.unitCube, x - 0.60f, 0.90f, z - 0.22f, 0.06f, 1.8f, 0.06f, rot, 0.72f, 0.75f, 0.80f, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitCube, x + 0.60f, 0.90f, z - 0.22f, 0.06f, 1.8f, 0.06f, rot, 0.72f, 0.75f, 0.80f, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitCube, x - 0.60f, 0.90f, z + 0.22f, 0.06f, 1.8f, 0.06f, rot, 0.72f, 0.75f, 0.80f, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitCube, x + 0.60f, 0.90f, z + 0.22f, 0.06f, 1.8f, 0.06f, rot, 0.72f, 0.75f, 0.80f, tex = TexId.BRUSHED_METAL)
                for (sy in listOf(0.32f, 0.82f, 1.32f, 1.76f)) {
                    shader.drawMesh(MeshLibrary.unitCube, x, sy, z, 1.24f, 0.05f, 0.50f, rot, 0.64f, 0.68f, 0.74f, tex = TexId.BRUSHED_METAL)
                }
                shader.drawMesh(MeshLibrary.unitCube, x - 0.30f, 1.48f, z, 0.36f, 0.24f, 0.34f, rot, 0.12f, 0.60f, 0.92f)
                shader.drawMesh(MeshLibrary.unitCylinder, x + 0.28f, 1.44f, z, 0.34f, 0.14f, 0.34f, rot, 0.94f, 0.76f, 0.16f)
                shader.drawMesh(MeshLibrary.unitCube, x - 0.24f, 0.98f, z, 0.42f, 0.26f, 0.34f, rot, 0.80f, 0.64f, 0.42f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitCube, x + 0.28f, 0.97f, z, 0.36f, 0.24f, 0.34f, rot, 0.16f, 0.74f, 0.48f)
                shader.drawMesh(MeshLibrary.unitCube, x, 0.48f, z, 0.58f, 0.28f, 0.36f, rot, 0.76f, 0.60f, 0.38f, tex = TexId.WOOD_WARM)
            }
            FurnitureType.CASHIER_COUNTER -> {
                shader.drawMesh(MeshLibrary.unitCube, x, 0.44f, z, type.width, 0.86f, type.depth, rot, 0.62f, 0.42f, 0.26f, tex = TexId.WOOD_WARM, tileU = 2f, tileV = 1f)
                shader.drawMesh(MeshLibrary.unitCube, x, 0.94f, z, type.width * 0.96f, 0.26f, type.depth * 0.92f, rot, 0.68f, 0.84f, 0.92f, 0.65f)
                shader.drawMesh(MeshLibrary.unitCube, x, 1.10f, z, type.width + 0.04f, 0.06f, type.depth + 0.04f, rot, 0.72f, 0.50f, 0.34f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitCube, x, 1.24f, z + 0.35f, 0.30f, 0.26f, 0.22f, rot, 0.88f, 0.90f, 0.88f, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitCube, x, 1.28f, z - 0.38f, 0.20f, 0.28f, 0.28f, rot, 0.84f, 0.88f, 0.82f)
                shader.drawMesh(MeshLibrary.unitCube, x, 1.32f, z - 0.36f, 0.04f, 0.18f, 0.20f, rot, 0.85f, 0.96f, 0.94f, 1f, 0.55f, tex = TexId.SCREEN_GLOW)
            }
            FurnitureType.WAITING_CHAIRS -> {
                for (i in -1..1) {
                    val offset = i * 0.56f
                    val ox = x + cos(Math.toRadians(rot.toDouble())).toFloat() * offset
                    val oz = z - sin(Math.toRadians(rot.toDouble())).toFloat() * offset
                    shader.drawMesh(MeshLibrary.unitRoundedBox, ox, 0.42f, oz, 0.44f, 0.07f, 0.44f, rot, 0.56f, 0.42f, 0.30f, tex = TexId.FABRIC_WEAVE)
                    shader.drawMesh(MeshLibrary.unitRoundedBox, ox, 0.68f, oz, 0.44f, 0.46f, 0.08f, rot, 0.56f, 0.42f, 0.30f, tex = TexId.FABRIC_WEAVE)
                    shader.drawMesh(MeshLibrary.unitCylinder, ox, 0.21f, oz, 0.34f, 0.42f, 0.34f, rot, 0.20f, 0.22f, 0.28f, tex = TexId.BRUSHED_METAL)
                }
            }
            FurnitureType.LED_WORK_LAMP -> {
                shader.drawMesh(MeshLibrary.unitCylinder, x, 0.06f, z, 0.26f, 0.08f, 0.26f, 0f, 0.86f, 0.88f, 0.90f, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitCylinder, x, 0.52f, z, 0.06f, 0.88f, 0.06f, rot, 0.78f, 0.80f, 0.84f, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitCube, x, 0.96f, z + 0.12f, 0.34f, 0.07f, 0.18f, rot, 0.96f, 0.98f, 1.0f, 1f, 0.85f)
            }
            FurnitureType.WALL_PLANT -> {
                shader.drawMesh(MeshLibrary.unitCylinder, x, 0.24f, z, 0.42f, 0.48f, 0.42f, 0f, 0.78f, 0.52f, 0.32f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitSphere, x, 0.68f, z, 0.54f, 0.56f, 0.54f, 0f, 0.18f, 0.64f, 0.30f, tex = TexId.FABRIC_WEAVE)
                shader.drawMesh(MeshLibrary.unitSphere, x + 0.12f, 0.88f, z - 0.08f, 0.38f, 0.42f, 0.38f, 0f, 0.24f, 0.76f, 0.36f, tex = TexId.FABRIC_WEAVE)
            }
            FurnitureType.PROMO_BOARD -> {
                shader.drawMesh(MeshLibrary.unitCube, x, 1.55f, z, 1.25f, 0.85f, 0.08f, rot, 0.82f, 0.68f, 0.48f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitCube, x - 0.25f, 1.62f, z + 0.05f, 0.32f, 0.36f, 0.02f, rot, 0.96f, 0.92f, 0.78f)
                shader.drawMesh(MeshLibrary.unitCube, x + 0.25f, 1.50f, z + 0.05f, 0.36f, 0.32f, 0.02f, rot, 0.96f, 0.82f, 0.26f)
            }
            FurnitureType.STANDING_FAN -> {
                shader.drawMesh(MeshLibrary.unitCylinder, x, 0.05f, z, 0.42f, 0.08f, 0.42f, 0f, 0.84f, 0.86f, 0.90f, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitCylinder, x, 0.65f, z, 0.08f, 1.15f, 0.08f, 0f, 0.80f, 0.84f, 0.88f, tex = TexId.BRUSHED_METAL)
                val fanSpin = (animTime * 280f) % 360f
                shader.drawMesh(MeshLibrary.unitCylinder, x, 1.32f, z + 0.04f, 0.48f, 0.48f, 0.14f, rot + fanSpin, 0.42f, 0.76f, 0.94f)
            }
            FurnitureType.CUSTOMER_SOFA -> {
                shader.drawMesh(MeshLibrary.unitCapsule, x, 0.26f, z, type.width, 0.36f, 0.75f, rot, 0.22f, 0.50f, 0.76f, tex = TexId.FABRIC_WEAVE)
                shader.drawMesh(MeshLibrary.unitRoundedBox, x, 0.60f, z - 0.28f, type.width, 0.48f, 0.18f, rot, 0.18f, 0.42f, 0.68f, tex = TexId.FABRIC_WEAVE)
            }
            FurnitureType.SERVER_RACK -> {
                shader.drawMesh(MeshLibrary.unitCube, x, 1.05f, z, 0.84f, 2.1f, 0.84f, rot, 0.84f, 0.88f, 0.92f, tex = TexId.SERVER_RACK, tileU = 1f, tileV = 2f)
                val pulse = 0.45f + 0.4f * sin(animTime * 5f + x)
                shader.drawMesh(MeshLibrary.unitCube, x, 1.55f, z + 0.43f, 0.62f, 0.06f, 0.02f, rot, 0.0f, 0.95f, 0.75f, 1f, pulse)
                shader.drawMesh(MeshLibrary.unitCube, x, 1.15f, z + 0.43f, 0.62f, 0.06f, 0.02f, rot, 0.0f, 0.75f, 1.0f, 1f, 0.55f)
                shader.drawMesh(MeshLibrary.unitCube, x, 0.75f, z + 0.43f, 0.62f, 0.06f, 0.02f, rot, 0.1f, 0.9f, 0.4f, 1f, 0.45f)
            }
            FurnitureType.MEETING_TABLE -> {
                shader.drawMesh(MeshLibrary.unitCube, x, 0.74f, z, type.width, 0.08f, type.depth, rot, 0.74f, 0.56f, 0.40f, tex = TexId.WOOD_WARM, tileU = 2.5f, tileV = 1.5f)
                shader.drawMesh(MeshLibrary.unitCylinder, x - 0.6f, 0.37f, z, 0.16f, 0.74f, 0.16f, 0f, 0.2f, 0.22f, 0.28f, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitCylinder, x + 0.6f, 0.37f, z, 0.16f, 0.74f, 0.16f, 0f, 0.2f, 0.22f, 0.28f, tex = TexId.BRUSHED_METAL)
            }
            FurnitureType.CCTV_CAMERA -> {
                shader.drawMesh(MeshLibrary.unitCylinder, x, 2.35f, z, 0.18f, 0.22f, 0.18f, rot, 0.85f, 0.88f, 0.92f, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitSphere, x, 2.30f, z + 0.12f, 0.09f, 0.09f, 0.1f, rot, 0.95f, 0.15f, 0.15f, 1f, 0.7f)
            }
            FurnitureType.WALL_LOGO -> {
                shader.drawMesh(MeshLibrary.unitCube, x, 2.18f, z, 2.2f, 0.38f, 0.08f, rot, 0.05f, 0.78f, 1.0f, 1f, 0.75f)
                shader.drawMesh(MeshLibrary.unitCube, x, 1.92f, z, 1.6f, 0.12f, 0.06f, rot, 0.96f, 0.78f, 0.20f, 1f, 0.55f)
            }
        }
    }

    /**
     * Detailed 3D workbench hardware & tools rendered identically in the 3D Repair/Install scene and 3D Upgrade Preview!
     */
    fun drawHardwareDevice3D(
        shader: GlShaderProgram,
        deviceKind: String, // ROUTER, ONT, SWITCH, ACCESS_POINT, LAPTOP, CABLE_TESTER
        tx: Float = 0f,
        ty: Float = 0.22f,
        tz: Float = 0f,
        rotY: Float = 0f,
        coverOpen: Boolean = false,
        signalQuality: Float = 0.85f,
        faultLed: Boolean = false,
        animTime: Float = 0f,
        scale: Float = 1f
    ) {
        val blink = 0.45f + 0.55f * abs(sin(animTime * 4f))
        when (deviceKind) {
            "LAPTOP" -> {
                // Base chassis + keyboard + trackpad
                shader.drawMesh(MeshLibrary.unitCube, tx, ty, tz, 1.25f * scale, 0.06f * scale, 0.85f * scale, rotY, 0.84f, 0.88f, 0.92f, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.035f * scale, tz - 0.08f * scale, 1.05f * scale, 0.02f * scale, 0.42f * scale, rotY, 0.14f, 0.16f, 0.20f)
                shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.035f * scale, tz + 0.24f * scale, 0.36f * scale, 0.015f * scale, 0.22f * scale, rotY, 0.62f, 0.66f, 0.72f)
                // Tilted screen lid + glowing Nayrex OS terminal
                shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.38f * scale, tz - 0.42f * scale, 1.24f * scale, 0.74f * scale, 0.04f * scale, rotY, 0.80f, 0.84f, 0.90f, rotX = -16f, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.38f * scale, tz - 0.39f * scale, 1.14f * scale, 0.64f * scale, 0.02f * scale, rotY, 0.92f, 0.98f, 1.0f, 1f, 0.65f, rotX = -16f, tex = TexId.SCREEN_GLOW)
            }
            "SWITCH" -> {
                // Enterprise 8-Port Gigabit Fiber Switch
                shader.drawMesh(MeshLibrary.unitCube, tx, ty, tz, 1.55f * scale, 0.22f * scale, 0.82f * scale, rotY, 0.20f, 0.24f, 0.30f, tex = TexId.BRUSHED_METAL)
                for (p in 0 until 8) {
                    val px = tx + (-0.58f + p * 0.16f) * scale
                    val active = (p % 2 == 0) || !faultLed
                    shader.drawMesh(MeshLibrary.unitCube, px, ty - 0.02f * scale, tz + 0.415f * scale, 0.10f * scale, 0.09f * scale, 0.03f * scale, rotY, 0.12f, 0.56f, 0.95f)
                    shader.drawMesh(MeshLibrary.unitCube, px, ty + 0.05f * scale, tz + 0.415f * scale, 0.04f * scale, 0.03f * scale, 0.02f * scale, rotY, if (active) 0.12f else 0.95f, if (active) 0.95f else 0.22f, 0.25f, 1f, blink)
                }
            }
            "ONT" -> {
                // Sleek White Fiber ONT Modem
                shader.drawMesh(MeshLibrary.unitRoundedBox, tx, ty, tz, 1.15f * scale, 0.22f * scale, 0.78f * scale, rotY, 0.94f, 0.96f, 0.98f, tex = TexId.FABRIC_WEAVE)
                shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.11f * scale, tz, 0.88f * scale, 0.02f * scale, 0.08f * scale, rotY, 0.10f, 0.74f, 0.98f, 1f, 0.45f)
                // Green SC/APC Fiber Port + Blue WAN
                shader.drawMesh(MeshLibrary.unitCube, tx - 0.28f * scale, ty - 0.03f * scale, tz + 0.38f * scale, 0.14f * scale, 0.10f * scale, 0.04f * scale, rotY, 0.12f, 0.86f, 0.38f)
                shader.drawMesh(MeshLibrary.unitCube, tx, ty - 0.03f * scale, tz + 0.38f * scale, 0.16f * scale, 0.10f * scale, 0.04f * scale, rotY, 0.15f, 0.55f, 0.95f)
                val losGlow = if (faultLed) blink else 0.05f
                shader.drawMesh(MeshLibrary.unitSphere, tx + 0.24f * scale, ty + 0.07f * scale, tz + 0.38f * scale, 0.06f * scale, 0.06f * scale, 0.04f * scale, rotY, 0.96f, 0.18f, 0.18f, 1f, losGlow)
                shader.drawMesh(MeshLibrary.unitSphere, tx - 0.24f * scale, ty + 0.07f * scale, tz + 0.38f * scale, 0.06f * scale, 0.06f * scale, 0.04f * scale, rotY, 0.12f, 0.95f, 0.48f, 1f, 0.8f)
            }
            "CABLE_TESTER" -> {
                // Digital Handheld Optical Power Meter & Cable Tester
                shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.05f * scale, tz, 0.68f * scale, 0.16f * scale, 1.05f * scale, rotY, 0.92f, 0.62f, 0.14f)
                shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.14f * scale, tz - 0.18f * scale, 0.50f * scale, 0.02f * scale, 0.38f * scale, rotY, 0.82f, 0.96f, 1.0f, 1f, 0.58f, tex = TexId.SCREEN_GLOW)
                for (b in 0 until 4) {
                    shader.drawMesh(MeshLibrary.unitCylinder, tx + (-0.18f + b * 0.12f) * scale, ty + 0.14f * scale, tz + 0.24f * scale, 0.08f * scale, 0.04f * scale, 0.08f * scale, rotY, 0.14f, 0.18f, 0.24f)
                }
            }
            else -> {
                // Multi-Part Flagship ISP Dual-Band WiFi 6 Router (with openable PCB interior!)
                shader.drawMesh(MeshLibrary.unitCube, tx, ty, tz, 1.40f * scale, 0.26f * scale, 0.94f * scale, rotY, 0.13f, 0.16f, 0.22f, tex = TexId.BRUSHED_METAL)
                if (coverOpen) {
                    // Internal Textured PCB + Copper Heatsink + Capacitors + Raised Lid!
                    shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.14f * scale, tz, 1.24f * scale, 0.04f * scale, 0.80f * scale, rotY, 0.90f, 0.96f, 0.90f, tex = TexId.PCB_BOARD)
                    shader.drawMesh(MeshLibrary.unitCube, tx - 0.22f * scale, ty + 0.20f * scale, tz, 0.36f * scale, 0.09f * scale, 0.36f * scale, rotY, 0.86f, 0.66f, 0.22f, tex = TexId.BRUSHED_METAL)
                    shader.drawMesh(MeshLibrary.unitCylinder, tx + 0.30f * scale, ty + 0.20f * scale, tz + 0.14f * scale, 0.14f * scale, 0.12f * scale, 0.14f * scale, rotY, 0.24f, 0.28f, 0.36f)
                    shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.42f * scale, tz - 0.36f * scale, 1.36f * scale, 0.04f * scale, 0.88f * scale, rotY, 0.18f, 0.24f, 0.34f, rotX = -32f)
                } else {
                    shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.15f * scale, tz, 1.36f * scale, 0.05f * scale, 0.90f * scale, rotY, 0.18f, 0.24f, 0.34f)
                    shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.18f * scale, tz + 0.10f * scale, 0.90f * scale, 0.02f * scale, 0.06f * scale, rotY, 0.06f, 0.78f, 1.0f, 1f, 0.45f)
                }

                // 4 Articulated Dual-Band Antennas
                val antTilt = (1f - signalQuality) * 42f
                val antPositions = listOf(-0.56f, -0.20f, 0.20f, 0.56f)
                for ((idx, ax) in antPositions.withIndex()) {
                    val tilt = if (idx % 2 == 0) antTilt else -antTilt
                    shader.drawMesh(MeshLibrary.unitCapsule, tx + ax * scale, ty + 0.44f * scale, tz - 0.44f * scale, 0.075f * scale, 0.66f * scale, 0.075f * scale, rotY, 0.10f, 0.12f, 0.18f, rotX = tilt)
                }

                // Glowing Status LEDs (PWR, WAN, LOS, WiFi)
                shader.drawMesh(MeshLibrary.unitSphere, tx - 0.36f * scale, ty + 0.03f * scale, tz + 0.47f * scale, 0.08f * scale, 0.06f * scale, 0.04f * scale, rotY, 0.08f, 0.95f, 0.52f, 1f, 0.85f)
                shader.drawMesh(MeshLibrary.unitSphere, tx - 0.12f * scale, ty + 0.03f * scale, tz + 0.47f * scale, 0.08f * scale, 0.06f * scale, 0.04f * scale, rotY, 0.0f, 0.85f, 1.0f, 1f, blink)
                val losEmissive = if (faultLed) blink else 0.05f
                shader.drawMesh(MeshLibrary.unitSphere, tx + 0.12f * scale, ty + 0.03f * scale, tz + 0.47f * scale, 0.08f * scale, 0.06f * scale, 0.04f * scale, rotY, 0.95f, 0.18f, 0.18f, 1f, losEmissive)
                shader.drawMesh(MeshLibrary.unitSphere, tx + 0.36f * scale, ty + 0.03f * scale, tz + 0.47f * scale, 0.08f * scale, 0.06f * scale, 0.04f * scale, rotY, 0.1f, 0.9f * signalQuality, 0.95f, 1f, 0.7f)

                // Color-Coded SC-APC Fiber, WAN & LAN RJ45 Ports
                shader.drawMesh(MeshLibrary.unitCube, tx - 0.42f * scale, ty - 0.07f * scale, tz + 0.47f * scale, 0.14f * scale, 0.09f * scale, 0.04f * scale, rotY, 0.1f, 0.8f, 0.35f)
                shader.drawMesh(MeshLibrary.unitCube, tx - 0.18f * scale, ty - 0.07f * scale, tz + 0.47f * scale, 0.16f * scale, 0.09f * scale, 0.04f * scale, rotY, 0.15f, 0.55f, 0.95f)
                shader.drawMesh(MeshLibrary.unitCube, tx + 0.06f * scale, ty - 0.07f * scale, tz + 0.47f * scale, 0.16f * scale, 0.09f * scale, 0.04f * scale, rotY, 0.95f, 0.72f, 0.15f)
                shader.drawMesh(MeshLibrary.unitCube, tx + 0.30f * scale, ty - 0.07f * scale, tz + 0.47f * scale, 0.16f * scale, 0.09f * scale, 0.04f * scale, rotY, 0.95f, 0.72f, 0.15f)
            }
        }
    }

    fun drawVehicle3D(
        shader: GlShaderProgram,
        vehicle: VehicleType,
        x: Float,
        y: Float,
        z: Float,
        rotY: Float = 0f
    ) {
        when (vehicle) {
            VehicleType.MOTORBIKE -> {
                shader.drawMesh(MeshLibrary.unitCapsule, x, y + 0.42f, z, 0.42f, 0.38f, 1.35f, rotY, 0.10f, 0.42f, 0.86f)
                shader.drawMesh(MeshLibrary.unitCylinder, x - 0.48f, y + 0.22f, z, 0.44f, 0.12f, 0.44f, rotY, 0.12f, 0.14f, 0.16f, rotX = 90f)
                shader.drawMesh(MeshLibrary.unitCylinder, x + 0.48f, y + 0.22f, z, 0.44f, 0.12f, 0.44f, rotY, 0.12f, 0.14f, 0.16f, rotX = 90f)
                shader.drawMesh(MeshLibrary.unitCube, x - 0.38f, y + 0.74f, z, 0.38f, 0.32f, 0.42f, rotY, 0.96f, 0.78f, 0.18f, emissive = 0.25f)
            }
            else -> {
                // Nayrex Tech Service Van
                shader.drawMesh(MeshLibrary.unitCube, x, y + 0.52f, z, 1.95f, 0.96f, 1.05f, rotY, 0.10f, 0.36f, 0.76f, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitCube, x + 0.55f, y + 0.72f, z, 0.65f, 0.46f, 0.98f, rotY, 0.58f, 0.84f, 0.98f, 0.82f)
                shader.drawMesh(MeshLibrary.unitCube, x - 0.15f, y + 1.10f, z, 1.35f, 0.20f, 0.84f, rotY, 0.96f, 0.78f, 0.18f, 1f, 0.35f)
                shader.drawMesh(MeshLibrary.unitCylinder, x - 0.58f, y + 0.20f, z + 0.52f, 0.38f, 0.14f, 0.38f, rotY, 0.12f, 0.14f, 0.16f, rotX = 90f)
                shader.drawMesh(MeshLibrary.unitCylinder, x + 0.58f, y + 0.20f, z + 0.52f, 0.38f, 0.14f, 0.38f, rotY, 0.12f, 0.14f, 0.16f, rotX = 90f)
            }
        }
    }
}
