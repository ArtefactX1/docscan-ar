package com.zacky.docar.data

/**
 * Penyimpanan ringan untuk daftar dokumen agar MainActivity tidak map sendiri
 * tiap kali. Holder ini hanya menampung hasil DB terbaru dan total hitung.
 */
class DokumenState {
    var daftar: List<Dokumen> = emptyList()
        private set

    val jumlahDokumen: Int get() = daftar.size
    val jumlahHalaman: Int get() = daftar.sumOf { it.jumlahHalaman }

    fun ganti(baru: List<Dokumen>) { daftar = baru }
}
