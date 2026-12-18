package com.example.engine3d

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class MeshBuffer(
    vertices: FloatArray,
    val vertexCount: Int
) {
    val buffer: FloatBuffer = ByteBuffer
        .allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(vertices)
            position(0)
        }
}

object MeshLibrary {

    // Interleaved layout: px, py, pz, nx, ny, nz, u, v (8 floats = 32 bytes per vertex)
    const val STRIDE_FLOATS = 8
    const val STRIDE_BYTES = 32

    val unitCube: MeshBuffer by lazy { buildUnitCube() }
    val unitBeveledBox: MeshBuffer by lazy { buildUnitBeveledBox(bevel = 0.07f) }
    val unitCylinder: MeshBuffer by lazy { buildCylinder(24) }
    val unitCone: MeshBuffer by lazy { buildCone(20) }
    val unitTorus: MeshBuffer by lazy { buildTorus(majorSegments = 24, minorSegments = 12, majorR = 0.40f, minorR = 0.09f) }
    val unitPrism: MeshBuffer by lazy { buildGablePrism() }
    val unitPlane: MeshBuffer by lazy { buildUnitPlane() }
    val unitSphere: MeshBuffer by lazy { buildUnitSphere(latSegments = 16, lonSegments = 22) }
    val unitCapsule: MeshBuffer by lazy { buildUnitCapsule(segments = 18, capRings = 6) }
    val unitRoundedBox: MeshBuffer by lazy { buildRoundedTorso(segments = 18) }

    // Bespoke Electronics, Fasteners, Tools & Humanoid Topology Meshes
    val meshScrewPhillips: MeshBuffer by lazy { buildScrewHead(isPhillips = true) }
    val meshScrewFlat: MeshBuffer by lazy { buildScrewHead(isPhillips = false) }
    val meshScrewThread: MeshBuffer by lazy { buildThreadedShaft(turns = 5, segments = 14) }
    val meshCapacitorRadial: MeshBuffer by lazy { buildCapacitorRadial(segments = 18) }
    val meshResistorAxial: MeshBuffer by lazy { buildResistorAxial(segments = 16) }
    val meshIcPackage: MeshBuffer by lazy { buildIcWithPins() }
    val meshConnectorJst: MeshBuffer by lazy { buildConnectorJst() }
    val meshRouterSculptedShell: MeshBuffer by lazy { buildRouterSculptedShell() }
    val meshMultimeterBody: MeshBuffer by lazy { buildMultimeterBody() }
    val meshScrewdriverGrip: MeshBuffer by lazy { buildFlutedGrip(flutes = 6, segments = 24) }
    val meshHumanHead: MeshBuffer by lazy { buildSculptedHumanHead() }
    val meshHumanTorso: MeshBuffer by lazy { buildSculptedHumanTorso(segments = 22) }
    val meshLimbTapered: MeshBuffer by lazy { buildTaperedLimb(segments = 16) }
    val meshShoeSculpted: MeshBuffer by lazy { buildSculptedShoe() }
    val meshPalmAnatomical: MeshBuffer by lazy { buildAnatomicalPalm() }
    val meshFingerPhalanx: MeshBuffer by lazy { buildFingerPhalanx(segments = 12) }

    // HD Low Poly Furniture, Environment, Fiber & Character Accessory Meshes
    val meshChairSculpted: MeshBuffer by lazy { buildSculptedChair() }
    val meshSofaPlush: MeshBuffer by lazy { buildSculptedSofa() }
    val meshTreeCanopy: MeshBuffer by lazy { buildTreeCanopy(segments = 14) }
    val meshCarSedan: MeshBuffer by lazy { buildSedanBody() }
    val meshSmaAntenna: MeshBuffer by lazy { buildSmaAntenna() }
    val meshHeatsinkFinned: MeshBuffer by lazy { buildHeatsinkFinned(fins = 5) }
    val meshLadderFrame: MeshBuffer by lazy { buildLadderFrame(rungs = 6) }
    val meshCatenaryCable: MeshBuffer by lazy { buildCatenaryCable(segments = 12, sag = 0.24f) }
    val meshLeafCluster: MeshBuffer by lazy { buildLeafCluster() }
    val meshHairHijab: MeshBuffer by lazy { buildHairHijab() }
    val meshCapVisor: MeshBuffer by lazy { buildCapVisor() }

    private fun buildUnitPlane(): MeshBuffer {
        val v = floatArrayOf(
            -0.5f, 0f, -0.5f, 0f, 1f, 0f, 0f, 0f,
            -0.5f, 0f, 0.5f, 0f, 1f, 0f, 0f, 1f,
            0.5f, 0f, 0.5f, 0f, 1f, 0f, 1f, 1f,

            -0.5f, 0f, -0.5f, 0f, 1f, 0f, 0f, 0f,
            0.5f, 0f, 0.5f, 0f, 1f, 0f, 1f, 1f,
            0.5f, 0f, -0.5f, 0f, 1f, 0f, 1f, 0f
        )
        return MeshBuffer(v, 6)
    }

    private fun buildUnitCube(): MeshBuffer {
        val faces = ArrayList<Float>(36 * STRIDE_FLOATS)
        fun quad(
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            x4: Float, y4: Float, z4: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            fun add(x: Float, y: Float, z: Float, u: Float, v: Float) {
                faces.add(x); faces.add(y); faces.add(z)
                faces.add(nx); faces.add(ny); faces.add(nz)
                faces.add(u); faces.add(v)
            }
            add(x1, y1, z1, 0f, 1f); add(x2, y2, z2, 1f, 1f); add(x3, y3, z3, 1f, 0f)
            add(x1, y1, z1, 0f, 1f); add(x3, y3, z3, 1f, 0f); add(x4, y4, z4, 0f, 0f)
        }
        val h = 0.5f
        quad(-h, -h, h, h, -h, h, h, h, h, -h, h, h, 0f, 0f, 1f)
        quad(h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -h, 0f, 0f, -1f)
        quad(-h, -h, -h, -h, -h, h, -h, h, h, -h, h, -h, -1f, 0f, 0f)
        quad(h, -h, h, h, -h, -h, h, h, -h, h, h, h, 1f, 0f, 0f)
        quad(-h, h, h, h, h, h, h, h, -h, -h, h, -h, 0f, 1f, 0f)
        quad(-h, -h, -h, h, -h, -h, h, -h, h, -h, -h, h, 0f, -1f, 0f)
        return MeshBuffer(faces.toFloatArray(), 36)
    }

    /**
     * Chamfered / beveled box so router shells, desks, casings, and cardboard boxes catch realistic edge highlights.
     */
    private fun buildUnitBeveledBox(bevel: Float): MeshBuffer {
        val data = ArrayList<Float>()
        val h = 0.5f
        val c = h - bevel

        fun emitTri(p1: FloatArray, p2: FloatArray, p3: FloatArray, u1: Float, v1: Float, u2: Float, v2: Float, u3: Float, v3: Float) {
            val ux = p2[0] - p1[0]; val uy = p2[1] - p1[1]; val uz = p2[2] - p1[2]
            val vx = p3[0] - p1[0]; val vy = p3[1] - p1[1]; val vz = p3[2] - p1[2]
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
            nx /= len; ny /= len; nz /= len
            // Ensure normal points outward from box center
            val cx = (p1[0] + p2[0] + p3[0]) / 3f
            val cy = (p1[1] + p2[1] + p3[1]) / 3f
            val cz = (p1[2] + p2[2] + p3[2]) / 3f
            if (nx * cx + ny * cy + nz * cz < 0f) {
                nx = -nx; ny = -ny; nz = -nz
                data.add(p1[0]); data.add(p1[1]); data.add(p1[2]); data.add(nx); data.add(ny); data.add(nz); data.add(u1); data.add(v1)
                data.add(p3[0]); data.add(p3[1]); data.add(p3[2]); data.add(nx); data.add(ny); data.add(nz); data.add(u3); data.add(v3)
                data.add(p2[0]); data.add(p2[1]); data.add(p2[2]); data.add(nx); data.add(ny); data.add(nz); data.add(u2); data.add(v2)
            } else {
                data.add(p1[0]); data.add(p1[1]); data.add(p1[2]); data.add(nx); data.add(ny); data.add(nz); data.add(u1); data.add(v1)
                data.add(p2[0]); data.add(p2[1]); data.add(p2[2]); data.add(nx); data.add(ny); data.add(nz); data.add(u2); data.add(v2)
                data.add(p3[0]); data.add(p3[1]); data.add(p3[2]); data.add(nx); data.add(ny); data.add(nz); data.add(u3); data.add(v3)
            }
        }

        fun quad(a: FloatArray, b: FloatArray, d: FloatArray, e: FloatArray) {
            emitTri(a, b, d, 0f, 1f, 1f, 1f, 1f, 0f)
            emitTri(a, d, e, 0f, 1f, 1f, 0f, 0f, 0f)
        }

        // Top inset face & bottom inset face
        val t00 = floatArrayOf(-c, h, c); val t10 = floatArrayOf(c, h, c); val t11 = floatArrayOf(c, h, -c); val t01 = floatArrayOf(-c, h, -c)
        val b00 = floatArrayOf(-c, -h, c); val b10 = floatArrayOf(c, -h, c); val b11 = floatArrayOf(c, -h, -c); val b01 = floatArrayOf(-c, -h, -c)

        // Upper shoulder ring (at y = c, full h extent on x/z)
        val ut00 = floatArrayOf(-c, c, h); val ut10 = floatArrayOf(c, c, h)
        val ur10 = floatArrayOf(h, c, c); val ur11 = floatArrayOf(h, c, -c)
        val ub11 = floatArrayOf(c, c, -h); val ub01 = floatArrayOf(-c, c, -h)
        val ul01 = floatArrayOf(-h, c, -c); val ul00 = floatArrayOf(-h, c, c)

        // Lower shoulder ring (at y = -c)
        val dt00 = floatArrayOf(-c, -c, h); val dt10 = floatArrayOf(c, -c, h)
        val dr10 = floatArrayOf(h, -c, c); val dr11 = floatArrayOf(h, -c, -c)
        val db11 = floatArrayOf(c, -c, -h); val db01 = floatArrayOf(-c, -c, -h)
        val dl01 = floatArrayOf(-h, -c, -c); val dl00 = floatArrayOf(-h, -c, c)

        quad(t00, t10, t11, t01)
        quad(b01, b11, b10, b00)

        // 4 Vertical main faces
        quad(dt00, dt10, ut10, ut00)
        quad(dr10, dr11, ur11, ur10)
        quad(db11, db01, ub01, ub11)
        quad(dl01, dl00, ul00, ul01)

        // 4 Vertical corner chamfers
        quad(dt10, dr10, ur10, ut10)
        quad(dr11, db11, ub11, ur11)
        quad(db01, dl01, ul01, ub01)
        quad(dl00, dt00, ut00, ul00)

        // Top 4 bevel slopes
        quad(ut00, ut10, t10, t00)
        quad(ur10, ur11, t11, t10)
        quad(ub11, ub01, t01, t11)
        quad(ul01, ul00, t00, t01)

        // Top 4 corner triangles
        emitTri(ut10, ur10, t10, 0f, 0f, 1f, 0f, 0.5f, 1f)
        emitTri(ur11, ub11, t11, 0f, 0f, 1f, 0f, 0.5f, 1f)
        emitTri(ub01, ul01, t01, 0f, 0f, 1f, 0f, 0.5f, 1f)
        emitTri(ul00, ut00, t00, 0f, 0f, 1f, 0f, 0.5f, 1f)

        // Bottom 4 bevel slopes
        quad(b00, b10, dt10, dt00)
        quad(b10, b11, dr11, dr10)
        quad(b11, b01, db01, db11)
        quad(b01, b00, dl00, dl01)

        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    private fun buildCylinder(segments: Int): MeshBuffer {
        val data = ArrayList<Float>(segments * 15 * STRIDE_FLOATS)
        fun add(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float) {
            data.add(x); data.add(y); data.add(z)
            data.add(nx); data.add(ny); data.add(nz)
            data.add(u); data.add(v)
        }
        for (i in 0 until segments) {
            val u0 = i.toFloat() / segments
            val u1 = (i + 1).toFloat() / segments
            val a0 = (2.0 * PI * i / segments).toFloat()
            val a1 = (2.0 * PI * (i + 1) / segments).toFloat()
            val x0 = cos(a0) * 0.5f; val z0 = sin(a0) * 0.5f
            val x1 = cos(a1) * 0.5f; val z1 = sin(a1) * 0.5f
            val nx0 = cos(a0); val nz0 = sin(a0)
            val nx1 = cos(a1); val nz1 = sin(a1)

            add(x0, -0.5f, z0, nx0, 0f, nz0, u0, 1f)
            add(x1, -0.5f, z1, nx1, 0f, nz1, u1, 1f)
            add(x1, 0.5f, z1, nx1, 0f, nz1, u1, 0f)

            add(x0, -0.5f, z0, nx0, 0f, nz0, u0, 1f)
            add(x1, 0.5f, z1, nx1, 0f, nz1, u1, 0f)
            add(x0, 0.5f, z0, nx0, 0f, nz0, u0, 0f)

            add(0f, 0.5f, 0f, 0f, 1f, 0f, 0.5f, 0.5f)
            add(x0, 0.5f, z0, 0f, 1f, 0f, 0.5f + x0, 0.5f + z0)
            add(x1, 0.5f, z1, 0f, 1f, 0f, 0.5f + x1, 0.5f + z1)

            add(0f, -0.5f, 0f, 0f, -1f, 0f, 0.5f, 0.5f)
            add(x1, -0.5f, z1, 0f, -1f, 0f, 0.5f + x1, 0.5f + z1)
            add(x0, -0.5f, z0, 0f, -1f, 0f, 0.5f + x0, 0.5f + z0)
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    private fun buildCone(segments: Int): MeshBuffer {
        val data = ArrayList<Float>(segments * 6 * STRIDE_FLOATS)
        fun add(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float) {
            data.add(x); data.add(y); data.add(z)
            data.add(nx); data.add(ny); data.add(nz)
            data.add(u); data.add(v)
        }
        for (i in 0 until segments) {
            val u0 = i.toFloat() / segments
            val u1 = (i + 1).toFloat() / segments
            val a0 = (2.0 * PI * i / segments).toFloat()
            val a1 = (2.0 * PI * (i + 1) / segments).toFloat()
            val x0 = cos(a0) * 0.5f; val z0 = sin(a0) * 0.5f
            val x1 = cos(a1) * 0.5f; val z1 = sin(a1) * 0.5f
            val am = (a0 + a1) * 0.5f
            add(x0, -0.5f, z0, cos(a0) * 0.89f, 0.45f, sin(a0) * 0.89f, u0, 1f)
            add(x1, -0.5f, z1, cos(a1) * 0.89f, 0.45f, sin(a1) * 0.89f, u1, 1f)
            add(0f, 0.5f, 0f, cos(am) * 0.89f, 0.45f, sin(am) * 0.89f, (u0 + u1) * 0.5f, 0f)

            add(0f, -0.5f, 0f, 0f, -1f, 0f, 0.5f, 0.5f)
            add(x1, -0.5f, z1, 0f, -1f, 0f, 0.5f + x1, 0.5f + z1)
            add(x0, -0.5f, z0, 0f, -1f, 0f, 0.5f + x0, 0.5f + z0)
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    private fun buildTorus(majorSegments: Int, minorSegments: Int, majorR: Float, minorR: Float): MeshBuffer {
        val data = ArrayList<Float>(majorSegments * minorSegments * 6 * STRIDE_FLOATS)
        fun sample(uFrac: Float, vFrac: Float): FloatArray {
            val theta = (2.0 * PI * uFrac).toFloat()
            val phi = (2.0 * PI * vFrac).toFloat()
            val ct = cos(theta); val st = sin(theta)
            val cp = cos(phi); val sp = sin(phi)
            val r = majorR + minorR * cp
            return floatArrayOf(
                ct * r, minorR * sp, st * r,
                ct * cp, sp, st * cp,
                uFrac, vFrac
            )
        }
        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }
        for (i in 0 until majorSegments) {
            val u0 = i.toFloat() / majorSegments
            val u1 = (i + 1).toFloat() / majorSegments
            for (j in 0 until minorSegments) {
                val v0 = j.toFloat() / minorSegments
                val v1 = (j + 1).toFloat() / minorSegments
                val p00 = sample(u0, v0); val p10 = sample(u1, v0)
                val p11 = sample(u1, v1); val p01 = sample(u0, v1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    private fun buildGablePrism(): MeshBuffer {
        val data = ArrayList<Float>()
        fun tri(x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, x3: Float, y3: Float, z3: Float, nx: Float, ny: Float, nz: Float) {
            data.add(x1); data.add(y1); data.add(z1); data.add(nx); data.add(ny); data.add(nz); data.add(0f); data.add(1f)
            data.add(x2); data.add(y2); data.add(z2); data.add(nx); data.add(ny); data.add(nz); data.add(1f); data.add(1f)
            data.add(x3); data.add(y3); data.add(z3); data.add(nx); data.add(ny); data.add(nz); data.add(0.5f); data.add(0f)
        }
        fun quad(x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, x3: Float, y3: Float, z3: Float, x4: Float, y4: Float, z4: Float, nx: Float, ny: Float, nz: Float) {
            data.add(x1); data.add(y1); data.add(z1); data.add(nx); data.add(ny); data.add(nz); data.add(0f); data.add(1f)
            data.add(x2); data.add(y2); data.add(z2); data.add(nx); data.add(ny); data.add(nz); data.add(1f); data.add(1f)
            data.add(x3); data.add(y3); data.add(z3); data.add(nx); data.add(ny); data.add(nz); data.add(1f); data.add(0f)
            data.add(x1); data.add(y1); data.add(z1); data.add(nx); data.add(ny); data.add(nz); data.add(0f); data.add(1f)
            data.add(x3); data.add(y3); data.add(z3); data.add(nx); data.add(ny); data.add(nz); data.add(1f); data.add(0f)
            data.add(x4); data.add(y4); data.add(z4); data.add(nx); data.add(ny); data.add(nz); data.add(0f); data.add(0f)
        }
        val h = 0.5f
        tri(-h, -h, h, h, -h, h, 0f, h, h, 0f, 0f, 1f)
        tri(h, -h, -h, -h, -h, -h, 0f, h, -h, 0f, 0f, -1f)
        quad(h, -h, h, h, -h, -h, 0f, h, -h, 0f, h, h, 0.89f, 0.45f, 0f)
        quad(-h, -h, -h, -h, -h, h, 0f, h, h, 0f, h, -h, -0.89f, 0.45f, 0f)
        quad(-h, -h, -h, h, -h, -h, h, -h, h, -h, -h, h, 0f, -1f, 0f)
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    private fun buildUnitSphere(latSegments: Int, lonSegments: Int): MeshBuffer {
        val data = ArrayList<Float>(latSegments * lonSegments * 6 * STRIDE_FLOATS)
        val r = 0.5f

        fun addVertex(theta: Float, phi: Float, u: Float, v: Float) {
            val sinT = sin(theta); val cosT = cos(theta)
            val cosP = cos(phi); val sinP = sin(phi)
            val nx = sinT * cosP; val ny = cosT; val nz = sinT * sinP
            data.add(nx * r); data.add(ny * r); data.add(nz * r)
            data.add(nx); data.add(ny); data.add(nz)
            data.add(u); data.add(v)
        }

        for (lat in 0 until latSegments) {
            val v0 = lat.toFloat() / latSegments
            val v1 = (lat + 1).toFloat() / latSegments
            val t0 = (PI * v0).toFloat()
            val t1 = (PI * v1).toFloat()
            for (lon in 0 until lonSegments) {
                val u0 = lon.toFloat() / lonSegments
                val u1 = (lon + 1).toFloat() / lonSegments
                val p0 = (2.0 * PI * u0).toFloat()
                val p1 = (2.0 * PI * u1).toFloat()

                addVertex(t0, p0, u0, v0); addVertex(t1, p0, u0, v1); addVertex(t1, p1, u1, v1)
                addVertex(t0, p0, u0, v0); addVertex(t1, p1, u1, v1); addVertex(t0, p1, u1, v0)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    private fun buildUnitCapsule(segments: Int, capRings: Int): MeshBuffer {
        val data = ArrayList<Float>()
        val r = 0.5f
        val cylHalf = 0.25f

        fun addP(px: Float, py: Float, pz: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float) {
            val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
            data.add(px); data.add(py); data.add(pz)
            data.add(nx / len); data.add(ny / len); data.add(nz / len)
            data.add(u); data.add(v)
        }

        data class Ring(val y: Float, val rad: Float, val ny: Float, val nRad: Float, val v: Float)
        val rings = ArrayList<Ring>()

        for (i in 0..capRings) {
            val frac = i.toFloat() / capRings
            val lat = (-PI / 2.0 + (PI / 2.0) * frac).toFloat()
            val nRad = cos(lat); val ny = sin(lat)
            rings.add(Ring(-cylHalf + ny * (r * 0.5f), nRad * r, ny, nRad, 1f - frac * 0.35f))
        }
        for (i in 0..capRings) {
            val frac = i.toFloat() / capRings
            val lat = ((PI / 2.0) * frac).toFloat()
            val nRad = cos(lat); val ny = sin(lat)
            rings.add(Ring(cylHalf + ny * (r * 0.5f), nRad * r, ny, nRad, 0.65f - frac * 0.65f))
        }

        for (ri in 0 until rings.size - 1) {
            val r0 = rings[ri]; val r1 = rings[ri + 1]
            for (s in 0 until segments) {
                val u0 = s.toFloat() / segments; val u1 = (s + 1).toFloat() / segments
                val p0 = (2.0 * PI * u0).toFloat(); val p1 = (2.0 * PI * u1).toFloat()
                val c0 = cos(p0); val s0 = sin(p0); val c1 = cos(p1); val s1 = sin(p1)

                addP(c0 * r0.rad, r0.y, s0 * r0.rad, c0 * r0.nRad, r0.ny, s0 * r0.nRad, u0, r0.v)
                addP(c0 * r1.rad, r1.y, s0 * r1.rad, c0 * r1.nRad, r1.ny, s0 * r1.nRad, u0, r1.v)
                addP(c1 * r1.rad, r1.y, s1 * r1.rad, c1 * r1.nRad, r1.ny, s1 * r1.nRad, u1, r1.v)

                addP(c0 * r0.rad, r0.y, s0 * r0.rad, c0 * r0.nRad, r0.ny, s0 * r0.nRad, u0, r0.v)
                addP(c1 * r1.rad, r1.y, s1 * r1.rad, c1 * r1.nRad, r1.ny, s1 * r1.nRad, u1, r1.v)
                addP(c1 * r0.rad, r0.y, s1 * r0.rad, c1 * r0.nRad, r0.ny, s1 * r0.nRad, u1, r0.v)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    private fun buildRoundedTorso(segments: Int): MeshBuffer {
        val data = ArrayList<Float>()
        val stacks = 10

        fun samplePoint(vFrac: Float, uFrac: Float): FloatArray {
            val angle = (2.0 * PI * uFrac).toFloat()
            val t = vFrac * PI.toFloat()
            val sinT = sin(t); val cosT = cos(t)
            val shoulderCurve = 1.0f + 0.16f * sin(vFrac * PI.toFloat() * 1.4f) - 0.14f * vFrac
            val rx = 0.50f * shoulderCurve * sinT
            val rz = 0.42f * shoulderCurve * sinT
            val ry = 0.50f * cosT
            return floatArrayOf(
                cos(angle) * rx, ry, sin(angle) * rz,
                cos(angle) * sinT, cosT, sin(angle) * sinT,
                uFrac, vFrac
            )
        }

        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }

        for (st in 0 until stacks) {
            val v0 = st.toFloat() / stacks; val v1 = (st + 1).toFloat() / stacks
            for (sg in 0 until segments) {
                val u0 = sg.toFloat() / segments; val u1 = (sg + 1).toFloat() / segments
                val p00 = samplePoint(v0, u0); val p10 = samplePoint(v1, u0)
                val p11 = samplePoint(v1, u1); val p01 = samplePoint(v0, u1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    /**
     * Helical / ribbed screw & bolt thread shaft tapering toward tip.
     */
    private fun buildThreadedShaft(turns: Int, segments: Int): MeshBuffer {
        val data = ArrayList<Float>()
        val stacks = turns * 4
        fun sample(vFrac: Float, uFrac: Float): FloatArray {
            val angle = (2.0 * PI * uFrac).toFloat()
            val y = 0.5f - vFrac
            val tipTaper = if (vFrac > 0.78f) 1f - ((vFrac - 0.78f) / 0.22f) * 0.75f else 1f
            val threadPhase = (vFrac * turns + uFrac) * 2.0 * PI
            val threadRidge = 0.36f + 0.14f * sin(threadPhase).toFloat()
            val r = threadRidge * tipTaper
            val c = cos(angle); val s = sin(angle)
            val ny = 0.22f * cos(threadPhase).toFloat()
            val len = sqrt(c * c + ny * ny + s * s).coerceAtLeast(1e-4f)
            return floatArrayOf(c * r, y, s * r, c / len, ny / len, s / len, uFrac, vFrac)
        }
        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }
        for (st in 0 until stacks) {
            val v0 = st.toFloat() / stacks; val v1 = (st + 1).toFloat() / stacks
            for (sg in 0 until segments) {
                val u0 = sg.toFloat() / segments; val u1 = (sg + 1).toFloat() / segments
                val p00 = sample(v0, u0); val p10 = sample(v1, u0)
                val p11 = sample(v1, u1); val p01 = sample(v0, u1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    /**
     * Domed pan/washer screw head with physical recessed Phillips (+) or Flat (-) drive groove.
     */
    private fun buildScrewHead(isPhillips: Boolean): MeshBuffer {
        val data = ArrayList<Float>()
        val segments = 24
        val rings = 6
        fun sample(rFrac: Float, uFrac: Float): FloatArray {
            val a = (2.0 * PI * uFrac).toFloat()
            val x = cos(a) * rFrac * 0.5f
            val z = sin(a) * rFrac * 0.5f
            val dome = sqrt((1f - rFrac * rFrac * 0.72f).coerceAtLeast(0.02f)) * 0.48f - 0.18f
            val inCrossH = kotlin.math.abs(z) < 0.085f && rFrac < 0.65f
            val inCrossV = kotlin.math.abs(x) < 0.085f && rFrac < 0.65f
            val inRecess = if (isPhillips) (inCrossH || inCrossV) else inCrossH
            val y = if (inRecess) dome - 0.18f else dome
            val nx = cos(a) * rFrac * 0.65f
            val nz = sin(a) * rFrac * 0.65f
            val ny = if (inRecess) 0.45f else 0.92f
            val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
            return floatArrayOf(x, y, z, nx / l, ny / l, nz / l, 0.5f + x, 0.5f + z)
        }
        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }
        for (rg in 0 until rings) {
            val r0 = rg.toFloat() / rings; val r1 = (rg + 1).toFloat() / rings
            for (sg in 0 until segments) {
                val u0 = sg.toFloat() / segments; val u1 = (sg + 1).toFloat() / segments
                val p00 = sample(r0, u0); val p10 = sample(r1, u0)
                val p11 = sample(r1, u1); val p01 = sample(r0, u1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        // Bottom flange ring
        for (sg in 0 until segments) {
            val u0 = sg.toFloat() / segments; val u1 = (sg + 1).toFloat() / segments
            val a0 = (2.0 * PI * u0).toFloat(); val a1 = (2.0 * PI * u1).toFloat()
            val x0 = cos(a0) * 0.5f; val z0 = sin(a0) * 0.5f
            val x1 = cos(a1) * 0.5f; val z1 = sin(a1) * 0.5f
            emit(floatArrayOf(0f, -0.30f, 0f, 0f, -1f, 0f, 0.5f, 0.5f))
            emit(floatArrayOf(x1, -0.30f, z1, 0f, -1f, 0f, 0.5f + x1, 0.5f + z1))
            emit(floatArrayOf(x0, -0.30f, z0, 0f, -1f, 0f, 0.5f + x0, 0.5f + z0))
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    /**
     * Radial electrolytic capacitor sleeve with neck crimp groove & top pressure-relief vent cap.
     */
    private fun buildCapacitorRadial(segments: Int): MeshBuffer {
        val data = ArrayList<Float>()
        val stacks = 10
        fun radProfile(v: Float): Float = when {
            v < 0.08f -> 0.40f + v * 1.1f
            v in 0.72f..0.82f -> 0.43f // neck crimp groove
            v > 0.94f -> 0.44f
            else -> 0.48f
        }
        fun sample(vFrac: Float, uFrac: Float): FloatArray {
            val a = (2.0 * PI * uFrac).toFloat()
            val y = 0.5f - vFrac
            val r = radProfile(vFrac)
            return floatArrayOf(cos(a) * r, y, sin(a) * r, cos(a), 0f, sin(a), uFrac, vFrac)
        }
        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }
        for (st in 0 until stacks) {
            val v0 = st.toFloat() / stacks; val v1 = (st + 1).toFloat() / stacks
            for (sg in 0 until segments) {
                val u0 = sg.toFloat() / segments; val u1 = (sg + 1).toFloat() / segments
                val p00 = sample(v0, u0); val p10 = sample(v1, u0)
                val p11 = sample(v1, u1); val p01 = sample(v0, u1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        for (sg in 0 until segments) {
            val a0 = (2.0 * PI * sg / segments).toFloat()
            val a1 = (2.0 * PI * (sg + 1) / segments).toFloat()
            val x0 = cos(a0) * 0.40f; val z0 = sin(a0) * 0.40f
            val x1 = cos(a1) * 0.40f; val z1 = sin(a1) * 0.40f
            emit(floatArrayOf(0f, 0.49f, 0f, 0f, 1f, 0f, 0.5f, 0.5f))
            emit(floatArrayOf(x0, 0.49f, z0, 0f, 1f, 0f, 0.5f + x0, 0.5f + z0))
            emit(floatArrayOf(x1, 0.49f, z1, 0f, 1f, 0f, 0.5f + x1, 0.5f + z1))
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    /**
     * Waisted dog-bone axial resistor body aligned along X axis (u runs along length for color bands).
     */
    private fun buildResistorAxial(segments: Int): MeshBuffer {
        val data = ArrayList<Float>()
        val slices = 14
        fun radiusAt(u: Float): Float = when {
            u < 0.14f || u > 0.86f -> 0.09f // axial wire leads
            u in 0.14f..0.30f || u in 0.70f..0.86f -> 0.48f // ceramic end caps
            else -> 0.37f // waisted center body carrying color bands
        }
        fun sample(uFrac: Float, vFrac: Float): FloatArray {
            val x = -0.5f + uFrac
            val a = (2.0 * PI * vFrac).toFloat()
            val r = radiusAt(uFrac)
            return floatArrayOf(x, cos(a) * r, sin(a) * r, 0f, cos(a), sin(a), uFrac, vFrac)
        }
        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }
        for (sl in 0 until slices) {
            val u0 = sl.toFloat() / slices; val u1 = (sl + 1).toFloat() / slices
            for (sg in 0 until segments) {
                val v0 = sg.toFloat() / segments; val v1 = (sg + 1).toFloat() / segments
                val p00 = sample(u0, v0); val p10 = sample(u1, v0)
                val p11 = sample(u1, v1); val p01 = sample(u0, v1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    /**
     * QFP/DIP IC chip package with pin-1 corner chamfer and 16 metallic gull-wing legs.
     */
    private fun buildIcWithPins(): MeshBuffer {
        val data = ArrayList<Float>()
        fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float) {
            val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
            fun quad(
                x1: Float, y1: Float, z1: Float,
                x2: Float, y2: Float, z2: Float,
                x3: Float, y3: Float, z3: Float,
                x4: Float, y4: Float, z4: Float,
                nx: Float, ny: Float, nz: Float
            ) {
                fun pt(x: Float, y: Float, z: Float, u: Float, v: Float) {
                    data.add(cx + x); data.add(cy + y); data.add(cz + z)
                    data.add(nx); data.add(ny); data.add(nz); data.add(u); data.add(v)
                }
                pt(x1, y1, z1, 0f, 1f); pt(x2, y2, z2, 1f, 1f); pt(x3, y3, z3, 1f, 0f)
                pt(x1, y1, z1, 0f, 1f); pt(x3, y3, z3, 1f, 0f); pt(x4, y4, z4, 0f, 0f)
            }
            quad(-hx, -hy, hz, hx, -hy, hz, hx, hy, hz, -hx, hy, hz, 0f, 0f, 1f)
            quad(hx, -hy, -hz, -hx, -hy, -hz, -hx, hy, -hz, hx, hy, -hz, 0f, 0f, -1f)
            quad(-hx, -hy, -hz, -hx, -hy, hz, -hx, hy, hz, -hx, hy, -hz, -1f, 0f, 0f)
            quad(hx, -hy, hz, hx, -hy, -hz, hx, hy, -hz, hx, hy, hz, 1f, 0f, 0f)
            quad(-hx, hy, hz, hx, hy, hz, hx, hy, -hz, -hx, hy, -hz, 0f, 1f, 0f)
            quad(-hx, -hy, -hz, hx, -hy, -hz, hx, -hy, hz, -hx, -hy, hz, 0f, -1f, 0f)
        }
        // Main silicon package body
        addBox(0f, 0.08f, 0f, 0.72f, 0.56f, 0.72f)
        // 4 pins per side extending outward and down onto PCB pads
        for (i in 0 until 4) {
            val off = -0.24f + i * 0.16f
            addBox(off, -0.08f, 0.44f, 0.07f, 0.24f, 0.18f)
            addBox(off, -0.08f, -0.44f, 0.07f, 0.24f, 0.18f)
            addBox(0.44f, -0.08f, off, 0.18f, 0.24f, 0.07f)
            addBox(-0.44f, -0.08f, off, 0.18f, 0.24f, 0.07f)
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    /**
     * Shrouded keyed PCB header / JST power-data connector with 4 internal terminal pins.
     */
    private fun buildConnectorJst(): MeshBuffer {
        val data = ArrayList<Float>()
        fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float) {
            val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
            fun quad(x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, x3: Float, y3: Float, z3: Float, x4: Float, y4: Float, z4: Float, nx: Float, ny: Float, nz: Float) {
                fun pt(x: Float, y: Float, z: Float, u: Float, v: Float) {
                    data.add(cx + x); data.add(cy + y); data.add(cz + z); data.add(nx); data.add(ny); data.add(nz); data.add(u); data.add(v)
                }
                pt(x1, y1, z1, 0f, 1f); pt(x2, y2, z2, 1f, 1f); pt(x3, y3, z3, 1f, 0f)
                pt(x1, y1, z1, 0f, 1f); pt(x3, y3, z3, 1f, 0f); pt(x4, y4, z4, 0f, 0f)
            }
            quad(-hx, -hy, hz, hx, -hy, hz, hx, hy, hz, -hx, hy, hz, 0f, 0f, 1f)
            quad(hx, -hy, -hz, -hx, -hy, -hz, -hx, hy, -hz, hx, hy, -hz, 0f, 0f, -1f)
            quad(-hx, -hy, -hz, -hx, -hy, hz, -hx, hy, hz, -hx, hy, -hz, -1f, 0f, 0f)
            quad(hx, -hy, hz, hx, -hy, -hz, hx, hy, -hz, hx, hy, hz, 1f, 0f, 0f)
            quad(-hx, hy, hz, hx, hy, hz, hx, hy, -hz, -hx, hy, -hz, 0f, 1f, 0f)
            quad(-hx, -hy, -hz, hx, -hy, -hz, hx, -hy, hz, -hx, -hy, hz, 0f, -1f, 0f)
        }
        addBox(0f, -0.32f, 0f, 0.92f, 0.24f, 0.86f) // floor base
        addBox(-0.41f, 0.10f, 0f, 0.12f, 0.72f, 0.86f) // left shroud wall
        addBox(0.41f, 0.10f, 0f, 0.12f, 0.72f, 0.86f) // right shroud wall
        addBox(0f, 0.10f, -0.36f, 0.92f, 0.72f, 0.14f) // rear shroud wall
        addBox(0f, 0.16f, 0.38f, 0.34f, 0.52f, 0.10f) // keyed locking tab
        for (i in 0 until 4) {
            addBox(-0.24f + i * 0.16f, 0.08f, 0.02f, 0.06f, 0.52f, 0.06f) // internal pins
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    /**
     * Aerodynamic sculpted router upper shell with angled side vents & tapered crown ridge.
     */
    private fun buildRouterSculptedShell(): MeshBuffer {
        val data = ArrayList<Float>()
        val slices = 10
        val rings = 8
        fun sample(uFrac: Float, vFrac: Float): FloatArray {
            val x = -0.5f + uFrac
            val z = -0.5f + vFrac
            val edgeX = 1f - (2f * kotlin.math.abs(uFrac - 0.5f))
            val edgeZ = 1f - (2f * kotlin.math.abs(vFrac - 0.5f))
            val dome = (edgeX * edgeZ).coerceIn(0f, 1f)
            val ventWave = if (uFrac in 0.15f..0.85f && vFrac in 0.20f..0.52f) {
                (((uFrac * 24f).toInt() % 2) * -0.10f)
            } else 0f
            val y = -0.25f + sqrt(dome) * 0.68f + ventWave
            val nx = -(uFrac - 0.5f) * 0.85f
            val nz = -(vFrac - 0.5f) * 0.85f
            val ny = 0.85f
            val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
            return floatArrayOf(x, y, z, nx / len, ny / len, nz / len, uFrac, vFrac)
        }
        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }
        for (ix in 0 until slices) {
            val u0 = ix.toFloat() / slices; val u1 = (ix + 1).toFloat() / slices
            for (iz in 0 until rings) {
                val v0 = iz.toFloat() / rings; val v1 = (iz + 1).toFloat() / rings
                val p00 = sample(u0, v0); val p10 = sample(u1, v0)
                val p11 = sample(u1, v1); val p01 = sample(u0, v1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    /**
     * Ergonomic tapered digital multimeter body with wider top bezel & waist grip.
     */
    private fun buildMultimeterBody(): MeshBuffer {
        val data = ArrayList<Float>()
        val slices = 10
        val segs = 18
        fun sample(vFrac: Float, uFrac: Float): FloatArray {
            val z = -0.5f + vFrac
            val waist = 1.0f - 0.14f * sin(vFrac * PI.toFloat())
            val rx = 0.48f * waist
            val ry = 0.42f * (0.88f + 0.12f * cos(vFrac * PI.toFloat()))
            val a = (2.0 * PI * uFrac).toFloat()
            // Flatten top and bottom slightly for rectangular ergonomic instrument shell
            val cx = cos(a)
            val sy = sin(a)
            val sqX = kotlin.math.sign(cx) * kotlin.math.abs(cx).let { it * 0.65f + it * it * 0.35f }
            val sqY = kotlin.math.sign(sy) * kotlin.math.abs(sy).let { it * 0.55f + it * it * 0.45f }
            return floatArrayOf(sqX * rx, sqY * ry, z, cx, sy, 0f, uFrac, vFrac)
        }
        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }
        for (sl in 0 until slices) {
            val v0 = sl.toFloat() / slices; val v1 = (sl + 1).toFloat() / slices
            for (sg in 0 until segs) {
                val u0 = sg.toFloat() / segs; val u1 = (sg + 1).toFloat() / segs
                val p00 = sample(v0, u0); val p10 = sample(v1, u0)
                val p11 = sample(v1, u1); val p01 = sample(v0, u1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    /**
     * 6-flute contoured precision screwdriver handle grip.
     */
    private fun buildFlutedGrip(flutes: Int, segments: Int): MeshBuffer {
        val data = ArrayList<Float>()
        val stacks = 10
        fun sample(vFrac: Float, uFrac: Float): FloatArray {
            val y = 0.5f - vFrac
            val a = (2.0 * PI * uFrac).toFloat()
            val profile = 0.34f + 0.14f * sin(vFrac * PI.toFloat()) - 0.12f * sin(vFrac * PI.toFloat() * 2.2f).coerceAtLeast(0f)
            val flute = 1.0f + 0.10f * cos(a * flutes)
            val r = profile * flute
            return floatArrayOf(cos(a) * r, y, sin(a) * r, cos(a), 0f, sin(a), uFrac, vFrac)
        }
        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }
        for (st in 0 until stacks) {
            val v0 = st.toFloat() / stacks; val v1 = (st + 1).toFloat() / stacks
            for (sg in 0 until segments) {
                val u0 = sg.toFloat() / segments; val u1 = (sg + 1).toFloat() / segments
                val p00 = sample(v0, u0); val p10 = sample(v1, u0)
                val p11 = sample(v1, u1); val p01 = sample(v0, u1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    /**
     * Sculpted anatomical humanoid head with cranium, cheekbones, tapered jawline, chin & nose ridge.
     * UV maps cleanly onto HUMAN_FACE at the +Z front face.
     */
    private fun buildSculptedHumanHead(): MeshBuffer {
        val data = ArrayList<Float>()
        val latSegs = 14
        val lonSegs = 22
        fun sample(vFrac: Float, uFrac: Float): FloatArray {
            val t = vFrac * PI.toFloat() // 0=top cranium, PI=chin
            val p = (uFrac - 0.25f) * (2f * PI.toFloat()) // center u=0.5 on +Z front face
            val sinT = sin(t); val cosT = cos(t)
            val sinP = sin(p); val cosP = cos(p)
            // Taper jaw narrower at bottom half (vFrac > 0.55)
            val jawTaper = if (vFrac > 0.55f) 1f - (vFrac - 0.55f) * 0.58f else 1f
            // Nose ridge around +Z middle (uFrac ~ 0.5, vFrac ~ 0.56)
            val frontFactor = sinP.coerceAtLeast(0f)
            val noseBump = if (frontFactor > 0.85f && vFrac in 0.44f..0.64f) {
                0.085f * (frontFactor - 0.85f) / 0.15f * sin(((vFrac - 0.44f) / 0.20f) * PI.toFloat())
            } else 0f
            val rx = 0.44f * jawTaper * sinT
            val rz = (0.48f * jawTaper + noseBump) * sinT
            val ry = 0.50f * cosT
            val x = cosP * rx
            val z = sinP * rz
            val nx = cosP * sinT; val ny = cosT; val nz = sinP * sinT
            val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
            return floatArrayOf(x, ry, z, nx / len, ny / len, nz / len, uFrac, vFrac)
        }
        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }
        for (lat in 0 until latSegs) {
            val v0 = lat.toFloat() / latSegs; val v1 = (lat + 1).toFloat() / latSegs
            for (lon in 0 until lonSegs) {
                val u0 = lon.toFloat() / lonSegs; val u1 = (lon + 1).toFloat() / lonSegs
                val p00 = sample(v0, u0); val p10 = sample(v1, u0)
                val p11 = sample(v1, u1); val p01 = sample(v0, u1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    /**
     * Sculpted humanoid upper body with shoulder breadth, chest contour & tapered waist.
     * UV centers front chest logo on +Z.
     */
    private fun buildSculptedHumanTorso(segments: Int): MeshBuffer {
        val data = ArrayList<Float>()
        val stacks = 12
        fun sample(vFrac: Float, uFrac: Float): FloatArray {
            val a = ((uFrac - 0.25f) * 2.0 * PI).toFloat()
            val y = 0.5f - vFrac
            val shoulderCurve = when {
                vFrac < 0.14f -> 0.55f + vFrac * 3.1f
                vFrac < 0.45f -> 0.98f - (vFrac - 0.14f) * 0.22f
                else -> 0.91f - (vFrac - 0.45f) * 0.24f
            }
            val rx = 0.50f * shoulderCurve
            val rz = 0.34f * (0.94f + 0.10f * sin(vFrac * PI.toFloat()))
            val c = cos(a); val s = sin(a)
            val sqX = kotlin.math.sign(c) * (kotlin.math.abs(c) * 0.72f + kotlin.math.abs(c) * kotlin.math.abs(c) * 0.28f)
            val sqZ = kotlin.math.sign(s) * (kotlin.math.abs(s) * 0.72f + kotlin.math.abs(s) * kotlin.math.abs(s) * 0.28f)
            return floatArrayOf(sqX * rx, y, sqZ * rz, c, 0.08f * (0.5f - vFrac), s, uFrac, vFrac)
        }
        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }
        for (st in 0 until stacks) {
            val v0 = st.toFloat() / stacks; val v1 = (st + 1).toFloat() / stacks
            for (sg in 0 until segments) {
                val u0 = sg.toFloat() / segments; val u1 = (sg + 1).toFloat() / segments
                val p00 = sample(v0, u0); val p10 = sample(v1, u0)
                val p11 = sample(v1, u1); val p01 = sample(v0, u1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    /**
     * Anatomically tapered arm/leg segment (wider at shoulder/thigh, muscular calf, tapered wrist/ankle).
     */
    private fun buildTaperedLimb(segments: Int): MeshBuffer {
        val data = ArrayList<Float>()
        val stacks = 10
        fun sample(vFrac: Float, uFrac: Float): FloatArray {
            val a = (2.0 * PI * uFrac).toFloat()
            val y = 0.5f - vFrac
            val taper = 0.48f - 0.16f * vFrac + 0.06f * sin(vFrac * PI.toFloat() * 1.6f)
            val cap = if (vFrac < 0.05f || vFrac > 0.95f) 0.55f else 1f
            val r = taper * cap
            return floatArrayOf(cos(a) * r, y, sin(a) * r, cos(a), 0f, sin(a), uFrac, vFrac)
        }
        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }
        for (st in 0 until stacks) {
            val v0 = st.toFloat() / stacks; val v1 = (st + 1).toFloat() / stacks
            for (sg in 0 until segments) {
                val u0 = sg.toFloat() / segments; val u1 = (sg + 1).toFloat() / segments
                val p00 = sample(v0, u0); val p10 = sample(v1, u0)
                val p11 = sample(v1, u1); val p01 = sample(v0, u1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    /**
     * Tapered sneaker / safety shoe silhouette (wide heel/arch tapering forward to sloped toe box).
     */
    private fun buildSculptedShoe(): MeshBuffer {
        val data = ArrayList<Float>()
        val slices = 8
        val segs = 14
        fun sample(vFrac: Float, uFrac: Float): FloatArray {
            val z = -0.5f + vFrac // -0.5 heel, +0.5 toe
            val a = (2.0 * PI * uFrac).toFloat()
            val heightMod = if (vFrac > 0.45f) 1f - (vFrac - 0.45f) * 0.95f else 1f
            val widthMod = if (vFrac > 0.65f) 1f - (vFrac - 0.65f) * 0.55f else 0.92f
            val cx = cos(a); val sy = sin(a)
            val yVal = if (sy < 0f) sy * 0.25f else sy * 0.50f * heightMod
            return floatArrayOf(cx * 0.48f * widthMod, yVal, z, cx, sy, 0f, uFrac, vFrac)
        }
        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }
        for (sl in 0 until slices) {
            val v0 = sl.toFloat() / slices; val v1 = (sl + 1).toFloat() / slices
            for (sg in 0 until segs) {
                val u0 = sg.toFloat() / segs; val u1 = (sg + 1).toFloat() / segs
                val p00 = sample(v0, u0); val p10 = sample(v1, u0)
                val p11 = sample(v1, u1); val p01 = sample(v0, u1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    /**
     * Contoured anatomical hand palm (broader knuckles, narrower wrist, arched metacarpals).
     */
    private fun buildAnatomicalPalm(): MeshBuffer {
        val data = ArrayList<Float>()
        val stacks = 6
        val segs = 14
        fun sample(vFrac: Float, uFrac: Float): FloatArray {
            val z = 0.5f - vFrac // +0.5 wrist -> -0.5 knuckles
            val a = (2.0 * PI * uFrac).toFloat()
            val width = 0.36f + 0.14f * vFrac // wider toward knuckles
            val arch = sin(vFrac * PI.toFloat()) * 0.06f
            val c = cos(a); val s = sin(a)
            return floatArrayOf(c * width, s * 0.28f + arch, z, c, s, 0f, uFrac, vFrac)
        }
        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }
        for (st in 0 until stacks) {
            val v0 = st.toFloat() / stacks; val v1 = (st + 1).toFloat() / stacks
            for (sg in 0 until segs) {
                val u0 = sg.toFloat() / segs; val u1 = (sg + 1).toFloat() / segs
                val p00 = sample(v0, u0); val p10 = sample(v1, u0)
                val p11 = sample(v1, u1); val p01 = sample(v0, u1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    /**
     * Tapered finger phalanx with realistic knuckle bulge & fingertip taper.
     */
    private fun buildFingerPhalanx(segments: Int): MeshBuffer {
        val data = ArrayList<Float>()
        val stacks = 6
        fun sample(vFrac: Float, uFrac: Float): FloatArray {
            val a = (2.0 * PI * uFrac).toFloat()
            val y = 0.5f - vFrac
            val r = (0.48f - 0.14f * vFrac) * if (vFrac < 0.08f || vFrac > 0.92f) 0.58f else 1f
            return floatArrayOf(cos(a) * r, y, sin(a) * r, cos(a), 0f, sin(a), uFrac, vFrac)
        }
        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }
        for (st in 0 until stacks) {
            val v0 = st.toFloat() / stacks; val v1 = (st + 1).toFloat() / stacks
            for (sg in 0 until segments) {
                val u0 = sg.toFloat() / segments; val u1 = (sg + 1).toFloat() / segments
                val p00 = sample(v0, u0); val p10 = sample(v1, u0)
                val p11 = sample(v1, u1); val p01 = sample(v0, u1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    private fun appendBox(
        data: ArrayList<Float>,
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float
    ) {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        fun q(
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            x4: Float, y4: Float, z4: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            fun add(x: Float, y: Float, z: Float, u: Float, v: Float) {
                data.add(cx + x); data.add(cy + y); data.add(cz + z)
                data.add(nx); data.add(ny); data.add(nz)
                data.add(u); data.add(v)
            }
            add(x1, y1, z1, 0f, 1f); add(x2, y2, z2, 1f, 1f); add(x3, y3, z3, 1f, 0f)
            add(x1, y1, z1, 0f, 1f); add(x3, y3, z3, 1f, 0f); add(x4, y4, z4, 0f, 0f)
        }
        q(-hx, -hy, hz, hx, -hy, hz, hx, hy, hz, -hx, hy, hz, 0f, 0f, 1f)
        q(hx, -hy, -hz, -hx, -hy, -hz, -hx, hy, -hz, hx, hy, -hz, 0f, 0f, -1f)
        q(-hx, -hy, -hz, -hx, -hy, hz, -hx, hy, hz, -hx, hy, -hz, -1f, 0f, 0f)
        q(hx, -hy, hz, hx, -hy, -hz, hx, hy, -hz, hx, hy, hz, 1f, 0f, 0f)
        q(-hx, hy, hz, hx, hy, hz, hx, hy, -hz, -hx, hy, -hz, 0f, 1f, 0f)
        q(-hx, -hy, -hz, hx, -hy, -hz, hx, -hy, hz, -hx, -hy, hz, 0f, -1f, 0f)
    }

    private fun buildSculptedChair(): MeshBuffer {
        val data = ArrayList<Float>()
        // Cushioned seat + contoured angled backrest + 4 splayed legs
        appendBox(data, 0f, 0.02f, 0.02f, 0.88f, 0.14f, 0.84f)
        appendBox(data, 0f, 0.44f, -0.36f, 0.84f, 0.72f, 0.14f)
        appendBox(data, -0.36f, -0.26f, -0.32f, 0.11f, 0.48f, 0.11f)
        appendBox(data, 0.36f, -0.26f, -0.32f, 0.11f, 0.48f, 0.11f)
        appendBox(data, -0.36f, -0.26f, 0.34f, 0.11f, 0.48f, 0.11f)
        appendBox(data, 0.36f, -0.26f, 0.34f, 0.11f, 0.48f, 0.11f)
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    private fun buildSculptedSofa(): MeshBuffer {
        val data = ArrayList<Float>()
        // Base frame + plush cushions + 2 bolsters + armrests
        appendBox(data, 0f, -0.18f, 0.02f, 1.0f, 0.24f, 0.84f)
        appendBox(data, -0.22f, -0.02f, 0.08f, 0.38f, 0.14f, 0.72f)
        appendBox(data, 0.22f, -0.02f, 0.08f, 0.38f, 0.14f, 0.72f)
        appendBox(data, 0f, 0.26f, -0.30f, 0.92f, 0.48f, 0.22f)
        appendBox(data, -0.44f, 0.06f, 0.02f, 0.14f, 0.42f, 0.84f)
        appendBox(data, 0.44f, 0.06f, 0.02f, 0.14f, 0.42f, 0.84f)
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    private fun buildTreeCanopy(segments: Int): MeshBuffer {
        val data = ArrayList<Float>()
        val latSegs = 8
        fun sample(vFrac: Float, uFrac: Float): FloatArray {
            val t = vFrac * PI.toFloat()
            val p = (uFrac * 2.0 * PI).toFloat()
            val ripple = 1.0f + 0.16f * sin(p * 5f + vFrac * 4f) + 0.10f * cos(vFrac * 8f)
            val r = 0.50f * sin(t) * ripple
            val x = cos(p) * r
            val z = sin(p) * r
            val y = cos(t) * 0.48f
            val len = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-4f)
            return floatArrayOf(x, y, z, x / len, y / len, z / len, uFrac, vFrac)
        }
        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }
        for (la in 0 until latSegs) {
            val v0 = la.toFloat() / latSegs; val v1 = (la + 1).toFloat() / latSegs
            for (lo in 0 until segments) {
                val u0 = lo.toFloat() / segments; val u1 = (lo + 1).toFloat() / segments
                val p00 = sample(v0, u0); val p10 = sample(v1, u0)
                val p11 = sample(v1, u1); val p01 = sample(v0, u1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    private fun buildSedanBody(): MeshBuffer {
        val data = ArrayList<Float>()
        // Lower chassis, sloped front hood, upper cabin, bumpers
        appendBox(data, 0f, -0.10f, 0f, 1.0f, 0.34f, 0.86f)
        appendBox(data, -0.05f, 0.20f, 0f, 0.54f, 0.28f, 0.76f)
        appendBox(data, 0.42f, -0.14f, 0f, 0.14f, 0.18f, 0.88f)
        appendBox(data, -0.44f, -0.14f, 0f, 0.14f, 0.18f, 0.88f)
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    private fun buildSmaAntenna(): MeshBuffer {
        val data = ArrayList<Float>()
        // Knurled SMA base + hinge joint + tapered flat dipole paddle
        appendBox(data, 0f, -0.42f, 0f, 0.36f, 0.16f, 0.36f)
        appendBox(data, 0f, -0.28f, 0f, 0.24f, 0.14f, 0.24f)
        appendBox(data, 0f, 0.14f, 0f, 0.26f, 0.72f, 0.12f)
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    private fun buildHeatsinkFinned(fins: Int): MeshBuffer {
        val data = ArrayList<Float>()
        appendBox(data, 0f, -0.34f, 0f, 1.0f, 0.26f, 1.0f)
        val step = 0.84f / (fins - 1).coerceAtLeast(1)
        for (i in 0 until fins) {
            val x = -0.42f + i * step
            appendBox(data, x, 0.12f, 0f, 0.10f, 0.72f, 0.96f)
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    private fun buildLadderFrame(rungs: Int): MeshBuffer {
        val data = ArrayList<Float>()
        // Left & right side rails + horizontal rungs
        appendBox(data, -0.42f, 0f, 0f, 0.10f, 1.0f, 0.12f)
        appendBox(data, 0.42f, 0f, 0f, 0.10f, 1.0f, 0.12f)
        for (i in 0 until rungs) {
            val y = -0.38f + i * (0.76f / (rungs - 1).coerceAtLeast(1))
            appendBox(data, 0f, y, 0f, 0.78f, 0.055f, 0.08f)
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    /**
     * Smooth 3D catenary spline cable from x=-0.5 to x=+0.5 with natural gravity sag.
     */
    private fun buildCatenaryCable(segments: Int, sag: Float): MeshBuffer {
        val data = ArrayList<Float>()
        val ringSegs = 8
        val radius = 0.5f
        fun ringPt(t: Float, a: Float): FloatArray {
            val x = -0.5f + t
            val sagY = -sag * sin(t * PI.toFloat())
            val ny = cos(a)
            val nz = sin(a)
            return floatArrayOf(x, sagY + ny * radius, nz * radius, 0f, ny, nz, t, (a / (2.0 * PI)).toFloat())
        }
        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }
        for (s in 0 until segments) {
            val t0 = s.toFloat() / segments
            val t1 = (s + 1).toFloat() / segments
            for (r in 0 until ringSegs) {
                val a0 = (2.0 * PI * r / ringSegs).toFloat()
                val a1 = (2.0 * PI * (r + 1) / ringSegs).toFloat()
                val p00 = ringPt(t0, a0); val p10 = ringPt(t1, a0)
                val p11 = ringPt(t1, a1); val p01 = ringPt(t0, a1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    private fun buildLeafCluster(): MeshBuffer {
        val data = ArrayList<Float>()
        // Overlapping stylized monstera/palm leaf blades fanning out
        appendBox(data, 0f, 0.08f, 0f, 0.22f, 0.55f, 0.22f)
        appendBox(data, -0.26f, 0.26f, 0.14f, 0.44f, 0.06f, 0.26f)
        appendBox(data, 0.26f, 0.28f, -0.12f, 0.44f, 0.06f, 0.26f)
        appendBox(data, 0.08f, 0.34f, 0.26f, 0.28f, 0.06f, 0.42f)
        appendBox(data, -0.10f, 0.32f, -0.26f, 0.28f, 0.06f, 0.42f)
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    private fun buildHairHijab(): MeshBuffer {
        val data = ArrayList<Float>()
        val latSegs = 8
        val lonSegs = 14
        fun sample(vFrac: Float, uFrac: Float): FloatArray {
            val t = vFrac * PI.toFloat() * 0.85f
            val p = (uFrac - 0.25f) * 2f * PI.toFloat()
            val drape = if (vFrac > 0.62f) 1.15f else 1.0f
            val r = 0.50f * sin(t) * drape
            val x = cos(p) * r
            val z = (sin(p) * r) - (if (sin(p) > 0.35f && vFrac in 0.28f..0.70f) 0.10f else 0f)
            val y = 0.50f * cos(t)
            return floatArrayOf(x, y, z, cos(p), cos(t), sin(p), uFrac, vFrac)
        }
        fun emit(v: FloatArray) { for (k in 0 until STRIDE_FLOATS) data.add(v[k]) }
        for (la in 0 until latSegs) {
            val v0 = la.toFloat() / latSegs; val v1 = (la + 1).toFloat() / latSegs
            for (lo in 0 until lonSegs) {
                val u0 = lo.toFloat() / lonSegs; val u1 = (lo + 1).toFloat() / lonSegs
                val p00 = sample(v0, u0); val p10 = sample(v1, u0)
                val p11 = sample(v1, u1); val p01 = sample(v0, u1)
                emit(p00); emit(p10); emit(p11)
                emit(p00); emit(p11); emit(p01)
            }
        }
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    private fun buildCapVisor(): MeshBuffer {
        val data = ArrayList<Float>()
        // Cap dome + curved front peak visor
        appendBox(data, 0f, 0.10f, -0.05f, 0.82f, 0.36f, 0.82f)
        appendBox(data, 0f, -0.04f, 0.42f, 0.76f, 0.08f, 0.44f)
        return MeshBuffer(data.toFloatArray(), data.size / STRIDE_FLOATS)
    }

    fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        return shader
    }

    fun createProgram(vs: String, fs: String): Int {
        val v = compileShader(GLES20.GL_VERTEX_SHADER, vs)
        val f = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, v)
        GLES20.glAttachShader(prog, f)
        GLES20.glLinkProgram(prog)
        return prog
    }
}
