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

        // 5. Back Wall (-Z): Office Section + Red-Brick ISP Technician Bay + Architectural Divider
        val leftSpan = w * 0.55f
        val rightSpan = w - leftSpan
        shader.drawMesh(MeshLibrary.unitCube, -hw + leftSpan * 0.5f, 1.45f, -hd, leftSpan, 2.9f, 0.18f, 0f, wallR, wallG, wallB, roughness = 0.75f)
        shader.drawMesh(MeshLibrary.unitCube, hw - rightSpan * 0.5f, 1.45f, -hd, rightSpan, 2.9f, 0.18f, 0f, 0.94f, 0.94f, 0.94f, tex = TexId.BRICK_WALL, tileU = 2.8f, tileV = 2.2f, roughness = 0.86f)
        // Workshop pillar / half-divider between admin & service bench
        shader.drawMesh(MeshLibrary.unitBeveledBox, 0.45f, 1.45f, -hd + 0.22f, 0.24f, 2.9f, 0.44f, 0f, 0.30f, 0.36f, 0.44f, tex = TexId.BRUSHED_METAL, roughness = 0.45f, metallic = 0.6f)

        // 6. Wall Details: AC Unit, Whiteboard Schedule, Analog Clock, ISP Posters, Tool Pegboard, Spinning Ceiling Fan
        // AC Unit
        shader.drawMesh(MeshLibrary.unitBeveledBox, -hw + 1.4f, 2.52f, -hd + 0.18f, 1.18f, 0.28f, 0.24f, 0f, 0.94f, 0.95f, 0.96f, tex = TexId.PLASTIC_ROUGH, roughness = 0.42f)
        // Whiteboard / Tech Shift Schedule
        shader.drawMesh(MeshLibrary.unitBeveledBox, -1.1f, 1.85f, -hd + 0.12f, 1.65f, 0.92f, 0.06f, 0f, 0.92f, 0.94f, 0.96f, tex = TexId.DECALS_ISP, roughness = 0.35f)
        // ISP Promotional Posters on Brick Wall
        shader.drawMesh(MeshLibrary.unitCube, 1.25f, 2.10f, -hd + 0.11f, 0.64f, 0.82f, 0.03f, 0f, 0.95f, 0.95f, 0.95f, tex = TexId.DECALS_ISP, roughness = 0.5f)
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
                shader.drawMesh(MeshLibrary.unitRoundedBox, x, 0.46f, z + 0.52f, 0.48f, 0.10f, 0.46f, rot, 0.18f, 0.26f, 0.40f, tex = TexId.FABRIC_WEAVE)
                shader.drawMesh(MeshLibrary.unitRoundedBox, x, 0.82f, z + 0.72f, 0.44f, 0.58f, 0.10f, rot, 0.16f, 0.44f, 0.80f, tex = TexId.FABRIC_WEAVE)
            }
            FurnitureType.REPAIR_BENCH -> {
                // Indonesian ISP Tech Bench: Solid timber top, steel frame, ESD Mat, solder station, router, parts tray & mug
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.76f, z, type.width, 0.09f, type.depth, rot, 0.84f, 0.68f, 0.48f, tex = TexId.WOOD_WARM, tileU = 2f, tileV = 1f, roughness = 0.58f)
                shader.drawMesh(MeshLibrary.unitCube, x - type.width * 0.42f, 0.38f, z, 0.10f, 0.76f, type.depth * 0.85f, rot, 0.68f, 0.50f, 0.32f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitCube, x + type.width * 0.42f, 0.38f, z, 0.10f, 0.76f, type.depth * 0.85f, rot, 0.68f, 0.50f, 0.32f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitCube, x, 0.815f, z, type.width * 0.58f, 0.02f, type.depth * 0.66f, rot, 0.90f, 0.96f, 0.90f, tex = TexId.ESD_MAT, tileU = 2f, tileV = 2f, roughness = 0.78f)
                // Router under service + blinking LEDs
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.87f, z, 0.38f, 0.09f, 0.25f, rot, 0.14f, 0.18f, 0.26f, tex = TexId.PLASTIC_ROUGH)
                shader.drawMesh(MeshLibrary.unitCylinder, x - 0.12f, 0.98f, z - 0.08f, 0.03f, 0.18f, 0.03f, rot, 0.1f, 0.12f, 0.16f)
                shader.drawMesh(MeshLibrary.unitCylinder, x + 0.12f, 0.98f, z - 0.08f, 0.03f, 0.18f, 0.03f, rot, 0.1f, 0.12f, 0.16f)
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
                    shader.drawMesh(MeshLibrary.unitRoundedBox, ox, 0.42f, oz, 0.44f, 0.07f, 0.44f, rot, 0.56f, 0.42f, 0.30f, tex = TexId.FABRIC_WEAVE)
                    shader.drawMesh(MeshLibrary.unitRoundedBox, ox, 0.68f, oz, 0.44f, 0.46f, 0.08f, rot, 0.56f, 0.42f, 0.30f, tex = TexId.FABRIC_WEAVE)
                    shader.drawMesh(MeshLibrary.unitCylinder, ox, 0.21f, oz, 0.34f, 0.42f, 0.34f, rot, 0.20f, 0.22f, 0.28f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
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
                shader.drawMesh(MeshLibrary.unitSphere, x, 0.68f, z, 0.54f, 0.56f, 0.54f, sway, 0.18f, 0.64f, 0.30f, tex = TexId.FABRIC_WEAVE)
                shader.drawMesh(MeshLibrary.unitSphere, x + 0.12f, 0.88f, z - 0.08f, 0.38f, 0.42f, 0.38f, -sway, 0.24f, 0.76f, 0.36f, tex = TexId.FABRIC_WEAVE)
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
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.26f, z, type.width, 0.36f, 0.75f, rot, 0.22f, 0.50f, 0.76f, tex = TexId.FABRIC_WEAVE)
                shader.drawMesh(MeshLibrary.unitRoundedBox, x, 0.60f, z - 0.28f, type.width, 0.48f, 0.18f, rot, 0.18f, 0.42f, 0.68f, tex = TexId.FABRIC_WEAVE)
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
        }
    }

    /**
     * Anatomically proportioned 3D Rigged Technician Hand + Forearm + Articulated Fingers + Active Tool.
     */
    fun drawRiggedHand3D(
        shader: GlShaderProgram,
        isRightHand: Boolean,
        baseX: Float,
        baseY: Float,
        baseZ: Float,
        yaw: Float,
        gripCurl: Float, // 0f = open relaxed, 1f = gripping tool tightly
        tool: WorkbenchTool?,
        animTime: Float
    ) {
        val dir = if (isRightHand) 1f else -1f
        val skinR = 0.90f; val skinG = 0.73f; val skinB = 0.59f

        // Forearm with blue Nayrex technician cuff
        shader.drawMesh(MeshLibrary.unitCapsule, baseX + dir * 0.22f, baseY - 0.04f, baseZ + 0.36f, 0.17f, 0.42f, 0.17f, yaw, skinR * 0.96f, skinG * 0.96f, skinB * 0.96f, rotX = 68f, tex = TexId.SKIN_TONE, roughness = 0.65f)
        shader.drawMesh(MeshLibrary.unitCylinder, baseX + dir * 0.26f, baseY - 0.08f, baseZ + 0.48f, 0.19f, 0.14f, 0.19f, yaw, 0.10f, 0.38f, 0.76f, rotX = 68f, tex = TexId.FABRIC_WEAVE)

        // Wrist & Anatomical Beveled Palm
        shader.drawMesh(MeshLibrary.unitSphere, baseX + dir * 0.08f, baseY + 0.01f, baseZ + 0.15f, 0.14f, 0.10f, 0.14f, yaw, skinR, skinG, skinB, tex = TexId.SKIN_TONE)
        shader.drawMesh(MeshLibrary.unitBeveledBox, baseX, baseY + 0.04f, baseZ + 0.04f, 0.16f, 0.07f, 0.18f, yaw, skinR, skinG, skinB, tex = TexId.SKIN_TONE, roughness = 0.62f)

        // Thumb (2 segments)
        val thumbIn = gripCurl * 24f
        shader.drawMesh(MeshLibrary.unitCapsule, baseX - dir * 0.08f, baseY + 0.03f, baseZ + 0.03f, 0.044f, 0.09f, 0.044f, yaw + dir * (28f + thumbIn), skinR, skinG, skinB, rotX = 52f, tex = TexId.SKIN_TONE)
        shader.drawMesh(MeshLibrary.unitCapsule, baseX - dir * 0.11f, baseY + 0.01f, baseZ - 0.03f, 0.038f, 0.075f, 0.038f, yaw + dir * (14f + thumbIn), skinR, skinG, skinB, rotX = 72f, tex = TexId.SKIN_TONE)

        // 4 Articulated Fingers (Index, Middle, Ring, Pinky) with proximal + distal phalanx & fingernail
        val fingerLengths = floatArrayOf(0.085f, 0.095f, 0.088f, 0.072f)
        val fingerCurlDeg = 28f + gripCurl * 54f
        for (f in 0 until 4) {
            val fx = baseX + (-0.054f + f * 0.036f)
            val fLen = fingerLengths[f]
            // Proximal segment
            shader.drawMesh(MeshLibrary.unitCapsule, fx, baseY + 0.045f, baseZ - 0.06f, 0.033f, fLen, 0.033f, yaw, skinR, skinG, skinB, rotX = 75f + fingerCurlDeg * 0.5f, tex = TexId.SKIN_TONE)
            // Distal segment + nail
            val tipDrop = 0.02f + gripCurl * 0.045f
            shader.drawMesh(MeshLibrary.unitCapsule, fx, baseY + 0.03f - tipDrop, baseZ - 0.115f, 0.029f, fLen * 0.8f, 0.029f, yaw, skinR * 0.98f, skinG * 0.98f, skinB * 0.98f, rotX = 95f + fingerCurlDeg, tex = TexId.SKIN_TONE)
            shader.drawMesh(MeshLibrary.unitCube, fx, baseY + 0.04f - tipDrop, baseZ - 0.135f, 0.020f, 0.012f, 0.022f, yaw, 0.96f, 0.86f, 0.82f, roughness = 0.3f)
        }

        // Held Precision 3D Tool
        val tx = baseX - dir * 0.04f
        val ty = baseY + 0.01f
        val tz = baseZ - 0.08f
        when (tool) {
            WorkbenchTool.OBENG -> {
                shader.drawMesh(MeshLibrary.unitCapsule, tx, ty + 0.04f, tz, 0.065f, 0.22f, 0.065f, yaw, 0.94f, 0.64f, 0.14f, rotX = 54f, tex = TexId.PLASTIC_ROUGH)
                shader.drawMesh(MeshLibrary.unitCylinder, tx - dir * 0.05f, ty - 0.05f, tz - 0.14f, 0.024f, 0.28f, 0.024f, yaw, 0.85f, 0.88f, 0.92f, rotX = 54f, tex = TexId.BRUSHED_METAL, metallic = 0.85f)
            }
            WorkbenchTool.CRIMPING -> {
                // Dual hinged handles (red/blue) + steel crimping head
                val squeeze = abs(sin(animTime * 4f)) * 10f
                shader.drawMesh(MeshLibrary.unitCapsule, tx - 0.03f, ty + 0.03f, tz + 0.02f, 0.04f, 0.22f, 0.04f, yaw + 12f - squeeze, 0.88f, 0.20f, 0.22f, rotX = 65f)
                shader.drawMesh(MeshLibrary.unitCapsule, tx + 0.03f, ty + 0.03f, tz + 0.02f, 0.04f, 0.22f, 0.04f, yaw - 12f + squeeze, 0.16f, 0.52f, 0.88f, rotX = 65f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, tx, ty - 0.02f, tz - 0.14f, 0.08f, 0.05f, 0.16f, yaw, 0.26f, 0.30f, 0.36f, tex = TexId.BRUSHED_METAL, metallic = 0.85f)
            }
            WorkbenchTool.SOLDER -> {
                // Soldering iron handle + ceramic barrel + hot glowing brass/copper tip
                shader.drawMesh(MeshLibrary.unitCapsule, tx, ty + 0.05f, tz + 0.02f, 0.055f, 0.24f, 0.055f, yaw, 0.12f, 0.62f, 0.94f, rotX = 50f)
                shader.drawMesh(MeshLibrary.unitCylinder, tx - dir * 0.04f, ty - 0.02f, tz - 0.12f, 0.028f, 0.22f, 0.028f, yaw, 0.82f, 0.86f, 0.90f, rotX = 50f, tex = TexId.BRUSHED_METAL, metallic = 0.9f)
                shader.drawMesh(MeshLibrary.unitCone, tx - dir * 0.07f, ty - 0.08f, tz - 0.21f, 0.026f, 0.08f, 0.026f, yaw, 1.0f, 0.64f, 0.22f, emissive = 0.85f, rotX = 50f)
            }
            WorkbenchTool.MULTIMETER -> {
                val probeColor = if (isRightHand) Triple(0.88f, 0.18f, 0.18f) else Triple(0.16f, 0.18f, 0.22f)
                shader.drawMesh(MeshLibrary.unitCylinder, tx, ty + 0.02f, tz - 0.04f, 0.036f, 0.26f, 0.036f, yaw, probeColor.first, probeColor.second, probeColor.third, rotX = 56f)
                shader.drawMesh(MeshLibrary.unitCone, tx - dir * 0.03f, ty - 0.07f, tz - 0.16f, 0.018f, 0.10f, 0.018f, yaw, 0.92f, 0.92f, 0.88f, rotX = 56f, metallic = 0.9f)
            }
            WorkbenchTool.CLEAVER -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, tx, ty + 0.01f, tz - 0.06f, 0.14f, 0.07f, 0.18f, yaw, 0.14f, 0.44f, 0.82f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
                shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.05f, tz - 0.06f, 0.10f, 0.02f, 0.12f, yaw, 0.20f, 0.92f, 0.78f, emissive = 0.35f)
            }
            WorkbenchTool.BRUSH -> {
                shader.drawMesh(MeshLibrary.unitCapsule, tx, ty + 0.04f, tz, 0.05f, 0.22f, 0.05f, yaw, 0.78f, 0.56f, 0.32f, rotX = 56f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitBeveledBox, tx - dir * 0.04f, ty - 0.04f, tz - 0.13f, 0.09f, 0.04f, 0.12f, yaw, 0.94f, 0.92f, 0.84f, tex = TexId.FABRIC_WEAVE)
            }
            null -> Unit
        }
    }

    /**
     * Detailed 3D workbench hardware & disassembly view.
     */
    fun drawHardwareDevice3D(
        shader: GlShaderProgram,
        deviceKind: String, // ROUTER, ONT, SWITCH, ACCESS_POINT, LAPTOP, CABLE_TESTER, CABLE_ZOOM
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
                shader.drawMesh(MeshLibrary.unitCube, tx - 0.28f * scale, ty - 0.03f * scale, tz + 0.38f * scale, 0.14f * scale, 0.10f * scale, 0.04f * scale, rotY, 0.12f, 0.86f, 0.38f)
                shader.drawMesh(MeshLibrary.unitCube, tx, ty - 0.03f * scale, tz + 0.38f * scale, 0.16f * scale, 0.10f * scale, 0.04f * scale, rotY, 0.15f, 0.55f, 0.95f)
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
                // Multi-Part Flagship ISP Dual-Band WiFi 6 Router with full interactive disassembly!
                val isLidOpen = coverOpen || repairWork.lidRemoved
                shader.drawMesh(MeshLibrary.unitBeveledBox, tx, ty, tz, 1.40f * scale, 0.24f * scale, 0.94f * scale, rotY, 0.13f, 0.16f, 0.22f, tex = TexId.PLASTIC_ROUGH, roughness = 0.52f)
                if (isLidOpen) {
                    // Internal Textured PCB + Copper Heatsink + Main SoC + Capacitors (damaged vs fixed!)
                    shader.drawMesh(MeshLibrary.unitBeveledBox, tx, ty + 0.13f * scale, tz, 1.24f * scale, 0.04f * scale, 0.80f * scale, rotY, 0.94f, 0.98f, 0.94f, tex = TexId.PCB_BOARD, roughness = 0.35f)
                    shader.drawMesh(MeshLibrary.unitBeveledBox, tx - 0.20f * scale, ty + 0.19f * scale, tz, 0.36f * scale, 0.09f * scale, 0.36f * scale, rotY, 0.86f, 0.66f, 0.22f, tex = TexId.BRUSHED_METAL, metallic = 0.85f)
                    // 2 Electrolytic Capacitors + RF Shield
                    val isFaultyCap = (deviceCondition == DeviceCondition.FAULTY_COMPONENT && !repairWork.componentReplaced)
                    shader.drawMesh(MeshLibrary.unitCylinder, tx + 0.28f * scale, ty + 0.19f * scale, tz + 0.12f * scale, 0.13f * scale, 0.14f * scale, 0.13f * scale, rotY, if (isFaultyCap) 0.22f else 0.12f, if (isFaultyCap) 0.16f else 0.68f, if (isFaultyCap) 0.14f else 0.92f, emissive = if (isFaultyCap) blink * 0.45f else 0f)
                    shader.drawMesh(MeshLibrary.unitCylinder, tx + 0.12f * scale, ty + 0.19f * scale, tz - 0.16f * scale, 0.11f * scale, 0.12f * scale, 0.11f * scale, rotY, 0.18f, 0.24f, 0.32f)
                    shader.drawMesh(MeshLibrary.unitBeveledBox, tx - 0.36f * scale, ty + 0.17f * scale, tz - 0.18f * scale, 0.26f * scale, 0.05f * scale, 0.24f * scale, rotY, 0.78f, 0.82f, 0.86f, tex = TexId.BRUSHED_METAL, metallic = 0.82f)

                    // Dust patches when dirty & not cleaned yet
                    if ((deviceCondition == DeviceCondition.DIRTY || deviceCondition == DeviceCondition.FAULTY_COMPONENT) && !repairWork.dustCleaned) {
                        shader.drawMesh(MeshLibrary.unitSphere, tx + 0.08f * scale, ty + 0.16f * scale, tz + 0.04f * scale, 0.34f * scale, 0.04f * scale, 0.28f * scale, rotY, 0.64f, 0.60f, 0.54f, 0.82f, roughness = 0.95f)
                        shader.drawMesh(MeshLibrary.unitSphere, tx - 0.30f * scale, ty + 0.20f * scale, tz + 0.16f * scale, 0.24f * scale, 0.04f * scale, 0.22f * scale, rotY, 0.62f, 0.58f, 0.52f, 0.78f, roughness = 0.95f)
                    }

                    // Detached Upper Shell placed neatly beside the router!
                    shader.drawMesh(MeshLibrary.unitBeveledBox, tx + 1.05f * scale, ty + 0.02f * scale, tz - 0.12f * scale, 1.18f * scale, 0.06f * scale, 0.82f * scale, rotY - 18f, 0.18f, 0.24f, 0.34f, tex = TexId.PLASTIC_ROUGH)
                } else {
                    shader.drawMesh(MeshLibrary.unitBeveledBox, tx, ty + 0.15f * scale, tz, 1.36f * scale, 0.06f * scale, 0.90f * scale, rotY, 0.18f, 0.24f, 0.34f, tex = TexId.PLASTIC_ROUGH)
                    shader.drawMesh(MeshLibrary.unitCube, tx, ty + 0.18f * scale, tz + 0.10f * scale, 0.90f * scale, 0.02f * scale, 0.06f * scale, rotY, 0.06f, 0.78f, 1.0f, 1f, 0.45f)
                    // 4 Corner Brass Screws (hide as removed)
                    val screwOffsets = listOf(-0.56f to -0.34f, 0.56f to -0.34f, -0.56f to 0.34f, 0.56f to 0.34f)
                    screwOffsets.forEachIndexed { idx, (sxOff, szOff) ->
                        if (idx >= repairWork.screwsRemoved) {
                            shader.drawMesh(MeshLibrary.unitCylinder, tx + sxOff * scale, ty + 0.185f * scale, tz + szOff * scale, 0.05f * scale, 0.02f * scale, 0.05f * scale, rotY, 0.92f, 0.78f, 0.32f, metallic = 0.85f)
                        }
                    }
                }

                // 4 Articulated Dual-Band Antennas
                val antTilt = (1f - signalQuality) * 42f
                val antPositions = listOf(-0.56f, -0.20f, 0.20f, 0.56f)
                for ((idx, ax) in antPositions.withIndex()) {
                    val tilt = if (idx % 2 == 0) antTilt else -antTilt
                    shader.drawMesh(MeshLibrary.unitCapsule, tx + ax * scale, ty + 0.44f * scale, tz - 0.44f * scale, 0.075f * scale, 0.66f * scale, 0.075f * scale, rotY, 0.10f, 0.12f, 0.18f, rotX = tilt, tex = TexId.PLASTIC_ROUGH)
                }

                // Glowing Status LEDs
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
}
