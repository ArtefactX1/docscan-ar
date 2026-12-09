package com.zacky.docar.gambar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeteksiPdfCraftTest {
    @Test
    fun bad_input_is_none_not_a_panic() {
        assertNull(DeteksiPdfCraft.detectDocument(ByteArray(0), 0, 0))
        assertNull(DeteksiPdfCraft.detectDocument(ByteArray(40), 10, 1))
        assertNull(DeteksiPdfCraft.detectDocument(ByteArray(64 * 64 * 4), 64, 63))
        assertNull(DeteksiPdfCraft.detectDocument(ByteArray(64 * 64 * 4) { 255.toByte() }, 64, 64))
    }

    @Test
    fun order_quad_reading_order() {
        val tl = doubleArrayOf(10.0, 12.0)
        val tr = doubleArrayOf(200.0, 5.0)
        val br = doubleArrayOf(210.0, 300.0)
        val bl = doubleArrayOf(0.0, 290.0)
        val q = arrayOf(br, tl, bl, tr)
        val ordered = DeteksiPdfCraft.orderQuad(q)
        assertNotNull(ordered)
        // smallest (x+y) first
        assertEquals(10.0, ordered!![0][0], 1e-6)
    }

    @Test
    fun concave_is_refused() {
        val dart = arrayOf(
            doubleArrayOf(0.0, 0.0),
            doubleArrayOf(100.0, 0.0),
            doubleArrayOf(20.0, 20.0),
            doubleArrayOf(0.0, 100.0),
        )
        assertNull(DeteksiPdfCraft.orderQuad(dart))
    }

    @Test
    fun white_paper_on_light_desk_synthetic() {
        data class Pt(val x: Double, val y: Double)
        val sheet = arrayOf(
            doubleArrayOf(150.0, 170.0),
            doubleArrayOf(760.0, 110.0),
            doubleArrayOf(820.0, 1050.0),
            doubleArrayOf(100.0, 1090.0),
        )
        val w = 900
        val h = 1200
        val rgba = photoBoxed(w, h, sheet, paper = 245f, desk = 200f, boxed = false)
        val found = DeteksiPdfCraft.detectDocument(rgba, w, h)
        assertNotNull("should find white paper on light desk", found)
        found!!
        for (k in 0..3) {
            val d = Math.hypot(found[k][0] - sheet[k][0], found[k][1] - sheet[k][1])
            assertTrue("corner $k distance $d > 12", d <= 12.0)
        }
    }

    /** Deterministic synthetic image like PdfCraft's photo_boxed logic (simplified). */
    private fun photoBoxed(
        w: Int,
        h: Int,
        sheet: Array<DoubleArray>,
        paper: Float,
        desk: Float,
        boxed: Boolean,
    ): ByteArray {
        fun inside(s: Array<DoubleArray>, x: Double, y: Double): Boolean {
            for (i in 0..3) {
                val a = s[i]; val b = s[(i + 1) % 4]
                if ((b[0] - a[0]) * (y - a[1]) - (b[1] - a[1]) * (x - a[0]) < 0) return false
            }
            return true
        }

        val rgba = ByteArray(w * h * 4)
        for (yy in 0 until h) for (xx in 0 until w) {
            val isPaper = inside(sheet, xx.toDouble(), yy.toDouble())
            val grey = if (isPaper) paper else desk
            val o = (yy * w + xx) * 4
            val gv = grey.toInt().coerceIn(0, 255).toByte()
            rgba[o] = gv; rgba[o + 1] = gv; rgba[o + 2] = gv; rgba[o + 3] = 255.toByte()
        }
        // draw a black box border when boxed=true, like form lines
        if (boxed) {
            for (k in 0..3) {
                val a = sheet[k]; val b = sheet[(k + 1) % 4]
                val len = Math.hypot(b[0] - a[0], b[1] - a[1]).toInt()
                for (i in 0..len) {
                    val t = i.toDouble() / len
                    val x = (a[0] + (b[0] - a[0]) * t).toInt()
                    val y = (a[1] + (b[1] - a[1]) * t).toInt()
                    if (x in 0 until w && y in 0 until h) {
                        val o = (y * w + x) * 4
                        rgba[o] = 0; rgba[o + 1] = 0; rgba[o + 2] = 0; rgba[o + 3] = 255.toByte()
                    }
                }
            }
        }
        return rgba
    }

    private fun assertNotNull(msg: String, v: Any?) {
        if (v == null) throw AssertionError(msg)
    }
}
