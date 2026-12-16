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
    BRUSHED_METAL
}

class TextureLibrary {
    private val texHandles = IntArray(TexId.entries.size)

    fun initAll() {
        upload(TexId.FLOOR_TILE, createFloorTileBitmap())
        upload(TexId.WOOD_WARM, createWoodBitmap())
        upload(TexId.BRICK_WALL, createBrickBitmap())
        upload(TexId.ESD_MAT, createEsdMatBitmap())
        upload(TexId.PCB_BOARD, createPcbBitmap())
        upload(TexId.SERVER_RACK, createServerRackBitmap())
        upload(TexId.ASPHALT, createAsphaltBitmap())
        upload(TexId.SCREEN_GLOW, createScreenGlowBitmap())
        upload(TexId.FABRIC_WEAVE, createFabricBitmap())
        upload(TexId.BRUSHED_METAL, createBrushedMetalBitmap())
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

    private fun createFloorTileBitmap(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(224, 228, 232))
        val paint = Paint()
        val rnd = Random(42)
        for (i in 0 until 240) {
            val shade = rnd.nextInt(212, 238)
            paint.color = Color.rgb(shade, shade + 2, shade + 4)
            c.drawRect(rnd.nextInt(s).toFloat(), rnd.nextInt(s).toFloat(), rnd.nextInt(s).toFloat(), rnd.nextInt(s).toFloat(), paint)
        }
        paint.color = Color.rgb(184, 190, 198)
        paint.strokeWidth = 3f
        for (g in listOf(0f, 128f)) {
            c.drawLine(g, 0f, g, s.toFloat(), paint)
            c.drawLine(0f, g, s.toFloat(), g, paint)
        }
        return bmp
    }

    private fun createWoodBitmap(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(218, 186, 148))
        val p = Paint()
        for (y in 0 until s step 3) {
            val wave = (sin(y * 0.14) * 14).toInt()
            val v = (205 + wave).coerceIn(160, 240)
            p.color = Color.rgb(v, (v * 0.82f).toInt(), (v * 0.62f).toInt())
            p.strokeWidth = 2.5f
            c.drawLine(0f, y.toFloat(), s.toFloat(), (y + wave * 0.35f), p)
        }
        p.color = Color.argb(40, 95, 58, 28)
        p.strokeWidth = 2f
        c.drawLine(0f, 128f, s.toFloat(), 128f, p)
        return bmp
    }

    private fun createBrickBitmap(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(198, 194, 188)) // mortar
        val p = Paint()
        val rows = 8
        val cols = 4
        val rh = s / rows
        val cw = s / cols
        val rnd = Random(77)
        for (r in 0 until rows) {
            val offset = if (r % 2 == 1) cw / 2 else 0
            for (col in -1..cols) {
                val base = rnd.nextInt(196, 232)
                p.color = Color.rgb(base, (base * 0.56f).toInt(), (base * 0.44f).toInt())
                val left = col * cw + offset + 3f
                val top = r * rh + 3f
                c.drawRect(left, top, left + cw - 6f, top + rh - 6f, p)
            }
        }
        return bmp
    }

    private fun createEsdMatBitmap(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(42, 168, 108))
        val p = Paint().apply {
            color = Color.argb(85, 195, 255, 222)
            strokeWidth = 2f
        }
        for (i in 0 until s step 32) {
            c.drawLine(i.toFloat(), 0f, i.toFloat(), s.toFloat(), p)
            c.drawLine(0f, i.toFloat(), s.toFloat(), i.toFloat(), p)
        }
        p.style = Paint.Style.STROKE
        p.strokeWidth = 4f
        c.drawRect(8f, 8f, s - 8f, s - 8f, p)
        return bmp
    }

    private fun createPcbBitmap(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(18, 108, 56))
        val trace = Paint().apply {
            color = Color.rgb(46, 175, 96)
            strokeWidth = 3f
        }
        val gold = Paint().apply {
            color = Color.rgb(235, 196, 72)
        }
        for (i in 24 until s step 28) {
            c.drawLine(i.toFloat(), 12f, i.toFloat(), s - 12f, trace)
            c.drawLine(12f, i.toFloat(), s - 12f, i.toFloat(), trace)
            c.drawCircle(i.toFloat(), i.toFloat(), 4f, gold)
        }
        c.drawRect(84f, 84f, 172f, 172f, Paint().apply { color = Color.rgb(26, 30, 38) })
        return bmp
    }

    private fun createServerRackBitmap(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(34, 42, 54))
        val p = Paint()
        for (y in 8 until s step 32) {
            p.color = Color.rgb(48, 58, 72)
            c.drawRect(14f, y.toFloat(), s - 14f, (y + 24).toFloat(), p)
            p.color = Color.rgb(24, 28, 36)
            for (vx in 24 until 160 step 14) {
                c.drawRect(vx.toFloat(), (y + 6).toFloat(), (vx + 8).toFloat(), (y + 18).toFloat(), p)
            }
            p.color = Color.rgb(24, 224, 170)
            c.drawCircle(212f, (y + 12).toFloat(), 4f, p)
            p.color = Color.rgb(56, 189, 248)
            c.drawCircle(228f, (y + 12).toFloat(), 4f, p)
        }
        return bmp
    }

    private fun createAsphaltBitmap(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(58, 63, 72))
        val p = Paint()
        val rnd = Random(101)
        for (i in 0 until 750) {
            val shade = rnd.nextInt(42, 82)
            p.color = Color.rgb(shade, shade + 2, shade + 6)
            val x = rnd.nextInt(s).toFloat()
            val y = rnd.nextInt(s).toFloat()
            c.drawRect(x, y, x + 3f, y + 3f, p)
        }
        return bmp
    }

    private fun createScreenGlowBitmap(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(16, 42, 74))
        val p = Paint()
        p.color = Color.rgb(28, 128, 198)
        c.drawRect(0f, 0f, s.toFloat(), 30f, p)
        p.color = Color.rgb(56, 189, 248)
        c.drawRect(18f, 48f, 118f, 118f, p)
        p.color = Color.rgb(34, 197, 94)
        c.drawRect(136f, 48f, 238f, 118f, p)
        p.color = Color.rgb(220, 238, 255)
        for (y in 138 until 226 step 22) {
            c.drawRect(18f, y.toFloat(), 238f, (y + 12).toFloat(), p)
        }
        return bmp
    }

    private fun createFabricBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(228, 232, 236))
        val p = Paint()
        for (y in 0 until s step 4) {
            for (x in 0 until s step 4) {
                val dark = ((x + y) / 4) % 2 == 0
                p.color = if (dark) Color.rgb(208, 214, 222) else Color.rgb(238, 240, 244)
                c.drawRect(x.toFloat(), y.toFloat(), (x + 4).toFloat(), (y + 4).toFloat(), p)
            }
        }
        return bmp
    }

    private fun createBrushedMetalBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(200, 206, 214))
        val p = Paint()
        val rnd = Random(9)
        for (y in 0 until s step 2) {
            val v = rnd.nextInt(185, 225)
            p.color = Color.rgb(v, v + 2, v + 5)
            c.drawLine(0f, y.toFloat(), s.toFloat(), y.toFloat(), p)
        }
        return bmp
    }
}
