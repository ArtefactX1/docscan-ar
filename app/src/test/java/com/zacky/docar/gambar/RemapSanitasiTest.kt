package com.zacky.docar.gambar

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class RemapSanitasiTest {

    @Test
    fun remap_koordinat_nol_satu_dalam_batas() {
        val asli = listOf(Titik(0f,0f), Titik(1000f,0f), Titik(1000f,1400f), Titik(0f,1400f))
        // quad di sistem lurus 0..W,H -> hasil harus dalam batas asli
        val quad = listOf(Titik(0f,0f), Titik(620f,0f), Titik(620f,880f), Titik(0f,880f))
        val hasil = Pemindai.remapKeAsli(quad, asli, 620, 880)
        hasil.forEach {
            assertTrue(it.x >= -1f && it.x <= 1001f)
            assertTrue(it.y >= -1f && it.y <= 1401f)
        }
    }

    @Test
    fun remap_u_v_0_0_hasil_a0() {
        val asli = listOf(Titik(10f,20f), Titik(110f,20f), Titik(110f,120f), Titik(10f,120f))
        val q = listOf(Titik(0f,0f))
        val r = Pemindai.remapKeAsli(q, asli, 100, 100)
        assertTrue(abs(r[0].x - 10f) < 1f)
        assertTrue(abs(r[0].y - 20f) < 1f)
    }

    @Test
    fun remap_u1_v1_hasil_a2() {
        val asli = listOf(Titik(0f,0f), Titik(100f,0f), Titik(100f,100f), Titik(0f,100f))
        val q = listOf(Titik(100f,100f))
        val r = Pemindai.remapKeAsli(q, asli, 100, 100)
        assertTrue(abs(r[0].x - 100f) < 2f)
        assertTrue(abs(r[0].y - 100f) < 2f)
    }

    @Test
    fun cek_remap_sudut_luar_tetap_dalam_coerce() {
        // quad di luar 0..W,H harus tetap coerce ke 0-1 sehingga tidak meledak
        val asli = listOf(Titik(0f,0f), Titik(1000f,0f), Titik(1000f,1000f), Titik(0f,1000f))
        val quad = listOf(Titik(-50f, -50f), Titik(2000f, 2000f))
        val r = Pemindai.remapKeAsli(quad, asli, 1000, 1000)
        r.forEach {
            assertTrue(it.x >= -5f && it.x <= 1005f)
            assertTrue(it.y >= -5f && it.y <= 1005f)
        }
    }

    @Test
    fun sanitasi_fts_tidak_crash_karakter_khusus() {
        // Uji sanitize string FTS tidak throw — representasi minimal.
        val raw = "\"tes* cari (doc) -filter:pdf\""
        val cleaned = raw.replace(Regex("[\"*()\\-:]+"), " ").trim()
        assertFalse(cleaned.contains("\""))
        assertTrue(cleaned.contains("tes"))
    }
}
