package com.zacky.docar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zacky.docar.ocr.BahasaOcr
import com.zacky.docar.ui.theme.Aksen
import com.zacky.docar.ui.theme.Angka
import com.zacky.docar.ui.theme.Garis
import com.zacky.docar.ui.theme.Latar
import com.zacky.docar.ui.theme.Permukaan
import com.zacky.docar.ui.theme.R2
import com.zacky.docar.ui.theme.S1
import com.zacky.docar.ui.theme.S2
import com.zacky.docar.ui.theme.S3
import com.zacky.docar.ui.theme.S4
import com.zacky.docar.ui.theme.S5
import com.zacky.docar.ui.theme.Teks
import com.zacky.docar.ui.theme.TeksRedup
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PengaturanScreen(
    sudutMaks: Float,
    modeSenter: Int,
    bahasaOcr: Int,
    autoCapture: Int,
    kualitasJpeg: Int,
    modeBuku: Int,
    sisiBuku: Int,
    getarSiap: Int,
    pdfOtomatis: Int,
    onSudut: (Float) -> Unit,
    onSenter: (Int) -> Unit,
    onBahasa: (Int) -> Unit,
    onSiapkanModel: () -> Unit,
    onAuto: (Int) -> Unit,
    onJpeg: (Int) -> Unit,
    onModeBuku: (Int) -> Unit,
    onSisiBuku: (Int) -> Unit,
    onGetar: (Int) -> Unit,
    onPdfOtomatis: (Int) -> Unit,
    onReset: () -> Unit = {},
    onKembali: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(Latar).windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = S4),
    ) {
        Spacer(Modifier.height(S3))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(S3)) {
            IkonKotak(Ikon.Kembali, "Kembali", onClick = onKembali)
            Text("Pengaturan", style = MaterialTheme.typography.headlineMedium, color = Teks, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(S4))

        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = S5), verticalArrangement = Arrangement.spacedBy(S5)) {

            // Grup: Pemindaian
            Grup("Pemindaian", Ikon.Sudut) {
                JudulKecil("Ambang sudut")
                TeksKecil("Peringatan saat miring melewati nilai ini. Tidak menghalangi capture — perspektif dikoreksi.")
                Spacer(Modifier.height(S2))
                Text("${sudutMaks.roundToInt()}°", style = Angka.copy(fontSize = 22.sp), color = Aksen)
                Slider(
                    value = sudutMaks,
                    onValueChange = { onSudut(it.roundToInt().toFloat()) },
                    valueRange = 1f..8f,
                    steps = 6,
                    colors = SliderDefaults.colors(thumbColor = Aksen, activeTrackColor = Aksen, inactiveTrackColor = Garis),
                )
                Spacer(Modifier.height(S2))
                Row(horizontalArrangement = Arrangement.spacedBy(S2)) {
                    PilihanSegmen("Mati", aktif = autoCapture == 0, onClick = { onAuto(0) }, modifier = Modifier.weight(1f))
                    PilihanSegmen("Nyala", aktif = autoCapture == 1, onClick = { onAuto(1) }, modifier = Modifier.weight(1f))
                }
                Text("Auto-capture", style = MaterialTheme.typography.labelSmall, color = TeksRedup, modifier = Modifier.padding(top = S1))
                Spacer(Modifier.height(S3))
                Row(horizontalArrangement = Arrangement.spacedBy(S2)) {
                    PilihanSegmen("Mati", aktif = getarSiap == 0, onClick = { onGetar(0) }, modifier = Modifier.weight(1f))
                    PilihanSegmen("Nyala", aktif = getarSiap == 1, onClick = { onGetar(1) }, modifier = Modifier.weight(1f))
                }
                Text("Getar saat siap", style = MaterialTheme.typography.labelSmall, color = TeksRedup, modifier = Modifier.padding(top = S1))
            }

            // Grup: Perangkat
            Grup("Perangkat", Ikon.Senter) {
                JudulKecil("Mode senter")
                TeksKecil("Otomatis menyala saat ruangan redup.")
                Spacer(Modifier.height(S2))
                Row(horizontalArrangement = Arrangement.spacedBy(S2)) {
                    PilihanSegmen("Otomatis", aktif = modeSenter == 0, onClick = { onSenter(0) }, modifier = Modifier.weight(1f))
                    PilihanSegmen("Nyala", aktif = modeSenter == 1, onClick = { onSenter(1) }, modifier = Modifier.weight(1f))
                    PilihanSegmen("Mati", aktif = modeSenter == 2, onClick = { onSenter(2) }, modifier = Modifier.weight(1f))
                }
            }

            // Grup: Dokumen
            Grup("Dokumen", Ikon.Berkas) {
                JudulKecil("Kualitas JPEG")
                TeksKecil("Lebih tinggi = file besar tapi tajam. Default 92% seimbang.")
                Spacer(Modifier.height(S2))
                Text("$kualitasJpeg%", style = Angka.copy(fontSize = 18.sp), color = Teks)
                Slider(
                    value = kualitasJpeg.toFloat(),
                    onValueChange = { onJpeg(it.roundToInt()) },
                    valueRange = 70f..100f,
                    steps = 5,
                    colors = SliderDefaults.colors(thumbColor = Aksen, activeTrackColor = Aksen, inactiveTrackColor = Garis),
                )
                Spacer(Modifier.height(S2))
                Row(horizontalArrangement = Arrangement.spacedBy(S2)) {
                    PilihanSegmen("Mati", aktif = pdfOtomatis == 0, onClick = { onPdfOtomatis(0) }, modifier = Modifier.weight(1f))
                    PilihanSegmen("Nyala", aktif = pdfOtomatis == 1, onClick = { onPdfOtomatis(1) }, modifier = Modifier.weight(1f))
                }
                Text("Simpan PDF otomatis", style = MaterialTheme.typography.labelSmall, color = TeksRedup, modifier = Modifier.padding(top = S1))
                Spacer(Modifier.height(S3))
                Row(horizontalArrangement = Arrangement.spacedBy(S2)) {
                    PilihanSegmen("Mati", aktif = modeBuku == 0, onClick = { onModeBuku(0) }, modifier = Modifier.weight(1f))
                    PilihanSegmen("Nyala", aktif = modeBuku == 1, onClick = { onModeBuku(1) }, modifier = Modifier.weight(1f))
                }
                Text("Mode buku", style = MaterialTheme.typography.labelSmall, color = TeksRedup, modifier = Modifier.padding(top = S1))
                if (modeBuku == 1) {
                    Spacer(Modifier.height(S3))
                    Text("Sisi halaman", style = MaterialTheme.typography.labelMedium, color = TeksRedup)
                    Spacer(Modifier.height(S2))
                    Row(horizontalArrangement = Arrangement.spacedBy(S2)) {
                        PilihanSegmen("Kiri", sisiBuku == 0, { onSisiBuku(0) }, Modifier.weight(1f))
                        PilihanSegmen("Kanan", sisiBuku == 1, { onSisiBuku(1) }, Modifier.weight(1f))
                        PilihanSegmen("Tengah", sisiBuku == 2, { onSisiBuku(2) }, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(S1))
                    Text("Deteksi punggung buku → pisah otomatis. Tengah = crop tengah saja untuk menghilangkan bayangan lipatan.", style = MaterialTheme.typography.labelSmall, color = TeksRedup.copy(0.7f))
                }
            }

            // Grup: OCR & data
            Grup("OCR & data", Ikon.Sorot) {
                JudulKecil("Bahasa OCR")
                TeksKecil("Model diunduh lewat Play Services sekali, lalu offline. Indonesia pakai Latin.")
                Spacer(Modifier.height(S3))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(S2), verticalArrangement = Arrangement.spacedBy(S2)) {
                    BahasaOcr.entries.forEachIndexed { i, b ->
                        PilihanSegmen(b.label, bahasaOcr == i, { onBahasa(i) })
                    }
                }
                Spacer(Modifier.height(S3))
                TeksAksi("Siapkan model", onClick = onSiapkanModel)
            }

            Grup("Reset", Ikon.Hapus) {
                TeksKecil("Kembalikan semua pengaturan ke default.")
                Spacer(Modifier.height(S2))
                TeksAksi("Reset ke default", onClick = onReset)
            }
        }
    }
}

@Composable
private fun Grup(judul: String, ikon: Ikon, isi: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(R2)).background(Permukaan).padding(horizontal = S4, vertical = S4),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(S2), verticalAlignment = Alignment.CenterVertically) {
            IkonGambar(ikon, TeksRedup, ukuran = 18.dp)
            Text(judul, style = MaterialTheme.typography.titleSmall, color = Teks)
        }
        HorizontalDivider(Modifier.padding(vertical = S3), 1.dp, Garis)
        isi()
    }
}

@Composable private fun JudulKecil(t: String) { Text(t, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp), color = Teks) }
@Composable private fun TeksKecil(t: String) { Spacer(Modifier.height(S1)); Text(t, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = TeksRedup) }
