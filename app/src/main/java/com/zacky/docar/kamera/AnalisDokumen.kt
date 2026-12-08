package com.zacky.docar.kamera

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.zacky.docar.gambar.Cahaya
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
    @Volatile private var sibuk = false

    override fun analyze(image: ImageProxy) {
        if (sibuk) { image.close(); return }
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
                Cahaya.rataRata(y),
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
        if (!Pemindai.pastikanOpenCv()) return null

        val lebar = image.width
        val tinggi = image.height
        if (lebar <= 0 || tinggi <= 0) return null

        val abu = Mat(tinggi, lebar, CvType.CV_8UC1)
        abu.put(0, 0, y)

        val targetLebar = 640
        val skala = if (lebar > targetLebar) targetLebar.toDouble() / lebar else 0.75
        val kecil = Mat()
        Imgproc.resize(abu, kecil, Size(lebar * skala, tinggi * skala))
        abu.release()

        val kandidat = Pemindai.cariSegiEmpatKandidat(kecil, 3)
        if (kandidat.isEmpty()) {
            kecil.release()
            val ditahan = penyangga.terima(null)
            if (ditahan == null) sebelumnya = null
            return ditahan
        }

        val derajat = image.imageInfo.rotationDegrees
        val ternormal = kandidat.map { segi ->
            val t = segi.map { Titik(it.x / kecil.cols(), it.y / kecil.rows()) }
            when (derajat) {
                90 -> t.map { Titik(1f - it.y, it.x) }
                180 -> t.map { Titik(1f - it.x, 1f - it.y) }
                270 -> t.map { Titik(it.y, 1f - it.x) }
                else -> t
            }.map { Titik(it.x.coerceIn(0f, 1f), it.y.coerceIn(0f, 1f)) }
        }

        val rasio = if (derajat == 90 || derajat == 270) {
            kecil.rows().toFloat() / kecil.cols()
        } else {
            kecil.cols().toFloat() / kecil.rows()
        }

        val urutKandidat = ternormal.map { UrutSudut.urut(it) }
        // Mode buku filter sisi: kiri <0.45, kanan >0.55, tengah bebas.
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
                // Dibandingkan dengan quad halus, bukan frame mentah sebelumnya:
                // jitter antar frame mentah terlalu besar untuk dijadikan patokan diam.
                stabil = Stabilkan.jarakMaks(lama, terbaik) <= JITTER_MAKS
            } else {
                // Kontur lain jauh dari quad sekarang: tahan yang lama daripada
                // melompat ke kandidat yang mungkin meja atau bayangan.
                dipilih = lama
                stabil = true
            }
        }

        val halus = if (lama == null) dipilih else Stabilkan.halus(lama, dipilih, ALPHA_HALUS)
        sebelumnya = halus
        kecil.release()
        return penyangga.terima(SegiLayar(halus, rasio, Stabilkan.luas(halus), stabil))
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
