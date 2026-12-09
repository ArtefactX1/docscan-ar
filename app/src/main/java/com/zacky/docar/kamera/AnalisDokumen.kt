package com.zacky.docar.kamera

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.zacky.docar.gambar.Cahaya
import com.zacky.docar.gambar.DeteksiPdfCraft
import com.zacky.docar.gambar.Pemindai
import com.zacky.docar.gambar.Stabilkan
import com.zacky.docar.gambar.Titik
import com.zacky.docar.gambar.UrutSudut
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

/** Segi empat dokumen dalam koordinat layar ternormalisasi (0..1) plus rasio gambar. */
data class SegiLayar(
    val titik: List<Titik>,
    val rasio: Float,
    /** Luas quad ternormalisasi (0..1), dipakai untuk menilai kertas terlalu jauh. */
    val luas: Float,
    /** Posisi hampir sama dengan frame sebelumnya (IoU tinggi). */
    val stabil: Boolean,
)

/**
 * Deteksi tepi pada frame kamera langsung, maksimal ~8 kali per detik pada lebar
 * 480 px supaya preview tidak tersendat.
 */
class AnalisDokumen(
    private val onSegi: (SegiLayar?) -> Unit,
    private val onCahaya: (terang: Float, bayangan: Boolean) -> Unit = { _, _ -> },
    var modeBuku: Boolean = false,
    var sisiBuku: Int = 2,
) : ImageAnalysis.Analyzer {
    private var terakhir = 0L
    private var sebelumnya: List<Titik>? = null
    private val penyangga = PenyanggaDeteksi(maksGagal = 8)

    @Volatile
    private var sibuk = false

    override fun analyze(image: ImageProxy) {
        if (sibuk) {
            image.close()
            return
        }
        val sekarang = System.currentTimeMillis()
        if (sekarang - terakhir < 120) {
            image.close()
            return
        }
        terakhir = sekarang
        sibuk = true
        try {
            val y = ambilY(image)
            onCahaya(
                // Subsample 4x: statistik cahaya tidak butuh tiap piksel.
                Cahaya.rataRata(y, 4),
                Cahaya.bayanganKiriKanan(y, image.width, image.height),
            )
            onSegi(cari(image, y))
        } catch (t: Throwable) {
            onSegi(null)
        } finally {
            sibuk = false
            image.close()
        }
    }

    private fun cari(image: ImageProxy, y: ByteArray): SegiLayar? {
        val lebar = image.width
        val tinggi = image.height
        if (lebar <= 0 || tinggi <= 0) return null

        // Jalur utama: port PdfCraft 1:1 (pure Kotlin, tanpa OpenCV). Y saja cukup:
        // abu-abu kertas vs meja sudah membedakan edge (p98 threshold). Kalau
        // gagal, fallback ke detektor OpenCV lama.
        val segiPdfCraft = segiDariPdfCraft(y, lebar, tinggi)
        val derajat = image.imageInfo.rotationDegrees
        val rasio = if (derajat == 90 || derajat == 270) {
            tinggi.toFloat() / lebar
        } else {
            lebar.toFloat() / tinggi
        }

        if (segiPdfCraft != null) {
            val ternormal = segiPdfCraft.map { Titik(it.x / lebar, it.y / tinggi) }
            val diputar = putarNormal(ternormal, derajat)
            val urut = UrutSudut.urut(diputar)
            return satukan(urut, rasio)
        }

        // Fallback lama — tetap dipertahankan untuk perangkat yang sangat gelap.
        if (!Pemindai.pastikanOpenCv()) return kosong(rasio)

        // Mat native wajib release di semua jalur keluar; bungkus try-finally
        // supaya kandidat kosong atau exception tidak menumpuk memori native.
        val abu = Mat(tinggi, lebar, CvType.CV_8UC1)
        val kecil = Mat()
        try {
            abu.put(0, 0, y)
            val targetLebar = 640
            val skala = if (lebar > targetLebar) targetLebar.toDouble() / lebar else 0.75
            Imgproc.resize(abu, kecil, Size(lebar * skala, tinggi * skala))

            val kandidat = Pemindai.cariSegiEmpatKandidat(kecil, 3)
            if (kandidat.isEmpty()) return kosong(rasio)

            val ternormal = kandidat.map { segi ->
                val t = segi.map { Titik(it.x / kecil.cols(), it.y / kecil.rows()) }
                putarNormal(t, derajat)
            }

            val urutKandidat = ternormal.map { UrutSudut.urut(it) }
            val kandidatSisi = if (!modeBuku || sisiBuku == 2) urutKandidat else {
                val filtered = urutKandidat.filter { quad ->
                    val cx = quad.map { it.x }.average().toFloat()
                    if (sisiBuku == 0) cx < 0.45f else cx > 0.55f
                }
                if (filtered.isNotEmpty()) filtered else urutKandidat
            }

            val lama = sebelumnya
            val dipilih: List<Titik>
            val stabil: Boolean
            if (lama == null) {
                dipilih = kandidatSisi.first()
                stabil = false
            } else {
                val terbaik = Stabilkan.pilihTerdekat(kandidatSisi, lama, IOU_GANTI)
                if (terbaik != null) {
                    dipilih = terbaik
                    stabil = Stabilkan.jarakMaks(lama, terbaik) <= JITTER_MAKS
                } else {
                    dipilih = lama
                    stabil = true
                }
            }
            val halus = if (lama == null) dipilih else Stabilkan.halus(lama, dipilih, ALPHA_HALUS)
            sebelumnya = halus
            return penyangga.terima(SegiLayar(halus, rasio, Stabilkan.luas(halus), stabil))
        } finally {
            abu.release()
            kecil.release()
        }
    }

    private fun segiDariPdfCraft(y: ByteArray, w: Int, h: Int): List<Titik>? {
        if (y.size != w * h) return null
        val rgba = ByteArray(w * h * 4)
        var j = 0
        for (i in y.indices) {
            val yy = y[i].toInt() and 0xFF
            val y2 = yy.toByte()
            rgba[j] = y2; rgba[j + 1] = y2; rgba[j + 2] = y2; rgba[j + 3] = -1
            j += 4
        }
        val quad = DeteksiPdfCraft.detectDocument(rgba, w, h) ?: return null
        if (quad.size != 4) return null
        return quad.map { Titik(it[0].toFloat(), it[1].toFloat()) }
    }

    private fun satukan(urut: List<Titik>, rasio: Float): SegiLayar? {
        val lama = sebelumnya
        val stabil: Boolean
        val dipilih: List<Titik>
        if (lama == null) {
            dipilih = urut
            stabil = false
        } else {
            val dekat = Stabilkan.pilihTerdekat(listOf(urut), lama, IOU_GANTI)
            if (dekat != null) {
                dipilih = dekat
                stabil = Stabilkan.jarakMaks(lama, dekat) <= JITTER_MAKS
            } else {
                dipilih = lama
                stabil = true
            }
        }
        if (deteksiRusak(dipilih)) {
            sebelumnya = null
            return kosong(rasio)
        }
        val halus = if (lama == null) dipilih else Stabilkan.halus(lama, dipilih, ALPHA_HALUS)
        sebelumnya = halus
        return penyangga.terima(SegiLayar(halus, rasio, Stabilkan.luas(halus), stabil))
    }

    private fun deteksiRusak(t: List<Titik>): Boolean = t.any { it.x.isNaN() || it.y.isNaN() }

    private fun kosong(rasio: Float): SegiLayar? {
        val ditahan = penyangga.terima(null)
        if (ditahan == null) sebelumnya = null
        return ditahan
    }

    private fun putarNormal(t: List<Titik>, derajat: Int): List<Titik> {
        val diputar = when (derajat) {
            90 -> t.map { Titik(1f - it.y, it.x) }
            180 -> t.map { Titik(1f - it.x, 1f - it.y) }
            270 -> t.map { Titik(it.y, 1f - it.x) }
            else -> t
        }
        return diputar.map { Titik(it.x.coerceIn(0f, 1f), it.y.coerceIn(0f, 1f)) }
    }

    private companion object {
        const val IOU_GANTI = 0.25f
        const val JITTER_MAKS = 0.04f
        const val ALPHA_HALUS = 0.35f
    }

    private fun ambilY(image: ImageProxy): ByteArray {
        val lebar = image.width
        val tinggi = image.height
        val bidang = image.planes[0]
        val buffer = bidang.buffer
        val baris = bidang.rowStride
        val piksel = bidang.pixelStride
        val keluar = ByteArray(lebar * tinggi)
        if (piksel == 1 && baris == lebar) {
            buffer.rewind()
            buffer.get(keluar, 0, minOf(keluar.size, buffer.remaining()))
            return keluar
        }
        val satuBaris = ByteArray(baris)
        var tulis = 0
        for (y in 0 until tinggi) {
            buffer.position(y * baris)
            val panjang = minOf(baris, buffer.remaining())
            buffer.get(satuBaris, 0, panjang)
            for (x in 0 until lebar) {
                keluar[tulis++] = satuBaris[x * piksel]
            }
        }
        return keluar
    }
}
