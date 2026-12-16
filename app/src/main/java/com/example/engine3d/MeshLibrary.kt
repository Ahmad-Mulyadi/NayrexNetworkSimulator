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
