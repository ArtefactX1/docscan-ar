package com.zacky.docar.ui

import android.graphics.Bitmap
import com.zacky.docar.gambar.Titik
import java.io.File

sealed interface Layar {
    data object Menu : Layar
    data object Petunjuk : Layar
    data object Tentang : Layar
    data class Kamera(val target: Long?, val sisiAwal: Int = 2) : Layar
    data class Proses(
        val file: File,
        val target: Long?,
        val previewQuad: List<com.zacky.docar.gambar.Titik>? = null,
        val modeBuku: Boolean = false,
        val sisiBuku: Int = 2,
    ) : Layar
    data class Hasil(
        val asli: Bitmap,
        val sudut: List<Titik>,
        val ditemukan: List<Titik>?,
        val target: Long?,
    ) : Layar
    data object Arsip : Layar
    data object Setelan : Layar
    data class Dokumen(val id: Long) : Layar
}
