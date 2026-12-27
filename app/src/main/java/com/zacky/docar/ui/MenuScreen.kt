package com.zacky.docar.ui

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zacky.docar.R
import com.zacky.docar.data.Dokumen
import com.zacky.docar.ui.theme.Aksen
import com.zacky.docar.ui.theme.Angka
import com.zacky.docar.ui.theme.Garis
import com.zacky.docar.ui.theme.Kertas
import com.zacky.docar.ui.theme.Latar
import com.zacky.docar.ui.theme.Permukaan
import com.zacky.docar.ui.theme.PermukaanNaik
import com.zacky.docar.ui.theme.R1
import com.zacky.docar.ui.theme.R2
import com.zacky.docar.ui.theme.S1
import com.zacky.docar.ui.theme.S2
import com.zacky.docar.ui.theme.S3
import com.zacky.docar.ui.theme.S4
import com.zacky.docar.ui.theme.S5
import com.zacky.docar.ui.theme.S6
import com.zacky.docar.ui.theme.Teks
import com.zacky.docar.ui.theme.TeksRedup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MenuScreen(
    jumlahDokumen: Int,
    jumlahHalaman: Int,
    totalUkuran: String = "",
    versi: String,
    terbaru: List<Dokumen>,
    onPindai: () -> Unit,
    onBukaDokumen: (Dokumen) -> Unit,
    onArsip: () -> Unit,
    onPetunjuk: () -> Unit,
    onTentang: () -> Unit,
    onSetelan: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Latar)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = S4),
        verticalArrangement = Arrangement.spacedBy(S2),
    ) {
        item { Spacer(Modifier.height(S4)) }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(S3),
            ) {
                LogoMark()
                Column {
                    Text(
                        text = "DocScan AR",
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                        color = Teks,
                    )
                    Text(
                        text = "Pemindai dokumen · semua lokal",
                        style = MaterialTheme.typography.labelSmall,
                        color = TeksRedup,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(S3)) }

        // Hero CTA — satu-satunya terang di dark, dominan.
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(R2))
                    .background(Aksen)
                    .clickable(onClickLabel = "Pindai dokumen", onClick = onPindai)
                    .semantics { role = Role.Button }
                    .padding(horizontal = S4, vertical = S4),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(S3),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                            .background(Latar.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) { IkonGambar(Ikon.Kamera, Latar, ukuran = 24.dp) }
                    Column(Modifier.weight(1f)) {
                        Text("Pindai dokumen", style = MaterialTheme.typography.titleMedium, color = Latar)
                        Text("Arahkan, jaga datar, otomatis jepret", style = MaterialTheme.typography.labelSmall, color = Latar.copy(alpha = 0.62f))
                    }
                    IkonGambar(Ikon.Panah, Latar.copy(alpha = 0.7f), ukuran = 18.dp)
                }
            }
        }

        // Stats + total ukuran
        if (jumlahDokumen > 0) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(S2), modifier = Modifier.fillMaxWidth()) {
                    StatKartu("$jumlahDokumen", "dokumen", Modifier.weight(1f))
                    StatKartu("$jumlahHalaman", "halaman", Modifier.weight(1f))
                    if (totalUkuran.isNotEmpty()) {
                        StatKartu(totalUkuran, "ukuran", Modifier.weight(1f))
                    }
                }
            }
        }

        // Recent 3
        if (terbaru.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = S3),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Terbaru", style = MaterialTheme.typography.labelMedium, color = TeksRedup)
                    if (jumlahDokumen > 3) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable(onClickLabel = "Lihat semua dokumen", onClick = onArsip)
                                .semantics { role = Role.Button }
                                .padding(start = S3),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            Text(
                                "Lihat semua",
                                style = MaterialTheme.typography.labelSmall.copy(color = Aksen),
                            )
                        }
                    }
                }
            }
            items(terbaru.take(3), key = { it.id }) { d ->
                BarisDokumenRingkas(d, onBukaDokumen)
            }
        }

        item { Spacer(Modifier.height(S2)) }

        item {
            DaftarBaris(
                baris = listOf(
                    BarisData(Ikon.Arsip, "Arsip", if (jumlahDokumen > 0) "$jumlahDokumen" else null, onArsip),
                    BarisData(Ikon.Petunjuk, "Petunjuk", null, onPetunjuk),
                    BarisData(Ikon.Info, "Tentang", versi, onTentang),
                    BarisData(Ikon.Setelan, "Pengaturan", null, onSetelan),
                ),
            )
        }

        item { Spacer(Modifier.height(S4)) }

        item {
            Text(
                text = "Tidak ada gambar yang dikirim ke server · semua pemrosesan di perangkat",
                style = MaterialTheme.typography.labelSmall,
                color = TeksRedup,
                modifier = Modifier.padding(bottom = S5),
            )
        }
    }
}

@Composable
private fun StatKartu(angka: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(R2))
            .background(Permukaan)
            .padding(horizontal = S4, vertical = S3),
    ) {
        Text(angka, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), color = Teks)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TeksRedup)
    }
}

@Composable
private fun BarisDokumenRingkas(d: Dokumen, onBuka: (Dokumen) -> Unit) {
    val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = d.thumb) {
        value = withContext(Dispatchers.IO) { muatThumb(d.thumb) }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(R2))
            .background(Permukaan)
            .clickable { onBuka(d) }
            .padding(S3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(width = 36.dp, height = 48.dp).clip(RoundedCornerShape(R1)).background(Kertas),
            contentAlignment = Alignment.Center,
        ) {
            val g = bmp
            if (g != null) Image(g, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Column(Modifier.weight(1f)) {
            Text(d.nama, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = Teks, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${d.jumlahHalaman} hal · ${tanggalPendek(d.diubah)}", style = MaterialTheme.typography.labelSmall, color = TeksRedup)
        }
        IkonGambar(Ikon.Panah, TeksRedup.copy(alpha = 0.5f), ukuran = 14.dp)
    }
}

private data class BarisData(
    val ikon: Ikon,
    val label: String,
    val nilai: String?,
    val onClick: () -> Unit,
)

@Composable
private fun DaftarBaris(baris: List<BarisData>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(R2))
            .background(Permukaan),
    ) {
        baris.forEachIndexed { i, b ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(onClickLabel = b.label, onClick = b.onClick)
                    .semantics { role = Role.Button }
                    .padding(horizontal = S4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(S3),
            ) {
                IkonGambar(b.ikon, TeksRedup, ukuran = 20.dp)
                Text(b.label, style = MaterialTheme.typography.bodyMedium, color = Teks, modifier = Modifier.weight(1f))
                if (b.nilai != null) Text(b.nilai, style = Angka, color = TeksRedup)
                IkonGambar(Ikon.Panah, TeksRedup.copy(alpha = 0.6f), ukuran = 16.dp)
            }
            if (i != baris.lastIndex) {
                HorizontalDivider(Modifier.padding(start = S4 + 20.dp + S3), 1.dp, Garis)
            }
        }
    }
}

@Composable
private fun LogoMark() {
    Image(
        painter = painterResource(R.drawable.logo_mark),
        contentDescription = null,
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(PermukaanNaik)
            .padding(6.dp),
    )
}

private fun tanggalPendek(ms: Long): String =
    SimpleDateFormat("d MMM", Locale("id", "ID")).format(Date(ms))
