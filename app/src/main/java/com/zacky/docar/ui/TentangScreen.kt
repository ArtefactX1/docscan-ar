package com.zacky.docar.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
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
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val REPO = "https://github.com/ArtefactX1/docscan-ar"

private val teknologi = listOf(
    "Kamera" to "CameraX",
    "Pengolahan citra" to "OpenCV 4.12 (core + imgproc)",
    "OCR" to "ML Kit text recognition (unbundled)",
    "PDF" to "PdfBox-Android",
    "Penyimpanan" to "SQLite + FTS4",
    "Antarmuka" to "Jetpack Compose",
)

private val lisensi = listOf(
    "DocScan AR" to "MIT",
    "OpenCV" to "Apache-2.0",
    "ML Kit" to "Google Play Services",
    "PdfBox-Android" to "Apache-2.0",
)

@Composable
fun TentangScreen(
    versi: String,
    ukuranPenyimpanan: String,
    code: Long,
    onKembali: () -> Unit,
    onBersihkanCache: (suspend () -> Unit)? = null,
    onBackup: (() -> Unit)? = null,
) {
    val tautan = LocalUriHandler.current
    val ctx = LocalContext.current
    var cacheHapus by remember { mutableStateOf(false) }
    var cacheMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Latar)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = S4),
    ) {
        Spacer(Modifier.height(S2))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(S1),
        ) {
            IkonKotak(Ikon.Kembali, "Kembali", onClick = onKembali)
            Text("Tentang", style = MaterialTheme.typography.headlineMedium, color = Teks, modifier = Modifier.weight(1f))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = S5),
        ) {
            Spacer(Modifier.height(S4))

            // Build info
            Text("DocScan AR", style = MaterialTheme.typography.headlineMedium, color = Teks)
            Spacer(Modifier.height(S1))
            Text("Versi $versi · build $code", style = Angka, color = TeksRedup)
            Spacer(Modifier.height(S1))
            Text("arm64-v8a · minSdk 26 · target 34", style = Angka, color = TeksRedup)
            Spacer(Modifier.height(S3))
            Text(
                "Pemindai dokumen dengan panduan kerataan dan koreksi perspektif. Semua pemrosesan berjalan di perangkat — tidak ada gambar, teks, atau PDF yang dikirim ke server.",
                style = MaterialTheme.typography.bodySmall,
                color = TeksRedup,
            )

            Spacer(Modifier.height(S5))
            BagianJudul("Dibangun dengan")
            KartuBaris(teknologi)

            Spacer(Modifier.height(S5))
            BagianJudul("Izin & privasi")
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(R2)).background(Permukaan),
            ) {
                BarisIkonTeks(Ikon.Kamera, "Kamera", "Diminta hanya saat buka pemindai. Tidak ada foto keluar perangkat.")
                androidx.compose.material3.HorizontalDivider(modifier = Modifier, thickness = 1.dp, color = Garis)
                BarisIkonTeks(Ikon.Berkas, "Penyimpanan", ukuranPenyimpanan)
                androidx.compose.material3.HorizontalDivider(modifier = Modifier, thickness = 1.dp, color = Garis)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                        runCatching {
                            val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.parse("package:${ctx.packageName}")
                            }
                            ctx.startActivity(i)
                        }
                    }.semantics { role = Role.Button }.padding(horizontal = S4, vertical = S3),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(S3),
                ) {
                    Text("Kelola izin sistem", style = MaterialTheme.typography.bodySmall, color = Aksen, modifier = Modifier.weight(1f))
                    IkonGambar(Ikon.Panah, Aksen, ukuran = 14.dp)
                }
            }

            Spacer(Modifier.height(S5))
            BagianJudul("Lisensi")
            KartuBaris(lisensi)

            Spacer(Modifier.height(S5))
            BagianJudul("Kode sumber")
            Box(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(R2)).background(Permukaan)
                    .clickable { runCatching { tautan.openUri(REPO) } }
                    .semantics { role = Role.Button }
                    .padding(horizontal = S4, vertical = S3),
            ) {
                Column {
                    Text(REPO, style = MaterialTheme.typography.bodySmall, color = Aksen)
                    Spacer(Modifier.height(2.dp))
                    Text("Buka di browser", style = MaterialTheme.typography.labelSmall, color = TeksRedup)
                }
            }

            if (onBersihkanCache != null) {
                Spacer(Modifier.height(S4))
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(R2)).background(Permukaan)
                        .clickable {
                            if (!cacheHapus) {
                                cacheHapus = true
                                runCatching {
                                    ctx.cacheDir.listFiles()?.forEach { f -> if (f.name.startsWith("scan_")) f.delete() }
                                    File(ctx.filesDir, "pdf").listFiles()?.filter { it.name.contains("_sorot") }?.forEach { it.delete() }
                                }
                                cacheMsg = "Cache dibersihkan"
                            }
                        }.semantics { role = Role.Button }.padding(horizontal = S4, vertical = S3),
                ) {
                    Column {
                        Text(if (cacheMsg != null) cacheMsg!! else "Bersihkan cache (scan_ + sorot PDF)", style = MaterialTheme.typography.bodySmall, color = Teks)
                        if (cacheMsg == null) Text("Aman — dokumen arsip tetap utuh", style = MaterialTheme.typography.labelSmall, color = TeksRedup)
                    }
                }
            }

            if (onBackup != null) {
                Spacer(Modifier.height(S3))
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(R2)).background(Permukaan)
                        .clickable { onBackup() }.semantics { role = Role.Button }.padding(horizontal = S4, vertical = S3),
                ) {
                    Column {
                        Text("Backup DB zip (SAF)", style = MaterialTheme.typography.bodySmall, color = Teks)
                        Text("Ekspor database ke zip via file picker", style = MaterialTheme.typography.labelSmall, color = TeksRedup)
                    }
                }
            }

            Spacer(Modifier.height(S3))
            Text("© 2025-2026 DocScan AR", style = MaterialTheme.typography.labelSmall, color = TeksRedup)
        }
    }
}

@Composable
private fun BagianJudul(j: String) {
    Column {
        Text(j, style = MaterialTheme.typography.titleMedium, color = Teks)
        Spacer(Modifier.height(S2))
    }
}

@Composable
private fun KartuBaris(list: List<Pair<String, String>>) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(R2)).background(Permukaan),
    ) {
        list.forEachIndexed { i, (k, v) ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = S4, vertical = S3),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(k, style = MaterialTheme.typography.bodySmall, color = TeksRedup, modifier = Modifier.weight(1f))
                Text(v, style = MaterialTheme.typography.bodySmall, color = Teks)
            }
            if (i != list.lastIndex) HorizontalDivider(thickness = 1.dp, color = Garis)
        }
    }
}

@Composable
private fun BarisIkonTeks(ikon: Ikon, judul: String, desc: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = S4, vertical = S3),
        horizontalArrangement = Arrangement.spacedBy(S3),
        verticalAlignment = Alignment.Top,
    ) {
        IkonGambar(ikon, TeksRedup, ukuran = 18.dp)
        Column(Modifier.weight(1f)) {
            Text(judul, style = MaterialTheme.typography.bodySmall, color = Teks)
            Spacer(Modifier.height(2.dp))
            Text(desc, style = MaterialTheme.typography.labelSmall, color = TeksRedup)
        }
    }
}
