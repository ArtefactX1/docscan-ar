package com.zacky.docar.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.zacky.docar.ui.theme.Siap
import com.zacky.docar.ui.theme.TeksRedup
import com.zacky.docar.ui.theme.S5
import com.zacky.docar.ui.theme.S6
import com.zacky.docar.ui.theme.Siap
import com.zacky.docar.ui.theme.Teks
import com.zacky.docar.ui.theme.TeksRedup

private enum class Ilus { ARah, Stabil, Jepret, Sudut, Mode, Simpan }

private data class Langkah(val judul: String, val isi: String, val ilus: Ilus)
private data class Faq(val q: String, val a: String)

private val langkah = listOf(
    Langkah("Arahkan ke kertas", "Kotak hijau muncul saat kertas menutup 8% layar. Dekatkan kamera atau tambah cahaya kalau belum muncul.", Ilus.ARah),
    Langkah("Diamkan sampai auto-capture", "Cincin mengisi selama posisi stabil ±0,7 detik lalu jepret otomatis. Bergerak = cincin mundur.", Ilus.Stabil),
    Langkah("Atau ambil manual", "Ketuk tombol besar kapan pun. Berguna untuk dokumen miring atau kertas mengkilap.", Ilus.Jepret),
    Langkah("Perbaiki sudut", "Ikon sudut → geser 4 titik hijau. Kaca pembesar 3× membantu. Auto-detect atau Seluruh foto sebagai fallback.", Ilus.Sudut),
    Langkah("Pilih mode hasil", "Asli=warna, Abu=bayangan hilang tek tajam, Hitam=biner kontras tinggi, Linear=rentang kontras untuk foto redup.", Ilus.Mode),
    Langkah("Simpan & atur halaman", "Simpan PDF menambah halaman ke dokumen. Dokumen bisa banyak halaman: tambah, naik/turun, hapus di layar dokumen.", Ilus.Simpan),
)

private val faq = listOf(
    Faq("Deteksi kertas meleset?", "Optimalkan cahaya, hindari bayangan tebal. Ketuk Seluruh foto lalu geser sudut manual."),
    Faq("OCR tidak akurat?", "Pastikan bahasa OCR di Pengaturan sesuai isi. Halaman miring otomatis diputar, tapi teks miring < 5° terlewat."),
    Faq("Foto buku?", "Mode buku — crop halaman kiri/kanan otomatis. Pilih sisi atau tengah di Pengaturan lalu pindai buku terbuka."),
    Faq("Data dikirim ke server?", "Tidak. Semua pemrosesan di perangkat. Model OCR diunduh sekali lewat Play Services lalu offline."),
)

@Composable
fun PetunjukScreen(onKembali: () -> Unit) {
    var faqBuka by remember { mutableIntStateOf(-1) }

    Column(
        Modifier.fillMaxSize().background(Latar).windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = S4),
    ) {
        Spacer(Modifier.height(S2))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(S1)) {
            IkonKotak(Ikon.Kembali, "Kembali", onClick = onKembali)
            Text("Petunjuk", style = MaterialTheme.typography.headlineMedium, color = Teks, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(S3))

        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(S4)) {
            itemsIndexed(langkah) { i, b ->
                Row(horizontalArrangement = Arrangement.spacedBy(S3), modifier = Modifier.fillMaxWidth()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(28.dp).clip(RoundedCornerShape(14.dp)).background(if (i == 0) Siap else Permukaan),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("${i + 1}", style = Angka.copy(fontWeight = FontWeight.SemiBold, color = if (i == 0) Latar else Teks))
                        }
                        if (i != langkah.lastIndex) {
                            Box(Modifier.size(width = 2.dp, height = 16.dp).padding(top = 4.dp).clip(RoundedCornerShape(1.dp)).background(Garis))
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(S3), verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(b.judul, style = MaterialTheme.typography.titleMedium.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize * 0.92f), color = Teks)
                                Spacer(Modifier.height(S1))
                                Text(b.isi, style = MaterialTheme.typography.bodySmall, color = TeksRedup)
                            }
                            IlustrasiLangkah(b.ilus)
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(S2))
                Text("Tanya jawab", style = MaterialTheme.typography.titleMedium, color = Teks)
                Spacer(Modifier.height(S2))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(R2)).background(Permukaan)) {
                    faq.forEachIndexed { i, f ->
                        FaqBaris(f, buka = faqBuka == i, onToggle = { faqBuka = if (faqBuka == i) -1 else i })
                        if (i != faq.lastIndex) androidx.compose.material3.HorizontalDivider(modifier = Modifier, thickness = 1.dp, color = Garis)
                    }
                }
            }

            item { Spacer(Modifier.height(S6)) }
        }
    }
}

@Composable
private fun IlustrasiLangkah(ilus: Ilus) {
    Canvas(Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)).background(Permukaan)) {
        val s = size.minDimension
        val t = s * 0.05f
        val hijau = Siap
        when (ilus) {
            Ilus.ARah -> {
                // kertas + frame
                val p = Path().apply { moveTo(s*0.28f,s*0.20f); lineTo(s*0.76f,s*0.16f); lineTo(s*0.80f,s*0.78f); lineTo(s*0.24f,s*0.82f); close() }
                drawPath(p, Aksen)
                drawRoundRect(Color.White.copy(0.06f), Offset.Zero, size, CornerRadius(s*0.22f), style = Stroke(1.dp.toPx()))
                // frame hijau
                val q = s * 0.24f; val r = s * 0.76f; val l = s*0.14f
                fun seg(a: Offset,b: Offset){ drawLine(hijau,a,b,t,StrokeCap.Round) }
                seg(Offset(q,q+l), Offset(q,q)); seg(Offset(q,q), Offset(q+l,q))
                seg(Offset(r-l,q), Offset(r,q)); seg(Offset(r,q), Offset(r,q+l))
            }
            Ilus.Stabil -> {
                drawCircle(Color.White.copy(0.08f), s*0.28f, Offset(s*0.5f,s*0.5f), style = Stroke(t*1.4f))
                drawArc(hijau, -90f, 270f, false, Offset(s*0.22f,s*0.22f), Size(s*0.56f,s*0.56f), style = Stroke(t*1.4f, cap = StrokeCap.Round))
                drawCircle(hijau, s*0.10f, Offset(s*0.5f,s*0.5f))
            }
            Ilus.Jepret -> {
                drawCircle(Color.White, s*0.30f, Offset(s*0.5f,s*0.5f))
                drawCircle(hijau, s*0.24f, Offset(s*0.5f,s*0.5f))
                drawCircle(Latar, s*0.06f, Offset(s*0.5f,s*0.5f))
            }
            Ilus.Sudut -> {
                val qq = s*0.28f; val rr = s*0.72f
                drawRoundRect(Aksen, Offset(qq,qq), Size(rr-qq,rr-qq), CornerRadius(s*0.04f))
                listOf(Offset(qq,qq), Offset(rr,qq), Offset(rr,rr), Offset(qq,rr)).forEach { c -> drawCircle(hijau, s*0.06f, c) }
            }
            Ilus.Mode -> {
                // 3 strip abu/biner/linear
                drawRoundRect(TeksRedup, Offset(s*0.15f,s*0.20f), Size(s*0.70f,s*0.12f), CornerRadius(s*0.03f))
                drawRoundRect(Color.White, Offset(s*0.15f,s*0.38f), Size(s*0.70f,s*0.12f), CornerRadius(s*0.03f))
                drawRoundRect(Color.Black, Offset(s*0.15f,s*0.56f), Size(s*0.70f,s*0.12f), CornerRadius(s*0.03f))
                drawLine(hijau, Offset(s*0.15f,s*0.74f), Offset(s*0.85f,s*0.74f), t, StrokeCap.Round)
            }
            Ilus.Simpan -> {
                drawRoundRect(Aksen, Offset(s*0.20f,s*0.18f), Size(s*0.60f,s*0.42f), CornerRadius(s*0.05f))
                drawRoundRect(Aksen.copy(0.7f), Offset(s*0.20f,s*0.45f), Size(s*0.60f,s*0.42f), CornerRadius(s*0.05f))
                drawCircle(hijau, s*0.09f, Offset(s*0.72f,s*0.74f))
            }
        }
    }
}

@Composable
private fun FaqBaris(f: Faq, buka: Boolean, onToggle: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp))
            .background(if (buka) Color.White.copy(alpha = 0.03f) else Color.Transparent)
            .clickable(onClick = onToggle)
            .semantics { role = Role.Button; stateDescription = if (buka) "Terbuka" else "Tertutup" }
            .padding(horizontal = S4, vertical = S3),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(f.q, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = Teks, modifier = Modifier.weight(1f))
            IkonGambar(if (buka) Ikon.Naik else Ikon.Turun, TeksRedup, ukuran = 14.dp)
        }
        if (buka) {
            Spacer(Modifier.height(S2))
            Text(f.a, style = MaterialTheme.typography.bodySmall, color = TeksRedup)
        }
    }
}
