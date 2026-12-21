package com.example.engine3d

import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.model.*
import java.nio.FloatBuffer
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
    private val glbTexHandles = HashMap<String, Int>()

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

            float rawDiff = max(dot(N, L), 0.0);
            // Soft stylized key/fill hemisphere shading inspired by clean diorama workshop visuals
            float diff = smoothstep(0.02, 0.95, rawDiff) * 0.72 + rawDiff * 0.28;
            vec3 fillDir = normalize(vec3(-0.65, 0.55, -0.50));
            float fillDiff = max(dot(N, fillDir), 0.0) * 0.24;
            float hemi = 0.5 + 0.5 * N.y;

            float effRough = clamp(uRoughness - uWetness * 0.38, 0.08, 0.96);
            float shininess = mix(96.0, 10.0, effRough);
            vec3 H = normalize(L + V);
            float specTerm = pow(max(dot(N, H), 0.0), shininess) * mix(0.70, 0.10, effRough);
            vec3 specColor = mix(vec3(1.0), baseColor, uMetallic) * specTerm * (1.0 + uWetness * 0.85);

            float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0) * (0.16 + 0.26 * uWetness + 0.18 * uMetallic);

            float wallAo = 1.0;
            if (vWorldPos.y < 0.42 && (vWorldPos.z < -2.1 || vWorldPos.x < -2.7)) {
                wallAo = mix(0.76, 1.0, clamp(vWorldPos.y / 0.42, 0.0, 1.0));
            }
            vec3 darkAlbedo = baseColor * (1.0 - uWetness * 0.12);
            vec3 keyCol = vec3(1.02, 0.99, 0.94);
            vec3 skyFillCol = vec3(0.78, 0.88, 1.02);
            vec3 diffuseContrib = darkAlbedo * (uAmbient + keyCol * 0.74 * diff + skyFillCol * fillDiff + skyFillCol * 0.18 * hemi) * wallAo;
            vec3 lit = diffuseContrib + specColor + darkAlbedo * uEmissive + skyFillCol * vec3(fresnel * 0.58);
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
        try {
            if (GlbAssetRegistry.isInitialized()) GlbAssetRegistry.prewarmCoreModels()
        } catch (_: Throwable) {
        }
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

        if (a < 0.99f) {
            GLES20.glDepthMask(false)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
            GLES20.glDepthMask(true)
        } else {
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        }
    }

    private fun getOrUploadGlbTexture(image: GlbImageAsset): Int {
        glbTexHandles[image.idKey]?.let { if (it != 0) return it }
        val bmp = image.bitmap ?: return 0
        val arr = IntArray(1)
        GLES20.glGenTextures(1, arr, 0)
        val handle = arr[0]
        if (handle != 0) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, handle)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            glbTexHandles[image.idKey] = handle
        }
        return handle
    }

    private val tmpJointWorld = FloatArray(16)
    private val tmpFinalModel = FloatArray(16)

    fun drawGlbModel(
        model: GlbModelData,
        tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float = sx, sz: Float = sx,
        rotY: Float = 0f,
        rotX: Float = 0f,
        rotZ: Float = 0f,
        tintR: Float = 1f, tintG: Float = 1f, tintB: Float = 1f, tintA: Float = 1f,
        emissiveBoost: Float = 0f,
        preMatrix: FloatArray? = null,
        fallbackTex: TexId = TexId.NONE
    ) {
        if (program == 0 || model.subMeshes.isEmpty()) return
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
        if (preMatrix != null) {
            Matrix.multiplyMM(tmpFinalModel, 0, modelMatrix, 0, preMatrix, 0)
            System.arraycopy(tmpFinalModel, 0, modelMatrix, 0, 16)
        }
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(uMvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModelHandle, 1, false, modelMatrix, 0)

        for (sm in model.subMeshes) {
            if (sm.vertexCount <= 0) continue
            val m = sm.material
            val r = (m.baseColor[0] * tintR).coerceIn(0f, 1f)
            val g = (m.baseColor[1] * tintG).coerceIn(0f, 1f)
            val b = (m.baseColor[2] * tintB).coerceIn(0f, 1f)
            val a = (m.baseColor[3] * tintA).coerceIn(0f, 1f)
            val em = (maxOf(m.emissive[0], m.emissive[1], m.emissive[2]) + emissiveBoost).coerceIn(0f, 1f)

            GLES20.glUniform4f(uColorHandle, r, g, b, a)
            GLES20.glUniform1f(uEmissiveHandle, em)
            GLES20.glUniform1f(uRoughnessHandle, m.roughness.coerceIn(0.06f, 0.98f))
            GLES20.glUniform1f(uMetallicHandle, m.metallic.coerceIn(0f, 1f))

            val imgAsset = model.images.getOrNull(m.baseColorImageIndex)
            val texHandle = if (imgAsset?.bitmap != null) getOrUploadGlbTexture(imgAsset) else 0
            if (texHandle != 0) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texHandle)
                GLES20.glUniform1i(uTexSamplerHandle, 0)
                GLES20.glUniform1f(uUseTexHandle, 1f)
                GLES20.glUniform2f(uTexTileHandle, 1f, 1f)
            } else if (fallbackTex != TexId.NONE) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.getHandle(fallbackTex))
                GLES20.glUniform1i(uTexSamplerHandle, 0)
                GLES20.glUniform1f(uUseTexHandle, 1f)
                GLES20.glUniform2f(uTexTileHandle, 1f, 1f)
            } else {
                GLES20.glUniform1f(uUseTexHandle, 0f)
                GLES20.glUniform2f(uTexTileHandle, 1f, 1f)
            }

            if (m.doubleSided) GLES20.glDisable(GLES20.GL_CULL_FACE) else GLES20.glDisable(GLES20.GL_CULL_FACE)

            val buf = sm.interleavedBuffer
            buf.position(0)
            GLES20.glEnableVertexAttribArray(aPosHandle)
            GLES20.glVertexAttribPointer(aPosHandle, 3, GLES20.GL_FLOAT, false, MeshLibrary.STRIDE_BYTES, buf)

            buf.position(3)
            GLES20.glEnableVertexAttribArray(aNormalHandle)
            GLES20.glVertexAttribPointer(aNormalHandle, 3, GLES20.GL_FLOAT, false, MeshLibrary.STRIDE_BYTES, buf)

            buf.position(6)
            GLES20.glEnableVertexAttribArray(aTexCoordHandle)
            GLES20.glVertexAttribPointer(aTexCoordHandle, 2, GLES20.GL_FLOAT, false, MeshLibrary.STRIDE_BYTES, buf)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, sm.vertexCount)
        }
    }

    fun drawSkinnedGlbCharacter(
        sorted: GlbAnimator.SortedCharacterGeometry,
        buf: FloatBuffer,
        tx: Float, ty: Float, tz: Float,
        scale: Float,
        rotY: Float,
        matInstance: CharacterMaterialInstance
    ) {
        if (program == 0 || sorted.vertexCount <= 0) return
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(uMvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModelHandle, 1, false, modelMatrix, 0)
        GLES20.glUniform1f(uEmissiveHandle, 0f)
        GLES20.glUniform1f(uMetallicHandle, 0.04f)
        GLES20.glUniform1f(uUseTexHandle, 0f)
        GLES20.glUniform2f(uTexTileHandle, 1f, 1f)

        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPosHandle)
        GLES20.glVertexAttribPointer(aPosHandle, 3, GLES20.GL_FLOAT, false, MeshLibrary.STRIDE_BYTES, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNormalHandle)
        GLES20.glVertexAttribPointer(aNormalHandle, 3, GLES20.GL_FLOAT, false, MeshLibrary.STRIDE_BYTES, buf)

        buf.position(6)
        GLES20.glEnableVertexAttribArray(aTexCoordHandle)
        GLES20.glVertexAttribPointer(aTexCoordHandle, 2, GLES20.GL_FLOAT, false, MeshLibrary.STRIDE_BYTES, buf)

        for (slice in sorted.slices) {
            val col = matInstance.colorFor(slice.zone)
            val rough = matInstance.roughnessFor(slice.zone)
            GLES20.glUniform4f(uColorHandle, col.first, col.second, col.third, 1f)
            GLES20.glUniform1f(uRoughnessHandle, rough)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, slice.startVertex, slice.vertexCount)
        }
    }

    fun drawSkinnedGlbHand(
        subMesh: GlbSubMesh,
        buf: FloatBuffer,
        tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float = sx, sz: Float = sx,
        rotY: Float = 0f,
        rotX: Float = 0f,
        rotZ: Float = 0f,
        skinR: Float = 0.90f, skinG: Float = 0.73f, skinB: Float = 0.59f
    ) {
        if (program == 0 || subMesh.vertexCount <= 0) return
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(uMvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModelHandle, 1, false, modelMatrix, 0)
        GLES20.glUniform4f(uColorHandle, skinR, skinG, skinB, 1f)
        GLES20.glUniform1f(uEmissiveHandle, 0f)
        GLES20.glUniform1f(uRoughnessHandle, 0.58f)
        GLES20.glUniform1f(uMetallicHandle, 0.02f)
        GLES20.glUniform1f(uUseTexHandle, 0f)

        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPosHandle)
        GLES20.glVertexAttribPointer(aPosHandle, 3, GLES20.GL_FLOAT, false, MeshLibrary.STRIDE_BYTES, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNormalHandle)
        GLES20.glVertexAttribPointer(aNormalHandle, 3, GLES20.GL_FLOAT, false, MeshLibrary.STRIDE_BYTES, buf)

        buf.position(6)
        GLES20.glEnableVertexAttribArray(aTexCoordHandle)
        GLES20.glVertexAttribPointer(aTexCoordHandle, 2, GLES20.GL_FLOAT, false, MeshLibrary.STRIDE_BYTES, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, subMesh.vertexCount)
    }
}

object Model3dDrawer {

    private val handScratch = GlbAnimator.SkinnedPoseScratch(maxNodes = 40, maxVerts = 2048, maxJoints = 32)
    private val extCharScratch = GlbAnimator.SkinnedPoseScratch(maxNodes = 64, maxVerts = 2048, maxJoints = 64)
    private val fanBladeMatrix = FloatArray(16)
    private val rightHandPreMatrix = FloatArray(16)
    private val rightHandArmMatrix = FloatArray(16)

    private fun drawKipasAngin3D(
        shader: GlShaderProgram,
        x: Float,
        y: Float,
        z: Float,
        rotY: Float,
        targetHeight: Float = 1.12f,
        animTime: Float = 0f
    ) {
        val fanBody = GlbAssetRegistry.getFanBodyModel()
        if (fanBody != null) {
            val fs = targetHeight / fanBody.sizeY
            val facingYaw = rotY + 90f // kipas_angin.glb faces -X in rest space
            shader.drawGlbModel(fanBody, x, y, z, fs, fs, fs, rotY = facingYaw)
            val fanBlades = GlbAssetRegistry.getFanBladesModel()
            if (fanBlades != null) {
                // Scale inside preMatrix BEFORE translations because drawGlbModel applies sx,sy,sz after preMatrix
                val fanSpin = (animTime * 680f) % 360f
                Matrix.setIdentityM(fanBladeMatrix, 0)
                Matrix.scaleM(fanBladeMatrix, 0, fs, fs, fs)
                Matrix.translateM(fanBladeMatrix, 0, 0f, 9.420f, 0f)
                Matrix.rotateM(fanBladeMatrix, 0, fanSpin, 1f, 0f, 0f)
                Matrix.translateM(fanBladeMatrix, 0, 0f, -10.4484f, 0.04379f)
                shader.drawGlbModel(fanBlades, x, y, z, 1f, 1f, 1f, rotY = facingYaw, preMatrix = fanBladeMatrix)
            }
            val radY = Math.toRadians(rotY.toDouble()).toFloat()
            val ledX = x + sin(radY) * 0.055f
            val ledZ = z + cos(radY) * 0.055f
            val pulse = 0.72f + 0.25f * sin(animTime * 4.5f)
            shader.drawMesh(MeshLibrary.unitSphere, ledX, y + targetHeight * 0.46f, ledZ, 0.032f, 0.032f, 0.032f, 0f, 0.12f, 0.96f, 0.44f, emissive = pulse)
        } else {
            shader.drawMesh(MeshLibrary.unitCylinder, x, y + 0.05f, z, 0.42f, 0.08f, 0.42f, 0f, 0.84f, 0.86f, 0.90f, tex = TexId.BRUSHED_METAL)
            shader.drawMesh(MeshLibrary.unitCylinder, x, y + 0.65f, z, 0.08f, 1.15f, 0.08f, 0f, 0.80f, 0.84f, 0.88f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
            val fanSpin = (animTime * 540f) % 360f
            shader.drawMesh(MeshLibrary.unitCylinder, x, y + 1.32f, z + 0.04f, 0.48f, 0.48f, 0.14f, rotY + fanSpin, 0.42f, 0.76f, 0.94f)
        }
    }

    private fun drawWallClock3D(
        shader: GlShaderProgram,
        x: Float,
        y: Float,
        z: Float,
        rotY: Float,
        diameter: Float,
        minuteOfDay: Int,
        animTime: Float
    ) {
        val glbClock = GlbAssetRegistry.getWallClockBodyModel()
        if (glbClock != null) {
            val cs = diameter / glbClock.sizeX
            shader.drawGlbModel(glbClock, x, y, z, cs, cs, cs, rotY = rotY, rotX = 90f)
        } else {
            shader.drawMesh(MeshLibrary.unitCylinder, x, y, z, diameter, 0.05f, diameter, rotY, 0.95f, 0.96f, 0.98f, rotX = 90f, roughness = 0.35f)
        }

        val radY = Math.toRadians(rotY.toDouble()).toFloat()
        val cosY = cos(radY)
        val sinY = sin(radY)

        fun drawClockHand(angleDeg: Float, length: Float, thickness: Float, frontOffset: Float, r: Float, g: Float, b: Float) {
            val aRad = Math.toRadians(angleDeg.toDouble()).toFloat()
            val hx = -sin(aRad) * (length * 0.40f)
            val hy = cos(aRad) * (length * 0.40f)
            val wx = x + hx * cosY + frontOffset * sinY
            val wz = z - hx * sinY + frontOffset * cosY
            shader.drawMesh(MeshLibrary.unitCube, wx, y + hy, wz, thickness, length, 0.008f, rotY, r, g, b, rotZ = angleDeg)
        }

        val hourAngle = -(((minuteOfDay.coerceAtLeast(0)) % 720) / 720f) * 360f
        val minuteAngle = -(((minuteOfDay.coerceAtLeast(0)) % 60) / 60f) * 360f
        val secondAngle = -((animTime * 60f) % 360f)
        val scaleRatio = diameter / 0.48f
        drawClockHand(hourAngle, 0.13f * scaleRatio, 0.018f * scaleRatio, 0.016f * scaleRatio, 0.08f, 0.09f, 0.11f)
        drawClockHand(minuteAngle, 0.18f * scaleRatio, 0.013f * scaleRatio, 0.020f * scaleRatio, 0.08f, 0.09f, 0.11f)
        drawClockHand(secondAngle, 0.19f * scaleRatio, 0.008f * scaleRatio, 0.024f * scaleRatio, 0.85f, 0.12f, 0.12f)
    }

    fun drawGlbCharacter3D(
        shader: GlShaderProgram,
        x: Float,
        y: Float,
        z: Float,
        yaw: Float,
        animTime: Float,
        walkBlend: Float,
        pose: String = "idle",
        matInstance: CharacterMaterialInstance = CharacterMaterialInstance(),
        scale: Float = 0.52f,
        isSpeaking: Boolean = false,
        scratch: GlbAnimator.SkinnedPoseScratch = extCharScratch
    ): Boolean {
        val charModel = GlbAssetRegistry.getCharacterModel() ?: return false
        val idleModel = GlbAssetRegistry.getIdleAnimModel()
        val walkModel = GlbAssetRegistry.getWalkAnimModel()
        val sorted = GlbAnimator.evaluateAndSkinCharacter(
            charModel = charModel,
            idleClip = idleModel?.findAnimation("Idle"),
            walkClip = walkModel?.findAnimation("Walk"),
            idleSourceNodes = idleModel?.nodes,
            walkSourceNodes = walkModel?.nodes,
            animTimeSec = animTime,
            walkSpeedFactor = walkBlend,
            pose = pose,
            isSpeaking = isSpeaking,
            scratch = scratch
        ) ?: return false
        shader.drawSkinnedGlbCharacter(
            sorted = sorted,
            buf = scratch.outBuffer,
            tx = x,
            ty = y,
            tz = z,
            scale = scale,
            rotY = yaw,
            matInstance = matInstance
        )
        return true
    }

    fun drawOfficeRoom3D(
        shader: GlShaderProgram,
        level: OfficeLevel,
        wallAccentIndex: Int,
        includeSidewalk: Boolean = true,
        doorOpenAngle: Float = 0f,
        animTime: Float = 0f,
        weather: WeatherType = WeatherType.SUNNY,
        minuteOfDay: Int = 540,
        bannerInstalled: Boolean = false,
        waitingRoutersCount: Int = 0,
        isShopOpen: Boolean = true
    ) {
        val hw = level.halfWidth
        val hd = level.halfDepth
        val w = hw * 2f
        val d = hd * 2f

        // 1. Floating Diorama Pedestal Base + Textured Workshop Floor
        shader.drawMesh(MeshLibrary.unitBeveledBox, 0f, -0.22f, 0f, w + 0.36f, 0.44f, d + 0.36f, 0f, 0.18f, 0.22f, 0.30f, tex = TexId.BRUSHED_METAL, roughness = 0.42f, metallic = 0.65f)
        shader.drawMesh(MeshLibrary.unitCube, 0f, -0.02f, 0f, w, 0.06f, d, 0f, 0.85f, 0.86f, 0.85f, tex = TexId.FLOOR_TILE, tileU = w * 0.65f, tileV = d * 0.65f, roughness = 0.50f)

        // Subtle dynamic indoor overhead light pools reacting to dusk/night/rainy weather
        val hourF = minuteOfDay / 60f
        val nightBoost = if (hourF >= 17.5f || hourF < 6.5f) 0.20f else if (weather.rainIntensity > 0.3f) 0.14f else 0.06f
        shader.drawMesh(MeshLibrary.unitCylinder, -1.35f, 0.012f, 0.8f, 3.2f, 0.008f, 2.8f, 0f, 0.96f, 0.98f, 1.0f, nightBoost, nightBoost * 0.8f)
        shader.drawMesh(MeshLibrary.unitCylinder, 2.15f, 0.012f, -0.6f, 2.8f, 0.008f, 2.6f, 0f, 1.0f, 0.95f, 0.82f, nightBoost, nightBoost * 0.9f)

        // 2. Sidewalk outside Entrance + Rain Puddles + Doormat + Optional Fixed-Price Event Banner
        if (includeSidewalk) {
            shader.drawMesh(MeshLibrary.unitBeveledBox, -hw - 0.95f, -0.14f, 0.2f, 1.75f, 0.28f, 4.0f, 0f, 0.68f, 0.70f, 0.72f, tex = TexId.FLOOR_TILE, tileU = 1.5f, tileV = 3f, roughness = 0.68f)
            shader.drawMesh(MeshLibrary.unitCube, -hw - 1.38f, 0.01f, 0.2f, 0.24f, 0.02f, 3.8f, 0f, 0.92f, 0.78f, 0.20f, roughness = 0.75f)
            // Exterior Nayrex WiFi Totem / Pole + Cardboard delivery stack outside door
            shader.drawMesh(MeshLibrary.unitCylinder, -hw - 1.40f, 0.88f, -1.25f, 0.10f, 1.75f, 0.10f, 0f, 0.84f, 0.88f, 0.92f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
            shader.drawMesh(MeshLibrary.unitBeveledBox, -hw - 1.40f, 1.72f, -1.25f, 0.12f, 0.44f, 0.62f, 0f, 0.08f, 0.68f, 0.96f, 1f, 0.35f, tex = TexId.DECALS_ISP)
            if (bannerInstalled) {
                val bx = -hw - 1.28f
                val bz = 1.48f
                shader.drawMesh(MeshLibrary.unitCylinder, bx, 0.56f, bz - 0.42f, 0.05f, 1.12f, 0.05f, 0f, 0.86f, 0.88f, 0.92f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
                shader.drawMesh(MeshLibrary.unitCylinder, bx, 0.56f, bz + 0.42f, 0.05f, 1.12f, 0.05f, 0f, 0.86f, 0.88f, 0.92f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, bx, 0.76f, bz, 0.08f, 0.68f, 0.92f, 0f, 0.06f, 0.58f, 0.94f, 1f, 0.25f, tex = TexId.DECALS_ISP)
                shader.drawMesh(MeshLibrary.unitCube, bx - 0.045f, 0.96f, bz, 0.02f, 0.14f, 0.80f, 0f, 0.98f, 0.80f, 0.18f, 1f, 0.35f)
            }
            if (weather.rainIntensity > 0.3f) {
                shader.drawMesh(MeshLibrary.unitCylinder, -hw - 0.85f, 0.015f, -0.45f, 0.85f, 0.012f, 0.65f, 0f, 0.42f, 0.56f, 0.72f, 0.72f, roughness = 0.06f, metallic = 0.35f)
            }
            shader.drawMesh(MeshLibrary.unitBeveledBox, -hw + 0.55f, 0.015f, 0.2f, 0.75f, 0.02f, 1.05f, 0f, 0.66f, 0.24f, 0.22f, tex = TexId.FABRIC_WEAVE, tileU = 2f, tileV = 2f, roughness = 0.88f)
        }
        // Customer DITINGGAL (dropped-off) routers stacked neatly beside workbench rack
        if (waitingRoutersCount > 0) {
            val dropRouter = GlbAssetRegistry.getRouterClosedModel()
            val showCount = waitingRoutersCount.coerceAtMost(4)
            for (rIdx in 0 until showCount) {
                val rx = 1.52f + (rIdx % 2) * 0.38f
                val rz = -hd + 1.08f + (rIdx / 2) * 0.28f
                if (dropRouter != null) {
                    val rs = 0.30f / dropRouter.sizeX
                    shader.drawGlbModel(dropRouter, rx, 0.02f, rz, rs, rs, rs, rotY = 180f + rIdx * 12f)
                } else {
                    shader.drawMesh(MeshLibrary.meshRouterSculptedShell, rx, 0.07f, rz, 0.28f, 0.08f, 0.20f, 0f, 0.16f, 0.22f, 0.30f, tex = TexId.PLASTIC_ROUGH)
                }
                shader.drawMesh(MeshLibrary.unitSphere, rx, 0.11f, rz + 0.08f, 0.03f, 0.03f, 0.03f, 0f, 0.98f, 0.78f, 0.18f, emissive = 0.65f)
            }
        }

        // 3. Indonesian Local ISP Workshop Clutter: Tangled Rubber Floor Cables, Fiber Reels & Cardboard Router Boxes
        shader.drawMesh(MeshLibrary.unitCube, 1.25f, 0.02f, -0.35f, 2.3f, 0.024f, 0.055f, 18f, 0.14f, 0.16f, 0.20f, tex = TexId.RUBBER_CABLE, roughness = 0.85f)
        shader.drawMesh(MeshLibrary.unitCube, 2.05f, 0.02f, 0.48f, 1.85f, 0.024f, 0.055f, -26f, 0.14f, 0.48f, 0.92f, tex = TexId.RUBBER_CABLE, roughness = 0.82f)
        shader.drawMesh(MeshLibrary.unitCube, 0.45f, 0.02f, 1.05f, 1.9f, 0.022f, 0.05f, 34f, 0.92f, 0.76f, 0.18f, tex = TexId.RUBBER_CABLE, roughness = 0.84f)
        // Black & Yellow fiber coil spools near bench
        shader.drawMesh(MeshLibrary.unitTorus, hw - 0.75f, 0.06f, -hd + 2.45f, 0.46f, 0.18f, 0.46f, 0f, 0.14f, 0.16f, 0.20f, tex = TexId.RUBBER_CABLE, roughness = 0.82f)
        shader.drawMesh(MeshLibrary.unitTorus, hw - 0.75f, 0.14f, -hd + 2.45f, 0.42f, 0.16f, 0.42f, 18f, 0.92f, 0.76f, 0.16f, tex = TexId.RUBBER_CABLE, roughness = 0.80f)
        // Stacked Router/ONT Cardboard Boxes (free_pack_-_boxes.glb) clamped cleanly to realistic workshop scale
        val box0 = GlbAssetRegistry.getBoxModel(0)
        val box1 = GlbAssetRegistry.getBoxModel(2)
        val bottomBoxTopY: Float
        if (box0 != null) {
            val s0 = fitGlbBoxScale(box0, 0.56f, 0.42f, 0.46f)
            shader.drawGlbModel(box0, hw - 0.55f, 0.01f, 1.45f, s0, s0, s0, rotY = 8f)
            bottomBoxTopY = 0.01f + box0.sizeY * s0
        } else {
            shader.drawMesh(MeshLibrary.unitBeveledBox, hw - 0.55f, 0.22f, 1.45f, 0.56f, 0.42f, 0.46f, 8f, 0.96f, 0.96f, 0.96f, tex = TexId.CARDBOARD_BOX, roughness = 0.86f)
            bottomBoxTopY = 0.43f
        }
        if (box1 != null) {
            val s1 = fitGlbBoxScale(box1, 0.44f, 0.32f, 0.38f)
            shader.drawGlbModel(box1, hw - 0.52f, bottomBoxTopY, 1.48f, s1, s1, s1, rotY = -14f)
        } else {
            shader.drawMesh(MeshLibrary.unitBeveledBox, hw - 0.52f, 0.58f, 1.48f, 0.44f, 0.30f, 0.38f, -14f, 0.98f, 0.98f, 0.98f, tex = TexId.CARDBOARD_BOX, roughness = 0.86f)
        }
        // Green Workshop Trash Bin (Tong Sampah Kabel)
        shader.drawMesh(MeshLibrary.unitCylinder, hw - 1.25f, 0.28f, 1.60f, 0.36f, 0.54f, 0.36f, 0f, 0.14f, 0.62f, 0.32f, tex = TexId.PLASTIC_ROUGH, roughness = 0.72f)
        shader.drawMesh(MeshLibrary.unitBeveledBox, hw - 1.25f, 0.56f, 1.60f, 0.38f, 0.05f, 0.38f, 0f, 0.10f, 0.44f, 0.22f, tex = TexId.PLASTIC_ROUGH)
        // Water Dispenser with 19L Galon placed neatly between SUPPLY_RACK (x=0.2) and REPAIR_BENCH (x=2.2)
        val dispenser = GlbAssetRegistry.getWaterDispenserModel()
        if (dispenser != null) {
            val ws = 1.22f / dispenser.sizeY
            shader.drawGlbModel(dispenser, 1.10f, 0.01f, -hd + 0.44f, ws, ws, ws, rotY = 0f)
        }

        val wallR = when (wallAccentIndex % 3) { 1 -> 0.88f; 2 -> 0.54f; else -> 0.74f }
        val wallG = when (wallAccentIndex % 3) { 1 -> 0.85f; 2 -> 0.66f; else -> 0.77f }
        val wallB = when (wallAccentIndex % 3) { 1 -> 0.78f; 2 -> 0.72f; else -> 0.81f }

        // 4. Left Cutaway Wall (-X) Split Around Large Kiosk Storefront Glass Window + Hinged Glass Entry Door
        val winZStart = -2.38f
        val winZEnd = -0.44f
        val winW = winZEnd - winZStart
        val winCenterZ = (winZStart + winZEnd) * 0.5f
        val winBottomY = 0.68f
        val winTopY = 2.38f
        val winH = winTopY - winBottomY
        val winCenterY = (winBottomY + winTopY) * 0.5f

        // Back corner pier (z: -hd .. winZStart)
        val backPierLen = (winZStart - (-hd)).coerceAtLeast(0.25f)
        shader.drawMesh(MeshLibrary.unitCube, -hw, 1.45f, -hd + backPierLen * 0.5f, 0.18f, 2.9f, backPierLen, 0f, wallR, wallG, wallB, roughness = 0.74f)
        // Low wall sill beneath kiosk window + header wall above kiosk window (leaving wide transparent glass opening!)
        shader.drawMesh(MeshLibrary.unitCube, -hw, winBottomY * 0.5f, winCenterZ, 0.18f, winBottomY, winW, 0f, wallR, wallG, wallB, roughness = 0.74f)
        shader.drawMesh(MeshLibrary.unitCube, -hw, winTopY + (2.9f - winTopY) * 0.5f, winCenterZ, 0.18f, 2.9f - winTopY, winW, 0f, wallR, wallG, wallB, roughness = 0.74f)
        // Narrow pier between kiosk window & door frame
        shader.drawMesh(MeshLibrary.unitCube, -hw, 1.45f, -0.41f, 0.18f, 2.9f, 0.08f, 0f, wallR, wallG, wallB, roughness = 0.74f)
        // Front segment (z: 0.78 .. hd)
        val frontLeftLen = (hd - 0.78f).coerceAtLeast(0.4f)
        shader.drawMesh(MeshLibrary.unitCube, -hw, 1.45f, 0.78f + frontLeftLen * 0.5f, 0.18f, 2.9f, frontLeftLen, 0f, wallR, wallG, wallB, roughness = 0.74f)
        // Door header above frame
        shader.drawMesh(MeshLibrary.unitCube, -hw, 2.52f, 0.20f, 0.18f, 0.76f, 1.16f, 0f, wallR, wallG, wallB, roughness = 0.74f)
        // Aluminum Door Jamb Frame
        shader.drawMesh(MeshLibrary.unitCube, -hw, 1.08f, -0.36f, 0.22f, 2.16f, 0.08f, 0f, 0.84f, 0.88f, 0.92f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
        shader.drawMesh(MeshLibrary.unitCube, -hw, 1.08f, 0.76f, 0.22f, 2.16f, 0.08f, 0f, 0.84f, 0.88f, 0.92f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)

        // Hinged Animated Glass Entry Door (pivots cleanly at z = -0.34f!) with true transparent glass & BUKA/TUTUP sign
        val hingeX = -hw + 0.02f
        val hingeZ = -0.34f
        val doorWidth = 1.06f
        val doorRad = Math.toRadians(doorOpenAngle.toDouble()).toFloat()
        val doorCenterX = hingeX + sin(doorRad) * (doorWidth * 0.5f)
        val doorCenterZ = hingeZ + cos(doorRad) * (doorWidth * 0.5f)
        // Outer slim aluminum door perimeter bars (keeps center truly open/see-through)
        shader.drawMesh(MeshLibrary.unitCube, doorCenterX, 2.08f, doorCenterZ, 0.09f, 0.10f, doorWidth, doorOpenAngle, 0.78f, 0.84f, 0.90f, tex = TexId.BRUSHED_METAL, metallic = 0.72f)
        shader.drawMesh(MeshLibrary.unitCube, doorCenterX, 0.22f, doorCenterZ, 0.09f, 0.42f, doorWidth, doorOpenAngle, 0.74f, 0.80f, 0.86f, tex = TexId.BRUSHED_METAL, metallic = 0.65f)
        shader.drawMesh(MeshLibrary.unitCube, hingeX + sin(doorRad) * 0.05f, 1.08f, hingeZ + cos(doorRad) * 0.05f, 0.09f, 2.12f, 0.09f, doorOpenAngle, 0.78f, 0.84f, 0.90f, tex = TexId.BRUSHED_METAL, metallic = 0.72f)
        shader.drawMesh(MeshLibrary.unitCube, hingeX + sin(doorRad) * (doorWidth - 0.05f), 1.08f, hingeZ + cos(doorRad) * (doorWidth - 0.05f), 0.09f, 2.12f, 0.09f, doorOpenAngle, 0.78f, 0.84f, 0.90f, tex = TexId.BRUSHED_METAL, metallic = 0.72f)
        // Semi-transparent sky-tinted door glass + diagonal specular reflection highlight
        shader.drawMesh(MeshLibrary.unitCube, doorCenterX, 1.24f, doorCenterZ, 0.028f, 1.62f, doorWidth - 0.16f, doorOpenAngle, 0.62f, 0.86f, 0.98f, 0.22f, emissive = 0.06f, roughness = 0.05f, metallic = 0.25f)
        shader.drawMesh(MeshLibrary.unitCube, doorCenterX + 0.02f, 1.38f, doorCenterZ - 0.12f, 0.01f, 0.95f, 0.12f, doorOpenAngle, 0.94f, 0.98f, 1.0f, 0.18f, emissive = 0.18f, rotX = 28f, roughness = 0.05f)
        // Crisp Dynamic BUKA (green) / TUTUP (red) Sign on glass door
        val signTex = if (isShopOpen) TexId.SIGN_BUKA else TexId.SIGN_TUTUP
        val signR = if (isShopOpen) 0.16f else 0.92f
        val signG = if (isShopOpen) 0.82f else 0.18f
        val signB = if (isShopOpen) 0.42f else 0.20f
        shader.drawMesh(MeshLibrary.unitCube, doorCenterX + 0.055f, 1.48f, doorCenterZ, 0.028f, 0.24f, 0.48f, doorOpenAngle, 1f, 1f, 1f, 1f, emissive = 0.30f, tex = signTex)
        shader.drawMesh(MeshLibrary.unitCube, doorCenterX - 0.055f, 1.48f, doorCenterZ, 0.028f, 0.24f, 0.48f, doorOpenAngle, 1f, 1f, 1f, 1f, emissive = 0.30f, tex = signTex)
        // Small hanging string/triangle accent
        shader.drawMesh(MeshLibrary.unitCube, doorCenterX + 0.055f, 1.66f, doorCenterZ, 0.016f, 0.10f, 0.02f, doorOpenAngle, signR, signG, signB, 1f, emissive = 0.25f)

        // Large Kiosk / Storefront Display Window next to door (truly open wall + slim aluminum frame + clear glass!)
        val winGlow = if (weather.rainIntensity > 0.4f) 0.10f else 0.22f
        // Outer metallic frame (top, bottom ledge, left & right jambs) + slim central mullion
        shader.drawMesh(MeshLibrary.unitBeveledBox, -hw, winTopY, winCenterZ, 0.24f, 0.08f, winW + 0.06f, 0f, 0.26f, 0.33f, 0.42f, tex = TexId.BRUSHED_METAL, metallic = 0.65f)
        shader.drawMesh(MeshLibrary.unitBeveledBox, -hw, winBottomY, winCenterZ, 0.28f, 0.09f, winW + 0.08f, 0f, 0.26f, 0.33f, 0.42f, tex = TexId.BRUSHED_METAL, metallic = 0.65f)
        shader.drawMesh(MeshLibrary.unitCube, -hw, winCenterY, winZStart + 0.03f, 0.22f, winH, 0.07f, 0f, 0.26f, 0.33f, 0.42f, tex = TexId.BRUSHED_METAL, metallic = 0.65f)
        shader.drawMesh(MeshLibrary.unitCube, -hw, winCenterY, winZEnd - 0.03f, 0.22f, winH, 0.07f, 0f, 0.26f, 0.33f, 0.42f, tex = TexId.BRUSHED_METAL, metallic = 0.65f)
        shader.drawMesh(MeshLibrary.unitCube, -hw, winCenterY, winCenterZ, 0.10f, winH - 0.08f, 0.045f, 0f, 0.30f, 0.38f, 0.48f, tex = TexId.BRUSHED_METAL, metallic = 0.62f)
        // Wide crystal-clear sky-tinted kiosk glass + crisp diagonal glass glare streaks
        shader.drawMesh(MeshLibrary.unitCube, -hw, winCenterY, winCenterZ, 0.025f, winH - 0.08f, winW - 0.10f, 0f, 0.58f, 0.86f, 0.99f, 0.20f, emissive = winGlow * 0.30f, roughness = 0.04f, metallic = 0.22f)
        shader.drawMesh(MeshLibrary.unitCube, -hw + 0.02f, winCenterY + 0.06f, winCenterZ - 0.46f, 0.01f, winH * 0.72f, 0.16f, 0f, 0.94f, 0.98f, 1.0f, 0.16f, emissive = 0.18f, rotX = 28f, roughness = 0.05f)
        shader.drawMesh(MeshLibrary.unitCube, -hw + 0.02f, winCenterY - 0.08f, winCenterZ + 0.38f, 0.01f, winH * 0.60f, 0.10f, 0f, 0.94f, 0.98f, 1.0f, 0.14f, emissive = 0.16f, rotX = 28f, roughness = 0.05f)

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
        // Rear Window Aluminum Frame, Center Mullion & True Transparent Outdoor Glass
        shader.drawMesh(MeshLibrary.unitBeveledBox, backWinX, 1.06f, -hd, backWinW + 0.06f, 0.06f, 0.22f, 0f, 0.26f, 0.32f, 0.40f, tex = TexId.BRUSHED_METAL, metallic = 0.65f)
        shader.drawMesh(MeshLibrary.unitBeveledBox, backWinX, 2.01f, -hd, backWinW + 0.06f, 0.06f, 0.22f, 0f, 0.26f, 0.32f, 0.40f, tex = TexId.BRUSHED_METAL, metallic = 0.65f)
        shader.drawMesh(MeshLibrary.unitCube, backWinX, 1.535f, -hd, 0.05f, 0.94f, 0.20f, 0f, 0.26f, 0.32f, 0.40f, tex = TexId.BRUSHED_METAL, metallic = 0.65f)
        shader.drawMesh(MeshLibrary.unitCube, backWinX, 1.535f, -hd, backWinW - 0.06f, 0.90f, 0.03f, 0f, 0.58f, 0.86f, 0.98f, 0.22f, winGlow * 0.35f, roughness = 0.05f, metallic = 0.2f)
        shader.drawMesh(MeshLibrary.unitCube, backWinX - 0.22f, 1.55f, -hd + 0.02f, 0.10f, 0.68f, 0.01f, 0f, 0.94f, 0.98f, 1.0f, 0.18f, 0.18f, rotZ = -28f, roughness = 0.05f)

        shader.drawMesh(MeshLibrary.unitCube, hw - rightSpan * 0.5f, 1.45f, -hd, rightSpan, 2.9f, 0.18f, 0f, 0.96f, 0.92f, 0.90f, tex = TexId.BRICK_WALL, tileU = 2.8f, tileV = 2.2f, roughness = 0.84f)
        // Clean dark architectural bevel caps along top edges of cutaway walls (matches diorama style)
        shader.drawMesh(MeshLibrary.unitCube, -hw, 2.93f, 0f, 0.24f, 0.08f, d + 0.18f, 0f, 0.19f, 0.23f, 0.30f, tex = TexId.BRUSHED_METAL, roughness = 0.45f, metallic = 0.55f)
        shader.drawMesh(MeshLibrary.unitCube, 0f, 2.93f, -hd, w + 0.18f, 0.08f, 0.24f, 0f, 0.19f, 0.23f, 0.30f, tex = TexId.BRUSHED_METAL, roughness = 0.45f, metallic = 0.55f)
        // Workshop pillar / half-divider between admin & service bench
        shader.drawMesh(MeshLibrary.unitBeveledBox, 0.45f, 1.45f, -hd + 0.22f, 0.24f, 2.9f, 0.44f, 0f, 0.30f, 0.36f, 0.44f, tex = TexId.BRUSHED_METAL, roughness = 0.45f, metallic = 0.6f)

        // 6. Wall Details: AC Unit, Whiteboard Schedule, Analog Clock, ISP Posters, Tool Pegboard, Spinning Ceiling Fan
        // AC Unit
        shader.drawMesh(MeshLibrary.unitBeveledBox, -hw + 1.4f, 2.52f, -hd + 0.18f, 1.18f, 0.28f, 0.24f, 0f, 0.94f, 0.95f, 0.96f, tex = TexId.PLASTIC_ROUGH, roughness = 0.42f)
        // Corkboard / Tech Shift Schedule (corkboard.glb)
        val corkboard = GlbAssetRegistry.getCorkboardModel()
        if (corkboard != null) {
            val cs = fitGlbBoxScale(corkboard, 1.54f, 0.86f, 0.10f)
            shader.drawGlbModel(corkboard, -1.1f, 1.42f, -hd + 0.13f, cs, cs, cs, rotY = 0f)
        } else {
            shader.drawMesh(MeshLibrary.unitBeveledBox, -1.1f, 1.85f, -hd + 0.12f, 1.65f, 0.92f, 0.06f, 0f, 0.92f, 0.94f, 0.96f, tex = TexId.DECALS_ISP, roughness = 0.35f)
        }
        // ISP Promotional Posters & Fiber Certificate on Brick Wall
        shader.drawMesh(MeshLibrary.unitCube, 1.25f, 2.10f, -hd + 0.11f, 0.64f, 0.82f, 0.03f, 0f, 0.96f, 0.96f, 0.96f, tex = TexId.WORKSHOP_POSTER, roughness = 0.5f)
        shader.drawMesh(MeshLibrary.unitCube, 2.05f, 2.12f, -hd + 0.11f, 0.62f, 0.46f, 0.03f, 0f, 0.96f, 0.96f, 0.96f, tex = TexId.CERTIFICATE_WALL, roughness = 0.45f)
        // Classic Analog Wall Clock synced to in-game time (classic_wallschool_clock_black_and_white..glb)
        drawWallClock3D(shader, hw - 0.55f, 2.36f, -hd + 0.12f, 0f, 0.48f, minuteOfDay, animTime)

        // Workshop Pegboard + Hanging Pliers/Screwdrivers/Fiber Patchcords
        shader.drawMesh(MeshLibrary.unitBeveledBox, hw - 1.65f, 1.72f, -hd + 0.13f, 1.85f, 0.88f, 0.06f, 0f, 0.88f, 0.90f, 0.88f, tex = TexId.PLASTIC_ROUGH, roughness = 0.65f)
        shader.drawMesh(MeshLibrary.unitCapsule, hw - 2.15f, 1.78f, -hd + 0.18f, 0.08f, 0.36f, 0.06f, 0f, 0.88f, 0.22f, 0.20f)
        shader.drawMesh(MeshLibrary.unitCapsule, hw - 1.92f, 1.78f, -hd + 0.18f, 0.08f, 0.36f, 0.06f, 0f, 0.18f, 0.56f, 0.92f)
        shader.drawMesh(MeshLibrary.unitTorus, hw - 1.35f, 1.76f, -hd + 0.18f, 0.34f, 0.08f, 0.34f, 0f, 0.96f, 0.80f, 0.16f, rotX = 90f, tex = TexId.RUBBER_CABLE)
        shader.drawMesh(MeshLibrary.unitTorus, hw - 0.95f, 1.76f, -hd + 0.18f, 0.34f, 0.08f, 0.34f, 0f, 0.10f, 0.82f, 0.44f, rotX = 90f, tex = TexId.RUBBER_CABLE)

        // Standing Kipas Angin near Service Bench (kipas_angin.glb)
        drawKipasAngin3D(shader, hw - 0.38f, 0.01f, -hd + 0.52f, rotY = -35f, targetHeight = 1.12f, animTime = animTime)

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
        camZ: Float = 14.5f,
        minuteOfDay: Int = 540,
        waitingSeatLevel: Int = 1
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
                val glbDesk = GlbAssetRegistry.getOfficeProp(if (isManager) "Cube.020" else "Cube.016")
                val deskTopY: Float
                if (glbDesk != null) {
                    val sx = type.width / glbDesk.sizeX
                    val sy = 0.76f / glbDesk.sizeY
                    val sz = type.depth / glbDesk.sizeZ
                    shader.drawGlbModel(glbDesk, x, 0f, z, sx, sy, sz, rotY = rot)
                    deskTopY = 0.76f
                } else {
                    val woodR = if (isManager) 0.58f else 0.82f
                    val woodG = if (isManager) 0.40f else 0.68f
                    val woodB = if (isManager) 0.28f else 0.50f
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.74f, z, type.width, 0.08f, type.depth, rot, woodR, woodG, woodB, tex = TexId.WOOD_WARM, tileU = 2f, tileV = 1f, roughness = 0.55f)
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x - type.width * 0.42f, 0.36f, z, 0.08f, 0.72f, type.depth * 0.85f, rot, 0.24f, 0.28f, 0.34f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x + type.width * 0.42f, 0.36f, z, 0.08f, 0.72f, type.depth * 0.85f, rot, 0.24f, 0.28f, 0.34f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
                    deskTopY = 0.78f
                }

                if (tier == 1) {
                    val glbPc = GlbAssetRegistry.getOfficeProp("Cube.007")
                    if (glbPc != null) {
                        val ps = 0.58f / glbPc.sizeX
                        shader.drawGlbModel(glbPc, x, deskTopY, z - 0.06f, ps, ps, ps, rotY = rot)
                    } else {
                        shader.drawMesh(MeshLibrary.unitCylinder, x, 0.82f, z - 0.14f, 0.18f, 0.08f, 0.16f, rot, 0.2f, 0.22f, 0.28f)
                        shader.drawMesh(MeshLibrary.unitBeveledBox, x, 1.04f, z - 0.14f, 0.62f, 0.40f, 0.05f, rot, 0.12f, 0.15f, 0.20f)
                        shader.drawMesh(MeshLibrary.unitCube, x, 1.04f, z - 0.105f, 0.56f, 0.32f, 0.02f, rot, 0.92f, 0.96f, 1.0f, 1f, 0.52f, tex = TexId.SCREEN_GLOW)
                    }
                } else if (tier == 2) {
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x - 0.24f, 1.05f, z - 0.14f, 0.52f, 0.36f, 0.05f, rot + 8f, 0.12f, 0.15f, 0.20f)
                    shader.drawMesh(MeshLibrary.unitCube, x - 0.24f, 1.05f, z - 0.105f, 0.46f, 0.30f, 0.02f, rot + 8f, 0.90f, 0.96f, 1.0f, 1f, 0.55f, tex = TexId.SCREEN_GLOW)
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x + 0.24f, 1.05f, z - 0.14f, 0.52f, 0.36f, 0.05f, rot - 8f, 0.12f, 0.15f, 0.20f)
                    shader.drawMesh(MeshLibrary.unitCube, x + 0.24f, 1.05f, z - 0.105f, 0.46f, 0.30f, 0.02f, rot - 8f, 0.90f, 0.96f, 1.0f, 1f, 0.55f, tex = TexId.SCREEN_GLOW)
                } else {
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x, 1.07f, z - 0.14f, 1.05f, 0.42f, 0.06f, rot, 0.10f, 0.14f, 0.20f)
                    shader.drawMesh(MeshLibrary.unitCube, x, 1.07f, z - 0.10f, 0.96f, 0.34f, 0.02f, rot, 0.94f, 0.98f, 1.0f, 1f, 0.65f, tex = TexId.SCREEN_GLOW)
                }
                shader.drawMesh(MeshLibrary.unitBeveledBox, x + 0.52f, 0.96f, z - 0.06f, 0.22f, 0.40f, 0.38f, rot, 0.16f, 0.19f, 0.26f, tex = TexId.SERVER_RACK)
                val glbMug = GlbAssetRegistry.getOfficeProp("Cylinder.006")
                if (glbMug != null) {
                    val ms = 0.12f / glbMug.sizeY
                    shader.drawGlbModel(glbMug, x - 0.52f, deskTopY, z + 0.16f, ms, ms, ms, rotY = 20f)
                } else {
                    shader.drawMesh(MeshLibrary.unitCylinder, x - 0.52f, 0.84f, z + 0.16f, 0.09f, 0.11f, 0.09f, 0f, 0.92f, 0.94f, 0.96f, roughness = 0.28f)
                }
                if (tier >= 2) {
                    val rgb = 0.4f + 0.5f * abs(sin(animTime * 2.5f))
                    shader.drawMesh(MeshLibrary.unitCube, x + 0.52f, 0.96f, z + 0.14f, 0.04f, 0.32f, 0.02f, rot, 0.12f, 0.86f, 1.0f, 1f, rgb)
                }
                val glbChair = GlbAssetRegistry.getOfficeProp("Cube.021")
                if (glbChair != null) {
                    val cs = 0.88f / glbChair.sizeY
                    shader.drawGlbModel(glbChair, x, 0f, z + 0.62f, cs, cs, cs, rotY = rot + 180f)
                } else {
                    shader.drawMesh(Asset3dManager.getMesh("chair_sculpted", lod), x, 0.44f, z + 0.62f, 0.52f, 0.82f, 0.52f, rot + 180f, 0.16f, 0.42f, 0.78f, tex = TexId.FABRIC_WEAVE)
                }
            }
            FurnitureType.REPAIR_BENCH -> {
                // Indonesian ISP Tech Bench: Solid timber top, ESD Mat, real 3D Router GLB, solder station, parts tray & 60s coffee mug
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.76f, z, type.width, 0.09f, type.depth, rot, 0.84f, 0.68f, 0.48f, tex = TexId.WOOD_WARM, tileU = 2f, tileV = 1f, roughness = 0.58f)
                shader.drawMesh(MeshLibrary.unitCube, x - type.width * 0.42f, 0.38f, z, 0.10f, 0.76f, type.depth * 0.85f, rot, 0.68f, 0.50f, 0.32f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitCube, x + type.width * 0.42f, 0.38f, z, 0.10f, 0.76f, type.depth * 0.85f, rot, 0.68f, 0.50f, 0.32f, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitCube, x, 0.815f, z, type.width * 0.58f, 0.02f, type.depth * 0.66f, rot, 0.90f, 0.96f, 0.90f, tex = TexId.ESD_MAT, tileU = 2f, tileV = 2f, roughness = 0.78f)
                val glbRouter = GlbAssetRegistry.getRouterClosedModel()
                if (glbRouter != null) {
                    val rs = 0.46f / glbRouter.sizeX
                    shader.drawGlbModel(glbRouter, x, 0.825f, z, rs, rs, rs, rotY = rot + 180f)
                } else {
                    shader.drawMesh(Asset3dManager.getMesh("router_shell", lod), x, 0.87f, z, 0.42f, 0.10f, 0.28f, rot, 0.16f, 0.22f, 0.30f, tex = TexId.PLASTIC_ROUGH)
                }
                val glbScrewBench = GlbAssetRegistry.getScrewdriverModel()
                if (glbScrewBench != null) {
                    val ss = 0.32f / glbScrewBench.sizeY
                    shader.drawGlbModel(glbScrewBench, x - 0.34f, 0.835f, z + 0.12f, ss, ss, ss, rotY = rot + 30f, rotX = 90f)
                }
                val glbMobo = GlbAssetRegistry.getMotherboardModel()
                if (glbMobo != null) {
                    val mbs = fitGlbBoxScale(glbMobo, 0.09f, 0.30f, 0.28f)
                    shader.drawGlbModel(glbMobo, x + 0.56f, 0.808f, z - 0.10f, mbs, mbs, mbs, rotY = rot + 14f, rotZ = 90f)
                } else {
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x + 0.56f, 0.87f, z - 0.10f, 0.26f, 0.12f, 0.24f, rot, 0.16f, 0.48f, 0.88f, tex = TexId.PLASTIC_ROUGH)
                }
                shader.drawMesh(MeshLibrary.unitBeveledBox, x - 0.58f, 0.85f, z - 0.05f, 0.28f, 0.08f, 0.32f, rot, 0.82f, 0.22f, 0.20f)
                val benchMug = GlbAssetRegistry.getOfficeProp("Cylinder.007")
                if (benchMug != null) {
                    val ms = 0.11f / benchMug.sizeY
                    shader.drawGlbModel(benchMug, x + 0.66f, 0.805f, z + 0.22f, ms, ms, ms, rotY = 45f)
                } else {
                    shader.drawMesh(MeshLibrary.unitCylinder, x + 0.66f, 0.85f, z + 0.22f, 0.08f, 0.10f, 0.08f, 0f, 0.92f, 0.94f, 0.96f)
                }
                val stool = GlbAssetRegistry.getOfficeProp("Cube.004")
                if (stool != null) {
                    val scs = 0.78f / stool.sizeY
                    shader.drawGlbModel(stool, x, 0f, z + 0.62f, scs, scs, scs, rotY = rot + 180f)
                } else {
                    shader.drawMesh(MeshLibrary.unitCylinder, x, 0.46f, z + 0.62f, 0.38f, 0.08f, 0.38f, 0f, 0.24f, 0.26f, 0.32f)
                    shader.drawMesh(MeshLibrary.unitCylinder, x, 0.23f, z + 0.62f, 0.08f, 0.44f, 0.08f, 0f, 0.18f, 0.20f, 0.24f, tex = TexId.BRUSHED_METAL, metallic = 0.8f)
                }
            }
            FurnitureType.SUPPLY_RACK -> {
                shader.drawMesh(MeshLibrary.unitCube, x - 0.60f, 0.90f, z - 0.22f, 0.06f, 1.8f, 0.06f, rot, 0.72f, 0.75f, 0.80f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
                shader.drawMesh(MeshLibrary.unitCube, x + 0.60f, 0.90f, z - 0.22f, 0.06f, 1.8f, 0.06f, rot, 0.72f, 0.75f, 0.80f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
                shader.drawMesh(MeshLibrary.unitCube, x - 0.60f, 0.90f, z + 0.22f, 0.06f, 1.8f, 0.06f, rot, 0.72f, 0.75f, 0.80f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
                shader.drawMesh(MeshLibrary.unitCube, x + 0.60f, 0.90f, z + 0.22f, 0.06f, 1.8f, 0.06f, rot, 0.72f, 0.75f, 0.80f, tex = TexId.BRUSHED_METAL, metallic = 0.75f)
                for (sy in listOf(0.32f, 0.82f, 1.32f, 1.76f)) {
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x, sy, z, 1.24f, 0.05f, 0.50f, rot, 0.64f, 0.68f, 0.74f, tex = TexId.BRUSHED_METAL, metallic = 0.65f)
                }
                // Component Bins, Cable Coils & Real Cardboard Router Boxes (free_pack_-_boxes.glb)
                shader.drawMesh(MeshLibrary.unitBeveledBox, x - 0.30f, 1.48f, z, 0.36f, 0.24f, 0.34f, rot, 0.12f, 0.60f, 0.92f, tex = TexId.PLASTIC_ROUGH)
                shader.drawMesh(MeshLibrary.unitTorus, x + 0.28f, 1.44f, z, 0.38f, 0.16f, 0.38f, rot, 0.94f, 0.76f, 0.16f, tex = TexId.RUBBER_CABLE)
                val shelfBox1 = GlbAssetRegistry.getBoxModel(3)
                val shelfBox2 = GlbAssetRegistry.getBoxModel(5)
                if (shelfBox1 != null) {
                    val bs = fitGlbBoxScale(shelfBox1, 0.44f, 0.32f, 0.34f)
                    shader.drawGlbModel(shelfBox1, x - 0.24f, 0.845f, z, bs, bs, bs, rotY = rot)
                } else {
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x - 0.24f, 0.98f, z, 0.42f, 0.26f, 0.34f, rot, 0.96f, 0.96f, 0.96f, tex = TexId.CARDBOARD_BOX)
                }
                shader.drawMesh(MeshLibrary.unitBeveledBox, x + 0.28f, 0.97f, z, 0.36f, 0.24f, 0.34f, rot, 0.16f, 0.74f, 0.48f, tex = TexId.PLASTIC_ROUGH)
                if (shelfBox2 != null) {
                    val bs2 = fitGlbBoxScale(shelfBox2, 0.68f, 0.34f, 0.36f)
                    shader.drawGlbModel(shelfBox2, x, 0.345f, z, bs2, bs2, bs2, rotY = rot + 12f)
                } else {
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.48f, z, 0.62f, 0.28f, 0.36f, rot, 0.96f, 0.96f, 0.96f, tex = TexId.CARDBOARD_BOX)
                }
            }
            FurnitureType.CASHIER_COUNTER -> {
                // Wood Base + Display Glass Showcase + POS Monitor + Receipt Printer + Cash Drawer + QRIS Standee
                val radC = Math.toRadians(rot.toDouble()).toFloat()
                val cosC = cos(radC)
                val sinC = sin(radC)
                fun cPos(lx: Float, lz: Float): Pair<Float, Float> =
                    (x + lx * cosC + lz * sinC) to (z - lx * sinC + lz * cosC)

                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.44f, z, type.width, 0.86f, type.depth, rot, 0.62f, 0.42f, 0.26f, tex = TexId.WOOD_WARM, tileU = 2f, tileV = 1f)
                shader.drawMesh(MeshLibrary.unitCube, x, 0.94f, z, type.width * 0.96f, 0.26f, type.depth * 0.92f, rot, 0.68f, 0.84f, 0.92f, 0.58f, roughness = 0.08f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 1.10f, z, type.width + 0.04f, 0.06f, type.depth + 0.04f, rot, 0.72f, 0.50f, 0.34f, tex = TexId.WOOD_WARM)

                // Cash Register Drawer & Receipt Printer neatly aligned on staff side (+lz)
                val (drwX, drwZ) = cPos(0.38f, 0.08f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, drwX, 1.19f, drwZ, 0.34f, 0.14f, 0.26f, rot, 0.24f, 0.28f, 0.34f, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
                val (prtX, prtZ) = cPos(-0.56f, 0.06f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, prtX, 1.24f, prtZ, 0.20f, 0.18f, 0.22f, rot, 0.18f, 0.22f, 0.26f, tex = TexId.PLASTIC_ROUGH)
                shader.drawMesh(MeshLibrary.unitCube, prtX, 1.35f, prtZ, 0.12f, 0.12f, 0.02f, rot, 0.96f, 0.98f, 1.0f, 1f, 0.2f)

                // QRIS Standee facing customers (-lz) & POS Monitor facing cashier (+lz)
                val (qrisX, qrisZ) = cPos(0.68f, -0.18f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, qrisX, 1.26f, qrisZ, 0.16f, 0.24f, 0.05f, rot, 0.96f, 0.98f, 1.0f, 1f, 0.3f, tex = TexId.DECALS_ISP)
                val (posX, posZ) = cPos(-0.14f, 0.06f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, posX, 1.32f, posZ, 0.34f, 0.26f, 0.06f, rot, 0.12f, 0.16f, 0.22f)
                val (scrX, scrZ) = cPos(-0.14f, 0.095f)
                shader.drawMesh(MeshLibrary.unitCube, scrX, 1.32f, scrZ, 0.28f, 0.20f, 0.02f, rot, 0.85f, 0.96f, 0.94f, 1f, 0.55f, tex = TexId.SCREEN_GLOW)
            }
            FurnitureType.WAITING_CHAIRS -> {
                val seatCount = (3 + waitingSeatLevel.coerceIn(1, 3) - 1).coerceIn(3, 5)
                val glbBakso = GlbAssetRegistry.getBaksoChairModel()
                val spacing = (1.68f / seatCount.coerceAtLeast(3)).coerceAtLeast(0.36f)
                for (i in 0 until seatCount) {
                    val offset = (i - (seatCount - 1) * 0.5f) * spacing
                    val ox = x + cos(Math.toRadians(rot.toDouble())).toFloat() * offset
                    val oz = z - sin(Math.toRadians(rot.toDouble())).toFloat() * offset
                    if (waitingSeatLevel >= 2 && glbBakso == null) {
                        shader.drawMesh(Asset3dManager.getMesh("chair_sculpted", lod), ox, 0.42f, oz, 0.42f, 0.58f, 0.42f, rot, 0.08f, 0.38f, 0.82f, tex = TexId.FABRIC_WEAVE)
                    } else if (glbBakso != null) {
                        val bs = 0.48f / glbBakso.sizeY
                        shader.drawGlbModel(glbBakso, ox, 0f, oz, bs, bs, bs, rotY = rot)
                    } else {
                        shader.drawMesh(Asset3dManager.getMesh("chair_sculpted", lod), ox, 0.42f, oz, 0.44f, 0.52f, 0.44f, rot, 0.16f, 0.52f, 0.24f, tex = TexId.PLASTIC_ROUGH)
                    }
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
                val corkboard = GlbAssetRegistry.getCorkboardModel()
                if (corkboard != null) {
                    val cs = fitGlbBoxScale(corkboard, 1.32f, 0.78f, 0.12f)
                    shader.drawGlbModel(corkboard, x, 1.18f, z, cs, cs, cs, rotY = rot)
                } else {
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x, 1.55f, z, 1.25f, 0.85f, 0.08f, rot, 0.82f, 0.68f, 0.48f, tex = TexId.WOOD_WARM)
                    shader.drawMesh(MeshLibrary.unitCube, x, 1.55f, z + 0.05f, 1.06f, 0.68f, 0.02f, rot, 0.96f, 0.96f, 0.96f, tex = TexId.DECALS_ISP)
                }
            }
            FurnitureType.STANDING_FAN -> {
                drawKipasAngin3D(shader, x, 0f, z, rotY = rot, targetHeight = 1.12f, animTime = animTime)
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
                drawWallClock3D(shader, x, 2.05f, z, rot, 0.48f, minuteOfDay, animTime)
            }
            FurnitureType.ISP_CALENDAR -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, 1.72f, z, 0.62f, 0.78f, 0.04f, rot, 0.96f, 0.96f, 0.96f, tex = TexId.WORKSHOP_POSTER)
                shader.drawMesh(MeshLibrary.unitCube, x, 2.10f, z + 0.02f, 0.58f, 0.08f, 0.04f, rot, 0.08f, 0.66f, 0.96f)
            }
            FurnitureType.TECH_CERTIFICATE -> {
                val glbFrame = GlbAssetRegistry.getOfficeProp("Cube.11647")
                if (glbFrame != null) {
                    val fs = 0.78f / glbFrame.sizeX
                    shader.drawGlbModel(glbFrame, x, 1.52f, z, fs, fs, fs, rotY = rot)
                } else {
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x, 1.82f, z, 0.74f, 0.54f, 0.06f, rot, 0.56f, 0.38f, 0.22f, tex = TexId.WOOD_WARM)
                    shader.drawMesh(MeshLibrary.unitCube, x, 1.82f, z + 0.04f, 0.62f, 0.44f, 0.02f, rot, 0.98f, 0.98f, 0.96f, tex = TexId.CERTIFICATE_WALL)
                }
            }
            FurnitureType.COMPONENT_DRAWER -> {
                val glbDrawer = GlbAssetRegistry.getOfficeProp("Cube.023")
                if (glbDrawer != null) {
                    val sx = 0.90f / glbDrawer.sizeX
                    val sy = 1.15f / glbDrawer.sizeY
                    val sz = 0.50f / glbDrawer.sizeZ
                    shader.drawGlbModel(glbDrawer, x, 0f, z, sx, sy, sz, rotY = rot)
                } else {
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.48f, z, 0.90f, 0.94f, 0.48f, rot, 0.20f, 0.25f, 0.34f, tex = TexId.BRUSHED_METAL, metallic = 0.65f)
                }
            }
            FurnitureType.TOOL_CABINET -> {
                val glbLocker = GlbAssetRegistry.getOfficeProp("Cube.022")
                if (glbLocker != null) {
                    val sx = 1.04f / glbLocker.sizeX
                    val sy = 1.55f / glbLocker.sizeY
                    val sz = 0.54f / glbLocker.sizeZ
                    shader.drawGlbModel(glbLocker, x, 0f, z, sx, sy, sz, rotY = rot, tintR = 0.95f, tintG = 0.62f, tintB = 0.58f)
                } else {
                    shader.drawMesh(MeshLibrary.unitBeveledBox, x, 0.68f, z, 1.08f, 1.32f, 0.52f, rot, 0.76f, 0.18f, 0.20f, tex = TexId.BRUSHED_METAL, metallic = 0.55f)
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
                val showRouter = GlbAssetRegistry.getRouterClosedModel()
                if (showRouter != null) {
                    val rs = 0.42f / showRouter.sizeX
                    shader.drawGlbModel(showRouter, x - 0.34f, 0.90f, z, rs, rs, rs, rotY = rot + 180f)
                    shader.drawGlbModel(showRouter, x + 0.34f, 0.90f, z, rs, rs, rs, rotY = rot + 180f, tintR = 0.78f, tintG = 0.88f, tintB = 0.98f)
                } else {
                    shader.drawMesh(MeshLibrary.meshRouterSculptedShell, x - 0.32f, 1.02f, z, 0.38f, 0.12f, 0.26f, rot, 0.16f, 0.20f, 0.28f)
                    shader.drawMesh(MeshLibrary.meshRouterSculptedShell, x + 0.32f, 1.02f, z, 0.38f, 0.12f, 0.26f, rot, 0.94f, 0.96f, 0.98f)
                }
            }
        }
    }

    /**
     * Right-Hand-Only 3D Technician Hand (`Low Poly Right Hand by Raziq Brown - cl8ax5B13cp.glb`)
     * with wrist-locked forearm & Nayrex blue uniform shirt sleeve + active precision tools.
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
        toolSpinDeg: Float = 0f,
        shirtR: Float = 0.10f,
        shirtG: Float = 0.38f,
        shirtB: Float = 0.76f
    ) {
        if (!isRightHand) return
        val dir = 1f
        val skinR = 0.94f; val skinG = 0.78f; val skinB = 0.64f

        val handPitch = when (tool) {
            WorkbenchTool.OBENG -> -16f
            WorkbenchTool.CRIMPING -> -12f
            WorkbenchTool.SOLDER -> -20f
            WorkbenchTool.MULTIMETER -> -18f
            WorkbenchTool.CLEAVER -> -14f
            WorkbenchTool.BRUSH -> -15f
            null -> -8f
        }
        val handRoll = when {
            toolSpinDeg != 0f -> sin(Math.toRadians(toolSpinDeg.toDouble())).toFloat() * 14f
            tool == WorkbenchTool.BRUSH -> sin(animTime * 6.5f) * 8f
            else -> 0f
        }
        val handYaw = yaw + 8f
        val hx = baseX
        val hy = baseY
        val hz = baseZ

        // Single authoritative hand transform matrix — wrist, sleeve, AND every tool transform inside this space
        Matrix.setIdentityM(rightHandArmMatrix, 0)
        Matrix.translateM(rightHandArmMatrix, 0, hx, hy, hz)
        Matrix.rotateM(rightHandArmMatrix, 0, handYaw, 0f, 1f, 0f)
        Matrix.rotateM(rightHandArmMatrix, 0, handPitch, 1f, 0f, 0f)
        Matrix.rotateM(rightHandArmMatrix, 0, handRoll, 0f, 0f, 1f)

        val glbRightHand = GlbAssetRegistry.getRepairRightHandModel()
        if (glbRightHand != null) {
            // Maps raw model axes (+Y wrist -> +Z back, -Y fingers -> -Z forward, +X palm -> -Y down, +Z thumb -> -X left)
            Matrix.setIdentityM(rightHandPreMatrix, 0)
            Matrix.rotateM(rightHandPreMatrix, 0, -90f, 0f, 1f, 0f)
            Matrix.rotateM(rightHandPreMatrix, 0, -90f, 0f, 0f, 1f)
            val hs = 0.34f / glbRightHand.sizeY.coerceAtLeast(0.1f)
            // Material baseColor in GLB is (0.5, 0.5, 0.5) so multiply tint by 2.0 for natural skin tone
            shader.drawGlbModel(
                model = glbRightHand,
                tx = hx,
                ty = hy,
                tz = hz,
                sx = hs,
                sy = hs,
                sz = hs,
                rotY = handYaw,
                rotX = handPitch,
                rotZ = handRoll,
                tintR = (skinR * 2f).coerceIn(0f, 2f),
                tintG = (skinG * 2f).coerceIn(0f, 2f),
                tintB = (skinB * 2f).coerceIn(0f, 2f),
                preMatrix = rightHandPreMatrix,
                fallbackTex = TexId.SKIN_TONE
            )

            // Coaxial proportional forearm -> snug cuff -> sleeve along local +Z from GLB wrist
            val wristBridge = FloatArray(4)
            val cuffRing = FloatArray(4)
            val sleeveCenter = FloatArray(4)
            Matrix.multiplyMV(wristBridge, 0, rightHandArmMatrix, 0, floatArrayOf(0f, 0.005f, 0.32f, 1f), 0)
            Matrix.multiplyMV(cuffRing, 0, rightHandArmMatrix, 0, floatArrayOf(0f, 0.008f, 0.45f, 1f), 0)
            Matrix.multiplyMV(sleeveCenter, 0, rightHandArmMatrix, 0, floatArrayOf(0f, 0.010f, 0.72f, 1f), 0)

            // Anatomical tapered wrist & forearm bridge meeting GLB wrist cleanly with zero gap
            shader.drawMesh(
                MeshLibrary.meshLimbTapered,
                wristBridge[0], wristBridge[1], wristBridge[2],
                0.115f, 0.28f, 0.105f,
                handYaw,
                skinR, skinG, skinB,
                rotX = 90f + handPitch,
                rotZ = handRoll,
                tex = TexId.SKIN_TONE,
                roughness = 0.60f
            )
            // Snug shirt cuff collar locked around wrist forearm
            shader.drawMesh(
                MeshLibrary.unitCylinder,
                cuffRing[0], cuffRing[1], cuffRing[2],
                0.140f, 0.06f, 0.132f,
                handYaw,
                (shirtR * 1.15f).coerceAtMost(1f), (shirtG * 1.15f).coerceAtMost(1f), (shirtB * 1.15f).coerceAtMost(1f),
                rotX = 90f + handPitch,
                rotZ = handRoll,
                tex = TexId.UNIFORM_NAYREX,
                roughness = 0.66f
            )
            // Proportional tapered sleeve extending smoothly backwards out of view
            shader.drawMesh(
                MeshLibrary.meshLimbTapered,
                sleeveCenter[0], sleeveCenter[1], sleeveCenter[2],
                0.165f, 0.54f, 0.155f,
                handYaw,
                0.85f + shirtR * 0.15f, 0.85f + shirtG * 0.15f, 0.85f + shirtB * 0.15f,
                rotX = 90f + handPitch,
                rotZ = handRoll,
                tex = TexId.UNIFORM_NAYREX,
                roughness = 0.72f
            )
        } else {
            val glbHand = GlbAssetRegistry.getHandModel()
            if (glbHand != null) {
                val animNorm = if (tool != null) {
                    (0.28f + gripCurl * 0.36f + abs(sin(animTime * 2.8f)) * 0.08f).coerceIn(0f, 0.98f)
                } else {
                    (0.10f + 0.06f * sin(animTime * 2f)).coerceIn(0f, 0.98f)
                }
                val skinned = GlbAnimator.evaluateAndSkinHand(
                    handModel = glbHand,
                    gripCurl = gripCurl,
                    animPhaseNorm = animNorm,
                    toolSpinDeg = toolSpinDeg,
                    scratch = handScratch
                )
                if (skinned != null) {
                    shader.drawSkinnedGlbHand(
                        subMesh = skinned.first,
                        buf = handScratch.outBuffer,
                        tx = hx,
                        ty = hy,
                        tz = hz,
                        sx = 0.27f,
                        sy = 0.27f,
                        sz = 0.27f,
                        rotY = handYaw,
                        rotX = handPitch,
                        skinR = skinR, skinG = skinG, skinB = skinB
                    )
                }
            } else {
                shader.drawMesh(MeshLibrary.meshPalmAnatomical, hx, hy, hz, 0.17f, 0.11f, 0.19f, handYaw, skinR, skinG, skinB, tex = TexId.SKIN_TONE, roughness = 0.60f)
            }
        }

        // Helper: transform a local palm-space point directly through rightHandArmMatrix so NO tool ever floats
        fun palmPoint(lx: Float, ly: Float, lz: Float): FloatArray {
            val out = FloatArray(4)
            Matrix.multiplyMV(out, 0, rightHandArmMatrix, 0, floatArrayOf(lx, ly, lz, 1f), 0)
            return out
        }

        // Per-tool anatomically fitted grip points in hand-local coordinates (palm sits near (0, -0.04, -0.06))
        when (tool) {
            WorkbenchTool.OBENG -> {
                val gripPt = palmPoint(-0.02f, -0.055f, -0.08f)
                val shaftPt = palmPoint(-0.02f, -0.07f, -0.26f)
                val glbScrew = GlbAssetRegistry.getScrewdriverModel()
                if (glbScrew != null) {
                    val sdScale = 0.095f
                    shader.drawGlbModel(
                        model = glbScrew,
                        tx = gripPt[0],
                        ty = gripPt[1] - 0.10f,
                        tz = gripPt[2],
                        sx = sdScale, sy = sdScale, sz = sdScale,
                        rotY = handYaw + toolSpinDeg,
                        rotX = handPitch + 76f,
                        rotZ = handRoll
                    )
                } else {
                    shader.drawMesh(MeshLibrary.meshScrewdriverGrip, gripPt[0], gripPt[1], gripPt[2], 0.068f, 0.22f, 0.068f, handYaw + toolSpinDeg, 0.94f, 0.64f, 0.14f, rotX = 76f + handPitch, rotZ = handRoll, tex = TexId.PLASTIC_ROUGH)
                    shader.drawMesh(MeshLibrary.unitCylinder, shaftPt[0], shaftPt[1], shaftPt[2], 0.020f, 0.26f, 0.020f, handYaw + toolSpinDeg, 0.88f, 0.90f, 0.94f, rotX = 76f + handPitch, rotZ = handRoll, tex = TexId.SCREW_STEEL, metallic = 0.9f)
                }
            }
            WorkbenchTool.CRIMPING -> {
                val squeeze = abs(sin(animTime * 4.2f)) * 9f
                val hL = palmPoint(-0.032f, -0.048f, -0.04f)
                val hR = palmPoint(0.032f, -0.048f, -0.04f)
                val jaw = palmPoint(0f, -0.056f, -0.20f)
                shader.drawMesh(MeshLibrary.meshLimbTapered, hL[0], hL[1], hL[2], 0.044f, 0.24f, 0.044f, handYaw + 10f - squeeze, 0.88f, 0.22f, 0.24f, rotX = 82f + handPitch, rotZ = handRoll)
                shader.drawMesh(MeshLibrary.meshLimbTapered, hR[0], hR[1], hR[2], 0.044f, 0.24f, 0.044f, handYaw - 10f + squeeze, 0.14f, 0.54f, 0.90f, rotX = 82f + handPitch, rotZ = handRoll)
                shader.drawMesh(MeshLibrary.unitBeveledBox, jaw[0], jaw[1], jaw[2], 0.11f, 0.055f, 0.16f, handYaw, 0.26f, 0.30f, 0.36f, rotX = handPitch, rotZ = handRoll, tex = TexId.BRUSHED_METAL, metallic = 0.85f)
            }
            WorkbenchTool.SOLDER -> {
                val handle = palmPoint(-0.015f, -0.048f, -0.06f)
                val barrel = palmPoint(-0.015f, -0.060f, -0.22f)
                val tip = palmPoint(-0.015f, -0.072f, -0.34f)
                shader.drawMesh(MeshLibrary.meshScrewdriverGrip, handle[0], handle[1], handle[2], 0.058f, 0.22f, 0.058f, handYaw, 0.12f, 0.62f, 0.94f, rotX = 78f + handPitch, rotZ = handRoll)
                shader.drawMesh(MeshLibrary.unitCylinder, barrel[0], barrel[1], barrel[2], 0.025f, 0.20f, 0.025f, handYaw, 0.82f, 0.86f, 0.90f, rotX = 78f + handPitch, rotZ = handRoll, tex = TexId.BRUSHED_METAL, metallic = 0.9f)
                shader.drawMesh(MeshLibrary.unitCone, tip[0], tip[1], tip[2], 0.024f, 0.075f, 0.024f, handYaw, 1.0f, 0.58f, 0.18f, emissive = 0.9f, rotX = -102f + handPitch, rotZ = handRoll)
            }
            WorkbenchTool.MULTIMETER -> {
                val probeBody = palmPoint(-0.015f, -0.045f, -0.08f)
                val probeTip = palmPoint(-0.015f, -0.065f, -0.23f)
                val cordEnd = palmPoint(-0.015f, -0.032f, 0.06f)
                shader.drawMesh(MeshLibrary.meshScrewdriverGrip, probeBody[0], probeBody[1], probeBody[2], 0.038f, 0.24f, 0.038f, handYaw, 0.90f, 0.18f, 0.18f, rotX = 76f + handPitch, rotZ = handRoll)
                shader.drawMesh(MeshLibrary.unitCone, probeTip[0], probeTip[1], probeTip[2], 0.016f, 0.10f, 0.016f, handYaw, 0.92f, 0.92f, 0.88f, rotX = -104f + handPitch, rotZ = handRoll, metallic = 0.9f)
                // Red probe lead cable connected continuously from the probe handle tail to the bench multimeter jack
                drawCatenarySpan3D(shader, cordEnd[0], cordEnd[1], cordEnd[2], 1.62f, 0.22f, 0.36f, 0.014f, 0.88f, 0.16f, 0.16f)
            }
            WorkbenchTool.CLEAVER -> {
                val grip = palmPoint(0f, -0.05f, -0.10f)
                val lid = palmPoint(0f, -0.02f, -0.10f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, grip[0], grip[1], grip[2], 0.13f, 0.065f, 0.17f, handYaw, 0.14f, 0.44f, 0.82f, rotX = handPitch, rotZ = handRoll, tex = TexId.BRUSHED_METAL, metallic = 0.7f)
                shader.drawMesh(MeshLibrary.unitCube, lid[0], lid[1], lid[2], 0.095f, 0.022f, 0.11f, handYaw, 0.20f, 0.92f, 0.78f, emissive = 0.35f, rotX = handPitch, rotZ = handRoll)
            }
            WorkbenchTool.BRUSH -> {
                val handle = palmPoint(-0.01f, -0.048f, -0.07f)
                val bristles = palmPoint(-0.01f, -0.064f, -0.22f)
                shader.drawMesh(MeshLibrary.meshScrewdriverGrip, handle[0], handle[1], handle[2], 0.052f, 0.22f, 0.052f, handYaw, 0.78f, 0.56f, 0.32f, rotX = 76f + handPitch, rotZ = handRoll, tex = TexId.WOOD_WARM)
                shader.drawMesh(MeshLibrary.unitBeveledBox, bristles[0], bristles[1], bristles[2], 0.095f, 0.036f, 0.11f, handYaw, 0.94f, 0.90f, 0.78f, rotX = handPitch, rotZ = handRoll, tex = TexId.FABRIC_WEAVE)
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
                // Real 3D Router (router_with_antennas.glb) + Internal PCB (circiut_kit.glb) + lowpoly_resistor.glb + Threaded Bolts & Trays
                val isLidOpen = coverOpen || repairWork.lidRemoved
                val screwList = repairWork.screws.ifEmpty { defaultRouterScrews() }
                val removedScrews = screwList.filter { it.removed }
                val removedParts = repairWork.components.filter { it.state == PcbComponentState.REMOVED }

                val glbRouterClosed = GlbAssetRegistry.getRouterClosedModel()
                val glbRouterCradle = GlbAssetRegistry.getRouterInternalCradleModel()
                val glbRouterTop = GlbAssetRegistry.getRouterTopCoverModel()
                val routerScale = 5.0f * scale

                if (isLidOpen) {
                    // Base Router Lower Chassis Tray + Antennas & Rear Copper/Orange Ports
                    if (glbRouterCradle != null) {
                        shader.drawGlbModel(glbRouterCradle, tx, ty - 0.10f * scale, tz, routerScale, routerScale, routerScale, rotY = rotY + 180f)
                    }
                    shader.drawMesh(MeshLibrary.unitBeveledBox, tx, ty + 0.01f * scale, tz, 1.34f * scale, 0.12f * scale, 0.86f * scale, rotY, 0.12f, 0.15f, 0.21f, tex = TexId.PLASTIC_ROUGH, roughness = 0.54f)

                    // Real PCB Mainboard from circiut_kit.glb fitted inside router housing
                    val glbPcb = GlbAssetRegistry.getPcbBoardModel()
                    if (glbPcb != null) {
                        val px = 1.16f * scale / glbPcb.sizeX
                        val py = 0.034f * scale / glbPcb.sizeY
                        val pz = 0.72f * scale / glbPcb.sizeZ
                        shader.drawGlbModel(glbPcb, tx, ty + 0.075f * scale, tz, px, py, pz, rotY = rotY)
                    } else {
                        shader.drawMesh(MeshLibrary.unitBeveledBox, tx, ty + 0.09f * scale, tz, 1.16f * scale, 0.03f * scale, 0.72f * scale, rotY, 0.94f, 0.98f, 0.94f, tex = TexId.PCB_BOARD, roughness = 0.34f)
                    }

                    // Proportionally scaled Heatsink + Terminal Strip & Jumper Wires inside router
                    shader.drawMesh(MeshLibrary.meshHeatsinkFinned, tx - 0.43f * scale, ty + 0.135f * scale, tz + 0.16f * scale, 0.18f * scale, 0.06f * scale, 0.18f * scale, rotY, 0.86f, 0.72f, 0.34f, tex = TexId.BRUSHED_METAL, metallic = 0.88f)
                    val glbTerminal = GlbAssetRegistry.getPcbTerminalStripModel()
                    if (glbTerminal != null) {
                        val ts = fitGlbBoxScale(glbTerminal, 0.26f * scale, 0.052f * scale, 0.064f * scale)
                        shader.drawGlbModel(glbTerminal, tx - 0.34f * scale, ty + 0.112f * scale, tz - 0.25f * scale, ts, ts, ts, rotY = rotY)
                    }
                    val glbWire = GlbAssetRegistry.getPcbJumperWireModel()
                    if (glbWire != null) {
                        val ws = fitGlbBoxScale(glbWire, 0.16f * scale, 0.032f * scale, 0.042f * scale)
                        shader.drawGlbModel(glbWire, tx + 0.04f * scale, ty + 0.116f * scale, tz + 0.02f * scale, ws, ws, ws, rotY = rotY + 35f)
                    }

                    // Interactive PCB Electronic Components proportionally scaled to fit the router PCB!
                    val glbResistor = GlbAssetRegistry.getResistorModel()
                    val glbCapacitor = GlbAssetRegistry.getPcbCapacitorModel()
                    val glbIc = GlbAssetRegistry.getPcbIcModel()
                    val glbConn = GlbAssetRegistry.getPcbConnectorModel()

                    repairWork.components.forEach { cmp ->
                        if (cmp.state != PcbComponentState.REMOVED) {
                            val cx = tx + cmp.localX * scale
                            val cz = tz + cmp.localZ * scale
                            val isDamaged = cmp.state == PcbComponentState.DAMAGED
                            val isSelected = repairWork.selectedComponentId == cmp.id || repairWork.measuredTargetId == cmp.id

                            if (isSelected) {
                                val ringGlow = 0.55f + 0.35f * abs(sin(animTime * 5f))
                                shader.drawMesh(MeshLibrary.unitTorus, cx, ty + 0.122f * scale, cz, 0.11f * scale, 0.014f * scale, 0.11f * scale, rotY, 0.10f, 0.88f, 1.0f, 0.95f, ringGlow)
                            }

                            when (cmp.kind) {
                                ComponentKind.CAPACITOR_470UF -> {
                                    if (glbCapacitor != null) {
                                        val cs = fitGlbBoxScale(glbCapacitor, 0.080f * scale, (if (isDamaged) 0.128f else 0.108f) * scale, 0.080f * scale)
                                        shader.drawGlbModel(
                                            glbCapacitor, cx, ty + 0.112f * scale, cz, cs, cs, cs,
                                            rotY = rotY,
                                            tintR = if (isDamaged) 0.42f else 1f, tintG = if (isDamaged) 0.35f else 1f, tintB = if (isDamaged) 0.32f else 1f,
                                            emissiveBoost = if (isDamaged) blink * 0.25f else 0f
                                        )
                                    } else {
                                        shader.drawMesh(MeshLibrary.meshCapacitorRadial, cx, ty + 0.155f * scale, cz, 0.08f * scale, 0.11f * scale, 0.08f * scale, rotY, 0.95f, 0.96f, 0.98f, tex = TexId.CAPACITOR_SLEEVE)
                                    }
                                }
                                ComponentKind.RESISTOR_220, ComponentKind.RESISTOR_2K2 -> {
                                    if (glbResistor != null) {
                                        val rs = fitGlbBoxScale(glbResistor, 0.135f * scale, 0.028f * scale, 0.028f * scale)
                                        shader.drawGlbModel(
                                            glbResistor, cx, ty + 0.112f * scale, cz, rs, rs, rs,
                                            rotY = rotY + if (cmp.kind == ComponentKind.RESISTOR_2K2) 90f else 0f,
                                            tintR = if (isDamaged) 0.38f else 1f, tintG = if (isDamaged) 0.30f else 1f, tintB = if (isDamaged) 0.26f else 1f
                                        )
                                    } else {
                                        shader.drawMesh(MeshLibrary.meshResistorAxial, cx, ty + 0.13f * scale, cz, 0.14f * scale, 0.036f * scale, 0.036f * scale, rotY, 1f, 1f, 1f, tex = TexId.RESISTOR_BANDS)
                                    }
                                }
                                ComponentKind.IC_WIFI_SOC -> {
                                    if (glbIc != null) {
                                        val isc = fitGlbBoxScale(glbIc, 0.20f * scale, 0.044f * scale, 0.125f * scale)
                                        shader.drawGlbModel(
                                            glbIc, cx, ty + 0.112f * scale, cz, isc, isc, isc,
                                            rotY = rotY,
                                            tintR = if (isDamaged) 0.45f else 1f, tintG = if (isDamaged) 0.40f else 1f, tintB = if (isDamaged) 0.40f else 1f
                                        )
                                    } else {
                                        shader.drawMesh(MeshLibrary.meshIcPackage, cx, ty + 0.135f * scale, cz, 0.18f * scale, 0.042f * scale, 0.18f * scale, rotY, 1f, 1f, 1f, tex = TexId.IC_PACKAGE)
                                    }
                                }
                                ComponentKind.CONNECTOR_DC_LAN -> {
                                    if (glbConn != null) {
                                        val cs = fitGlbBoxScale(glbConn, 0.105f * scale, 0.062f * scale, 0.115f * scale)
                                        shader.drawGlbModel(glbConn, cx, ty + 0.112f * scale, cz, cs, cs, cs, rotY = rotY)
                                    } else {
                                        shader.drawMesh(MeshLibrary.meshConnectorJst, cx, ty + 0.14f * scale, cz, 0.11f * scale, 0.062f * scale, 0.10f * scale, rotY, 0.88f, 0.90f, 0.94f)
                                    }
                                }
                            }
                        }
                    }

                    // Dust patches when dirty & not cleaned yet
                    if ((deviceCondition == DeviceCondition.DIRTY || deviceCondition == DeviceCondition.FAULTY_COMPONENT) && !repairWork.dustCleaned) {
                        shader.drawMesh(MeshLibrary.unitSphere, tx + 0.08f * scale, ty + 0.125f * scale, tz + 0.04f * scale, 0.22f * scale, 0.025f * scale, 0.18f * scale, rotY, 0.64f, 0.60f, 0.54f, 0.78f, roughness = 0.95f)
                        shader.drawMesh(MeshLibrary.unitSphere, tx - 0.26f * scale, ty + 0.135f * scale, tz + 0.14f * scale, 0.16f * scale, 0.025f * scale, 0.15f * scale, rotY, 0.62f, 0.58f, 0.52f, 0.74f, roughness = 0.95f)
                    }

                    // Detached Router Upper Casing placed neatly beside the PCB!
                    if (glbRouterTop != null) {
                        shader.drawGlbModel(glbRouterTop, tx + 1.15f * scale, ty - 0.10f * scale, tz - 0.12f * scale, routerScale, routerScale, routerScale, rotY = rotY + 162f)
                    } else {
                        shader.drawMesh(MeshLibrary.meshRouterSculptedShell, tx + 1.08f * scale, ty - 0.02f * scale, tz - 0.14f * scale, 1.24f * scale, 0.18f * scale, 0.86f * scale, rotY - 18f, 0.18f, 0.24f, 0.34f, tex = TexId.PLASTIC_ROUGH)
                    }
                } else {
                    // Closed Complete 3D Router (router_with_antennas.glb)
                    if (glbRouterClosed != null) {
                        shader.drawGlbModel(glbRouterClosed, tx, ty - 0.11f * scale, tz, routerScale, routerScale, routerScale, rotY = rotY + 180f)
                    } else {
                        shader.drawMesh(MeshLibrary.unitBeveledBox, tx, ty, tz, 1.42f * scale, 0.22f * scale, 0.96f * scale, rotY, 0.12f, 0.15f, 0.21f, tex = TexId.PLASTIC_ROUGH, roughness = 0.54f)
                        shader.drawMesh(MeshLibrary.meshRouterSculptedShell, tx, ty + 0.15f * scale, tz, 1.38f * scale, 0.16f * scale, 0.92f * scale, rotY, 0.18f, 0.24f, 0.34f, tex = TexId.PLASTIC_ROUGH)
                    }

                    // 4 Interactive Threaded Screws (Phillips + / Flat -) mounted cleanly on router top corners
                    screwList.forEachIndexed { idx, bolt ->
                        val bx = tx + bolt.localX * scale
                        val bz = tz + bolt.localZ * scale
                        val boltBaseY = ty + 0.11f * scale
                        if (bolt.removed) {
                            shader.drawMesh(MeshLibrary.unitCylinder, bx, boltBaseY, bz, 0.042f * scale, 0.014f * scale, 0.042f * scale, rotY, 0.05f, 0.07f, 0.10f)
                        } else {
                            val lift = bolt.turnProgress * 0.16f * scale
                            val spin = rotY + bolt.turnProgress * 720f
                            val headMesh = if (bolt.headType == ScrewHeadType.PHILLIPS) MeshLibrary.meshScrewPhillips else MeshLibrary.meshScrewFlat
                            shader.drawMesh(headMesh, bx, boltBaseY + 0.01f * scale + lift, bz, 0.068f * scale, 0.036f * scale, 0.068f * scale, spin, 0.92f, 0.94f, 0.98f, tex = TexId.SCREW_STEEL, metallic = 0.92f, roughness = 0.24f)
                            if (bolt.turnProgress > 0.05f) {
                                shader.drawMesh(MeshLibrary.meshScrewThread, bx, boltBaseY - 0.025f * scale + lift, bz, 0.032f * scale, 0.08f * scale, 0.032f * scale, spin, 0.84f, 0.88f, 0.92f, tex = TexId.SCREW_STEEL, metallic = 0.9f)
                            }
                            if (idx == repairWork.selectedScrewIndex && repairWork.screwsRemoved < 4) {
                                shader.drawMesh(MeshLibrary.unitTorus, bx, boltBaseY + 0.015f * scale, bz, 0.095f * scale, 0.015f * scale, 0.095f * scale, 0f, 0.12f, 0.88f, 1.0f, 0.9f, blink * 0.7f)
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
                            ComponentKind.CAPACITOR_470UF -> {
                                val glbCap = GlbAssetRegistry.getPcbCapacitorModel()
                                if (glbCap != null) {
                                    val tc = fitGlbBoxScale(glbCap, 0.068f * scale, 0.095f * scale, 0.068f * scale)
                                    shader.drawGlbModel(glbCap, px, ty - 0.03f * scale, pz, tc, tc, tc, rotY = 22f, rotZ = 70f, tintR = 0.42f, tintG = 0.35f, tintB = 0.32f)
                                } else shader.drawMesh(MeshLibrary.meshCapacitorRadial, px, ty - 0.01f * scale, pz, 0.07f * scale, 0.09f * scale, 0.07f * scale, 22f, 0.32f, 0.26f, 0.24f, rotZ = 68f)
                            }
                            ComponentKind.IC_WIFI_SOC -> {
                                val glbIc = GlbAssetRegistry.getPcbIcModel()
                                if (glbIc != null) {
                                    val ti = fitGlbBoxScale(glbIc, 0.15f * scale, 0.035f * scale, 0.10f * scale)
                                    shader.drawGlbModel(glbIc, px, ty - 0.03f * scale, pz, ti, ti, ti, rotY = 15f)
                                } else shader.drawMesh(MeshLibrary.meshIcPackage, px, ty - 0.02f * scale, pz, 0.14f * scale, 0.04f * scale, 0.14f * scale, 15f, 0.35f, 0.35f, 0.35f, tex = TexId.IC_PACKAGE)
                            }
                            else -> {
                                val glbRes = GlbAssetRegistry.getResistorModel()
                                if (glbRes != null) {
                                    val tr = fitGlbBoxScale(glbRes, 0.10f * scale, 0.024f * scale, 0.024f * scale)
                                    shader.drawGlbModel(glbRes, px, ty - 0.03f * scale, pz, tr, tr, tr, rotY = 18f, tintR = 0.4f, tintG = 0.32f, tintB = 0.28f)
                                } else shader.drawMesh(MeshLibrary.meshResistorAxial, px, ty - 0.02f * scale, pz, 0.11f * scale, 0.03f * scale, 0.03f * scale, 18f, 0.5f, 0.5f, 0.5f, tex = TexId.RESISTOR_BANDS)
                            }
                        }
                    }
                }

                // Glowing Live Status LEDs synced to faultLed & signalQuality
                shader.drawMesh(MeshLibrary.unitSphere, tx - 0.36f * scale, ty + 0.06f * scale, tz + 0.44f * scale, 0.055f * scale, 0.045f * scale, 0.03f * scale, rotY, 0.08f, 0.95f, 0.52f, 1f, 0.85f)
                shader.drawMesh(MeshLibrary.unitSphere, tx - 0.12f * scale, ty + 0.06f * scale, tz + 0.44f * scale, 0.055f * scale, 0.045f * scale, 0.03f * scale, rotY, 0.0f, 0.85f, 1.0f, 1f, blink)
                val losEmissive = if (faultLed) blink else 0.05f
                shader.drawMesh(MeshLibrary.unitSphere, tx + 0.12f * scale, ty + 0.06f * scale, tz + 0.44f * scale, 0.055f * scale, 0.045f * scale, 0.03f * scale, rotY, 0.95f, 0.18f, 0.18f, 1f, losEmissive)
                shader.drawMesh(MeshLibrary.unitSphere, tx + 0.36f * scale, ty + 0.06f * scale, tz + 0.44f * scale, 0.055f * scale, 0.045f * scale, 0.03f * scale, rotY, 0.1f, 0.9f * signalQuality, 0.95f, 1f, 0.7f)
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

    fun fitGlbBoxScale(box: GlbModelData, maxW: Float, maxH: Float, maxD: Float): Float {
        return minOf(maxW / box.sizeX, maxH / box.sizeY, maxD / box.sizeZ)
    }

    fun drawVehicle3D(
        shader: GlShaderProgram,
        vehicle: VehicleType,
        x: Float,
        y: Float,
        z: Float,
        rotY: Float = 0f,
        cargoUpgradeLevel: Int = 1
    ) {
        when (vehicle) {
            VehicleType.MOTORBIKE -> {
                shader.drawMesh(MeshLibrary.unitCapsule, x, y + 0.42f, z, 0.42f, 0.38f, 1.35f, rotY, 0.10f, 0.42f, 0.86f, tex = TexId.PLASTIC_ROUGH)
                shader.drawMesh(MeshLibrary.unitCylinder, x - 0.48f, y + 0.22f, z, 0.44f, 0.12f, 0.44f, rotY, 0.12f, 0.14f, 0.16f, rotX = 90f, tex = TexId.RUBBER_CABLE)
                shader.drawMesh(MeshLibrary.unitCylinder, x + 0.48f, y + 0.22f, z, 0.44f, 0.12f, 0.44f, rotY, 0.12f, 0.14f, 0.16f, rotX = 90f, tex = TexId.RUBBER_CABLE)
                val boxScale = 1f + (cargoUpgradeLevel - 1) * 0.16f
                shader.drawMesh(MeshLibrary.unitBeveledBox, x - 0.38f, y + 0.74f, z, 0.38f * boxScale, 0.32f * boxScale, 0.42f * boxScale, rotY, 0.96f, 0.78f, 0.18f, emissive = 0.25f)
            }
            VehicleType.FOOT -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, y + 0.24f, z, 0.54f, 0.42f, 0.34f, rotY, 0.12f, 0.52f, 0.86f, tex = TexId.FABRIC_WEAVE)
            }
            VehicleType.TECH_VAN -> {
                shader.drawMesh(MeshLibrary.unitBeveledBox, x, y + 0.52f, z, 1.95f, 0.96f, 1.05f, rotY, 0.10f, 0.36f, 0.76f, tex = TexId.BRUSHED_METAL, metallic = 0.6f)
                shader.drawMesh(MeshLibrary.unitBeveledBox, x + 0.55f, y + 0.72f, z, 0.65f, 0.46f, 0.98f, rotY, 0.58f, 0.84f, 0.98f, 0.82f, roughness = 0.15f)
                val rackScale = 1f + (cargoUpgradeLevel - 1) * 0.12f
                shader.drawMesh(MeshLibrary.unitBeveledBox, x - 0.15f, y + 1.10f, z, 1.35f * rackScale, 0.20f, 0.84f * rackScale, rotY, 0.96f, 0.78f, 0.18f, 1f, 0.35f, tex = TexId.CARDBOARD_BOX)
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

        // Street asphalt & opposite ground plane sized cleanly for max zoom-out
        val roadX = -hw - 3.9f
        shader.drawMesh(MeshLibrary.unitCube, 0f, -0.14f, 0f, 44f, 0.10f, 44f, 0f, 0.20f, 0.34f, 0.24f, roughness = 0.92f)
        shader.drawMesh(MeshLibrary.unitCube, roadX, -0.10f, 0f, 4.1f, 0.16f, 34f, 0f, 0.84f, 0.85f, 0.88f, tex = TexId.ASPHALT, tileU = 2f, tileV = 14f, roughness = 0.72f)
        shader.drawMesh(MeshLibrary.unitCube, roadX - 3.2f, -0.06f, 0f, 3.8f, 0.22f, 34f, 0f, 0.26f, 0.48f, 0.28f, roughness = 0.88f)
        for (dz in -15..15 step 3) {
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

        // Animated passing individual vehicles split from low_poly_vehicle_mini_pack_7.glb
        val carCount = if (graphicsQuality == 0) 1 else 2
        val carColors = listOf(Triple(0.18f, 0.54f, 0.88f), Triple(0.84f, 0.26f, 0.24f))
        for (c in 0 until carCount) {
            val speed = 2.6f + c * 0.9f
            val phase = animTime * speed + c * 11f
            val loopIdx = (phase / 24f).toInt()
            val zTravel = -12f + (phase % 24f)
            val cx = roadX + if (c == 0) -0.82f else 0.82f
            val dirZ = if (c == 0) zTravel else -zTravel
            if (!Asset3dManager.shouldCullExterior(graphicsQuality, cx, dirZ, camX, camZ)) {
                val glbVeh = GlbAssetRegistry.getVehiclePackModel(c + loopIdx * 2)
                if (glbVeh != null) {
                    val vs = fitGlbBoxScale(glbVeh, 1.05f, 1.08f, 2.15f)
                    val vehYaw = if (c == 0) 0f else 180f // van.* models face +Z
                    shader.drawGlbModel(glbVeh, cx, -0.02f, dirZ, vs, vs, vs, rotY = vehYaw)
                    if (isNight || weather.rainIntensity > 0.4f) {
                        val halfLen = glbVeh.sizeZ * vs * 0.5f
                        val beamZ = dirZ + if (c == 0) halfLen else -halfLen
                        shader.drawMesh(MeshLibrary.unitSphere, cx, 0.34f, beamZ, 0.16f, 0.10f, 0.12f, 0f, 1.0f, 0.94f, 0.65f, 0.9f, 0.85f)
                    }
                } else {
                    val lod = Asset3dManager.computeLod(graphicsQuality, cx, dirZ, camX, camZ)
                    val yaw = if (c == 0) 270f else 90f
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

        // Animated strolling neighborhood pedestrian on the front sidewalk (real character-large.glb + walk.glb)
        val pedZ = -4.5f + ((animTime * 1.15f) % 9.0f)
        val pedX = -hw - 1.10f
        if (!Asset3dManager.shouldCullExterior(graphicsQuality, pedX, pedZ, camX, camZ)) {
            val drewGlb = drawGlbCharacter3D(
                shader = shader,
                x = pedX,
                y = 0f,
                z = pedZ,
                yaw = 0f,
                animTime = animTime,
                walkBlend = 1f,
                pose = "idle",
                matInstance = CharacterMaterialInstance(
                    shirtR = 0.16f, shirtG = 0.62f, shirtB = 0.88f,
                    pantsR = 0.18f, pantsG = 0.24f, pantsB = 0.36f
                ),
                scale = 0.50f
            )
            if (!drewGlb) {
                val stride = sin(animTime * 5.2f) * 18f
                shader.drawMesh(MeshLibrary.meshLimbTapered, pedX - 0.08f, 0.28f, pedZ, 0.13f, 0.52f, 0.13f, 0f, 0.18f, 0.24f, 0.36f, rotX = stride)
                shader.drawMesh(MeshLibrary.meshLimbTapered, pedX + 0.08f, 0.28f, pedZ, 0.13f, 0.52f, 0.13f, 0f, 0.18f, 0.24f, 0.36f, rotX = -stride)
                shader.drawMesh(MeshLibrary.meshHumanTorso, pedX, 0.82f, pedZ, 0.38f, 0.52f, 0.24f, 0f, 0.16f, 0.62f, 0.88f, tex = TexId.FABRIC_WEAVE)
                shader.drawMesh(MeshLibrary.meshHumanHead, pedX, 1.24f, pedZ, 0.26f, 0.28f, 0.26f, 0f, 0.90f, 0.73f, 0.59f, tex = TexId.SKIN_TONE)
            }
        }
    }
}
