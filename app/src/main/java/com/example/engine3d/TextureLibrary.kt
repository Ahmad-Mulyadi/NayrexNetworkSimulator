package com.example.engine3d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.math.sin
import kotlin.random.Random

enum class TexId {
    NONE,
    FLOOR_TILE,
    WOOD_WARM,
    BRICK_WALL,
    ESD_MAT,
    PCB_BOARD,
    SERVER_RACK,
    ASPHALT,
    SCREEN_GLOW,
    FABRIC_WEAVE,
    BRUSHED_METAL,
    CARDBOARD_BOX,
    RUBBER_CABLE,
    PLASTIC_ROUGH,
    SKIN_TONE,
    DECALS_ISP
}

class TextureLibrary {
    private val texHandles = IntArray(TexId.entries.size)

    fun initAll(hiResScale: Int = 2) {
        val res = if (hiResScale >= 2) 512 else 256
        upload(TexId.FLOOR_TILE, createFloorTileBitmap(res))
        upload(TexId.WOOD_WARM, createWoodBitmap(res))
        upload(TexId.BRICK_WALL, createBrickBitmap(res))
        upload(TexId.ESD_MAT, createEsdMatBitmap(res))
        upload(TexId.PCB_BOARD, createPcbBitmap(res))
        upload(TexId.SERVER_RACK, createServerRackBitmap(res))
        upload(TexId.ASPHALT, createAsphaltBitmap(res))
        upload(TexId.SCREEN_GLOW, createScreenGlowBitmap(res))
        upload(TexId.FABRIC_WEAVE, createFabricBitmap(res / 2))
        upload(TexId.BRUSHED_METAL, createBrushedMetalBitmap(res / 2))
        upload(TexId.CARDBOARD_BOX, createCardboardBitmap(res))
        upload(TexId.RUBBER_CABLE, createRubberCableBitmap(res / 2))
        upload(TexId.PLASTIC_ROUGH, createRoughPlasticBitmap(res / 2))
        upload(TexId.SKIN_TONE, createSkinToneBitmap(res / 2))
        upload(TexId.DECALS_ISP, createIspDecalBitmap(res))
    }

    fun getHandle(id: TexId): Int = texHandles[id.ordinal]

    private fun upload(id: TexId, bmp: Bitmap) {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val handle = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, handle)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bmp.recycle()
        texHandles[id.ordinal] = handle
    }

    private fun createFloorTileBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(218, 222, 226))
        val paint = Paint()
        val rnd = Random(42)
        // Subtle workshop tile speckles & minor scuff marks
        for (i in 0 until s * 3) {
            val shade = rnd.nextInt(198, 236)
            paint.color = Color.rgb(shade, shade + 2, shade + 4)
            val rx = rnd.nextInt(s).toFloat()
            val ry = rnd.nextInt(s).toFloat()
            val sz = rnd.nextInt(3, 14).toFloat()
            c.drawRect(rx, ry, rx + sz, ry + sz * 0.7f, paint)
        }
        // Subtle wear marks
        paint.color = Color.argb(26, 75, 82, 92)
        paint.strokeWidth = (s / 90f).coerceAtLeast(2f)
        for (i in 0 until 18) {
            val sx = rnd.nextInt(s).toFloat()
            val sy = rnd.nextInt(s).toFloat()
            c.drawLine(sx, sy, sx + rnd.nextInt(-25, 25), sy + rnd.nextInt(-18, 18), paint)
        }
        // Grout lines
        paint.color = Color.rgb(162, 168, 178)
        paint.strokeWidth = (s / 70f).coerceAtLeast(3f)
        val half = s / 2f
        for (g in listOf(0f, half)) {
            c.drawLine(g, 0f, g, s.toFloat(), paint)
            c.drawLine(0f, g, s.toFloat(), g, paint)
        }
        return bmp
    }

    private fun createWoodBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(214, 178, 138))
        val p = Paint()
        for (y in 0 until s step 2) {
            val wave = (sin(y * 0.09) * 14 + sin(y * 0.27) * 6).toInt()
            val v = (202 + wave).coerceIn(155, 240)
            p.color = Color.rgb(v, (v * 0.80f).toInt(), (v * 0.58f).toInt())
            p.strokeWidth = 2.5f
            c.drawLine(0f, y.toFloat(), s.toFloat(), (y + wave * 0.30f), p)
        }
        // Plank joints & wood knots
        p.color = Color.argb(55, 88, 52, 24)
        p.strokeWidth = (s / 120f).coerceAtLeast(2f)
        c.drawLine(0f, s * 0.25f, s.toFloat(), s * 0.25f, p)
        c.drawLine(0f, s * 0.50f, s.toFloat(), s * 0.50f, p)
        c.drawLine(0f, s * 0.75f, s.toFloat(), s * 0.75f, p)
        p.style = Paint.Style.STROKE
        c.drawOval(s * 0.62f, s * 0.34f, s * 0.72f, s * 0.40f, p)
        return bmp
    }

    private fun createBrickBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(186, 180, 172)) // mortar
        val p = Paint()
        val rows = 10
        val cols = 5
        val rh = s / rows
        val cw = s / cols
        val rnd = Random(77)
        for (r in 0 until rows) {
            val offset = if (r % 2 == 1) cw / 2 else 0
            for (col in -1..cols) {
                val base = rnd.nextInt(184, 228)
                p.color = Color.rgb(base, (base * 0.52f).toInt(), (base * 0.40f).toInt())
                val left = col * cw + offset + 3f
                val top = r * rh + 3f
                c.drawRect(left, top, left + cw - 6f, top + rh - 6f, p)
                // Weathered brick highlight
                p.color = Color.argb(30, 255, 220, 190)
                c.drawRect(left + 2f, top + 2f, left + cw - 10f, top + 6f, p)
            }
        }
        return bmp
    }

    private fun createEsdMatBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(34, 152, 98))
        val p = Paint().apply {
            color = Color.argb(95, 195, 255, 222)
            strokeWidth = (s / 140f).coerceAtLeast(2f)
        }
        val step = s / 8
        for (i in 0 until s step step) {
            c.drawLine(i.toFloat(), 0f, i.toFloat(), s.toFloat(), p)
            c.drawLine(0f, i.toFloat(), s.toFloat(), i.toFloat(), p)
        }
        // Subtle ESD snap button & metric ruler markings
        p.style = Paint.Style.STROKE
        p.strokeWidth = (s / 70f).coerceAtLeast(3f)
        c.drawRect(10f, 10f, s - 10f, s - 10f, p)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(218, 226, 232)
        c.drawCircle(s * 0.10f, s * 0.12f, s * 0.032f, p)
        return bmp
    }

    private fun createPcbBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(14, 98, 52))
        val trace = Paint().apply {
            color = Color.rgb(44, 178, 96)
            strokeWidth = (s / 96f).coerceAtLeast(2.5f)
        }
        val fineTrace = Paint().apply {
            color = Color.rgb(36, 154, 82)
            strokeWidth = (s / 180f).coerceAtLeast(1.5f)
        }
        val gold = Paint().apply { color = Color.rgb(238, 198, 72) }
        val step = s / 10
        for (i in step until s step step) {
            c.drawLine(i.toFloat(), 14f, i.toFloat(), s - 14f, trace)
            c.drawLine(14f, i.toFloat(), s - 14f, i.toFloat(), trace)
            c.drawLine(i + step * 0.4f, 18f, i + step * 0.4f, s - 18f, fineTrace)
            c.drawCircle(i.toFloat(), i.toFloat(), (s / 64f).coerceAtLeast(3f), gold)
        }
        // Central SoC pad footprint + silkscreen border
        val box = Paint().apply { color = Color.rgb(24, 28, 36) }
        c.drawRect(s * 0.32f, s * 0.32f, s * 0.68f, s * 0.68f, box)
        val silk = Paint().apply {
            color = Color.rgb(228, 240, 232)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        c.drawRect(s * 0.29f, s * 0.29f, s * 0.71f, s * 0.71f, silk)
        return bmp
    }

    private fun createServerRackBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(30, 38, 50))
        val p = Paint()
        val unitH = s / 8
        for (y in 8 until s step unitH) {
            p.color = Color.rgb(48, 58, 72)
            c.drawRect(16f, y.toFloat(), s - 16f, (y + unitH * 0.76f), p)
            p.color = Color.rgb(20, 24, 32)
            for (vx in (s / 10) until (s * 65 / 100) step (s / 18)) {
                c.drawRect(vx.toFloat(), y + unitH * 0.2f, vx + s / 32f, y + unitH * 0.56f, p)
            }
            p.color = Color.rgb(24, 228, 172)
            c.drawCircle(s * 0.80f, y + unitH * 0.38f, s / 64f, p)
            p.color = Color.rgb(56, 189, 248)
            c.drawCircle(s * 0.86f, y + unitH * 0.38f, s / 64f, p)
        }
        return bmp
    }

    private fun createAsphaltBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(56, 62, 70))
        val p = Paint()
        val rnd = Random(101)
        for (i in 0 until s * 6) {
            val shade = rnd.nextInt(38, 86)
            p.color = Color.rgb(shade, shade + 2, shade + 6)
            val x = rnd.nextInt(s).toFloat()
            val y = rnd.nextInt(s).toFloat()
            c.drawRect(x, y, x + 3f, y + 3f, p)
        }
        return bmp
    }

    private fun createScreenGlowBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(14, 34, 62))
        val p = Paint()
        p.color = Color.rgb(24, 132, 206)
        c.drawRect(0f, 0f, s.toFloat(), s * 0.12f, p)
        p.color = Color.rgb(56, 189, 248)
        c.drawRect(s * 0.07f, s * 0.18f, s * 0.46f, s * 0.46f, p)
        p.color = Color.rgb(34, 197, 94)
        c.drawRect(s * 0.53f, s * 0.18f, s * 0.93f, s * 0.46f, p)
        p.color = Color.rgb(210, 235, 255)
        for (y in (s * 54 / 100) until (s * 90 / 100) step (s / 11)) {
            c.drawRect(s * 0.07f, y.toFloat(), s * 0.93f, y + s * 0.045f, p)
        }
        return bmp
    }

    private fun createFabricBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(224, 228, 234))
        val p = Paint()
        for (y in 0 until s step 4) {
            for (x in 0 until s step 4) {
                val dark = ((x + y) / 4) % 2 == 0
                p.color = if (dark) Color.rgb(204, 210, 220) else Color.rgb(236, 238, 244)
                c.drawRect(x.toFloat(), y.toFloat(), (x + 4).toFloat(), (y + 4).toFloat(), p)
            }
        }
        return bmp
    }

    private fun createBrushedMetalBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(198, 204, 212))
        val p = Paint()
        val rnd = Random(9)
        for (y in 0 until s step 2) {
            val v = rnd.nextInt(182, 228)
            p.color = Color.rgb(v, v + 2, v + 5)
            c.drawLine(0f, y.toFloat(), s.toFloat(), y.toFloat(), p)
        }
        return bmp
    }

    private fun createCardboardBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(194, 152, 102))
        val p = Paint()
        val rnd = Random(303)
        // Corrugated paper fiber flecks
        for (i in 0 until s * 4) {
            val shade = rnd.nextInt(168, 212)
            p.color = Color.rgb(shade, (shade * 0.78f).toInt(), (shade * 0.52f).toInt())
            c.drawLine(rnd.nextInt(s).toFloat(), rnd.nextInt(s).toFloat(), rnd.nextInt(s).toFloat(), rnd.nextInt(s).toFloat(), p)
        }
        // Packing tape strip & ISP barcode label
        p.color = Color.rgb(225, 198, 138)
        c.drawRect(s * 0.42f, 0f, s * 0.58f, s.toFloat(), p)
        p.color = Color.rgb(245, 247, 250)
        c.drawRect(s * 0.14f, s * 0.56f, s * 0.42f, s * 0.80f, p)
        p.color = Color.rgb(28, 34, 42)
        for (bx in (s * 17 / 100) until (s * 39 / 100) step (s / 40).coerceAtLeast(3)) {
            c.drawRect(bx.toFloat(), s * 0.62f, bx + 2f, s * 0.75f, p)
        }
        return bmp
    }

    private fun createRubberCableBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(210, 214, 220))
        val p = Paint().apply { strokeWidth = 3f }
        for (i in -s until s * 2 step 12) {
            p.color = Color.rgb(185, 190, 198)
            c.drawLine(i.toFloat(), 0f, (i + s).toFloat(), s.toFloat(), p)
            p.color = Color.rgb(232, 236, 242)
            c.drawLine(i.toFloat(), s.toFloat(), (i + s).toFloat(), 0f, p)
        }
        return bmp
    }

    private fun createRoughPlasticBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(218, 222, 228))
        val p = Paint()
        val rnd = Random(515)
        for (i in 0 until s * 5) {
            val v = rnd.nextInt(198, 240)
            p.color = Color.rgb(v, v, v + 3)
            val x = rnd.nextInt(s).toFloat()
            val y = rnd.nextInt(s).toFloat()
            c.drawRect(x, y, x + 2f, y + 2f, p)
        }
        return bmp
    }

    private fun createSkinToneBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(236, 206, 186))
        val p = Paint()
        val rnd = Random(616)
        for (i in 0 until s * 3) {
            val r = rnd.nextInt(224, 246)
            p.color = Color.rgb(r, (r * 0.85f).toInt(), (r * 0.76f).toInt())
            val x = rnd.nextInt(s).toFloat()
            val y = rnd.nextInt(s).toFloat()
            c.drawRect(x, y, x + 3f, y + 3f, p)
        }
        return bmp
    }

    private fun createIspDecalBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(18, 34, 62))
        val p = Paint()
        // Cyan ISP header banner + signal arc motif + pricing rows
        p.color = Color.rgb(14, 165, 233)
        c.drawRect(0f, 0f, s.toFloat(), s * 0.24f, p)
        p.color = Color.rgb(245, 158, 11)
        c.drawRect(s * 0.10f, s * 0.34f, s * 0.90f, s * 0.48f, p)
        p.color = Color.rgb(236, 244, 255)
        c.drawRect(s * 0.10f, s * 0.56f, s * 0.90f, s * 0.70f, p)
        p.color = Color.rgb(16, 185, 129)
        c.drawRect(s * 0.10f, s * 0.76f, s * 0.90f, s * 0.90f, p)
        return bmp
    }
}
