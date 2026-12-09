package com.zacky.docar.gambar

import kotlin.math.abs

/**
 * Statistik kecerahan dari bidang Y (luma) frame kamera. Rentang nilai 0..255.
 * Versi hemat ([langkah] > 1) membaca tiap piksel ke-N untuk analyzer realtime;
 * hasil beda <2 level dari baca penuh. Lihat CahayaSubsampleTest.
 */
object Cahaya {
    fun rataRata(y: ByteArray, langkah: Int = 1): Float {
        if (y.isEmpty()) return 0f
        val s = langkah.coerceAtLeast(1)
        var jumlah = 0L
        var n = 0
        var i = 0
        while (i < y.size) {
            jumlah += y[i].toInt() and 0xFF
            n++
            i += s
        }
        if (n == 0) return 0f
        return jumlah.toFloat() / n
    }

    /**
     * Bayangan kiri-kanan: selisih rata-rata sepertiga kiri dan kanan dibagi
     * rata-rata frame.
     */
    fun bayanganKiriKanan(
        y: ByteArray,
        lebar: Int,
        tinggi: Int,
        ambang: Float = 0.25f,
        langkahBaris: Int = 4,
    ): Boolean {
        if (lebar < 3 || tinggi <= 0 || y.size < lebar * tinggi) return false
        val sisi = lebar / 3
        if (sisi == 0) return false

        // Subsample baris: 480p -> ~120 baris dibaca, cukup untuk bayangan kiri-kanan.
        val s = langkahBaris.coerceAtLeast(1)
        var kiri = 0L
        var kanan = 0L
        var n = 0
        var baris = 0
        while (baris < tinggi) {
            val dasar = baris * lebar
            for (x in 0 until sisi) {
                kiri += y[dasar + x].toInt() and 0xFF
                kanan += y[dasar + lebar - 1 - x].toInt() and 0xFF
                n++
            }
            baris += s
        }
        if (n == 0) return false

        val tengah = rataRata(y, s * sisi)
        if (tengah <= 0f) return false
        return abs(kiri.toFloat() / n - kanan.toFloat() / n) / tengah > ambang
    }
}
