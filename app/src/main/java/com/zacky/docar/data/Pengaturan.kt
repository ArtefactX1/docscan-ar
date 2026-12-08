package com.zacky.docar.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.zacky.docar.ocr.BahasaOcr

import com.zacky.docar.sensor.Kesiapan

/**
 * SharedPreferences cukup: beberapa nilai, tanpa alur async.
 * Properti memakai state Compose supaya layar ikut berubah saat disetel.
 */
class Pengaturan(context: Context) {
    private val p = context.getSharedPreferences("pengaturan", Context.MODE_PRIVATE)

    var sudutMaks by mutableFloatStateOf(p.getFloat(KUNCI_SUDUT, Kesiapan.SUDUT_MAKS))
        private set

    /** 0 = otomatis mengikuti cahaya, 1 = selalu nyala, 2 = selalu mati. */
    var modeSenter by mutableIntStateOf(p.getInt(KUNCI_SENTER, 0))
        private set

    /** Petunjuk hanya dibuka otomatis sekali. */
    var panduanDibuka by mutableIntStateOf(p.getInt(KUNCI_PANDUAN, 0))
        private set

    /** Indeks [com.zacky.docar.ocr.BahasaOcr]. */
    var bahasaOcr by mutableIntStateOf(p.getInt(KUNCI_BAHASA, 0))
        private set

    // Baru: untuk G006+G007
    var autoCapture by mutableIntStateOf(p.getInt(KUNCI_AUTO, 1))
        private set
    var kualitasJpeg by mutableIntStateOf(p.getInt(KUNCI_JPEG, 92))
        private set
    var modeBuku by mutableIntStateOf(p.getInt(KUNCI_BUKU, 0))
        private set
    var sisiBuku by mutableIntStateOf(p.getInt(KUNCI_SISI, 0))
        private set
    var getarSiap by mutableIntStateOf(p.getInt(KUNCI_GETAR, 1))
        private set
    var simpanOtomatisPdf by mutableIntStateOf(p.getInt(KUNCI_PDF_OTOMATIS, 1))
        private set

    fun ubahSudut(nilai: Float) {
        sudutMaks = nilai.coerceIn(1f, 8f)
        p.edit().putFloat(KUNCI_SUDUT, sudutMaks).apply()
    }

    fun ubahSenter(nilai: Int) {
        modeSenter = nilai.coerceIn(0, 2)
        p.edit().putInt(KUNCI_SENTER, modeSenter).apply()
    }

    fun ubahBahasa(nilai: Int) {
        bahasaOcr = nilai.coerceIn(0, BahasaOcr.entries.lastIndex)
        p.edit().putInt(KUNCI_BAHASA, bahasaOcr).apply()
    }

    fun tandaiPanduan() {
        if (panduanDibuka == 1) return
        panduanDibuka = 1
        p.edit().putInt(KUNCI_PANDUAN, 1).apply()
    }

    fun ubahAuto(n: Int) { autoCapture = n.coerceIn(0, 1); p.edit().putInt(KUNCI_AUTO, autoCapture).apply() }
    fun ubahJpeg(n: Int) { kualitasJpeg = n.coerceIn(70, 100); p.edit().putInt(KUNCI_JPEG, kualitasJpeg).apply() }
    fun ubahModeBuku(n: Int) { modeBuku = n.coerceIn(0, 1); p.edit().putInt(KUNCI_BUKU, modeBuku).apply() }
    fun ubahSisiBuku(n: Int) { sisiBuku = n.coerceIn(0, 2); p.edit().putInt(KUNCI_SISI, sisiBuku).apply() }
    fun ubahGetar(n: Int) { getarSiap = n.coerceIn(0, 1); p.edit().putInt(KUNCI_GETAR, getarSiap).apply() }
    fun ubahPdfOtomatis(n: Int) { simpanOtomatisPdf = n.coerceIn(0, 1); p.edit().putInt(KUNCI_PDF_OTOMATIS, simpanOtomatisPdf).apply() }

    fun resetDefault() {
        p.edit().clear().apply()
        sudutMaks = Kesiapan.SUDUT_MAKS
        modeSenter = 0
        bahasaOcr = 0
        autoCapture = 1
        kualitasJpeg = 92
        modeBuku = 0
        sisiBuku = 0
        getarSiap = 1
        simpanOtomatisPdf = 1
        panduanDibuka = 0
    }

    private companion object {
        const val KUNCI_SUDUT = "sudut_maks"
        const val KUNCI_SENTER = "mode_senter"
        const val KUNCI_BAHASA = "bahasa_ocr"
        const val KUNCI_PANDUAN = "panduan_dibuka"
        const val KUNCI_AUTO = "auto_capture"
        const val KUNCI_JPEG = "kualitas_jpeg"
        const val KUNCI_BUKU = "mode_buku"
        const val KUNCI_SISI = "sisi_buku"
        const val KUNCI_GETAR = "getar_siap"
        const val KUNCI_PDF_OTOMATIS = "pdf_otomatis"
    }
}
