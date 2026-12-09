package com.zacky.docar.pdf

import android.content.Context
import android.graphics.Bitmap
import com.zacky.docar.ocr.BarisOcr
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.GregorianCalendar

data class HalamanPdf(val gambar: Bitmap, val baris: List<BarisOcr>)

object PdfBuat {
    private var siap = false

    /**
     * Init ringan tanpa dokumen: ekstrak aset font di background sebelum
     * simpan pertama. Idempoten, aman dipanggil dari thread mana pun.
     */
    fun prewarm(context: Context) {
        if (siap) return
        synchronized(this) {
            if (siap) return
            PDFBoxResourceLoader.init(context.applicationContext)
            siap = true
        }
    }

    fun buat(
        context: Context,
        halaman: List<HalamanPdf>,
        file: File,
        judul: String,
        sorot: String? = null,
        kualitasJpeg: Int = 92,
    ) {
        prewarm(context.applicationContext)

        PDDocument().use { dokumen ->
            dokumen.documentInformation = PDDocumentInformation().apply {
                title = judul
                author = "DocScan AR"
                creator = "DocScan AR"
                creationDate = GregorianCalendar()
            }

            halaman.forEach { h ->
                val halamanPdf = PDPage(PDRectangle.A4)
                dokumen.addPage(halamanPdf)

                val jpeg = ByteArrayOutputStream().use { aliran ->
                    h.gambar.compress(Bitmap.CompressFormat.JPEG, kualitasJpeg.coerceIn(70, 100), aliran)
                    aliran.toByteArray()
                }
                val gambar = PDImageXObject.createFromByteArray(dokumen, jpeg, "halaman")

                PDPageContentStream(dokumen, halamanPdf).use { konten ->
                    konten.drawImage(gambar, 0f, 0f, PDRectangle.A4.width, PDRectangle.A4.height)

                    val skalaX = PDRectangle.A4.width / h.gambar.width
                    val skalaY = PDRectangle.A4.height / h.gambar.height

                    // Sorotan kueri hanya untuk ekspor; PDF arsip tetap bersih.
                    if (!sorot.isNullOrBlank()) {
                        val kunci = sorot.trim()
                        konten.setNonStrokingColor(1f, 0.86f, 0.16f)
                        h.baris.forEach { b ->
                            if (!b.teks.contains(kunci, ignoreCase = true)) return@forEach
                            konten.addRect(
                                b.kiri * skalaX,
                                PDRectangle.A4.height - b.bawah * skalaY,
                                (b.kanan - b.kiri) * skalaX,
                                (b.bawah - b.atas) * skalaY,
                            )
                        }
                        konten.fill()
                    }

                    // Teks tak terlihat: bisa dicari dan disalin, tidak menutupi gambar.
                    konten.setRenderingMode(RenderingMode.NEITHER)

                    h.baris.forEach { b ->
                        val teks = bersihkan(b.teks)
                        if (teks.isEmpty()) return@forEach

                        val tinggi = ((b.bawah - b.atas) * skalaY * 0.8f).coerceIn(4f, 24f)
                        konten.beginText()
                        konten.setFont(PDType1Font.HELVETICA, tinggi)
                        konten.newLineAtOffset(
                            b.kiri * skalaX,
                            PDRectangle.A4.height - b.bawah * skalaY,
                        )
                        konten.showText(teks)
                        konten.endText()
                    }
                }
            }

            dokumen.save(file)
        }
    }

    /** Font standar PDF hanya WinAnsi; ganti di luar 32..255. */
    private fun bersihkan(teks: String): String {
        val sb = StringBuilder(teks.length)
        var ada = false
        for (c in teks) {
            val ok = c.code in 32..255
            sb.append(if (ok) c else ' ')
            if (ok && c != ' ') ada = true
        }
        if (!ada) return ""
        return sb.toString().trim()
    }
}
