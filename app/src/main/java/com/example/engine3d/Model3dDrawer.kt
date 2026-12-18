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
    var uRoughnessHandle = 0
    var uMetallicHandle = 0
    var uWetnessHandle = 0
    var uLightningHandle = 0
    var uEyePosHandle = 0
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
        uniform float uRoughness;
        uniform float uMetallic;
        uniform float uWetness;
        uniform float uLightning;
        uniform vec3 uEyePos;
        varying vec3 vNormal;
        varying vec3 vWorldPos;
        varying vec2 vTexCoord;
        void main() {
            vec3 N = normalize(vNormal);
            vec3 L = normalize(uLightDir);
            vec3 V = normalize(uEyePos - vWorldPos);
            vec2 uv = vTexCoord * uTexTile;
            vec3 texRgb = texture2D(uTexSampler, uv).rgb;
            vec3 baseColor = mix(uColor.rgb, uColor.rgb * texRgb, uUseTex);

            // Micro-bump perturbation derived from texel gradient for crisp PBR-like surface relief
            if (uUseTex > 0.5) {
                float texLumC = dot(texRgb, vec3(0.299, 0.587, 0.114));
                float texLumX = dot(texture2D(uTexSampler, uv + vec2(0.003, 0.0)).rgb, vec3(0.299, 0.587, 0.114));
                float texLumY = dot(texture2D(uTexSampler, uv + vec2(0.0, 0.003)).rgb, vec3(0.299, 0.587, 0.114));
                vec3 bump = vec3((texLumC - texLumX) * 2.2, 0.0, (texLumC - texLumY) * 2.2);
                N = normalize(N + bump * (0.28 + 0.35 * (1.0 - uRoughness)));
            }

            float diff = max(dot(N, L), 0.0);
            float hemi = 0.5 + 0.5 * N.y;

            float effRough = clamp(uRoughness - uWetness * 0.38, 0.08, 0.96);
            float shininess = mix(96.0, 8.0, effRough);
            vec3 H = normalize(L + V);
            float specTerm = pow(max(dot(N, H), 0.0), shininess) * mix(0.65, 0.08, effRough);
            vec3 specColor = mix(vec3(1.0), baseColor, uMetallic) * specTerm * (1.0 + uWetness * 0.8);

            float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.2) * (0.14 + 0.22 * uWetness + 0.15 * uMetallic);

            float wallAo = 1.0;
            if (vWorldPos.y < 0.40 && (vWorldPos.z < -2.1 || vWorldPos.x < -2.7)) {
                wallAo = 0.86;
            }
            vec3 darkAlbedo = baseColor * (1.0 - uWetness * 0.16);
            vec3 diffuseContrib = darkAlbedo * (uAmbient + vec3(0.78) * diff + vec3(0.16) * hemi) * wallAo;
            vec3 lit = diffuseContrib + specColor + darkAlbedo * uEmissive + vec3(fresnel * 0.72);
            lit += vec3(0.75, 0.85, 1.0) * (uLightning * 0.48 * (0.4 + 0.6 * diff));
            gl_FragColor = vec4(clamp(lit, 0.0, 1.0), uColor.a);
        }
    """.trimIndent()

    fun init(hiResScale: Int = 2) {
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
        uRoughnessHandle = GLES20.glGetUniformLocation(program, "uRoughness")
        uMetallicHandle = GLES20.glGetUniformLocation(program, "uMetallic")
        uWetnessHandle = GLES20.glGetUniformLocation(program, "uWetness")
        uLightningHandle = GLES20.glGetUniformLocation(program, "uLightning")
        uEyePosHandle = GLES20.glGetUniformLocation(program, "uEyePos")
        aPosHandle = GLES20.glGetAttribLocation(program, "aPos")
        aNormalHandle = GLES20.glGetAttribLocation(program, "aNormal")
        aTexCoordHandle = GLES20.glGetAttribLocation(program, "aTexCoord")

        MeshLibrary.unitCube
        MeshLibrary.unitBeveledBox
        MeshLibrary.unitCylinder
        MeshLibrary.unitCone
        MeshLibrary.unitTorus
        MeshLibrary.unitPrism
        MeshLibrary.unitPlane
        MeshLibrary.unitSphere
        MeshLibrary.unitCapsule
        MeshLibrary.unitRoundedBox
        MeshLibrary.meshScrewPhillips
        MeshLibrary.meshScrewFlat
        MeshLibrary.meshScrewThread
        MeshLibrary.meshCapacitorRadial
        MeshLibrary.meshResistorAxial
        MeshLibrary.meshIcPackage
        MeshLibrary.meshConnectorJst
        MeshLibrary.meshRouterSculptedShell
        MeshLibrary.meshMultimeterBody
        MeshLibrary.meshScrewdriverGrip
        MeshLibrary.meshHumanHead
        MeshLibrary.meshHumanTorso
        MeshLibrary.meshLimbTapered
        MeshLibrary.meshShoeSculpted
        MeshLibrary.meshPalmAnatomical
        MeshLibrary.meshFingerPhalanx
        Asset3dManager.prewarmAll()
        textures.initAll(hiResScale)
    }

    fun setEnvironmentState(eyeX: Float, eyeY: Float, eyeZ: Float, wetness: Float, lightning: Float) {
        if (program == 0) return
        GLES20.glUniform3f(uEyePosHandle, eyeX, eyeY, eyeZ)
        GLES20.glUniform1f(uWetnessHandle, wetness.coerceIn(0f, 1f))
        GLES20.glUniform1f(uLightningHandle, lightning.coerceIn(0f, 1f))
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
        tileV: Float = 1f,
        roughness: Float = 0.58f,
        metallic: Float = 0.0f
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
        GLES20.glUniform1f(uRoughnessHandle, roughness.coerceIn(0.05f, 1f))
        GLES20.glUniform1f(uMetallicHandle, metallic.coerceIn(0f, 1f))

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
        includeSidewalk: Boolean = true,
        doorOpenAngle: Float = 0f,
        animTime: Float = 0f,
        weather: WeatherType = WeatherType.SUNNY
    ) {
        val hw = level.halfWidth
        val hd = level.halfDepth
        val w = hw * 2f
        val d = hd * 2f

        // 1. Floating Diorama Pedestal Base + Textured Workshop Floor
        shader.drawMesh(MeshLibrary.unitBeveledBox, 0f, -0.22f, 0f, w + 0.36f, 0.44f, d + 0.36f, 0f, 0.18f, 0.22f, 0.30f, tex = TexId.BRUSHED_METAL, roughness = 0.42f, metallic = 0.65f)
        shader.drawMesh(MeshLibrary.unitCube, 0f, -0.02f, 0f, w, 0.06f, d, 0f, 0.85f, 0.86f, 0.85f, tex = TexId.FLOOR_TILE, tileU = w * 0.65f, tileV = d * 0.65f, roughness = 0.50f)

        // 2. Sidewalk outside Entrance + Rain Puddles + Doormat
        if (includeSidewalk) {
            shader.drawMesh(MeshLibrary.unitBeveledBox, -hw - 0.95f, -0.14f, 0.2f, 1.75f, 0.28f, 4.0f, 0f, 0.68f, 0.70f, 0.72f, tex = TexId.FLOOR_TILE, tileU = 1.5f, tileV = 3f, roughness = 0.68f)
            shader.drawMesh(MeshLibrary.unitCube, -hw - 1.38f, 0.01f, 0.2f, 0.24f, 0.02f, 3.8f, 0f, 0.92f, 0.78f, 0.20f, roughness = 0.75f)
            // Exterior Nayrex WiFi Totem / Pole + Cardboard delivery stack outside door
            shader.drawMesh(MeshLibrary.unitCylinder, -hw - 1.40f, 0.88f, -1.25f, 0.10f, 1.75f, 0.10f, 0f, 0.84f, 0.88f, 0.92f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
            shader.drawMesh(MeshLibrary.unitBeveledBox, -hw - 1.40f, 1.72f, -1.25f, 0.12f, 0.44f, 0.62f, 0f, 0.08f, 0.68f, 0.96f, 1f, 0.35f, tex = TexId.DECALS_ISP)
            if (weather.rainIntensity > 0.3f) {
                // Wet specular puddle on sidewalk
                shader.drawMesh(MeshLibrary.unitCylinder, -hw - 0.85f, 0.015f, -0.45f, 0.85f, 0.012f, 0.65f, 0f, 0.42f, 0.56f, 0.72f, 0.72f, roughness = 0.06f, metallic = 0.35f)
            }
            shader.drawMesh(MeshLibrary.unitBeveledBox, -hw + 0.55f, 0.015f, 0.2f, 0.75f, 0.02f, 1.05f, 0f, 0.66f, 0.24f, 0.22f, tex = TexId.FABRIC_WEAVE, tileU = 2f, tileV = 2f, roughness = 0.88f)
        }

        // 3. Indonesian Local ISP Workshop Clutter: Tangled Rubber Floor Cables, Fiber Reels & Cardboard Router Boxes
        shader.drawMesh(MeshLibrary.unitCube, 1.25f, 0.02f, -0.35f, 2.3f, 0.024f, 0.055f, 18f, 0.14f, 0.16f, 0.20f, tex = TexId.RUBBER_CABLE, roughness = 0.85f)
        shader.drawMesh(MeshLibrary.unitCube, 2.05f, 0.02f, 0.48f, 1.85f, 0.024f, 0.055f, -26f, 0.14f, 0.48f, 0.92f, tex = TexId.RUBBER_CABLE, roughness = 0.82f)
        shader.drawMesh(MeshLibrary.unitCube, 0.45f, 0.02f, 1.05f, 1.9f, 0.022f, 0.05f, 34f, 0.92f, 0.76f, 0.18f, tex = TexId.RUBBER_CABLE, roughness = 0.84f)
        // Black & Yellow fiber coil spools near bench
        shader.drawMesh(MeshLibrary.unitTorus, hw - 0.75f, 0.06f, -hd + 2.45f, 0.46f, 0.18f, 0.46f, 0f, 0.14f, 0.16f, 0.20f, tex = TexId.RUBBER_CABLE, roughness = 0.82f)
        shader.drawMesh(MeshLibrary.unitTorus, hw - 0.75f, 0.14f, -hd + 2.45f, 0.42f, 0.16f, 0.42f, 18f, 0.92f, 0.76f, 0.16f, tex = TexId.RUBBER_CABLE, roughness = 0.80f)
        // Stacked Router/ONT Cardboard Boxes next to supply rack & trash bin
        shader.drawMesh(MeshLibrary.unitBeveledBox, hw - 0.55f, 0.22f, 1.45f, 0.56f, 0.42f, 0.46f, 8f, 0.96f, 0.96f, 0.96f, tex = TexId.CARDBOARD_BOX, roughness = 0.86f)
        shader.drawMesh(MeshLibrary.unitBeveledBox, hw - 0.52f, 0.58f, 1.48f, 0.44f, 0.30f, 0.38f, -14f, 0.98f, 0.98f, 0.98f, tex = TexId.CARDBOARD_BOX, roughness = 0.86f)
        // Green Workshop Trash Bin (Tong Sampah Kabel)
        shader.drawMesh(MeshLibrary.unitCylinder, hw - 1.25f, 0.28f, 1.60f, 0.36f, 0.54f, 0.36f, 0f, 0.14f, 0.62f, 0.32f, tex = TexId.PLASTIC_ROUGH, roughness = 0.72f)
        shader.drawMesh(MeshLibrary.unitBeveledBox, hw - 1.25f, 0.56f, 1.60f, 0.38f, 0.05f, 0.38f, 0f, 0.10f, 0.44f, 0.22f, tex = TexId.PLASTIC_ROUGH)

        val wallR = when (wallAccentIndex % 3) { 1 -> 0.88f; 2 -> 0.54f; else -> 0.74f }
        val wallG = when (wallAccentIndex % 3) { 1 -> 0.85f; 2 -> 0.66f; else -> 0.77f }
        val wallB = when (wallAccentIndex % 3) { 1 -> 0.78f; 2 -> 0.72f; else -> 0.81f }

        // 4. Left Cutaway Wall (-X) Split Around Hinged Glass Entry Door + Front Window
        // Back segment (z: -hd .. -0.38)
        val backLeftLen = (-0.38f - (-hd)).coerceAtLeast(0.4f)
        shader.drawMesh(MeshLibrary.unitCube, -hw, 1.45f, -hd + backLeftLen * 0.5f, 0.18f, 2.9f, backLeftLen, 0f, wallR, wallG, wallB, roughness = 0.74f)
        // Front segment (z: 0.78 .. hd)
        val frontLeftLen = (hd - 0.78f).coerceAtLeast(0.4f)
        shader.drawMesh(MeshLibrary.unitCube, -hw, 1.45f, 0.78f + frontLeftLen * 0.5f, 0.18f, 2.9f, frontLeftLen, 0f, wallR, wallG, wallB, roughness = 0.74f)
        // Door header above frame
        shader.drawMesh(MeshLibrary.unitCube, -hw, 2.52f, 0.20f, 0.18f, 0.76f, 1.16f, 0f, wallR, wallG, wallB, roughness = 0.74f)
        // Aluminum Door Jamb Frame
        shader.drawMesh(MeshLibrary.unitCube, -hw, 1.08f, -0.36f, 0.22f, 2.16f, 0.08f, 0f, 0.84f, 0.88f, 0.92f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
        shader.drawMesh(MeshLibrary.unitCube, -hw, 1.08f, 0.76f, 0.22f, 2.16f, 0.08f, 0f, 0.84f, 0.88f, 0.92f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)

        // Hinged Animated Glass Entry Door (pivots cleanly at z = -0.34f!)
        val hingeX = -hw + 0.02f
        val hingeZ = -0.34f
        val doorWidth = 1.06f
        val doorRad = Math.toRadians(doorOpenAngle.toDouble()).toFloat()
        val doorCenterX = hingeX + sin(doorRad) * (doorWidth * 0.5f)
        val doorCenterZ = hingeZ + cos(doorRad) * (doorWidth * 0.5f)
        shader.drawMesh(MeshLibrary.unitBeveledBox, doorCenterX, 1.08f, doorCenterZ, 0.08f, 2.08f, doorWidth, doorOpenAngle, 0.84f, 0.88f, 0.92f, tex = TexId.BRUSHED_METAL, roughness = 0.35f, metallic = 0.72f)
        shader.drawMesh(MeshLibrary.unitCube, doorCenterX, 1.24f, doorCenterZ, 0.10f, 1.32f, doorWidth * 0.78f, doorOpenAngle, 0.45f, 0.76f, 0.92f, 0.62f, roughness = 0.08f)
        // BUKA emerald sign on glass door
        shader.drawMesh(MeshLibrary.unitCube, doorCenterX + 0.06f, 1.45f, doorCenterZ, 0.03f, 0.22f, 0.42f, doorOpenAngle, 0.08f, 0.82f, 0.45f, 1f, 0.55f)

        // Left Front Window looking out to weather
        val winGlow = if (weather.rainIntensity > 0.4f) 0.25f else 0.55f
        shader.drawMesh(MeshLibrary.unitBeveledBox, -hw + 0.05f, 1.65f, -1.35f, 0.22f, 1.12f, 1.48f, 0f, 0.26f, 0.32f, 0.40f, tex = TexId.BRUSHED_METAL, metallic = 0.5f)
        shader.drawMesh(MeshLibrary.unitCube, -hw + 0.06f, 1.65f, -1.35f, 0.24f, 0.96f, 1.32f, 0f, 0.42f, 0.68f, 0.88f, 0.65f, winGlow, roughness = 0.08f)
        shader.drawMesh(MeshLibrary.unitCube, -hw + 0.12f, 1.75f, -1.35f, 0.04f, 0.24f, 0.95f, 0f, 0.08f, 0.78f, 1.0f, 1f, 0.78f)

        // 5. Back Wall (-Z): Office Section with Rear Outdoor Window + Red-Brick ISP Technician Bay + Architectural Divider
        val leftSpan = w * 0.55f
        val rightSpan = w - leftSpan
        val backWinX = -hw + 1.05f
        val backWinW = 1.08f
        val leftPierW = (backWinX - backWinW * 0.5f) - (-hw)
        val rightAdminStart = backWinX + backWinW * 0.5f
        val rightAdminLen = ((-hw + leftSpan) - rightAdminStart).coerceAtLeast(0.4f)
        if (leftPierW > 0.05f) {
            shader.drawMesh(MeshLibrary.unitCube, -hw + leftPierW * 0.5f, 1.45f, -hd, leftPierW, 2.9f, 0.18f, 0f, wallR, wallG, wallB, roughness = 0.75f)
        }
        shader.drawMesh(MeshLibrary.unitCube, backWinX, 0.525f, -hd, backWinW, 1.05f, 0.18f, 0f, wallR, wallG, wallB, roughness = 0.75f)
        shader.drawMesh(MeshLibrary.unitCube, backWinX, 2.46f, -hd, backWinW, 0.88f, 0.18f, 0f, wallR, wallG, wallB, roughness = 0.75f)
        shader.drawMesh(MeshLibrary.unitCube, rightAdminStart + rightAdminLen * 0.5f, 1.45f, -hd, rightAdminLen, 2.9f, 0.18f, 0f, wallR, wallG, wallB, roughness = 0.75f)
        // Rear Window Aluminum Frame, Center Mullion & Clear Outdoor Glass
        shader.drawMesh(MeshLibrary.unitBeveledBox, backWinX, 1.06f, -hd, backWinW + 0.06f, 0.06f, 0.22f, 0f, 0.26f, 0.32f, 0.40f, tex = TexId.BRUSHED_METAL, metallic = 0.65f)
        shader.drawMesh(MeshLibrary.unitBeveledBox, backWinX, 2.01f, -hd, backWinW + 0.06f, 0.06f, 0.22f, 0f, 0.26f, 0.32f, 0.40f, tex = TexId.BRUSHED_METAL, metallic = 0.65f)
        shader.drawMesh(MeshLibrary.unitCube, backWinX, 1.535f, -hd, 0.05f, 0.94f, 0.20f, 0f, 0.26f, 0.32f, 0.40f, tex = TexId.BRUSHED_METAL, metallic = 0.65f)
        shader.drawMesh(MeshLibrary.unitCube, backWinX, 1.535f, -hd, backWinW - 0.06f, 0.90f, 0.04f, 0f, 0.52f, 0.78f, 0.96f, 0.34f, winGlow * 0.45f, roughness = 0.08f)

        shader.drawMesh(MeshLibrary.unitCube, hw - rightSpan * 0.5f, 1.45f, -hd, rightSpan, 2.9f, 0.18f, 0f, 0.94f, 0.94f, 0.94f, tex = TexId.BRICK_WALL, tileU = 2.8f, tileV = 2.2f, roughness = 0.86f)
        // Workshop pillar / half-divider between admin & service bench
        shader.drawMesh(MeshLibrary.unitBeveledBox, 0.45f, 1.45f, -hd + 0.22f, 0.24f, 2.9f, 0.44f, 0f, 0.30f, 0.36f, 0.44f, tex = TexId.BRUSHED_METAL, roughness = 0.45f, metallic = 0.6f)

        // 6. Wall Details: AC Unit, Whiteboard Schedule, Analog Clock, ISP Posters, Tool Pegboard, Spinning Ceiling Fan
        // AC Unit
        shader.drawMesh(MeshLibrary.unitBeveledBox, -hw + 1.4f, 2.52f, -hd + 0.18f, 1.18f, 0.28f, 0.24f, 0f, 0.94f, 0.95f, 0.96f, tex = TexId.PLASTIC_ROUGH, roughness = 0.42f)
        // Whiteboard / Tech Shift Schedule
        shader.drawMesh(MeshLibrary.unitBeveledBox, -1.1f, 1.85f, -hd + 0.12f, 1.65f, 0.92f, 0.06f, 0f, 0.92f, 0.94f, 0.96f, tex = TexId.DECALS_ISP, roughness = 0.35f)
        // ISP Promotional Posters & Fiber Certificate on Brick Wall
        shader.drawMesh(MeshLibrary.unitCube, 1.25f, 2.10f, -hd + 0.11f, 0.64f, 0.82f, 0.03f, 0f, 0.96f, 0.96f, 0.96f, tex = TexId.WORKSHOP_POSTER, roughness = 0.5f)
        shader.drawMesh(MeshLibrary.unitCube, 2.05f, 2.12f, -hd + 0.11f, 0.62f, 0.46f, 0.03f, 0f, 0.96f, 0.96f, 0.96f, tex = TexId.CERTIFICATE_WALL, roughness = 0.45f)
        // Analog Wall Clock with moving hand
        shader.drawMesh(MeshLibrary.unitCylinder, hw - 0.55f, 2.36f, -hd + 0.12f, 0.42f, 0.05f, 0.42f, 0f, 0.95f, 0.96f, 0.98f, rotX = 90f, roughness = 0.35f)
        shader.drawMesh(MeshLibrary.unitCube, hw - 0.55f, 2.36f, -hd + 0.16f, 0.03f, 0.15f, 0.02f, 0f, 0.12f, 0.14f, 0.18f, rotZ = (animTime * 24f) % 360f)

        // Workshop Pegboard + Hanging Pliers/Screwdrivers/Fiber Patchcords
        shader.drawMesh(MeshLibrary.unitBeveledBox, hw - 1.65f, 1.72f, -hd + 0.13f, 1.85f, 0.88f, 0.06f, 0f, 0.88f, 0.90f, 0.88f, tex = TexId.PLASTIC_ROUGH, roughness = 0.65f)
        shader.drawMesh(MeshLibrary.unitCapsule, hw - 2.15f, 1.78f, -hd + 0.18f, 0.08f, 0.36f, 0.06f, 0f, 0.88f, 0.22f, 0.20f)
        shader.drawMesh(MeshLibrary.unitCapsule, hw - 1.92f, 1.78f, -hd + 0.18f, 0.08f, 0.36f, 0.06f, 0f, 0.18f, 0.56f, 0.92f)
        shader.drawMesh(MeshLibrary.unitTorus, hw - 1.35f, 1.76f, -hd + 0.18f, 0.34f, 0.08f, 0.34f, 0f, 0.96f, 0.80f, 0.16f, rotX = 90f, tex = TexId.RUBBER_CABLE)
        shader.drawMesh(MeshLibrary.unitTorus, hw - 0.95f, 1.76f, -hd + 0.18f, 0.34f, 0.08f, 0.34f, 0f, 0.10f, 0.82f, 0.44f, rotX = 90f, tex = TexId.RUBBER_CABLE)

        // Spinning Workshop Wall Fan near Service Bench
        val fanSpin = (animTime * 340f) % 360f
        shader.drawMesh(MeshLibrary.unitCylinder, hw - 0.25f, 2.05f, -hd + 0.28f, 0.12f, 0.12f, 0.20f, 0f, 0.22f, 0.26f, 0.32f, tex = TexId.BRUSHED_METAL)
        shader.drawMesh(MeshLibrary.unitCube, hw - 0.25f, 2.05f, -hd + 0.38f, 0.48f, 0.08f, 0.03f, 0f, 0.24f, 0.72f, 0.96f, rotZ = fanSpin)
        shader.drawMesh(MeshLibrary.unitCube, hw - 0.25f, 2.05f, -hd + 0.38f, 0.48f, 0.08f, 0.03f, 0f, 0.24f, 0.72f, 0.96f, rotZ = fanSpin + 90f)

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
        drawShadow: Boolean = true,
        graphicsQuality: Int = 2,
        camX: Float = 14.5f,
        camZ: Float = 14.5f
    ) {
        val lod = Asset3dManager.computeLod(graphicsQuality, x, z, camX, camZ)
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
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.74f, z, type.width, 0.08f, type.depth, rot, woodR, woodG, woodB, tex = TexId.WOOD_WARM, tileU = 2f, tileV = 1f, roughness = 0.55f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, x - type.width * 0.42f, 0.36f, z, 0.08f, 0.72f, type.depth * 0.85f, rot, 0.24f, 0.28f, 0.34f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, x + type.width * 0.42f, 0.36f, z, 0.08f, 0.72f, type.depth * 0.85f, rot, 0.24f, 0.28f, 0.34f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)

                if (tier == 1) {
                    shader.drawMesh(MeshLibrary.unitCylinder, x, 0.82f, z - 0.14f, 0.18f, 0.08f, 0.16f, rot, 0.2f, 0.22f, 0.28f)
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x, 1.04f, z - 0.14f, 0.62f, 0.40f, 0.05f, rot, 0.12f, 0.15f, 0.20f)
                    shader.drawMesh(MeshLibrary.unitCube, x, 1.04f, z - 0.105f, 0.56f, 0.32f, 0.02f, rot, 0.92f, 0.96f, 1.0f, 1f, 0.52f, tex = TexId.SCREEN_GLOW)
                } else if (tier == 2) {
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x - 0.24f, 1.05f, z - 0.14f, 0.52f, 0.36f, 0.05f, rot + 8f, 0.12f, 0.15f, 0.20f)
                    shader.drawMesh(MeshLibrary.unitCube, x - 0.24f, 1.05f, z - 0.105f, 0.46f, 0.30f, 0.02f, rot + 8f, 0.90f, 0.96f, 1.0f, 1f, 0.55f, tex = TexId.SCREEN_GLOW)
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x + 0.24f, 1.05f, z - 0.14f, 0.52f, 0.36f, 0.05f, rot - 8f, 0.12f, 0.15f, 0.20f)
                    shader.drawMesh(MeshLibrary.unitCube, x + 0.24f, 1.05f, z - 0.105f, 0.46f, 0.30f, 0.02f, rot - 8f, 0.90f, 0.96f, 1.0f, 1f, 0.55f, tex = TexId.SCREEN_GLOW)
                } else {
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x, 1.07f, z - 0.14f, 1.05f, 0.42f, 0.06f, rot, 0.10f, 0.14f, 0.20f)
                    shader.drawMesh(MeshLibrary.unitCube, x, 1.07f, z - 0.10f, 0.96f, 0.34f, 0.02f, rot, 0.94f, 0.98f, 1.0f, 1f, 0.65f, tex = TexId.SCREEN_GLOW)
                }
                shader.drawMesh(MeshLibrary.unitBeveledBox, x - 0.06f, 0.80f, z + 0.12f, 0.42f, 0.03f, 0.15f, rot, 0.18f, 0.20f, 0.24f)
                shader.drawMesh(MeshLibrary.unitCapsule, x + 0.25f, 0.80f, z + 0.12f, 0.08f, 0.04f, 0.12f, rot, 0.22f, 0.24f, 0.30f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, x + 0.52f, 0.96f, z - 0.06f, 0.22f, 0.40f, 0.38f, rot, 0.16f, 0.19f, 0.26f, tex = TexId.SERVER_RACK)
                // Coffee mug on desk!
                shader.drawMesh(MeshLibrary.unitCylinder, x - 0.52f, 0.84f, z + 0.16f, 0.09f, 0.11f, 0.09f, 0f, 0.92f, 0.94f, 0.96f, roughness = 0.28f)
                shader.drawMesh(MeshLibrary.unitCylinder, x - 0.52f, 0.89f, z + 0.16f, 0.07f, 0.02f, 0.07f, 0f, 0.22f, 0.12f, 0.06f, roughness = 0.12f)
                if (tier >= 2) {
                    val rgb = 0.4f + 0.5f * abs(sin(animTime * 2.5f))
                    shader.drawMesh(MeshLibrary.unitCube, x + 0.52f, 0.96f, z + 0.14f, 0.04f, 0.32f, 0.02f, rot, 0.12f, 0.86f, 1.0f, 1f, rgb)
                }
                shader.drawMesh(Asset3dManager.getMesh("chair_sculpted", lod), x, 0.44f, z + 0.62f, 0.52f, 0.82f, 0.52f, rot + 180f, 0.16f, 0.42f, 0.78f, tex = TexId.FABRIC_WEAVE)
            }
            FurnitureType.REPAIR_BENCH -> {
                // Indonesian ISP Tech Bench: Solid timber top, steel frame, ESD Mat, solder station, router, parts tray & mug
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.76f, z, type.width, 0.09f, type.depth, rot, 0.84f, 0.68f, 0.48f, tex = TexId.WOOD_WARM, tileU = 2f, tileV = 1f, roughness = 0.58f)
                shader.drawMesh(MeshLibrary.unitCube, x - type.width * 0.42f, 0.38f, z, 0.10f, 0.76f, type.depth * 0.85f, rot, 0.68f, 0.50f, 0.32f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitCube, x + type.width * 0.42f, 0.38f, z, 0.10f, 0.76f, type.depth * 0.85f, rot, 0.68f, 0.50f, 0.32f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitCube, x, 0.815f, z, type.width * 0.58f, 0.02f, type.depth * 0.66f, rot, 0.90f, 0.96f, 0.90f, tex = TexId.ESD_MAT, tileU = 2f, tileV = 2f, roughness = 0.78f)
                // Sculpted Router under service + SMA antennas
                shader.drawMesh(Asset3dManager.getMesh("router_shell", lod), x, 0.87f, z, 0.42f, 0.10f, 0.28f, rot, 0.16f, 0.22f, 0.30f, tex = TexId.PLASTIC_ROUGH)
                shader.drawMesh(Asset3dManager.getMesh("sma_antenna", lod), x - 0.13f, 0.98f, z - 0.10f, 0.055f, 0.22f, 0.055f, rot, 0.12f, 0.14f, 0.18f)
                shader.drawMesh(Asset3dManager.getMesh("sma_antenna", lod), x + 0.13f, 0.98f, z - 0.10f, 0.055f, 0.22f, 0.055f, rot, 0.12f, 0.14f, 0.18f)
                // Soldering Station + Red Parts Organizer + Coffee Cup
                shader.drawMesh(MeshLibrary.unitBeveledBox, x + 0.56f, 0.87f, z - 0.10f, 0.26f, 0.12f, 0.24f, rot, 0.16f, 0.48f, 0.88f, tex = TexId.PLASTIC_ROUGH)
                shader.drawMesh(MeshLibrary.unitBeveledBox, x - 0.58f, 0.85f, z - 0.05f, 0.28f, 0.08f, 0.32f, rot, 0.82f, 0.22f, 0.20f)
                shader.drawMesh(MeshLibrary.unitCylinder, x + 0.66f, 0.85f, z + 0.22f, 0.08f, 0.10f, 0.08f, 0f, 0.92f, 0.94f, 0.96f)
                shader.drawMesh(MeshLibrary.unitCylinder, x, 0.46f, z + 0.62f, 0.38f, 0.08f, 0.38f, 0f, 0.24f, 0.26f, 0.32f)
                shader.drawMesh(MeshLibrary.unitCylinder, x, 0.23f, z + 0.62f, 0.08f, 0.44f, 0.08f, 0f, 0.18f, 0.20f, 0.24f, tex = TexId.BRUSHED_METAL, metallic = 0.8f)
            }
            FurnitureType.SUPPLY_RACK -> {
                shader.drawMesh(MeshLibrary.unitCube, x - 0.60f, 0.90f, z - 0.22f, 0.06f, 1.8f, 0.06f, rot, 0.72f, 0.75f, 0.80f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
                shader.drawMesh(MeshLibrary.unitCube, x + 0.60f, 0.90f, z - 0.22f, 0.06f, 1.8f, 0.06f, rot, 0.72f, 0.75f, 0.80f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
                shader.drawMesh(MeshLibrary.unitCube, x - 0.60f, 0.90f, z + 0.22f, 0.06f, 1.8f, 0.06f, rot, 0.72f, 0.75f, 0.80f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
                shader.drawMesh(MeshLibrary.unitCube, x + 0.60f, 0.90f, z + 0.22f, 0.06f, 1.8f, 0.06f, rot, 0.72f, 0.75f, 0.80f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
                for (sy in listOf(0.32f, 0.82f, 1.32f, 1.76f)) {
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x, sy, z, 1.24f, 0.05f, 0.50f, rot, 0.64f, 0.68f, 0.74f, tex = TexId.BRUSHED_METAL, metallic = 0.65f)
                }
                // Component Bins, Cable Coils & Cardboard Router Boxes
                shader.drawMesh(MeshLibrary.unitBeveledBox, x - 0.30f, 1.48f, z, 0.36f, 0.24f, 0.34f, rot, 0.12f, 0.60f, 0.92f, tex = TexId.PLASTIC_ROUGH)
                shader.drawMesh(MeshLibrary.unitTorus, x + 0.28f, 1.44f, z, 0.38f, 0.16f, 0.38f, rot, 0.94f, 0.76f, 0.16f, tex = TexId.RUBBER_CABLE)
                shader.drawMesh(MeshLibrary.unitBeveledBox, x - 0.24f, 0.98f, z, 0.42f, 0.26f, 0.34f, rot, 0.96f, 0.96f, 0.96f, tex = TexId.CARDBOARD_BOX)
                shader.drawMesh(MeshLibrary.unitBeveledBox, x + 0.28f, 0.97f, z, 0.36f, 0.24f, 0.34f, rot, 0.16f, 0.74f, 0.48f, tex = TexId.PLASTIC_ROUGH)
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.48f, z, 0.62f, 0.28f, 0.36f, rot, 0.96f, 0.96f, 0.96f, tex = TexId.CARDBOARD_BOX)
            }
            FurnitureType.CASHIER_COUNTER -> {
                // Wood Base + Display Glass Showcase + POS Monitor + Receipt Printer + Cash Drawer + QRIS Standee
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.44f, z, type.width, 0.86f, type.depth, rot, 0.62f, 0.42f, 0.26f, tex = TexId.WOOD_WARM, tileU = 2f, tileV = 1f)
                shader.drawMesh(MeshLibrary.unitCube, x, 0.94f, z, type.width * 0.96f, 0.26f, type.depth * 0.92f, rot, 0.68f, 0.84f, 0.92f, 0.58f, roughness = 0.08f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 1.10f, z, type.width + 0.04f, 0.06f, type.depth + 0.04f, rot, 0.72f, 0.50f, 0.34f, tex = TexId.WOOD_WARM)
                // Cash Register Drawer & Receipt Printer
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 1.19f, z + 0.32f, 0.34f, 0.14f, 0.26f, rot, 0.24f, 0.28f, 0.34f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 1.24f, z - 0.54f, 0.22f, 0.18f, 0.20f, rot, 0.18f, 0.22f, 0.26f, tex = TexId.PLASTIC_ROUGH)
                shader.drawMesh(MeshLibrary.unitCube, x, 1.35f, z - 0.54f, 0.02f, 0.12f, 0.12f, rot, 0.96f, 0.98f, 1.0f, 1f, 0.2f)
                // QRIS Standee + POS Screen
                shader.drawMesh(MeshLibrary.unitBeveledBox, x + 0.14f, 1.26f, z + 0.65f, 0.05f, 0.24f, 0.16f, rot, 0.96f, 0.98f, 1.0f, 1f, 0.3f, tex = TexId.DECALS_ISP)
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 1.32f, z - 0.18f, 0.06f, 0.26f, 0.34f, rot, 0.12f, 0.16f, 0.22f)
                shader.drawMesh(MeshLibrary.unitCube, x + 0.035f, 1.32f, z - 0.18f, 0.02f, 0.20f, 0.28f, rot, 0.85f, 0.96f, 0.94f, 1f, 0.55f, tex = TexId.SCREEN_GLOW)
            }
            FurnitureType.WAITING_CHAIRS -> {
                for (i in -1..1) {
                    val offset = i * 0.56f
                    val ox = x + cos(Math.toRadians(rot.toDouble())).toFloat() * offset
                    val oz = z - sin(Math.toRadians(rot.toDouble())).toFloat() * offset
                    shader.drawMesh(Asset3dManager.getMesh("chair_sculpted", lod), ox, 0.42f, oz, 0.50f, 0.78f, 0.50f, rot, 0.56f, 0.42f, 0.30f, tex = TexId.FABRIC_WEAVE)
                }
            }
            FurnitureType.LED_WORK_LAMP -> {
                shader.drawMesh(MeshLibrary.unitCylinder, x, 0.06f, z, 0.26f, 0.08f, 0.26f, 0f, 0.86f, 0.88f, 0.90f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
                shader.drawMesh(MeshLibrary.unitCylinder, x, 0.52f, z, 0.06f, 0.88f, 0.06f, rot, 0.78f, 0.80f, 0.84f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
                shader.drawMesh(MeshLibrary.unitCone, x, 0.96f, z + 0.12f, 0.32f, 0.16f, 0.24f, rot, 0.96f, 0.98f, 1.0f, 1f, 0.85f)
            }
            FurnitureType.WALL_PLANT -> {
                val sway = sin(animTime * 1.8f + x) * 3f
                shader.drawMesh(MeshLibrary.unitCylinder, x, 0.24f, z, 0.42f, 0.48f, 0.42f, 0f, 0.78f, 0.52f, 0.32f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.meshLeafCluster, x, 0.62f, z, 0.66f, 0.56f, 0.66f, sway, 0.85f, 0.95f, 0.85f, tex = TexId.TREE_FOLIAGE, roughness = 0.68f)
                shader.drawMesh(MeshLibrary.meshLeafCluster, x + 0.04f, 0.84f, z - 0.02f, 0.50f, 0.46f, 0.50f, 45f - sway, 0.95f, 1.0f, 0.92f, tex = TexId.TREE_FOLIAGE, roughness = 0.65f)
            }
            FurnitureType.PROMO_BOARD -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 1.55f, z, 1.25f, 0.85f, 0.08f, rot, 0.82f, 0.68f, 0.48f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitCube, x, 1.55f, z + 0.05f, 1.06f, 0.68f, 0.02f, rot, 0.96f, 0.96f, 0.96f, tex = TexId.DECALS_ISP)
            }
            FurnitureType.STANDING_FAN -> {
                shader.drawMesh(MeshLibrary.unitCylinder, x, 0.05f, z, 0.42f, 0.08f, 0.42f, 0f, 0.84f, 0.86f, 0.90f, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitCylinder, x, 0.65f, z, 0.08f, 1.15f, 0.08f, 0f, 0.80f, 0.84f, 0.88f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
                val fanSpin = (animTime * 300f) % 360f
                shader.drawMesh(MeshLibrary.unitCylinder, x, 1.32f, z + 0.04f, 0.48f, 0.48f, 0.14f, rot + fanSpin, 0.42f, 0.76f, 0.94f)
            }
            FurnitureType.CUSTOMER_SOFA -> {
                shader.drawMesh(Asset3dManager.getMesh("sofa_plush", lod), x, 0.34f, z, type.width, 0.72f, 0.82f, rot, 0.22f, 0.50f, 0.76f, tex = TexId.FABRIC_WEAVE, roughness = 0.82f)
            }
            FurnitureType.SERVER_RACK -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 1.05f, z, 0.84f, 2.1f, 0.84f, rot, 0.84f, 0.88f, 0.92f, tex = TexId.SERVER_RACK, tileU = 1f, tileV = 2f, metallic = 0.6f)
                val pulse = 0.45f + 0.4f * sin(animTime * 5f + x)
                shader.drawMesh(MeshLibrary.unitCube, x, 1.55f, z + 0.43f, 0.62f, 0.06f, 0.02f, rot, 0.0f, 0.95f, 0.75f, 1f, pulse)
                shader.drawMesh(MeshLibrary.unitCube, x, 1.15f, z + 0.43f, 0.62f, 0.06f, 0.02f, rot, 0.0f, 0.75f, 1.0f, 1f, 0.55f)
                shader.drawMesh(MeshLibrary.unitCube, x, 0.75f, z + 0.43f, 0.62f, 0.06f, 0.02f, rot, 0.1f, 0.9f, 0.4f, 1f, 0.45f)
            }
            FurnitureType.MEETING_TABLE -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.74f, z, type.width, 0.08f, type.depth, rot, 0.74f, 0.56f, 0.40f, tex = TexId.WOOD_WARM, tileU = 2.5f, tileV = 1.5f)
                shader.drawMesh(MeshLibrary.unitCylinder, x - 0.6f, 0.37f, z, 0.16f, 0.74f, 0.16f, 0f, 0.2f, 0.22f, 0.28f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
                shader.drawMesh(MeshLibrary.unitCylinder, x + 0.6f, 0.37f, z, 0.16f, 0.74f, 0.16f, 0f, 0.2f, 0.22f, 0.28f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
            }
            FurnitureType.CCTV_CAMERA -> {
                shader.drawMesh(MeshLibrary.unitCylinder, x, 2.35f, z, 0.18f, 0.22f, 0.18f, rot, 0.85f, 0.88f, 0.92f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
                shader.drawMesh(MeshLibrary.unitSphere, x, 2.30f, z + 0.12f, 0.09f, 0.09f, 0.1f, rot, 0.95f, 0.15f, 0.15f, 1f, 0.7f)
            }
            FurnitureType.WALL_LOGO -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 2.18f, z, 2.2f, 0.38f, 0.08f, rot, 0.05f, 0.78f, 1.0f, 1f, 0.75f)
                shader.drawMesh(MeshLibrary.unitCube, x, 1.92f, z, 1.6f, 0.12f, 0.06f, rot, 0.96f, 0.78f, 0.20f, 1f, 0.55f)
            }
            FurnitureType.WALL_CLOCK -> {
                shader.drawMesh(MeshLibrary.unitCylinder, x, 2.05f, z, 0.46f, 0.07f, 0.46f, rot, 0.18f, 0.22f, 0.28f, rotX = 90f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
                shader.drawMesh(MeshLibrary.unitCylinder, x, 2.05f, z + 0.03f, 0.38f, 0.03f, 0.38f, rot, 0.96f, 0.97f, 0.99f, rotX = 90f)
                shader.drawMesh(MeshLibrary.unitCube, x, 2.05f, z + 0.06f, 0.03f, 0.15f, 0.02f, rot, 0.12f, 0.16f, 0.22f, rotZ = (animTime * 24f) % 360f)
            }
            FurnitureType.ISP_CALENDAR -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 1.72f, z, 0.62f, 0.78f, 0.04f, rot, 0.96f, 0.96f, 0.96f, tex = TexId.WORKSHOP_POSTER)
                shader.drawMesh(MeshLibrary.unitCube, x, 2.10f, z + 0.02f, 0.58f, 0.08f, 0.04f, rot, 0.08f, 0.66f, 0.96f)
            }
            FurnitureType.TECH_CERTIFICATE -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 1.82f, z, 0.74f, 0.54f, 0.06f, rot, 0.56f, 0.38f, 0.22f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitCube, x, 1.82f, z + 0.04f, 0.62f, 0.44f, 0.02f, rot, 0.98f, 0.98f, 0.96f, tex = TexId.CERTIFICATE_WALL)
            }
            FurnitureType.COMPONENT_DRAWER -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.48f, z, 0.90f, 0.94f, 0.48f, rot, 0.20f, 0.25f, 0.34f, tex = TexId.BRUSHED_METAL, metallic = 0.65f)
                for (row in 0 until 4) {
                    for (col in 0 until 3) {
                        val dx = -0.26f + col * 0.26f
                        val dy = 0.18f + row * 0.20f
                        shader.drawMesh(MeshLibrary.unitBeveledBox, x + dx, dy, z + 0.23f, 0.22f, 0.15f, 0.06f, rot, 0.12f, 0.56f, 0.88f, tex = TexId.PLASTIC_ROUGH)
                    }
                }
            }
            FurnitureType.TOOL_CABINET -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.68f, z, 1.08f, 1.32f, 0.52f, rot, 0.76f, 0.18f, 0.20f, tex = TexId.BRUSHED_METAL, metallic = 0.55f)
                for (dy in listOf(0.24f, 0.50f, 0.76f, 1.02f)) {
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x, dy, z + 0.25f, 0.94f, 0.18f, 0.05f, rot, 0.20f, 0.23f, 0.28f)
                    shader.drawMesh(MeshLibrary.unitCube, x, dy + 0.02f, z + 0.29f, 0.34f, 0.03f, 0.03f, rot, 0.88f, 0.90f, 0.94f, metallic = 0.85f)
                }
            }
            FurnitureType.WORKSHOP_RUG -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.02f, z, type.width, 0.025f, type.depth, rot, 0.20f, 0.44f, 0.64f, tex = TexId.FABRIC_WEAVE, tileU = 3f, tileV = 2f, roughness = 0.9f)
                shader.drawMesh(MeshLibrary.unitCube, x, 0.035f, z, type.width * 0.86f, 0.01f, type.depth * 0.80f, rot, 0.08f, 0.72f, 0.92f, 0.35f)
            }
            FurnitureType.PENDANT_LIGHT -> {
                shader.drawMesh(MeshLibrary.unitCylinder, x, 2.38f, z, 0.05f, 0.52f, 0.05f, rot, 0.18f, 0.20f, 0.24f, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 2.08f, z, 1.05f, 0.08f, 0.26f, rot, 0.22f, 0.26f, 0.32f, tex = TexId.BRUSHED_METAL)
                shader.drawMesh(MeshLibrary.unitCube, x, 2.03f, z, 0.96f, 0.03f, 0.18f, rot, 0.94f, 0.98f, 1.0f, 1f, 0.92f)
            }
            FurnitureType.ROUTER_SHOWCASE -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.44f, z, type.width, 0.88f, type.depth, rot, 0.18f, 0.24f, 0.34f, tex = TexId.BRUSHED_METAL, metallic = 0.6f)
                shader.drawMesh(MeshLibrary.unitCube, x, 1.18f, z, type.width * 0.94f, 0.56f, type.depth * 0.90f, rot, 0.66f, 0.86f, 0.96f, 0.48f, roughness = 0.08f)
                // Display Routers inside glass showcase
                shader.drawMesh(MeshLibrary.meshRouterSculptedShell, x - 0.32f, 1.02f, z, 0.38f, 0.12f, 0.26f, rot, 0.16f, 0.20f, 0.28f)
                shader.drawMesh(MeshLibrary.meshRouterSculptedShell, x + 0.32f, 1.02f, z, 0.38f, 0.12f, 0.26f, rot, 0.94f, 0.96f, 0.98f)
            }
        }
    }

    /**
     * Anatomically proportioned 3D Rigged Technician Hand + Forearm + Articulated Phalanges + Active Tool.
     */
    fun drawRiggedHand3D(
        shader: GlShaderProgram,
        isRightHand: Boolean,
        baseX: Float,
        baseY: Float,
        baseZ: Float,
        yaw: Float,
        gripCurl: Float,
        tool: WorkbenchTool?,
        animTime: Float,
        toolSpinDeg: Float = 0f
    ) {
        val dir = if (isRightHand) 1f else -1f
        val skinR = 0.90f; val skinG = 0.73f; val skinB = 0.59f

        // Tapered anatomical forearm + Nayrex technician cuff
        shader.drawMesh(MeshLibrary.meshLimbTapered, baseX + dir * 0.22f, baseY - 0.04f, baseZ + 0.36f, 0.16f, 0.44f, 0.16f, yaw, skinR * 0.96f, skinG * 0.96f, skinB * 0.96f, rotX = 68f, tex = TexId.SKIN_TONE, roughness = 0.65f)
        shader.drawMesh(MeshLibrary.unitCylinder, baseX + dir * 0.26f, baseY - 0.08f, baseZ + 0.48f, 0.18f, 0.14f, 0.18f, yaw, 0.10f, 0.38f, 0.76f, rotX = 68f, tex = TexId.FABRIC_WEAVE)

        // Wrist & Anatomical Contoured Palm
        shader.drawMesh(MeshLibrary.unitSphere, baseX + dir * 0.07f, baseY + 0.01f, baseZ + 0.14f, 0.12f, 0.085f, 0.12f, yaw, skinR, skinG, skinB, tex = TexId.SKIN_TONE)
        shader.drawMesh(MeshLibrary.meshPalmAnatomical, baseX, baseY + 0.04f, baseZ + 0.04f, 0.17f, 0.11f, 0.19f, yaw, skinR, skinG, skinB, tex = TexId.SKIN_TONE, roughness = 0.60f)

        // Articulated Opposable Thumb (2 phalanx segments)
        val thumbIn = gripCurl * 26f
        shader.drawMesh(MeshLibrary.meshFingerPhalanx, baseX - dir * 0.085f, baseY + 0.03f, baseZ + 0.025f, 0.042f, 0.088f, 0.042f, yaw + dir * (28f + thumbIn), skinR, skinG, skinB, rotX = 52f, tex = TexId.SKIN_TONE)
        shader.drawMesh(MeshLibrary.meshFingerPhalanx, baseX - dir * 0.112f, baseY + 0.012f, baseZ - 0.032f, 0.036f, 0.072f, 0.036f, yaw + dir * (14f + thumbIn), skinR, skinG, skinB, rotX = 74f, tex = TexId.SKIN_TONE)

        // 4 Articulated Fingers (Proximal + Middle/Distal Phalanx + Fingernail)
        val fingerLengths = floatArrayOf(0.084f, 0.094f, 0.086f, 0.070f)
        val fingerCurlDeg = 28f + gripCurl * 56f
        for (f in 0 until 4) {
            val fx = baseX + (-0.052f + f * 0.035f)
            val fLen = fingerLengths[f]
            shader.drawMesh(MeshLibrary.meshFingerPhalanx, fx, baseY + 0.045f, baseZ - 0.06f, 0.032f, fLen, 0.032f, yaw, skinR, skinG, skinB, rotX = 76f + fingerCurlDeg * 0.5f, tex = TexId.SKIN_TONE)
            val tipDrop = 0.018f + gripCurl * 0.046f
            shader.drawMesh(MeshLibrary.meshFingerPhalanx, fx, baseY + 0.028f - tipDrop, baseZ - 0.115f, 0.028f, fLen * 0.78f, 0.028f, yaw, skinR * 0.98f, skinG * 0.98f, skinB * 0.98f, rotX = 96f + fingerCurlDeg, tex = TexId.SKIN_TONE)
            shader.drawMesh(MeshLibrary.unitCube, fx, baseY + 0.038f - tipDrop, baseZ - 0.135f, 0.019f, 0.010f, 0.020f, yaw, 0.96f, 0.86f, 0.82f, roughness = 0.28f)
        }

        // Held Precision 3D Tool
        val tx = baseX - dir * 0.04f
        val ty = baseY + 0.01f
        val tz = baseZ - 0.08f
        when (tool) {
            WorkbenchTool.OBENG -> {
                shader.drawMesh(MeshLibrary.meshScrewdriverGrip, tx, ty + 0.04f, tz, 0.076f, 0.23f, 0.076f, yaw + toolSpinDeg, 0.94f, 0.64f, 0.14f, rotX = 54f, tex = TexId.PLASTIC_ROUGH)
                shader.drawMesh(MeshLibrary.unitCylinder, tx - dir * 0.05f, ty - 0.05f, tz - 0.14f, 0.022f, 0.29f, 0.022f, yaw + toolSpinDeg, 0.88f, 0.90f, 0.94f, rotX = 54f, tex = TexId.SCREW_STEEL, metallic = 0.9f)
            }
            WorkbenchTool.CRIMPING -> {
                val squeeze = abs(sin(animTime * 4f)) * 10f
                shader.drawMesh(MeshLibrary.meshLimbTapered, tx - 0.03f, ty + 0.03f, tz + 0.02f, 0.044f, 0.22f, 0.044f, yaw + 12f - squeeze, 0.88f, 0.20f, 0.22f, rotX = 65f)
                shader.drawMesh(MeshLibrary.meshLimbTapered, tx + 0.03f, ty + 0.03f, tz + 0.02f, 0.044f, 0.22f, 0.044f, yaw - 12f + squeeze, 0.16f, 0.52f, 0.88f, rotX = 65f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, tx, ty - 0.02f, tz - 0.14f, 0.08f, 0.05f, 0.16f, yaw, 0.26f, 0.30f, 0.36f, tex = TexId.BRUSHED_METAL, metallic = 0.85f)
            }
            WorkbenchTool.SOLDER -> {
                shader.drawMesh(MeshLibrary.meshScrewdriverGrip, tx, ty + 0.05f, tz + 0.02f, 0.062f, 0.24f, 0.062f, yaw, 0.12f, 0.62f, 0.94f, rotX = 50f)
                shader.drawMesh(MeshLibrary.unitCylinder, tx - dir * 0.04f, ty - 0.02f, tz - 0.12f, 0.028f, 0.22f, 0.028f, yaw, 0.82f, 0.86f, 0.90f, rotX = 50f, tex = TexId.BRUSHED_METAL, metallic = 0.9f)
                shader.drawMesh(MeshLibrary.unitCone, tx - dir * 0.07f, ty - 0.08f, tz - 0.21f, 0.026f, 0.08f, 0.026f, yaw, 1.0f, 0.64f, 0.22f, emissive = 0.85f, rotX = 50f)
            }
            WorkbenchTool.MULTIMETER -> {
                val probeColor = if (isRightHand) Triple(0.88f, 0.18f, 0.18f) else Triple(0.16f, 0.18f, 0.22f)
                shader.drawMesh(MeshLibrary.meshScrewdriverGrip, tx, ty + 0.02f, tz - 0.04f, 0.040f, 0.26f, 0.040f, yaw, probeColor.first, probeColor.second, probeColor.third, rotX = 56f)
                shader.drawMesh(MeshLibrary.unitCone, tx - dir * 0.03f, ty - 0.07f, tz - 0.16f, 0.018f, 0.10f, 0.018f, yaw, 0.92f, 0.92f, 0.88f, rotX = 56f, metallic = 0.9f)
            }
            WorkbenchTool.CLEAVER -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, tx, ty + 0.01f, tz - 0.06f, 0.14f, 0.07f, 0.18f, yaw, 0.14f, 0.44f, 0.82f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
                shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.05f, tz - 0.06f, 0.10f, 0.02f, 0.12f, yaw, 0.20f, 0.92f, 0.78f, emissive = 0.35f)
            }
            WorkbenchTool.BRUSH -> {
                shader.drawMesh(MeshLibrary.meshScrewdriverGrip, tx, ty + 0.04f, tz, 0.056f, 0.22f, 0.056f, yaw, 0.78f, 0.56f, 0.32f, rotX = 56f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitBeveledBox, tx - dir * 0.04f, ty - 0.04f, tz - 0.13f, 0.09f, 0.04f, 0.12f, yaw, 0.94f, 0.92f, 0.84f, tex = TexId.FABRIC_WEAVE)
            }
            null -> Unit
        }
    }

    /**
     * Functional 3D Digital Multimeter with live LCD canvas texture, rotating dial, COM/VΩ sockets & probes.
     */
    fun drawMultimeter3D(
        shader: GlShaderProgram,
        repairWork: RepairWorkState,
        tx: Float = 1.48f,
        ty: Float = 0.14f,
        tz: Float = 0.12f,
        rotY: Float = -22f
    ) {
        val subHint = if (repairWork.measuringActive) "HOLD • PROBE" else "AUTO RANGE"
        shader.textures.updateMultimeterLcd(
            readingText = repairWork.lcdDisplayText,
            modeLabel = repairWork.multimeterMode.label,
            subHint = subHint
        )
        // Yellow protective rubber holster + dark ergonomic multimeter body
        shader.drawMesh(MeshLibrary.meshMultimeterBody, tx, ty, tz, 0.66f, 0.24f, 0.94f, rotY, 0.94f, 0.68f, 0.12f, tex = TexId.PLASTIC_ROUGH, roughness = 0.72f)
        shader.drawMesh(MeshLibrary.meshMultimeterBody, tx, ty + 0.02f, tz, 0.58f, 0.22f, 0.86f, rotY, 0.18f, 0.21f, 0.26f, tex = TexId.PLASTIC_ROUGH, roughness = 0.52f)
        // Live LCD Display Panel (textured via MULTIMETER_LCD canvas)
        shader.drawMesh(MeshLibrary.unitPlane, tx, ty + 0.132f, tz - 0.23f, 0.44f, 1f, 0.26f, rotY, 1f, 1f, 1f, emissive = 0.28f, tex = TexId.MULTIMETER_LCD, roughness = 0.16f)

        // Central Rotary Selector Dial rotated dynamically by MultimeterMode
        val dialX = tx
        val dialZ = tz + 0.05f
        shader.drawMesh(MeshLibrary.unitCylinder, dialX, ty + 0.125f, dialZ, 0.30f, 0.04f, 0.30f, rotY, 0.12f, 0.14f, 0.18f)
        shader.drawMesh(MeshLibrary.unitBeveledBox, dialX, ty + 0.155f, dialZ, 0.06f, 0.05f, 0.24f, rotY + repairWork.multimeterMode.dialDeg, 0.86f, 0.88f, 0.92f, metallic = 0.45f)

        // Red (VΩmA) & Black (COM) Banana Plug Ports
        shader.drawMesh(MeshLibrary.unitCylinder, tx + 0.14f, ty + 0.125f, tz + 0.30f, 0.08f, 0.05f, 0.08f, rotY, 0.88f, 0.18f, 0.18f)
        shader.drawMesh(MeshLibrary.unitCylinder, tx - 0.14f, ty + 0.125f, tz + 0.30f, 0.08f, 0.05f, 0.08f, rotY, 0.10f, 0.12f, 0.15f)

        // Target PCB component point for live probes when measuring
        val targetComp = repairWork.components.firstOrNull { it.id == repairWork.measuredTargetId }
        if (targetComp != null && repairWork.measuringActive) {
            val px = targetComp.localX
            val pz = targetComp.localZ
            // Red probe lead touching component pad (+), Black probe touching ground (-)
            shader.drawMesh(MeshLibrary.meshScrewdriverGrip, px + 0.14f, 0.46f, pz + 0.08f, 0.042f, 0.26f, 0.042f, 12f, 0.88f, 0.18f, 0.18f, rotX = 48f, rotZ = 22f)
            shader.drawMesh(MeshLibrary.unitCone, px + 0.03f, 0.34f, pz + 0.02f, 0.016f, 0.10f, 0.016f, 12f, 0.92f, 0.92f, 0.88f, rotX = 48f, rotZ = 22f, metallic = 0.95f)
            shader.drawMesh(MeshLibrary.meshScrewdriverGrip, px - 0.18f, 0.46f, pz + 0.14f, 0.042f, 0.26f, 0.042f, -14f, 0.14f, 0.16f, 0.20f, rotX = 48f, rotZ = -22f)
            shader.drawMesh(MeshLibrary.unitCone, px - 0.06f, 0.34f, pz + 0.04f, 0.016f, 0.10f, 0.016f, -14f, 0.92f, 0.92f, 0.88f, rotX = 48f, rotZ = -22f, metallic = 0.95f)
        }
    }

    /**
     * Detailed 3D workbench hardware & disassembly view with realistic screws, PCB components, and tray.
     */
    fun drawHardwareDevice3D(
        shader: GlShaderProgram,
        deviceKind: String,
        tx: Float = 0f,
        ty: Float = 0.22f,
        tz: Float = 0f,
        rotY: Float = 0f,
        coverOpen: Boolean = false,
        signalQuality: Float = 0.85f,
        faultLed: Boolean = false,
        animTime: Float = 0f,
        scale: Float = 1f,
        repairWork: RepairWorkState = RepairWorkState(),
        deviceCondition: DeviceCondition = DeviceCondition.NORMAL
    ) {
        val blink = 0.45f + 0.55f * abs(sin(animTime * 4f))
        when (deviceKind) {
            "CABLE_ZOOM" -> {
                drawCableCrossSection3D(shader, tx, ty, tz, rotY, animTime, repairWork, scale)
            }
            "LAPTOP" -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, tx, ty, tz, 1.25f * scale, 0.06f * scale, 0.85f * scale, rotY, 0.84f, 0.88f, 0.92f, tex = TexId.BRUSHED_METAL, metallic = 0.72f)
                shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.035f * scale, tz - 0.08f * scale, 1.05f * scale, 0.02f * scale, 0.42f * scale, rotY, 0.14f, 0.16f, 0.20f)
                shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.035f * scale, tz + 0.24f * scale, 0.36f * scale, 0.015f * scale, 0.22f * scale, rotY, 0.62f, 0.66f, 0.72f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, tx, ty + 0.38f * scale, tz - 0.42f * scale, 1.24f * scale, 0.74f * scale, 0.04f * scale, rotY, 0.80f, 0.84f, 0.90f, rotX = -16f, tex = TexId.BRUSHED_METAL, metallic = 0.72f)
                shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.38f * scale, tz - 0.39f * scale, 1.14f * scale, 0.64f * scale, 0.02f * scale, rotY, 0.92f, 0.98f, 1.0f, 1f, 0.65f, rotX = -16f, tex = TexId.SCREEN_GLOW)
            }
            "SWITCH" -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, tx, ty, tz, 1.55f * scale, 0.22f * scale, 0.82f * scale, rotY, 0.20f, 0.24f, 0.30f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
                for (p in 0 until 8) {
                    val px = tx + (-0.58f + p * 0.16f) * scale
                    val active = (p % 2 == 0) || !faultLed
                    shader.drawMesh(MeshLibrary.unitCube, px, ty - 0.02f * scale, tz + 0.415f * scale, 0.10f * scale, 0.09f * scale, 0.03f * scale, rotY, 0.12f, 0.56f, 0.95f)
                    shader.drawMesh(MeshLibrary.unitCube, px, ty + 0.05f * scale, tz + 0.415f * scale, 0.04f * scale, 0.03f * scale, 0.02f * scale, rotY, if (active) 0.12f else 0.95f, if (active) 0.95f else 0.22f, 0.25f, 1f, blink)
                }
            }
            "ONT" -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, tx, ty, tz, 1.15f * scale, 0.22f * scale, 0.78f * scale, rotY, 0.94f, 0.96f, 0.98f, tex = TexId.PLASTIC_ROUGH, roughness = 0.42f)
                shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.11f * scale, tz, 0.88f * scale, 0.02f * scale, 0.08f * scale, rotY, 0.10f, 0.74f, 0.98f, 1f, 0.45f)
                shader.drawMesh(MeshLibrary.meshConnectorJst, tx - 0.28f * scale, ty - 0.03f * scale, tz + 0.38f * scale, 0.14f * scale, 0.10f * scale, 0.08f * scale, rotY, 0.12f, 0.86f, 0.38f)
                shader.drawMesh(MeshLibrary.meshConnectorJst, tx, ty - 0.03f * scale, tz + 0.38f * scale, 0.16f * scale, 0.10f * scale, 0.08f * scale, rotY, 0.15f, 0.55f, 0.95f)
                val losGlow = if (faultLed) blink else 0.05f
                shader.drawMesh(MeshLibrary.unitSphere, tx + 0.24f * scale, ty + 0.07f * scale, tz + 0.38f * scale, 0.06f * scale, 0.06f * scale, 0.04f * scale, rotY, 0.96f, 0.18f, 0.18f, 1f, losGlow)
                shader.drawMesh(MeshLibrary.unitSphere, tx - 0.24f * scale, ty + 0.07f * scale, tz + 0.38f * scale, 0.06f * scale, 0.06f * scale, 0.04f * scale, rotY, 0.12f, 0.95f, 0.48f, 1f, 0.8f)
            }
            "CABLE_TESTER" -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, tx, ty + 0.05f * scale, tz, 0.68f * scale, 0.16f * scale, 1.05f * scale, rotY, 0.92f, 0.62f, 0.14f, tex = TexId.PLASTIC_ROUGH)
                shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.14f * scale, tz - 0.18f * scale, 0.50f * scale, 0.02f * scale, 0.38f * scale, rotY, 0.82f, 0.96f, 1.0f, 1f, 0.58f, tex = TexId.SCREEN_GLOW)
                for (b in 0 until 4) {
                    shader.drawMesh(MeshLibrary.unitCylinder, tx + (-0.18f + b * 0.12f) * scale, ty + 0.14f * scale, tz + 0.24f * scale, 0.08f * scale, 0.04f * scale, 0.08f * scale, rotY, 0.14f, 0.18f, 0.24f)
                }
            }
            else -> {
                // Multi-Part Sculpted Router (Variant-aware) + Threaded Bolts + Soldered PCB Electronics
                val isLidOpen = coverOpen || repairWork.lidRemoved
                shader.drawMesh(MeshLibrary.unitBeveledBox, tx, ty, tz, 1.42f * scale, 0.22f * scale, 0.96f * scale, rotY, 0.12f, 0.15f, 0.21f, tex = TexId.PLASTIC_ROUGH, roughness = 0.54f)

                val screwList = repairWork.screws.ifEmpty { defaultRouterScrews() }
                val removedScrews = screwList.filter { it.removed }
                val removedParts = repairWork.components.filter { it.state == PcbComponentState.REMOVED }

                if (isLidOpen) {
                    // Internal Textured PCB Mainboard
                    shader.drawMesh(MeshLibrary.unitBeveledBox, tx, ty + 0.12f * scale, tz, 1.24f * scale, 0.035f * scale, 0.80f * scale, rotY, 0.94f, 0.98f, 0.94f, tex = TexId.PCB_BOARD, roughness = 0.34f)
                    // Sculpted Finned Aluminum Heatsink + Shrouded JST Connector + Tactile Reset Switch
                    shader.drawMesh(MeshLibrary.meshHeatsinkFinned, tx - 0.42f * scale, ty + 0.18f * scale, tz + 0.16f * scale, 0.26f * scale, 0.10f * scale, 0.26f * scale, rotY, 0.86f, 0.72f, 0.34f, tex = TexId.BRUSHED_METAL, metallic = 0.88f)
                    shader.drawMesh(MeshLibrary.meshConnectorJst, tx - 0.40f * scale, ty + 0.18f * scale, tz - 0.22f * scale, 0.16f * scale, 0.10f * scale, 0.14f * scale, rotY, 0.94f, 0.92f, 0.86f)
                    shader.drawMesh(MeshLibrary.unitBeveledBox, tx + 0.48f * scale, ty + 0.15f * scale, tz - 0.26f * scale, 0.09f * scale, 0.04f * scale, 0.09f * scale, rotY, 0.22f, 0.24f, 0.28f, tex = TexId.BRUSHED_METAL)
                    shader.drawMesh(MeshLibrary.unitCylinder, tx + 0.48f * scale, ty + 0.18f * scale, tz - 0.26f * scale, 0.045f * scale, 0.03f * scale, 0.045f * scale, rotY, 0.88f, 0.22f, 0.22f)

                    // Render each realistic PCB electronic component
                    repairWork.components.forEach { cmp ->
                        if (cmp.state != PcbComponentState.REMOVED) {
                            val cx = tx + cmp.localX * scale
                            val cz = tz + cmp.localZ * scale
                            val isDamaged = cmp.state == PcbComponentState.DAMAGED
                            val isSelected = repairWork.selectedComponentId == cmp.id || repairWork.measuredTargetId == cmp.id

                            if (isSelected) {
                                val ringGlow = 0.55f + 0.35f * abs(sin(animTime * 5f))
                                shader.drawMesh(MeshLibrary.unitTorus, cx, ty + 0.145f * scale, cz, 0.16f * scale, 0.02f * scale, 0.16f * scale, rotY, 0.10f, 0.88f, 1.0f, 0.95f, ringGlow)
                            }

                            when (cmp.kind) {
                                ComponentKind.CAPACITOR_470UF -> {
                                    val cR = if (isDamaged) 0.26f else 0.95f
                                    val cG = if (isDamaged) 0.22f else 0.96f
                                    val cB = if (isDamaged) 0.20f else 0.98f
                                    val swell = if (isDamaged) 1.24f else 1.0f
                                    shader.drawMesh(MeshLibrary.meshCapacitorRadial, cx, ty + 0.21f * scale, cz, 0.13f * scale * swell, 0.16f * scale, 0.13f * scale * swell, rotY, cR, cG, cB, tex = TexId.CAPACITOR_SLEEVE, emissive = if (isDamaged) blink * 0.35f else 0f)
                                    shader.drawMesh(MeshLibrary.unitCylinder, cx, ty + 0.292f * scale, cz, 0.10f * scale * swell, 0.01f * scale, 0.10f * scale * swell, rotY, 0.84f, 0.86f, 0.90f, metallic = 0.9f)
                                }
                                ComponentKind.RESISTOR_220, ComponentKind.RESISTOR_2K2 -> {
                                    val tint = if (isDamaged) 0.45f else 1.0f
                                    shader.drawMesh(MeshLibrary.meshResistorAxial, cx, ty + 0.165f * scale, cz, 0.22f * scale, 0.06f * scale, 0.06f * scale, rotY, tint, tint, tint, tex = TexId.RESISTOR_BANDS, roughness = 0.35f)
                                }
                                ComponentKind.IC_WIFI_SOC -> {
                                    val icTint = if (isDamaged) 0.45f else 1.0f
                                    shader.drawMesh(MeshLibrary.meshIcPackage, cx, ty + 0.175f * scale, cz, 0.28f * scale, 0.065f * scale, 0.28f * scale, rotY, icTint, icTint, icTint, tex = TexId.IC_PACKAGE, roughness = 0.42f, metallic = 0.25f)
                                }
                                ComponentKind.CONNECTOR_DC_LAN -> {
                                    shader.drawMesh(MeshLibrary.meshConnectorJst, cx, ty + 0.18f * scale, cz, 0.18f * scale, 0.11f * scale, 0.15f * scale, rotY, 0.88f, 0.90f, 0.94f)
                                }
                            }
                        }
                    }

                    // Dust patches when dirty & not cleaned yet
                    if ((deviceCondition == DeviceCondition.DIRTY || deviceCondition == DeviceCondition.FAULTY_COMPONENT) && !repairWork.dustCleaned) {
                        shader.drawMesh(MeshLibrary.unitSphere, tx + 0.08f * scale, ty + 0.16f * scale, tz + 0.04f * scale, 0.34f * scale, 0.035f * scale, 0.28f * scale, rotY, 0.64f, 0.60f, 0.54f, 0.80f, roughness = 0.95f)
                        shader.drawMesh(MeshLibrary.unitSphere, tx - 0.30f * scale, ty + 0.18f * scale, tz + 0.16f * scale, 0.24f * scale, 0.035f * scale, 0.22f * scale, rotY, 0.62f, 0.58f, 0.52f, 0.76f, roughness = 0.95f)
                    }

                    // Detached Sculpted Upper Shell placed neatly beside the router!
                    shader.drawMesh(MeshLibrary.meshRouterSculptedShell, tx + 1.08f * scale, ty - 0.02f * scale, tz - 0.14f * scale, 1.24f * scale, 0.18f * scale, 0.86f * scale, rotY - 18f, 0.18f, 0.24f, 0.34f, tex = TexId.PLASTIC_ROUGH)
                } else {
                    // Sculpted Upper Shell with vents + LED accent stripe
                    shader.drawMesh(MeshLibrary.meshRouterSculptedShell, tx, ty + 0.15f * scale, tz, 1.38f * scale, 0.16f * scale, 0.92f * scale, rotY, 0.18f, 0.24f, 0.34f, tex = TexId.PLASTIC_ROUGH)
                    shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.195f * scale, tz + 0.12f * scale, 0.88f * scale, 0.018f * scale, 0.055f * scale, rotY, 0.06f, 0.78f, 1.0f, 1f, 0.45f)

                    // 4 Threaded Screws (Phillips + / Flat -) with rotation & lift animation
                    screwList.forEachIndexed { idx, bolt ->
                        val bx = tx + bolt.localX * scale
                        val bz = tz + bolt.localZ * scale
                        if (bolt.removed) {
                            // Empty dark threaded screw hole
                            shader.drawMesh(MeshLibrary.unitCylinder, bx, ty + 0.17f * scale, bz, 0.042f * scale, 0.014f * scale, 0.042f * scale, rotY, 0.05f, 0.07f, 0.10f)
                        } else {
                            val lift = bolt.turnProgress * 0.14f * scale
                            val spin = rotY + bolt.turnProgress * 720f
                            val headMesh = if (bolt.headType == ScrewHeadType.PHILLIPS) MeshLibrary.meshScrewPhillips else MeshLibrary.meshScrewFlat
                            shader.drawMesh(headMesh, bx, ty + 0.18f * scale + lift, bz, 0.068f * scale, 0.036f * scale, 0.068f * scale, spin, 0.92f, 0.94f, 0.98f, tex = TexId.SCREW_STEEL, metallic = 0.92f, roughness = 0.24f)
                            if (bolt.turnProgress > 0.05f) {
                                shader.drawMesh(MeshLibrary.meshScrewThread, bx, ty + 0.145f * scale + lift, bz, 0.032f * scale, 0.08f * scale, 0.032f * scale, spin, 0.84f, 0.88f, 0.92f, tex = TexId.SCREW_STEEL, metallic = 0.9f)
                            }
                            if (idx == repairWork.selectedScrewIndex && repairWork.screwsRemoved < 4) {
                                shader.drawMesh(MeshLibrary.unitTorus, bx, ty + 0.175f * scale, bz, 0.095f * scale, 0.015f * scale, 0.095f * scale, 0f, 0.12f, 0.88f, 1.0f, 0.9f, blink * 0.7f)
                            }
                        }
                    }
                }

                // Screw Tray & Removed Damaged Component Tray visible next to Router!
                if (removedScrews.isNotEmpty() || removedParts.isNotEmpty()) {
                    val trayX = tx - 1.14f * scale
                    val trayZ = tz + 0.24f * scale
                    shader.drawMesh(MeshLibrary.unitBeveledBox, trayX, ty - 0.07f * scale, trayZ, 0.50f * scale, 0.06f * scale, 0.42f * scale, rotY + 8f, 0.24f, 0.28f, 0.34f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
                    removedScrews.forEachIndexed { i, bolt ->
                        val hMesh = if (bolt.headType == ScrewHeadType.PHILLIPS) MeshLibrary.meshScrewPhillips else MeshLibrary.meshScrewFlat
                        shader.drawMesh(hMesh, trayX - 0.12f + (i % 2) * 0.10f, ty - 0.03f * scale, trayZ - 0.08f + (i / 2) * 0.10f, 0.06f * scale, 0.032f * scale, 0.06f * scale, i * 35f, 0.90f, 0.92f, 0.96f, tex = TexId.SCREW_STEEL, metallic = 0.9f)
                    }
                    removedParts.forEachIndexed { i, cmp ->
                        val px = trayX + 0.12f
                        val pz = trayZ + (i * 0.10f - 0.04f)
                        when (cmp.kind) {
                            ComponentKind.CAPACITOR_470UF -> shader.drawMesh(MeshLibrary.meshCapacitorRadial, px, ty - 0.01f * scale, pz, 0.09f * scale, 0.11f * scale, 0.09f * scale, 22f, 0.32f, 0.26f, 0.24f, rotZ = 68f)
                            ComponentKind.IC_WIFI_SOC -> shader.drawMesh(MeshLibrary.meshIcPackage, px, ty - 0.02f * scale, pz, 0.14f * scale, 0.04f * scale, 0.14f * scale, 15f, 0.35f, 0.35f, 0.35f, tex = TexId.IC_PACKAGE)
                            else -> shader.drawMesh(MeshLibrary.meshResistorAxial, px, ty - 0.02f * scale, pz, 0.14f * scale, 0.04f * scale, 0.04f * scale, 18f, 0.5f, 0.5f, 0.5f, tex = TexId.RESISTOR_BANDS)
                        }
                    }
                }

                // Multi-Antenna Array matching RouterVariant (2, 4, or 6 Sculpted SMA Dipole Antennas)
                val antTilt = (1f - signalQuality) * 42f
                val antPositions = when (repairWork.routerVariant.antennaCount) {
                    2 -> listOf(-0.42f, 0.42f)
                    6 -> listOf(-0.60f, -0.36f, -0.12f, 0.12f, 0.36f, 0.60f)
                    else -> listOf(-0.56f, -0.20f, 0.20f, 0.56f)
                }
                for ((idx, ax) in antPositions.withIndex()) {
                    val tilt = if (idx % 2 == 0) antTilt else -antTilt
                    shader.drawMesh(MeshLibrary.meshSmaAntenna, tx + ax * scale, ty + 0.42f * scale, tz - 0.44f * scale, 0.12f * scale, 0.68f * scale, 0.10f * scale, rotY, 0.12f, 0.14f, 0.20f, rotX = tilt, tex = TexId.PLASTIC_ROUGH)
                    shader.drawMesh(MeshLibrary.unitCylinder, tx + ax * scale, ty + 0.11f * scale, tz - 0.44f * scale, 0.06f * scale, 0.07f * scale, 0.06f * scale, rotY, 0.88f, 0.72f, 0.22f, metallic = 0.92f)
                }

                // Glowing Status LEDs
                shader.drawMesh(MeshLibrary.unitSphere, tx - 0.36f * scale, ty + 0.03f * scale, tz + 0.48f * scale, 0.07f * scale, 0.055f * scale, 0.035f * scale, rotY, 0.08f, 0.95f, 0.52f, 1f, 0.85f)
                shader.drawMesh(MeshLibrary.unitSphere, tx - 0.12f * scale, ty + 0.03f * scale, tz + 0.48f * scale, 0.07f * scale, 0.055f * scale, 0.035f * scale, rotY, 0.0f, 0.85f, 1.0f, 1f, blink)
                val losEmissive = if (faultLed) blink else 0.05f
                shader.drawMesh(MeshLibrary.unitSphere, tx + 0.12f * scale, ty + 0.03f * scale, tz + 0.48f * scale, 0.07f * scale, 0.055f * scale, 0.035f * scale, rotY, 0.95f, 0.18f, 0.18f, 1f, losEmissive)
                shader.drawMesh(MeshLibrary.unitSphere, tx + 0.36f * scale, ty + 0.03f * scale, tz + 0.48f * scale, 0.07f * scale, 0.055f * scale, 0.035f * scale, rotY, 0.1f, 0.9f * signalQuality, 0.95f, 1f, 0.7f)

                // Shrouded Color-Coded SC-APC Fiber, WAN & LAN RJ45 Ports
                shader.drawMesh(MeshLibrary.meshConnectorJst, tx - 0.42f * scale, ty - 0.06f * scale, tz + 0.46f * scale, 0.14f * scale, 0.09f * scale, 0.06f * scale, rotY, 0.1f, 0.8f, 0.35f)
                shader.drawMesh(MeshLibrary.meshConnectorJst, tx - 0.18f * scale, ty - 0.06f * scale, tz + 0.46f * scale, 0.16f * scale, 0.09f * scale, 0.06f * scale, rotY, 0.15f, 0.55f, 0.95f)
                shader.drawMesh(MeshLibrary.meshConnectorJst, tx + 0.06f * scale, ty - 0.06f * scale, tz + 0.46f * scale, 0.16f * scale, 0.09f * scale, 0.06f * scale, rotY, 0.95f, 0.72f, 0.15f)
                shader.drawMesh(MeshLibrary.meshConnectorJst, tx + 0.30f * scale, ty - 0.06f * scale, tz + 0.46f * scale, 0.16f * scale, 0.09f * scale, 0.06f * scale, rotY, 0.95f, 0.72f, 0.15f)
            }
        }
    }

    /**
     * Zoomed-in 3D Ethernet Cat6 & RJ45 Connector cross-section (Outer jacket -> twisted color pairs -> copper pins -> clear RJ45 plug).
     */
    fun drawCableCrossSection3D(
        shader: GlShaderProgram,
        tx: Float,
        ty: Float,
        tz: Float,
        rotY: Float,
        animTime: Float,
        repairWork: RepairWorkState,
        scale: Float
    ) {
        // Blue Outer Cable Jacket
        shader.drawMesh(MeshLibrary.unitCapsule, tx - 0.55f * scale, ty + 0.10f * scale, tz, 0.24f * scale, 0.92f * scale, 0.24f * scale, rotY, 0.10f, 0.46f, 0.88f, rotZ = 90f, tex = TexId.RUBBER_CABLE, roughness = 0.75f)
        // Stripped inner foil shield collar
        shader.drawMesh(MeshLibrary.unitCylinder, tx - 0.08f * scale, ty + 0.10f * scale, tz, 0.18f * scale, 0.14f * scale, 0.18f * scale, rotY, 0.84f, 0.88f, 0.92f, rotZ = 90f, tex = TexId.BRUSHED_METAL, metallic = 0.85f)

        // 8 T568B Individual Color Wires spreading into RJ45 housing
        val wireColors = listOf(
            Triple(0.95f, 0.75f, 0.45f), // Putih-Oranye
            Triple(0.96f, 0.48f, 0.10f), // Oranye
            Triple(0.75f, 0.95f, 0.78f), // Putih-Hijau
            Triple(0.14f, 0.46f, 0.95f), // Biru
            Triple(0.70f, 0.84f, 0.98f), // Putih-Biru
            Triple(0.14f, 0.80f, 0.36f), // Hijau
            Triple(0.82f, 0.70f, 0.58f), // Putih-Cokelat
            Triple(0.46f, 0.28f, 0.16f)  // Cokelat
        )
        for (i in wireColors.indices) {
            val zOff = (-0.175f + i * 0.05f) * scale
            val col = wireColors[i]
            val spread = if (repairWork.cableCrimped) 0f else sin(animTime * 2f + i) * 0.015f
            shader.drawMesh(MeshLibrary.unitCylinder, tx + 0.24f * scale, ty + (0.10f + spread) * scale, tz + zOff, 0.032f * scale, 0.46f * scale, 0.032f * scale, rotY, col.first, col.second, col.third, rotZ = 90f)
            // Exposed Copper Tip
            shader.drawMesh(MeshLibrary.unitCube, tx + 0.49f * scale, ty + 0.10f * scale, tz + zOff, 0.08f * scale, 0.024f * scale, 0.024f * scale, rotY, 0.92f, 0.62f, 0.24f, metallic = 0.9f)
        }

        // Translucent RJ45 Plug Housing (slides over pins when crimped!)
        val plugX = if (repairWork.cableCrimped) tx + 0.50f * scale else tx + 0.72f * scale
        shader.drawMesh(MeshLibrary.unitBeveledBox, plugX, ty + 0.10f * scale, tz, 0.36f * scale, 0.16f * scale, 0.44f * scale, rotY, 0.74f, 0.90f, 0.98f, 0.62f, roughness = 0.15f)
        // Gold RJ45 Locking Pins on top
        shader.drawMesh(MeshLibrary.unitCube, plugX + 0.08f * scale, ty + 0.185f * scale, tz, 0.12f * scale, 0.02f * scale, 0.34f * scale, rotY, 0.95f, 0.80f, 0.22f, metallic = 0.95f)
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
                shader.drawMesh(MeshLibrary.unitCapsule, x, y + 0.42f, z, 0.42f, 0.38f, 1.35f, rotY, 0.10f, 0.42f, 0.86f, tex = TexId.PLASTIC_ROUGH)
                shader.drawMesh(MeshLibrary.unitCylinder, x - 0.48f, y + 0.22f, z, 0.44f, 0.12f, 0.44f, rotY, 0.12f, 0.14f, 0.16f, rotX = 90f, tex = TexId.RUBBER_CABLE)
                shader.drawMesh(MeshLibrary.unitCylinder, x + 0.48f, y + 0.22f, z, 0.44f, 0.12f, 0.44f, rotY, 0.12f, 0.14f, 0.16f, rotX = 90f, tex = TexId.RUBBER_CABLE)
                shader.drawMesh(MeshLibrary.unitBeveledBox, x - 0.38f, y + 0.74f, z, 0.38f, 0.32f, 0.42f, rotY, 0.96f, 0.78f, 0.18f, emissive = 0.25f)
            }
            else -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, y + 0.52f, z, 1.95f, 0.96f, 1.05f, rotY, 0.10f, 0.36f, 0.76f, tex = TexId.BRUSHED_METAL, metallic = 0.6f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, x + 0.55f, y + 0.72f, z, 0.65f, 0.46f, 0.98f, rotY, 0.58f, 0.84f, 0.98f, 0.82f, roughness = 0.15f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, x - 0.15f, y + 1.10f, z, 1.35f, 0.20f, 0.84f, rotY, 0.96f, 0.78f, 0.18f, 1f, 0.35f, tex = TexId.CARDBOARD_BOX)
                shader.drawMesh(MeshLibrary.unitCylinder, x - 0.58f, y + 0.20f, z + 0.52f, 0.38f, 0.14f, 0.38f, rotY, 0.12f, 0.14f, 0.16f, rotX = 90f, tex = TexId.RUBBER_CABLE)
                shader.drawMesh(MeshLibrary.unitCylinder, x + 0.58f, y + 0.20f, z + 0.52f, 0.38f, 0.14f, 0.38f, rotY, 0.12f, 0.14f, 0.16f, rotX = 90f, tex = TexId.RUBBER_CABLE)
            }
        }
    }

    /**
     * Smooth 3D catenary spline cable connecting two arbitrary world coordinates with natural gravity sag.
     */
    fun drawCatenarySpan3D(
        shader: GlShaderProgram,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        thickness: Float = 0.045f,
        r: Float = 0.10f, g: Float = 0.12f, b: Float = 0.16f,
        emissive: Float = 0f,
        lod: LodTier = LodTier.HIGH
    ) {
        val dx = x2 - x1
        val dy = y2 - y1
        val dz = z2 - z1
        val horiz = kotlin.math.sqrt(dx * dx + dz * dz).coerceAtLeast(0.05f)
        val totalLen = kotlin.math.sqrt(horiz * horiz + dy * dy).coerceAtLeast(0.05f)
        val yaw = -Math.toDegrees(kotlin.math.atan2(dz.toDouble(), dx.toDouble())).toFloat()
        val pitch = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), horiz.toDouble())).toFloat()
        shader.drawMesh(
            mesh = Asset3dManager.getMesh("catenary_cable", lod),
            tx = (x1 + x2) * 0.5f,
            ty = (y1 + y2) * 0.5f,
            tz = (z1 + z2) * 0.5f,
            sx = totalLen,
            sy = thickness,
            sz = thickness,
            rotY = yaw,
            r = r, g = g, b = b,
            emissive = emissive,
            rotZ = pitch,
            tex = TexId.RUBBER_CABLE
        )
    }

    /**
     * Lively lightweight Indonesian neighborhood street, houses, trees, passing sedans & pedestrians visible outside the workshop glass door/window.
     */
    fun drawExteriorNeighborhood3D(
        shader: GlShaderProgram,
        hw: Float,
        hd: Float,
        animTime: Float,
        minuteOfDay: Int,
        weather: WeatherType,
        graphicsQuality: Int,
        camX: Float,
        camZ: Float
    ) {
        val hour = minuteOfDay / 60f
        val isNight = hour >= 18f || hour < 6f
        val winGlow = if (isNight) 0.78f else if (weather.rainIntensity > 0.4f) 0.42f else 0.18f

        // Street asphalt & opposite sidewalk along the -X exterior frontage
        val roadX = -hw - 3.9f
        shader.drawMesh(MeshLibrary.unitCube, roadX, -0.10f, 0f, 4.1f, 0.16f, 24f, 0f, 0.84f, 0.85f, 0.88f, tex = TexId.ASPHALT, tileU = 2f, tileV = 10f, roughness = 0.72f)
        shader.drawMesh(MeshLibrary.unitCube, roadX - 3.2f, -0.06f, 0f, 2.5f, 0.22f, 24f, 0f, 0.26f, 0.48f, 0.28f, roughness = 0.88f)
        for (dz in -9..9 step 3) {
            shader.drawMesh(MeshLibrary.unitCube, roadX, -0.01f, dz.toFloat(), 0.14f, 0.01f, 1.35f, 0f, 0.94f, 0.86f, 0.28f)
        }

        // Exterior ISP poles & sagging catenary fiber wires visible past window/door
        val poleX = -hw - 2.15f
        for (pz in listOf(-6.2f, 0.9f, 7.6f)) {
            if (!Asset3dManager.shouldCullExterior(graphicsQuality, poleX, pz, camX, camZ)) {
                shader.drawMesh(MeshLibrary.unitCylinder, poleX, 2.0f, pz, 0.14f, 4.0f, 0.14f, 0f, 0.36f, 0.38f, 0.42f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, poleX + 0.06f, 2.65f, pz, 0.18f, 0.28f, 0.22f, 0f, 0.92f, 0.94f, 0.96f, tex = TexId.ODP_BOX_LABEL)
            }
        }
        drawCatenarySpan3D(shader, poleX, 3.85f, -6.2f, poleX, 3.85f, 0.9f, 0.045f, 0.10f, 0.12f, 0.16f)
        drawCatenarySpan3D(shader, poleX, 3.85f, 0.9f, poleX, 3.85f, 7.6f, 0.045f, 0.10f, 0.12f, 0.16f)

        // Neighboring Indonesian houses across the street (culled by graphicsQuality)
        val neighborDefs = listOf(
            Triple(-5.4f, Triple(0.92f, 0.88f, 0.80f), Triple(0.76f, 0.30f, 0.22f)),
            Triple(0.2f, Triple(0.84f, 0.90f, 0.94f), Triple(0.24f, 0.34f, 0.46f)),
            Triple(5.8f, Triple(0.94f, 0.84f, 0.68f), Triple(0.20f, 0.52f, 0.38f))
        )
        val houseX = roadX - 3.65f
        for ((nz, wallCol, roofCol) in neighborDefs) {
            if (!Asset3dManager.shouldCullExterior(graphicsQuality, houseX, nz, camX, camZ)) {
                shader.drawMesh(MeshLibrary.unitBeveledBox, houseX, 1.25f, nz, 2.6f, 2.5f, 3.0f, 0f, wallCol.first, wallCol.second, wallCol.third, tex = TexId.BRICK_WALL, tileU = 2f, tileV = 2f)
                shader.drawMesh(MeshLibrary.unitPrism, houseX, 3.05f, nz, 2.95f, 1.1f, 3.35f, 90f, roofCol.first, roofCol.second, roofCol.third, tex = TexId.ROOF_TILES)
                shader.drawMesh(MeshLibrary.unitCube, houseX + 1.32f, 1.35f, nz, 0.05f, 0.68f, 0.85f, 0f, 0.98f, 0.88f, 0.58f, 1f, winGlow)
            }
        }

        // Low-poly Neighborhood Trees with LOD switching
        val treeSpots = listOf(
            (roadX - 2.25f) to -2.6f,
            (roadX - 2.25f) to 3.0f,
            (roadX + 2.2f) to -hd - 2.1f
        )
        for ((tx, tz) in treeSpots) {
            if (!Asset3dManager.shouldCullExterior(graphicsQuality, tx, tz, camX, camZ)) {
                val lod = Asset3dManager.computeLod(graphicsQuality, tx, tz, camX, camZ)
                shader.drawMesh(MeshLibrary.unitCylinder, tx, 0.72f, tz, 0.24f, 1.44f, 0.24f, 0f, 0.48f, 0.30f, 0.18f, tex = TexId.WOOD_WARM)
                shader.drawMesh(Asset3dManager.getMesh("tree_canopy", lod), tx, 1.85f, tz, 1.55f, 1.45f, 1.55f, (animTime * 4f + tz) % 360f, 0.90f, 0.96f, 0.88f, tex = TexId.TREE_FOLIAGE)
            }
        }

        // Animated passing Sedan Cars along exterior street (when graphicsQuality >= 1 or 1 car on Low)
        val carCount = if (graphicsQuality == 0) 1 else 2
        val carColors = listOf(Triple(0.18f, 0.54f, 0.88f), Triple(0.84f, 0.26f, 0.24f))
        for (c in 0 until carCount) {
            val zTravel = -12f + ((animTime * (2.6f + c * 0.9f) + c * 11f) % 24f)
            val cx = roadX + if (c == 0) -0.82f else 0.82f
            val dirZ = if (c == 0) zTravel else -zTravel
            val yaw = if (c == 0) 270f else 90f
            if (!Asset3dManager.shouldCullExterior(graphicsQuality, cx, dirZ, camX, camZ)) {
                val lod = Asset3dManager.computeLod(graphicsQuality, cx, dirZ, camX, camZ)
                val col = carColors[c % carColors.size]
                shader.drawMesh(Asset3dManager.getMesh("car_sedan", lod), cx, 0.46f, dirZ, 1.65f, 0.74f, 0.88f, yaw, col.first, col.second, col.third, metallic = 0.45f, roughness = 0.32f)
                shader.drawMesh(MeshLibrary.unitCylinder, cx - 0.35f, 0.18f, dirZ + 0.45f, 0.28f, 0.12f, 0.28f, yaw, 0.10f, 0.12f, 0.15f, rotX = 90f)
                shader.drawMesh(MeshLibrary.unitCylinder, cx + 0.35f, 0.18f, dirZ - 0.45f, 0.28f, 0.12f, 0.28f, yaw, 0.10f, 0.12f, 0.15f, rotX = 90f)
                if (isNight || weather.rainIntensity > 0.4f) {
                    val beamZ = dirZ + if (c == 0) 0.86f else -0.86f
                    shader.drawMesh(MeshLibrary.unitSphere, cx, 0.38f, beamZ, 0.16f, 0.10f, 0.12f, 0f, 1.0f, 0.94f, 0.65f, 0.9f, 0.85f)
                }
            }
        }

        // Rear (-Z) neighborhood backyard lawn, fence, alley road, houses, ODP pole & trees visible through rear workshop window
        val rearZ = -hd - 3.6f
        shader.drawMesh(MeshLibrary.unitCube, 0f, -0.10f, -hd - 1.3f, hw * 2.4f, 0.16f, 2.4f, 0f, 0.28f, 0.50f, 0.30f, roughness = 0.88f)
        shader.drawMesh(MeshLibrary.unitCube, 0f, -0.10f, rearZ - 0.6f, hw * 2.6f, 0.16f, 3.2f, 0f, 0.82f, 0.84f, 0.88f, tex = TexId.ASPHALT, tileU = 8f, tileV = 2f, roughness = 0.74f)
        shader.drawMesh(MeshLibrary.unitBeveledBox, 0f, 0.42f, -hd - 2.35f, hw * 2.1f, 0.76f, 0.12f, 0f, 0.72f, 0.54f, 0.38f, tex = TexId.WOOD_WARM)

        val rearPoleX = -hw + 0.9f
        val rearPoleZ = -hd - 1.75f
        if (!Asset3dManager.shouldCullExterior(graphicsQuality, rearPoleX, rearPoleZ, camX, camZ)) {
            shader.drawMesh(MeshLibrary.unitCylinder, rearPoleX, 1.95f, rearPoleZ, 0.13f, 3.9f, 0.13f, 0f, 0.36f, 0.38f, 0.42f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
            shader.drawMesh(MeshLibrary.unitBeveledBox, rearPoleX, 2.55f, rearPoleZ + 0.08f, 0.22f, 0.26f, 0.16f, 0f, 0.92f, 0.94f, 0.96f, tex = TexId.ODP_BOX_LABEL)
            drawCatenarySpan3D(shader, rearPoleX, 3.65f, rearPoleZ, -hw + 0.9f, 2.75f, -hd, 0.04f, 0.10f, 0.12f, 0.16f)
        }

        val rearHouses = listOf(
            Triple(-2.4f, Triple(0.88f, 0.84f, 0.78f), Triple(0.68f, 0.28f, 0.22f)),
            Triple(2.4f, Triple(0.80f, 0.88f, 0.94f), Triple(0.22f, 0.36f, 0.50f))
        )
        for ((hx, wCol, rCol) in rearHouses) {
            val hz = rearZ - 4.1f
            if (!Asset3dManager.shouldCullExterior(graphicsQuality, hx, hz, camX, camZ)) {
                shader.drawMesh(MeshLibrary.unitBeveledBox, hx, 1.25f, hz, 3.0f, 2.5f, 2.5f, 0f, wCol.first, wCol.second, wCol.third, tex = TexId.BRICK_WALL, tileU = 2f, tileV = 2f)
                shader.drawMesh(MeshLibrary.unitPrism, hx, 3.05f, hz, 3.35f, 1.1f, 2.85f, 0f, rCol.first, rCol.second, rCol.third, tex = TexId.ROOF_TILES)
                shader.drawMesh(MeshLibrary.unitCube, hx, 1.35f, hz + 1.28f, 0.85f, 0.68f, 0.05f, 0f, 0.98f, 0.88f, 0.58f, 1f, winGlow)
            }
        }

        for (tx in listOf(-3.2f, 0.2f, 3.4f)) {
            val tz = -hd - 2.0f
            if (!Asset3dManager.shouldCullExterior(graphicsQuality, tx, tz, camX, camZ)) {
                val lod = Asset3dManager.computeLod(graphicsQuality, tx, tz, camX, camZ)
                shader.drawMesh(MeshLibrary.unitCylinder, tx, 0.70f, tz, 0.22f, 1.40f, 0.22f, 0f, 0.48f, 0.30f, 0.18f, tex = TexId.WOOD_WARM)
                shader.drawMesh(Asset3dManager.getMesh("tree_canopy", lod), tx, 1.80f, tz, 1.45f, 1.35f, 1.45f, (animTime * 3.5f + tx) % 360f, 0.88f, 0.96f, 0.86f, tex = TexId.TREE_FOLIAGE)
            }
        }

        // Animated strolling neighborhood pedestrian on the front sidewalk
        val pedZ = -4.5f + ((animTime * 1.15f) % 9.0f)
        val pedX = -hw - 1.10f
        if (!Asset3dManager.shouldCullExterior(graphicsQuality, pedX, pedZ, camX, camZ)) {
            val stride = sin(animTime * 5.2f) * 18f
            shader.drawMesh(MeshLibrary.meshLimbTapered, pedX - 0.08f, 0.28f, pedZ, 0.13f, 0.52f, 0.13f, 0f, 0.18f, 0.24f, 0.36f, rotX = stride)
            shader.drawMesh(MeshLibrary.meshLimbTapered, pedX + 0.08f, 0.28f, pedZ, 0.13f, 0.52f, 0.13f, 0f, 0.18f, 0.24f, 0.36f, rotX = -stride)
            shader.drawMesh(MeshLibrary.meshHumanTorso, pedX, 0.82f, pedZ, 0.38f, 0.52f, 0.24f, 0f, 0.16f, 0.62f, 0.88f, tex = TexId.FABRIC_WEAVE)
            shader.drawMesh(MeshLibrary.meshHumanHead, pedX, 1.24f, pedZ, 0.26f, 0.28f, 0.26f, 0f, 0.90f, 0.73f, 0.59f, tex = TexId.SKIN_TONE)
        }
    }
}
