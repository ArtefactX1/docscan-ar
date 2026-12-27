package com.zacky.docar.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.zacky.docar.gambar.Orientasi
import com.zacky.docar.gambar.Pemindai
import com.zacky.docar.ocr.BahasaOcr
import com.zacky.docar.ocr.BarisOcr
import com.zacky.docar.ocr.Klasifikasi
import com.zacky.docar.ocr.KotakTeks
import com.zacky.docar.ocr.OcrEngine
import com.zacky.docar.pdf.HalamanPdf
import com.zacky.docar.pdf.PdfBuat
import java.io.File
import java.io.FileOutputStream

/**
 * PDF selalu dibangun ulang dari halaman, jadi urutan dan penghapusan cukup
 * mengubah tabel.
 */
class Repositori(private val context: Context, private val db: DokumenDb) {

    private val folderHalaman = File(context.filesDir, "halaman").apply { mkdirs() }
    private val folderPdf = File(context.filesDir, "pdf").apply { mkdirs() }

    fun dokumen(): List<Dokumen> = db.dokumen()

    fun cari(kata: String): List<Dokumen> = db.cari(kata)

    fun dokumenById(id: Long): Dokumen? = db.dokumenById(id)

    fun halaman(dokumenId: Long): List<Halaman> = db.halaman(dokumenId)

    fun buatDokumen(nama: String): Long = db.tambahDokumen(nama)

    fun ubahNama(id: Long, nama: String) = db.ubahNama(id, nama)

    suspend fun tambahHalaman(
        dokumenId: Long,
        bitmap: Bitmap,
        bahasa: BahasaOcr = BahasaOcr.LATIN,
        kualitasJpeg: Int = 92,
    ): Long {
        val (gambar, baris) = bacaTegak(bitmap, bahasa)
        val dasar = "h_${System.currentTimeMillis()}"

        val berkas = File(folderHalaman, "$dasar.jpg")
        FileOutputStream(berkas).use { gambar.compress(Bitmap.CompressFormat.JPEG, kualitasJpeg.coerceIn(70, 100), it) }

        val kecil = Bitmap.createScaledBitmap(
            gambar,
            240,
            (240f * gambar.height / gambar.width).toInt().coerceAtLeast(1),
            true,
        )
        val thumb = File(folderHalaman, "${dasar}_t.jpg")
        FileOutputStream(thumb).use { kecil.compress(Bitmap.CompressFormat.JPEG, 80, it) }

        val id = db.tambahHalaman(
            dokumenId = dokumenId,
            gambar = berkas.absolutePath,
            thumb = thumb.absolutePath,
            teks = baris.joinToString("\n") { it.teks },
            kotak = KotakTeks.keJson(baris),
        )
        // Halaman pertama: beri nama dokumen sesuai isinya kalau jenisnya dikenali.
        if (db.halaman(dokumenId).size == 1) {
            val jenis = Klasifikasi.jenis(baris.joinToString(" ") { it.teks })
            val lama = dokumenById(dokumenId)?.nama.orEmpty()
            if (jenis != Klasifikasi.Jenis.UMUM && lama.startsWith("Scan ")) {
                db.ubahNama(dokumenId, jenis.label + lama.removePrefix("Scan"))
            }
        }
        bangunPdf(dokumenId)
        return id
    }

    /**
     * OCR tegak: coba orientasi 0 dulu; hanya jika <30 char baru coba 90/270 pada
     * versi kecil untuk hemat 1 OCR call mayoritas kasus tegak.
     */
    private suspend fun bacaTegak(
        bitmap: Bitmap,
        bahasa: BahasaOcr,
    ): Pair<Bitmap, List<BarisOcr>> {
        val awal = OcrEngine.baca(bitmap, bahasa)
        val len0 = awal.sumOf { it.teks.length }
        if (!Orientasi.perluCobaLain(len0)) return bitmap to awal

        val kecil = Pemindai.kecilkan(bitmap, 480)
        var bestIdx = 0; var bestLen = len0
        // 90/270 dulu; 180 hanya jika teks tetap tipis (foto terbalik).
        for (rot in listOf(1, 3, 2)) {
            if (rot == 2 && bestLen >= 30) break
            val putar = Pemindai.putar(kecil, rot * 90)
            val l = OcrEngine.baca(putar, bahasa).sumOf { it.teks.length }
            if (l > bestLen) { bestLen = l; bestIdx = rot }
            if (putar !== kecil) putar.recycle()
        }
        if (kecil !== bitmap) kecil.recycle()

        if (bestIdx == 0) return bitmap to awal
        val tegak = Pemindai.putar(bitmap, bestIdx * 90)
        return tegak to OcrEngine.baca(tegak, bahasa)
    }

    suspend fun hapusHalaman(halaman: Halaman) {
        db.hapusHalaman(halaman)
        runCatching { File(halaman.gambar).delete() }
        runCatching { File(halaman.thumb).delete() }
        bangunPdf(halaman.dokumenId)
    }

    suspend fun urutkanUlang(dokumenId: Long, urutanBaru: List<Long>) {
        db.urutkanUlang(dokumenId, urutanBaru)
        bangunPdf(dokumenId)
    }

    suspend fun hapusDokumen(id: Long) {
        db.halaman(id).forEach { h ->
            runCatching { File(h.gambar).delete() }
            runCatching { File(h.thumb).delete() }
        }
        db.hapusDokumen(id)
        runCatching { pdfDari(id).delete() }
    }

    /** Hapus banyak sekaligus; satu refresh daftar cukup untuk semuanya. */
    suspend fun hapusBanyak(idList: List<Long>) {
        idList.forEach { hapusDokumen(it) }
    }

    fun pdfDari(dokumenId: Long): File = File(folderPdf, "dok_$dokumenId.pdf")

    /**
     * [sorot] hanya untuk ekspor, jadi hasilnya file terpisah dan PDF arsip tetap bersih.
     * onProgress dipakai untuk progress bar ekspor.
     */
    suspend fun bangunPdf(
        dokumenId: Long,
        sorot: String? = null,
        kualitasJpeg: Int = 92,
        onProgress: ((Int, Int) -> Unit)? = null,
    ): File? {
        val daftar = db.halaman(dokumenId)
        if (daftar.isEmpty()) {
            runCatching { pdfDari(dokumenId).delete() }
            return null
        }

        val halaman = mutableListOf<HalamanPdf>()
        daftar.forEachIndexed { idx, h ->
            onProgress?.invoke(idx, daftar.size)
            val bitmap = BitmapFactory.decodeFile(h.gambar) ?: return@forEachIndexed
            halaman.add(HalamanPdf(bitmap, KotakTeks.dariJson(h.kotak)))
        }
        if (halaman.isEmpty()) return null

        val file = if (sorot.isNullOrBlank()) pdfDari(dokumenId) else File(folderPdf, "dok_${dokumenId}_sorot.pdf")
        PdfBuat.buat(context, halaman, file, dokumenById(dokumenId)?.nama ?: "Dokumen", sorot, kualitasJpeg)
        onProgress?.invoke(halaman.size, halaman.size)
        return file
    }

    /** Ekspor TXT dengan header dokumen. */
    fun bangunTxt(dokumenId: Long): String {
        val dok = dokumenById(dokumenId)
        val daftar = db.halaman(dokumenId)
        val header = "Dokumen: ${dok?.nama ?: "—"}\nHalaman: ${daftar.size}\nTanggal: ${java.text.SimpleDateFormat("d MMM yyyy HH:mm", java.util.Locale("id","ID")).format(java.util.Date(dok?.dibuat ?: System.currentTimeMillis()))}\n\n"
        val isi = buildString {
            daftar.forEachIndexed { i, h ->
                if (i > 0) append("\n\n--- Halaman ${i + 1} ---\n\n")
                append(h.teks.ifBlank { "(tanpa teks)" })
            }
        }
        return header + isi
    }

    /** Zip backup DB + filesDir info via SAF uri. */
    fun backupDbZip(uri: android.net.Uri): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            val zos = java.util.zip.ZipOutputStream(out)
            // DB file
            val dbFile = context.getDatabasePath("docscan.db")
            if (dbFile.exists()) {
                zos.putNextEntry(java.util.zip.ZipEntry("docscan.db"))
                dbFile.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
            // halaman (gambar + thumb) ikut agar backup tidak yatim
            var jumlahGambar = 0
            folderHalaman.listFiles()?.forEach { f ->
                if (f.isFile) {
                    zos.putNextEntry(java.util.zip.ZipEntry("halaman/${f.name}"))
                    f.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                    jumlahGambar++
                }
            }
            // manifest
            zos.putNextEntry(java.util.zip.ZipEntry("manifest.txt"))
            zos.write("DocScan AR backup ${java.util.Date()}\nDokumen: ${db.dokumen().size}\nGambar: $jumlahGambar\n".toByteArray())
            zos.closeEntry()
            zos.finish()
        } != null
    }.getOrDefault(false)
}
