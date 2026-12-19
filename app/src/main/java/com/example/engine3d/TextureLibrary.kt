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
    DECALS_ISP,
    RESISTOR_BANDS,
    CAPACITOR_SLEEVE,
    IC_PACKAGE,
    SCREW_STEEL,
    UNIFORM_NAYREX,
    HUMAN_FACE,
    MULTIMETER_LCD,
    WORKSHOP_POSTER,
    CERTIFICATE_WALL,
    BATIK_PATTERN,
    CASUAL_STRIPE,
    TREE_FOLIAGE,
    ROOF_TILES,
    ODP_BOX_LABEL,
    SIGN_BUKA,
    SIGN_TUTUP
}

class TextureLibrary {
    private val texHandles = IntArray(TexId.entries.size)
    private var lcdBitmap: Bitmap? = null
    private var lcdCanvas: Canvas? = null
    private var lastLcdKey: String = ""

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
        upload(TexId.RESISTOR_BANDS, createResistorBandsBitmap(res / 2))
        upload(TexId.CAPACITOR_SLEEVE, createCapacitorSleeveBitmap(res / 2))
        upload(TexId.IC_PACKAGE, createIcPackageBitmap(res / 2))
        upload(TexId.SCREW_STEEL, createScrewSteelBitmap(res / 2))
        upload(TexId.UNIFORM_NAYREX, createNayrexUniformBitmap(res))
        upload(TexId.HUMAN_FACE, createHumanFaceBitmap(res / 2))
        upload(TexId.WORKSHOP_POSTER, createWorkshopPosterBitmap(res))
        upload(TexId.CERTIFICATE_WALL, createCertificateBitmap(res))
        upload(TexId.BATIK_PATTERN, createBatikBitmap(res / 2))
        upload(TexId.CASUAL_STRIPE, createCasualStripeBitmap(res / 2))
        upload(TexId.TREE_FOLIAGE, createFoliageBitmap(res / 2))
        upload(TexId.ROOF_TILES, createRoofTilesBitmap(res / 2))
        upload(TexId.ODP_BOX_LABEL, createOdpBoxBitmap(res / 2))
        upload(TexId.SIGN_BUKA, createShopSignBitmap(isOpen = true))
        upload(TexId.SIGN_TUTUP, createShopSignBitmap(isOpen = false))
        initMultimeterLcdTexture()
    }

    private fun createShopSignBitmap(isOpen: Boolean): Bitmap {
        val w = 256
        val h = 128
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(if (isOpen) Color.rgb(22, 163, 74) else Color.rgb(220, 38, 38))
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 10f
        }
        c.drawRoundRect(8f, 8f, w - 8f, h - 8f, 16f, 16f, border)
        val label = if (isOpen) "BUKA" else "TUTUP"
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (isOpen) 72f else 62f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val fm = txt.fontMetrics
        val baseline = h * 0.5f - (fm.ascent + fm.descent) * 0.5f
        c.drawText(label, w * 0.5f, baseline, txt)
        return bmp
    }

    private fun initMultimeterLcdTexture() {
        val bmp = Bitmap.createBitmap(256, 128, Bitmap.Config.ARGB_8888)
        lcdBitmap = bmp
        lcdCanvas = Canvas(bmp)
        lastLcdKey = ""
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val handle = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, handle)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        texHandles[TexId.MULTIMETER_LCD.ordinal] = handle
        updateMultimeterLcd("0.00 V", "DC VOLT", "AUTO RANGE")
    }

    fun updateMultimeterLcd(readingText: String, modeLabel: String, subHint: String = "TRUE RMS") {
        val bmp = lcdBitmap ?: return
        val c = lcdCanvas ?: return
        val handle = texHandles[TexId.MULTIMETER_LCD.ordinal]
        if (handle == 0) return
        val key = "$readingText|$modeLabel|$subHint"
        if (key == lastLcdKey) return
        lastLcdKey = key

        // Backlit olive-green digital multimeter LCD panel
        c.drawColor(Color.rgb(162, 188, 134))
        val framePaint = Paint().apply {
            color = Color.rgb(32, 46, 28)
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        c.drawRect(3f, 3f, 253f, 125f, framePaint)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 38, 22)
            textSize = 18f
            isFakeBoldText = true
        }
        c.drawText(modeLabel.take(14), 14f, 24f, headerPaint)
        headerPaint.textAlign = Paint.Align.RIGHT
        headerPaint.textSize = 14f
        c.drawText(subHint.take(12), 242f, 23f, headerPaint)

        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 26, 14)
            textSize = 48f
            isFakeBoldText = true
            textAlign = Paint.Align.RIGHT
            typeface = android.graphics.Typeface.MONOSPACE
        }
        c.drawText(readingText.take(10), 238f, 88f, valPaint)

        val barPaint = Paint().apply { color = Color.rgb(34, 52, 28) }
        for (b in 0 until 14) {
            val h = if (readingText != "OL" && readingText != "---") 10f else 4f
            c.drawRect(14f + b * 16f, 114f - h, 24f + b * 16f, 114f, barPaint)
        }

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, handle)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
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

    private fun createResistorBandsBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(218, 194, 152)) // tan ceramic resistor body
        val p = Paint()
        // Wire lead silver ends
        p.color = Color.rgb(210, 216, 224)
        c.drawRect(0f, 0f, s * 0.14f, s.toFloat(), p)
        c.drawRect(s * 0.86f, 0f, s.toFloat(), s.toFloat(), p)
        // Standard 4-band color rings (Red - Red - Red - Gold = 2.2 kOhm +-5%)
        p.color = Color.rgb(210, 32, 32) // Band 1: Red
        c.drawRect(s * 0.28f, 0f, s * 0.35f, s.toFloat(), p)
        p.color = Color.rgb(210, 32, 32) // Band 2: Red
        c.drawRect(s * 0.41f, 0f, s * 0.48f, s.toFloat(), p)
        p.color = Color.rgb(210, 32, 32) // Multiplier: Red (x100)
        c.drawRect(s * 0.54f, 0f, s * 0.61f, s.toFloat(), p)
        p.color = Color.rgb(228, 182, 54) // Tolerance: Gold
        c.drawRect(s * 0.70f, 0f, s * 0.76f, s.toFloat(), p)
        return bmp
    }

    private fun createCapacitorSleeveBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(22, 74, 148))
        val p = Paint()
        // Negative polarity grey-silver stripe down one side + value markers
        p.color = Color.rgb(220, 228, 238)
        c.drawRect(s * 0.10f, 0f, s * 0.28f, s.toFloat(), p)
        p.color = Color.rgb(18, 42, 84)
        c.drawRect(s * 0.16f, s * 0.25f, s * 0.22f, s * 0.40f, p)
        c.drawRect(s * 0.16f, s * 0.60f, s * 0.22f, s * 0.75f, p)
        // Gold rating text band
        p.color = Color.rgb(232, 198, 96)
        c.drawRect(s * 0.45f, s * 0.30f, s * 0.85f, s * 0.38f, p)
        c.drawRect(s * 0.45f, s * 0.54f, s * 0.75f, s * 0.62f, p)
        return bmp
    }

    private fun createIcPackageBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(34, 38, 46))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Pin-1 circular dot + laser etched markings
        p.color = Color.rgb(180, 188, 200)
        c.drawCircle(s * 0.22f, s * 0.22f, s * 0.06f, p)
        p.textSize = s * 0.11f
        p.isFakeBoldText = true
        c.drawText("NRX-WIFI6", s * 0.20f, s * 0.52f, p)
        p.textSize = s * 0.08f
        c.drawText("SOC-2492", s * 0.24f, s * 0.68f, p)
        return bmp
    }

    private fun createScrewSteelBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(206, 212, 222))
        val p = Paint()
        for (y in 0 until s step 4) {
            p.color = if ((y / 4) % 2 == 0) Color.rgb(232, 236, 244) else Color.rgb(168, 174, 186)
            c.drawRect(0f, y.toFloat(), s.toFloat(), (y + 2).toFloat(), p)
        }
        return bmp
    }

    private fun createNayrexUniformBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(228, 234, 242))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Collar, front placket stitches & technician pocket on left chest
        p.color = Color.rgb(16, 48, 92)
        c.drawRect(0f, 0f, s.toFloat(), s * 0.10f, p)
        // Cyan technical shoulder stripe
        p.color = Color.rgb(28, 188, 238)
        c.drawRect(0f, s * 0.14f, s.toFloat(), s * 0.20f, p)
        // Nayrex chest pocket & logo badge centered around u=0.5 (front +Z)
        p.color = Color.rgb(22, 68, 126)
        c.drawRect(s * 0.54f, s * 0.30f, s * 0.68f, s * 0.48f, p)
        p.color = Color.rgb(38, 212, 250)
        c.drawRect(s * 0.55f, s * 0.31f, s * 0.67f, s * 0.35f, p)
        // Seam lines
        p.color = Color.argb(64, 12, 24, 48)
        p.strokeWidth = 2f
        c.drawLine(s * 0.50f, s * 0.12f, s * 0.50f, s.toFloat(), p)
        return bmp
    }

    private fun createHumanFaceBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(240, 210, 188))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Subtle warm cheek blush
        p.color = Color.argb(38, 224, 122, 112)
        c.drawCircle(s * 0.41f, s * 0.60f, s * 0.055f, p)
        c.drawCircle(s * 0.59f, s * 0.60f, s * 0.055f, p)
        // Eyes centered at u=0.50 (front +Z of meshHumanHead)
        p.color = Color.WHITE
        c.drawOval(s * 0.41f, s * 0.44f, s * 0.47f, s * 0.50f, p)
        c.drawOval(s * 0.53f, s * 0.44f, s * 0.59f, s * 0.50f, p)
        p.color = Color.rgb(34, 28, 24)
        c.drawCircle(s * 0.44f, s * 0.47f, s * 0.022f, p)
        c.drawCircle(s * 0.56f, s * 0.47f, s * 0.022f, p)
        // Expressive eyebrows
        p.strokeWidth = (s / 48f).coerceAtLeast(3f)
        p.strokeCap = Paint.Cap.ROUND
        c.drawLine(s * 0.405f, s * 0.40f, s * 0.475f, s * 0.39f, p)
        c.drawLine(s * 0.525f, s * 0.39f, s * 0.595f, s * 0.40f, p)
        // Friendly natural mouth
        p.color = Color.rgb(184, 102, 92)
        p.style = Paint.Style.STROKE
        p.strokeWidth = (s / 55f).coerceAtLeast(2.5f)
        c.drawArc(s * 0.455f, s * 0.61f, s * 0.545f, s * 0.675f, 15f, 150f, false, p)
        return bmp
    }

    private fun createWorkshopPosterBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(20, 30, 52))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(14, 165, 233)
        c.drawRect(s * 0.06f, s * 0.06f, s * 0.94f, s * 0.28f, p)
        p.color = Color.WHITE
        p.textSize = s * 0.11f
        p.isFakeBoldText = true
        c.drawText("FIBER OPTIC", s * 0.12f, s * 0.21f, p)
        p.color = Color.rgb(250, 204, 21)
        c.drawRect(s * 0.10f, s * 0.36f, s * 0.90f, s * 0.48f, p)
        p.color = Color.rgb(16, 185, 129)
        c.drawRect(s * 0.10f, s * 0.56f, s * 0.90f, s * 0.72f, p)
        p.color = Color.rgb(226, 232, 240)
        c.drawRect(s * 0.10f, s * 0.78f, s * 0.90f, s * 0.88f, p)
        return bmp
    }

    private fun createCertificateBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(245, 242, 232))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(180, 140, 46)
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.04f
        c.drawRect(s * 0.06f, s * 0.06f, s * 0.94f, s * 0.94f, p)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(26, 46, 86)
        p.textSize = s * 0.10f
        p.isFakeBoldText = true
        c.drawText("SERTIFIKAT", s * 0.18f, s * 0.32f, p)
        p.color = Color.rgb(210, 48, 48)
        c.drawCircle(s * 0.76f, s * 0.74f, s * 0.10f, p)
        return bmp
    }

    private fun createBatikBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(42, 30, 22))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val step = s / 4f
        for (row in 0..4) {
            for (col in 0..4) {
                val cx = col * step + (if (row % 2 == 1) step * 0.5f else 0f)
                val cy = row * step
                p.style = Paint.Style.STROKE
                p.strokeWidth = (s / 54f).coerceAtLeast(2f)
                p.color = Color.rgb(214, 164, 72)
                c.drawCircle(cx, cy, step * 0.36f, p)
                p.style = Paint.Style.FILL
                p.color = Color.rgb(240, 212, 148)
                c.drawCircle(cx, cy, step * 0.10f, p)
            }
        }
        return bmp
    }

    private fun createCasualStripeBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(232, 236, 244))
        val p = Paint()
        for (y in 0 until s step (s / 8).coerceAtLeast(8)) {
            p.color = if ((y / ((s / 8).coerceAtLeast(8))) % 2 == 0) Color.rgb(206, 218, 236) else Color.rgb(244, 246, 250)
            c.drawRect(0f, y.toFloat(), s.toFloat(), (y + s / 16f), p)
        }
        return bmp
    }

    private fun createFoliageBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(44, 128, 64))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rnd = Random(314)
        for (i in 0 until 90) {
            val g = rnd.nextInt(118, 190)
            p.color = Color.rgb((g * 0.35f).toInt(), g, (g * 0.42f).toInt())
            c.drawCircle(rnd.nextInt(s).toFloat(), rnd.nextInt(s).toFloat(), rnd.nextFloat() * s * 0.08f + 4f, p)
        }
        return bmp
    }

    private fun createRoofTilesBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(168, 72, 48))
        val p = Paint()
        val rows = 8
        val cols = 6
        val rh = s / rows
        val cw = s / cols
        for (r in 0 until rows) {
            for (col in 0 until cols) {
                p.color = if ((r + col) % 2 == 0) Color.rgb(184, 82, 54) else Color.rgb(154, 64, 42)
                c.drawRect(col * cw + 2f, r * rh + 2f, (col + 1) * cw - 2f, (r + 1) * rh - 2f, p)
            }
        }
        return bmp
    }

    private fun createOdpBoxBitmap(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(228, 232, 238))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(14, 165, 233)
        c.drawRect(s * 0.10f, s * 0.12f, s * 0.90f, s * 0.30f, p)
        p.color = Color.rgb(234, 179, 8)
        c.drawRect(s * 0.25f, s * 0.42f, s * 0.75f, s * 0.62f, p)
        p.color = Color.rgb(24, 34, 52)
        p.textSize = s * 0.11f
        p.isFakeBoldText = true
        c.drawText("ODP-NRX", s * 0.18f, s * 0.25f, p)
        return bmp
    }
}
