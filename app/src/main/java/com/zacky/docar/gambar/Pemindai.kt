package com.zacky.docar.gambar

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.File
import kotlin.math.hypot
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

enum class ModeWarna { ASLI, ABU, HITAM_PUTIH, LINEAR }

data class HasilScan(val halaman: Bitmap, val sudut: List<Titik>)

object Pemindai {
    private const val SISI_MAKS = 2000
    private const val LUAS_MIN = 0.08f
    private const val LUAS_MAKS = 0.80f
    private const val LONJONG_MAKS = 4.5f
    private const val TEPI_MIN = 0.5f
    private val EPSILON = listOf(0.02, 0.03, 0.05)
    private const val SISI_DETEKSI = 900
    internal const val LEBAR_A4 = 1240.0
    internal const val TINGGI_A4 = 1754.0

    private var openCvSiap = false

    fun pastikanOpenCv(): Boolean {
        if (!openCvSiap) openCvSiap = OpenCVLoader.initLocal()
        return openCvSiap
    }

    fun bacaGambar(file: File): Bitmap? {
        if (!file.exists() || file.length() <= 0L) return null
        val ukuran = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, ukuran)
        if (ukuran.outWidth <= 0 || ukuran.outHeight <= 0) return null
        // power-of-two ceil
        fun sampleFor(dim: Int): Int {
            var s = 1
            while (dim / s > SISI_MAKS) s *= 2
            return s
        }
        val skala = maxOf(sampleFor(ukuran.outWidth), sampleFor(ukuran.outHeight))
        val bitmap = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = skala },
        ) ?: return null
        val derajat = runCatching {
            when (
                ExifInterface(file.absolutePath)
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            ) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
        if (derajat == 0f) return bitmap
        val putar = Matrix().apply { postRotate(derajat) }
        val hasil = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, putar, true)
        if (hasil !== bitmap) bitmap.recycle()
        return hasil
    }

    fun sudutCadangan(lebar: Int, tinggi: Int): List<Titik> {
        val mx = lebar * 0.08f
        val my = tinggi * 0.08f
        return listOf(
            Titik(mx, my),
            Titik(lebar - mx, my),
            Titik(lebar - mx, tinggi - my),
            Titik(mx, tinggi - my),
        )
    }

    /** Tarik quad 1% ke dalam terhadap pusatnya untuk membuang pinggiran bayangan/meja. */
    fun kempiskan(t: List<Titik>, fraksi: Float = 0.01f): List<Titik> = t

    // === Mode buku ===
    private const val PUNGGUNG_MARGIN_FRAC = 0.03f

    fun deteksiPunggung(lurus: Bitmap): Int? {
        if (!pastikanOpenCv()) return null
        var rgba: Mat? = null
        var abu: Mat? = null
        var sobel: Mat? = null
        var absSobel: Mat? = null
        return try {
            rgba = Mat()
            Utils.bitmapToMat(lurus, rgba)
            abu = Mat()
            Imgproc.cvtColor(rgba, abu, Imgproc.COLOR_RGBA2GRAY)
            val w = abu.cols(); val h = abu.rows()

            // 1) Sobel X untuk tepi vertikal (punggung buku = garis gelap vertikal).
            sobel = Mat()
            Imgproc.Sobel(abu, sobel, org.opencv.core.CvType.CV_16S, 1, 0, 3)
            absSobel = Mat()
            Core.convertScaleAbs(sobel, absSobel)

            // Threshold adaptif: mean + 0.8*stddev, mirip pdfcraft Sobel adaptif.
            val meanStd = org.opencv.core.MatOfDouble(); val stdStd = org.opencv.core.MatOfDouble()
            Core.meanStdDev(absSobel, meanStd, stdStd)
            val mean = meanStd.get(0, 0)[0]; val std = stdStd.get(0, 0)[0]
            val thr = mean + std * 0.8
            val mask = Mat()
            try {
                Imgproc.threshold(absSobel, mask, thr.coerceIn(20.0, 120.0), 255.0, Imgproc.THRESH_BINARY)

                // 2) Band tengah 25-75% x, 33-66% y — akumulasi vertikal pada Sobel + kegelapan.
                val x0 = (w * 0.25).toInt(); val x1 = (w * 0.75).toInt()
                val y0 = h / 3; val y1 = h * 2 / 3
                val profileSobel = FloatArray(x1 - x0)
                val profileDark = FloatArray(x1 - x0)
                val rowMask = ByteArray(w)
                val rowGray = ByteArray(w)
                for (y in y0 until y1) {
                    mask.get(y, 0, rowMask)
                    abu.get(y, 0, rowGray)
                    for (x in x0 until x1) {
                        val m = rowMask[x].toInt() and 0xFF
                        val g = rowGray[x].toInt() and 0xFF
                        profileSobel[x - x0] += m.toFloat()
                        profileDark[x - x0] += (255 - g).toFloat()
                    }
                }
                val n = (y1 - y0).coerceAtLeast(1)
                for (i in profileSobel.indices) { profileSobel[i] /= n; profileDark[i] /= n }

                // Smooth 5
                fun smooth(src: FloatArray): FloatArray = FloatArray(src.size) { idx ->
                    var s = 0f; var c = 0
                    for (k in -2..2) { val j = idx + k; if (j in src.indices) { s += src[j]; c++ } }
                    s / c
                }
                val smSobel = smooth(profileSobel)
                val smDark = smooth(profileDark)

                // Gabung: bobot 0.6 sobel + 0.4 kegelapan
                val gabung = FloatArray(smSobel.size) { i -> smSobel[i] * 0.6f + smDark[i] * 0.4f * 0.35f }

                val search0 = ((w * 0.35).toInt() - x0).coerceAtLeast(0)
                val search1 = ((w * 0.65).toInt() - x0).coerceAtMost(gabung.size - 1)
                var bestIdx = -1; var bestVal = 0f
                for (i in search0..search1) if (gabung[i] > bestVal) { bestVal = gabung[i]; bestIdx = i }
                if (bestIdx < 0) return null
                val win = (w * 0.06).toInt()
                var avgSide = 0f; var cnt = 0
                for (i in (bestIdx - win).coerceAtLeast(0)..(bestIdx + win).coerceAtMost(gabung.size - 1)) {
                    if (kotlin.math.abs(i - bestIdx) > win / 2) { avgSide += gabung[i]; cnt++ }
                }
                if (cnt == 0) return null; avgSide /= cnt
                // Adaptif: butuh lonjakan 12 dari rerata samping.
                if (bestVal < avgSide + 12f) return null
                x0 + bestIdx
            } finally { mask.release() }
        } catch (_: Throwable) { null } finally {
            rgba?.release(); abu?.release(); sobel?.release(); absSobel?.release()
        }
    }

    /** Potong sisi buku, kembalikan bitmap saja (quad konsisten diurus caller). */
    fun potongSisiBuku(lurus: Bitmap, spineX: Int?, sisi: Int): Bitmap {
        val w = lurus.width; val h = lurus.height
        if (sisi == 2 || spineX == null) {
            val mx = (w * 0.08f).toInt(); val my = (h * 0.02f).toInt()
            return Bitmap.createBitmap(lurus, mx, my, (w - mx * 2).coerceAtLeast(w / 2), (h - my * 2).coerceAtLeast(h / 2))
        }
        val margin = (w * PUNGGUNG_MARGIN_FRAC).toInt()
        return when (sisi) {
            0 -> {
                val cw = (spineX - margin).coerceIn(w / 3, w - 1)
                Bitmap.createBitmap(lurus, 0, 0, cw, h)
            }
            else -> {
                val x0 = (spineX + margin).coerceIn(0, w * 2 / 3)
                Bitmap.createBitmap(lurus, x0, 0, (w - x0).coerceAtLeast(w / 3), h)
            }
        }
    }

    /** Quad crop di ruang A4 untuk remap konsisten. */
    fun quadCropSisiBuku(lurusW: Int, lurusH: Int, spineX: Int?, sisi: Int): List<Titik> {
        if (sisi == 2 || spineX == null) {
            val mx = (lurusW * 0.08f); val my = (lurusH * 0.02f)
            return listOf(
                Titik(mx, my),
                Titik(lurusW - mx, my),
                Titik(lurusW - mx, lurusH - my),
                Titik(mx, lurusH - my),
            )
        }
        val margin = lurusW * PUNGGUNG_MARGIN_FRAC
        return when (sisi) {
            0 -> {
                val cw = (spineX - margin).coerceIn(lurusW / 3f, (lurusW - 1).toFloat())
                listOf(Titik(0f, 0f), Titik(cw, 0f), Titik(cw, lurusH.toFloat()), Titik(0f, lurusH.toFloat()))
            }
            else -> {
                val x0 = (spineX + margin).coerceIn(0f, lurusW * 2f / 3f)
                listOf(Titik(x0, 0f), Titik(lurusW.toFloat(), 0f), Titik(lurusW.toFloat(), lurusH.toFloat()), Titik(x0, lurusH.toFloat()))
            }
        }
    }

    fun remapKeAsli(quadLurus: List<Titik>, sudutAsli: List<Titik>, lurusW: Int = LEBAR_A4.toInt(), lurusH: Int = TINGGI_A4.toInt()): List<Titik> {
        if (sudutAsli.size != 4) return sudutAsli
        val rw = if (lurusW > 0) lurusW.toFloat() else LEBAR_A4.toFloat()
        val rh = if (lurusH > 0) lurusH.toFloat() else TINGGI_A4.toFloat()
        val a0 = sudutAsli[0]; val a1 = sudutAsli[1]; val a2 = sudutAsli[2]; val a3 = sudutAsli[3]
        return quadLurus.map { p ->
            val u = (p.x / rw).coerceIn(0f, 1f); val v = (p.y / rh).coerceIn(0f, 1f)
            val ax = a0.x + (a1.x - a0.x) * u; val ay = a0.y + (a1.y - a0.y) * u
            val bx = a3.x + (a2.x - a3.x) * u; val by = a3.y + (a2.y - a3.y) * u
            Titik(ax + (bx - ax) * v, ay + (by - ay) * v)
        }
    }

    fun cariTepi(bitmap: Bitmap): List<Titik>? {
        if (!pastikanOpenCv()) return null
        var rgba: Mat? = null
        var abu: Mat? = null
        var kecil: Mat? = null
        return try {
            rgba = Mat(); Utils.bitmapToMat(bitmap, rgba)
            abu = Mat(); Imgproc.cvtColor(rgba, abu, Imgproc.COLOR_RGBA2GRAY)
            val sisiMaks = maxOf(abu.cols(), abu.rows())
            val faktor = if (sisiMaks > SISI_DETEKSI) SISI_DETEKSI.toDouble() / sisiMaks else 1.0
            kecil = Mat()
            if (faktor < 1.0) {
                Imgproc.resize(abu, kecil, Size(abu.cols() * faktor, abu.rows() * faktor))
            } else {
                abu.copyTo(kecil)
            }
            val segi = cariSegiEmpatKandidat(kecil, 3).firstOrNull() ?: return null
            val pembesar = bitmap.width.toFloat() / kecil.cols()
            UrutSudut.urut(segi.map { Titik(it.x * pembesar, it.y * pembesar) })
        } finally {
            rgba?.release(); abu?.release(); kecil?.release()
        }
    }

    fun cariSegiEmpat(abu: Mat): List<Titik>? = cariSegiEmpatKandidat(abu, 1).firstOrNull()

    fun cariSegiEmpatKandidat(abu: Mat, maks: Int = 3): List<List<Titik>> {
        if (!pastikanOpenCv()) return emptyList()
        var halus: Mat? = null
        var tegas: Mat? = null
        var longgar: Mat? = null
        var tepi: Mat? = null
        var hierarki: Mat? = null
        val kontur = ArrayList<MatOfPoint>()
        return try {
            halus = Mat()
            Imgproc.GaussianBlur(abu, halus, Size(5.0, 5.0), 0.0)
            val lebar = abu.cols(); val tinggi = abu.rows()
            val luasFrame = lebar * tinggi
            val luasMin = luasFrame * LUAS_MIN; val luasMaks = luasFrame * LUAS_MAKS
            tegas = Mat(); longgar = Mat()
            Imgproc.Canny(halus, tegas, 50.0, 150.0)
            Imgproc.Canny(halus, longgar, 30.0, 90.0)
            tepi = Mat(); Core.bitwise_or(tegas, longgar, tepi)
            Imgproc.dilate(tepi, tepi, Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(3.0, 3.0)))
            val peta = ByteArray(lebar * tinggi); tepi.get(0, 0, peta)
            val kandidat = LinkedHashMap<String, List<Titik>>()
            hierarki = Mat()
            Imgproc.findContours(tepi, kontur, hierarki, Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE)
            for (k in kontur) {
                val luas = Imgproc.contourArea(k)
                if (luas <= luasMin) continue
                val kontur2f = MatOfPoint2f(*k.toArray())
                val keliling = try { Imgproc.arcLength(kontur2f, true) } finally { kontur2f.release() }
                val segi = cariSegiEmpat(k, keliling, halus) ?: continue
                if (!kertasSah(segi, luas, lebar, tinggi, peta, luasMin, luasMaks)) continue
                kandidat[kunci(segi)] = segi
            }
            kandidatKecerahan(halus, lebar, tinggi, peta, luasMin, luasMaks)
                .forEach { kandidat[kunci(it.second)] = it.second }
            kandidat.values.sortedByDescending { Stabilkan.luas(it) }.take(maks)
        } finally {
            kontur.forEach { runCatching { it.release() } }
            hierarki?.release()
            halus?.release(); tegas?.release(); longgar?.release(); tepi?.release()
        }
    }

    private fun kandidatKecerahan(
        halus: Mat, lebar: Int, tinggi: Int, peta: ByteArray, luasMin: Float, luasMaks: Float,
    ): List<Pair<Double, List<Titik>>> {
        var biner: Mat? = null
        var bidang: Mat? = null
        var hierarki: Mat? = null
        val kontur = ArrayList<MatOfPoint>()
        return try {
            biner = Mat()
            Imgproc.threshold(halus, biner, 0.0, 255.0, Imgproc.THRESH_BINARY + Imgproc.THRESH_OTSU)
            bidang = Mat()
            Imgproc.morphologyEx(biner, bidang, Imgproc.MORPH_CLOSE, Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(9.0, 9.0)))
            hierarki = Mat()
            Imgproc.findContours(bidang, kontur, hierarki, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
            kontur.mapNotNull { k ->
                val luas = Imgproc.contourArea(k)
                if (luas <= luasMin) return@mapNotNull null
                val kontur2f = MatOfPoint2f(*k.toArray())
                val keliling = try { Imgproc.arcLength(kontur2f, true) } finally { kontur2f.release() }
                val segi = cariSegiEmpat(k, keliling, halus) ?: kotakDari(k, lebar, tinggi) ?: return@mapNotNull null
                if (!kertasSah(segi, luas, lebar, tinggi, peta, luasMin, luasMaks)) return@mapNotNull null
                luas to segi
            }
        } finally {
            kontur.forEach { runCatching { it.release() } }
            hierarki?.release()
            biner?.release(); bidang?.release()
        }
    }

    private fun kertasSah(segi: List<Titik>, luas: Double, lebar: Int, tinggi: Int, peta: ByteArray, luasMin: Float, luasMaks: Float): Boolean {
        if (luas < luasMin || luas > luasMaks) return false
        if (Stabilkan.menempelBingkai(segi, lebar.toFloat(), tinggi.toFloat()) >= 3) return false
        if (Stabilkan.lonjong(segi) > LONJONG_MAKS) return false
        return sokongTepi(segi, peta, lebar, tinggi) >= TEPI_MIN
    }

    private fun sokongTepi(segi: List<Titik>, peta: ByteArray, lebar: Int, tinggi: Int): Float {
        val perSisi = 12; var kena = 0; var total = 0
        for (i in segi.indices) {
            val a = segi[i]; val b = segi[(i + 1) % 4]
            for (s in 0 until perSisi) {
                val t = (s + 0.5f) / perSisi
                val x = (a.x + (b.x - a.x) * t).toInt(); val y = (a.y + (b.y - a.y) * t).toInt()
                total++
                if (dekatTepi(peta, lebar, tinggi, x, y)) kena++
            }
        }
        if (total == 0) return 0f; return kena.toFloat() / total
    }

    private fun dekatTepi(peta: ByteArray, lebar: Int, tinggi: Int, x: Int, y: Int): Boolean {
        for (dy in -4..4) {
            val py = y + dy; if (py < 0 || py >= tinggi) continue
            for (dx in -4..4) {
                val px = x + dx; if (px < 0 || px >= lebar) continue
                if (peta[py * lebar + px].toInt() != 0) return true
            }
        }
        return false
    }

    private fun kotakDari(kontur: MatOfPoint, lebar: Int, tinggi: Int): List<Titik>? {
        val persegi = Imgproc.minAreaRect(MatOfPoint2f(*kontur.toArray()))
        val titik = arrayOfNulls<Point>(4); persegi.points(titik)
        val segi = titik.filterNotNull().map { Titik(it.x.toFloat(), it.y.toFloat()) }
        if (segi.size != 4) return null
        val urut = UrutSudut.urut(segi)
        if (!Stabilkan.sah(urut, lebar.toFloat(), tinggi.toFloat())) return null
        return urut
    }

    private fun cariSegiEmpat(kontur: MatOfPoint, keliling: Double, abu: Mat): List<Titik>? {
        val sumber = MatOfPoint2f(*kontur.toArray())
        try {
            for (eps in EPSILON) {
                val perkiraan = MatOfPoint2f()
                try {
                    Imgproc.approxPolyDP(sumber, perkiraan, eps * keliling, true)
                    if (perkiraan.total() != 4L) continue
                    val segi = MatOfPoint(*perkiraan.toArray())
                    try {
                        if (!Imgproc.isContourConvex(segi)) continue
                    } finally { segi.release() }
                    val urut = UrutSudut.urut(perkiraan.toArray().map { Titik(it.x.toFloat(), it.y.toFloat()) })
                    if (!Stabilkan.sah(urut, abu.cols().toFloat(), abu.rows().toFloat())) continue
                    return urut
                } finally { perkiraan.release() }
            }
        } finally { sumber.release() }
        return null
    }

    private fun kunci(t: List<Titik>): String = t.joinToString("|") { "${(it.x / 8).toInt()},${(it.y / 8).toInt()}" }

    fun luruskan(bitmap: Bitmap, sudut: List<Titik>): Bitmap {
        var asli: Mat? = null
        var asal: MatOfPoint2f? = null
        var tujuan: MatOfPoint2f? = null
        var matriks: Mat? = null
        var keluar: Mat? = null
        return try {
            asli = Mat(); Utils.bitmapToMat(bitmap, asli)
            asal = MatOfPoint2f(*sudut.map { Point(it.x.toDouble(), it.y.toDouble()) }.toTypedArray())
            tujuan = MatOfPoint2f(Point(0.0, 0.0), Point(LEBAR_A4, 0.0), Point(LEBAR_A4, TINGGI_A4), Point(0.0, TINGGI_A4))
            matriks = Imgproc.getPerspectiveTransform(asal, tujuan)
            keluar = Mat()
            Imgproc.warpPerspective(asli, keluar, matriks, Size(LEBAR_A4, TINGGI_A4))
            val hasil = Bitmap.createBitmap(LEBAR_A4.toInt(), TINGGI_A4.toInt(), Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(keluar, hasil); hasil
        } finally {
            asli?.release(); asal?.release(); tujuan?.release(); matriks?.release(); keluar?.release()
        }
    }

    fun perjelas(bitmap: Bitmap, warna: ModeWarna): Bitmap {
        var asli: Mat? = null
        var abu: Mat? = null
        var latar: Mat? = null
        var rata: Mat? = null
        var keluar: Mat? = null
        var kabur: Mat? = null
        var lab: Mat? = null
        var terang: Mat? = null
        var rgb: Mat? = null
        var rgba: Mat? = null
        var biner: Mat? = null
        var kanal0: Mat? = null
        var kanal1: Mat? = null
        var kanal2: Mat? = null
        return try {
            asli = Mat(); Utils.bitmapToMat(bitmap, asli)
            keluar = when (warna) {
                ModeWarna.ABU -> {
                    abu = Mat(); Imgproc.cvtColor(asli, abu, Imgproc.COLOR_RGBA2GRAY)
                    latar = Mat(); Imgproc.medianBlur(abu, latar, 21)
                    rata = Mat(); Core.divide(abu, latar, rata, 255.0)
                    val k = Mat(); Imgproc.createCLAHE(2.5, Size(8.0, 8.0)).apply(rata, k)
                    kabur = Mat(); Imgproc.GaussianBlur(k, kabur, Size(0.0, 0.0), 3.0)
                    Core.addWeighted(k, 1.5, kabur, -0.5, 0.0, k); k
                }
                ModeWarna.ASLI -> {
                    lab = Mat(); Imgproc.cvtColor(asli, lab, Imgproc.COLOR_RGBA2RGB)
                    Imgproc.cvtColor(lab, lab, Imgproc.COLOR_RGB2Lab)
                    val kanal = ArrayList<Mat>(3); Core.split(lab, kanal)
                    kanal0 = kanal[0]; kanal1 = kanal[1]; kanal2 = kanal[2]
                    terang = Mat(); Imgproc.createCLAHE(1.5, Size(8.0, 8.0)).apply(kanal0, terang)
                    Core.merge(listOf(terang, kanal1, kanal2), lab)
                    rgb = Mat(); Imgproc.cvtColor(lab, rgb, Imgproc.COLOR_Lab2RGB)
                    rgba = Mat(); Imgproc.cvtColor(rgb, rgba, Imgproc.COLOR_RGB2RGBA); rgba
                }
                ModeWarna.HITAM_PUTIH -> {
                    abu = Mat(); Imgproc.cvtColor(asli, abu, Imgproc.COLOR_RGBA2GRAY)
                    latar = Mat(); Imgproc.medianBlur(abu, latar, 21)
                    rata = Mat(); Core.divide(abu, latar, rata, 255.0)
                    biner = Mat()
                    Imgproc.adaptiveThreshold(rata, biner, 255.0, Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C, Imgproc.THRESH_BINARY, 25, 10.0); biner
                }
                ModeWarna.LINEAR -> {
                    abu = Mat(); Imgproc.cvtColor(asli, abu, Imgproc.COLOR_RGBA2GRAY)
                    val k = Mat(); Core.normalize(abu, k, 0.0, 255.0, Core.NORM_MINMAX); k
                }
            }
            val bmp = Bitmap.createBitmap(keluar.cols(), keluar.rows(), Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(keluar, bmp); bmp
        } finally {
            asli?.release(); abu?.release(); latar?.release(); rata?.release()
            // keluar may be same as rgba or biner, release once
            if (keluar !== rgba && keluar !== biner) keluar?.release()
            kabur?.release(); lab?.release(); terang?.release(); rgb?.release(); rgba?.release()
            biner?.let { if (it !== keluar) it.release() }
            kanal0?.release(); kanal1?.release(); kanal2?.release()
        }
    }

    /** Null jika quad terlalu kecil (pakai foto asli tanpa warp). */
    fun luruskanSaja(asli: Bitmap, sudut: List<Titik>): Bitmap? {
        val luas = luasSegi(sudut)
        if (luas < asli.width * asli.height * 0.02) return null
        return luruskan(asli, sudut)
    }

    fun rapikan(asli: Bitmap, sudut: List<Titik>, warna: ModeWarna): Bitmap {
        val dasar = luruskanSaja(asli, sudut) ?: return asli
        return perjelas(dasar, warna)
    }

    /**
     * Strip sisa meja/bayangan yang ikut karena quad preview longgar: pindai dari
     * tepi menuju tengah, cari garis tempat rata-rata kecerahan naik tajam.
     * Mengembalikan rect (x,y,w,h) atau null kalau tidak yakin.
     */
    fun autoCropSetelahWarp(bmp: Bitmap): Rect?
    {
        if (!pastikanOpenCv()) return null
        return try {
            val abu = Mat()
            Utils.bitmapToMat(bmp, abu)
            val abuG = Mat()
            Imgproc.cvtColor(abu, abuG, Imgproc.COLOR_RGBA2GRAY)
            val w = abuG.cols()
            val h = abuG.rows()
            if (w < 100 || h < 100) return null
            val row = ByteArray(w)
            val col = ByteArray(h)
            fun rataX(x0: Int, x1: Int, y: Int): Float {
                abuG.get(y, 0, row)
                var s = 0
                for (x in x0 until x1) s += row[x].toInt() and 0xFF
                return s.toFloat() / (x1 - x0).coerceAtLeast(1)
            }
            fun rataY(y0: Int, y1: Int, x: Int): Float {
                var s = 0
                for (y in y0 until y1) {
                    abuG.get(y, 0, row)
                    s += row[x].toInt() and 0xFF
                }
                return s.toFloat() / (y1 - y0).coerceAtLeast(1)
            }
            // Cari tebal border gelap di masing-masing sisi (maks 12% dari sisi)
            val maxX = w * 12 / 100
            val maxY = h * 12 / 100
            var left = 0
            var right = w - 1
            var top = 0
            var bottom = h - 1
            val ym = h / 2
            var r0 = rataX(0, maxX, ym)
            for (x in 0 until maxX) {
                if (rataX(x, x + 1, ym) > r0 + 14f) { left = x; break }
            }
            r0 = rataX(w - maxX, w, ym)
            for (x in w - 1 downTo w - maxX) {
                if (rataX(x, x + 1, ym) > r0 + 14f) { right = x; break }
            }
            val xm = w / 2
            var c0 = rataY(0, maxY, xm)
            for (y in 0 until maxY) {
                if (rataY(y, y + 1, xm) > c0 + 14f) { top = y; break }
            }
            c0 = rataY(h - maxY, h, xm)
            for (y in h - 1 downTo h - maxY) {
                if (rataY(y, y + 1, xm) > c0 + 14f) { bottom = y; break }
            }
            val rw = right - left + 1
            val rh = bottom - top + 1
            if (rw < w * 0.75 || rh < h * 0.75) return null
            if (rw == w && rh == h) return null
            org.opencv.core.Rect(left, top, rw, rh)
        } catch (_: Throwable) { null }
    }

    fun putar(bitmap: Bitmap, derajat: Int): Bitmap {
        val d = ((derajat % 360) + 360) % 360
        if (d == 0) return bitmap
        val matriks = Matrix().apply { postRotate(d.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matriks, true)
    }

    fun kecilkan(bitmap: Bitmap, lebar: Int): Bitmap {
        if (bitmap.width <= lebar) return bitmap
        val tinggi = (lebar.toFloat() * bitmap.height / bitmap.width).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, lebar, tinggi, true)
    }

    fun konveks(t: List<Titik>): Boolean {
        if (t.size != 4) return false
        var tanda = 0
        for (i in 0 until 4) {
            val a = t[i]; val b = t[(i + 1) % 4]; val c = t[(i + 2) % 4]
            val silang = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
            val s = when { silang > 1e-4f -> 1; silang < -1e-4f -> -1; else -> return false }
            if (tanda != 0 && s != tanda) return false; tanda = s
        }
        return true
    }

    /**
     * Quad dari preview kadang miring/skala beda dari foto full-res (resolusi
     * capture bisa beda piksel). Validasi: buang titik persis bingkai, pastikan
     * konveks dan luas wajar (2–98% foto). Gagal = null supaya fallback cariTepi.
     */
    fun validasiKeAsli(t: List<Titik>, lebar: Int, tinggi: Int): List<Titik>? {
        if (t.size != 4) return null
        val bingkai = t.count { p ->
            p.x <= 0.5f || p.y <= 0.5f || p.x >= lebar - 0.5f || p.y >= tinggi - 0.5f
        }
        if (bingkai >= 3) return null
        if (!konveks(t)) return null
        val luas = luasSegi(t)
        val area = lebar.toFloat() * tinggi.toFloat()
        if (luas < area * 0.02f || luas > area * 0.98f) return null
        return t
    }

    private fun luasSegi(t: List<Titik>): Float {
        if (t.size != 4) return 0f
        var jumlah = 0f
        for (i in t.indices) { val a = t[i]; val b = t[(i + 1) % 4]; jumlah += a.x * b.y - b.x * a.y }
        return kotlin.math.abs(jumlah) / 2f
    }
}
