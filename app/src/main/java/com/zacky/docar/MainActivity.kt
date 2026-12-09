package com.zacky.docar

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.zacky.docar.data.Dokumen
import com.zacky.docar.data.DokumenDb
import com.zacky.docar.data.DokumenState
import com.zacky.docar.data.Halaman
import com.zacky.docar.data.Pengaturan
import com.zacky.docar.data.Repositori
import com.zacky.docar.data.bersihkanCache
import com.zacky.docar.data.bukaPdf
import com.zacky.docar.data.hitungUkuranSimpan
import com.zacky.docar.data.naik as naikUtil
import com.zacky.docar.data.turun as turunUtil
import com.zacky.docar.data.tulis
import com.zacky.docar.ocr.BahasaOcr
import com.zacky.docar.ocr.OcrEngine
import com.zacky.docar.ui.ArsipScreen
import com.zacky.docar.ui.DokumenScreen
import com.zacky.docar.ui.HasilScreen
import com.zacky.docar.ui.IzinKamera
import com.zacky.docar.ui.KameraScreen
import com.zacky.docar.ui.Layar
import com.zacky.docar.ui.MenuScreen
import com.zacky.docar.ui.PetunjukScreen
import com.zacky.docar.ui.TentangScreen
import com.zacky.docar.ui.PengaturanScreen
import com.zacky.docar.ui.ProsesScreen
import com.zacky.docar.ui.SplashOverlay
import com.zacky.docar.ui.theme.DocScanTheme
import com.zacky.docar.pdf.PdfBuat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    /**
     * Prewarm PdfBox sekali per proses. Init mengekstrak aset font (~1 detik);
     * jalan di IO saat Menu tampil supaya simpan pertama tidak macet.
     */
    private var pdfSiap = false
    private fun prewarmPdf() {
        if (pdfSiap) return
        pdfSiap = true
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            runCatching { PdfBuat.prewarm(this@MainActivity) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DocScanTheme {
                val repo = remember { Repositori(this, DokumenDb(this)) }
                val pengaturan = remember { Pengaturan(this) }
                var izinDiberikan by remember { mutableStateOf(false) }
                val versi = remember {
                    runCatching {
                        packageManager.getPackageInfo(packageName, 0).versionName
                    }.getOrNull() ?: "—"
                }
                val buildCode = remember {
                    runCatching {
                        @Suppress("DEPRECATION")
                        packageManager.getPackageInfo(packageName, 0).longVersionCode
                    }.getOrDefault(1L)
                }
                var ukuranSimpan by remember { mutableStateOf("—") }
                LaunchedEffect(Unit) {
                    ukuranSimpan = withContext(Dispatchers.IO) {
                        runCatching {
                            val total = hitungUkuranSimpan(this@MainActivity)
                            when {
                                total < 1024L * 1024L -> "${total / 1024L} KB"
                                else -> "%.1f MB".format(total / (1024.0 * 1024.0))
                            }
                        }.getOrDefault("—")
                    }
                }
                // Pembukaan pertama langsung ke petunjuk, setelah itu ke menu.
                var layar by remember {
                    mutableStateOf<Layar>(
                        if (pengaturan.panduanDibuka == 1) Layar.Menu else Layar.Petunjuk
                    )
                }
                var menyimpan by remember { mutableStateOf(false) }
                val dokumenState = remember { DokumenState() }
                var daftar by remember { mutableStateOf<List<Dokumen>>(emptyList()) }
                var kueri by remember { mutableStateOf("") }
                // sinkron daftar <-> DokumenState holder
                LaunchedEffect(daftar) { dokumenState.ganti(daftar) }
                var dokumen by remember { mutableStateOf<Dokumen?>(null) }
                var halaman by remember { mutableStateOf<List<Halaman>>(emptyList()) }
                var galat by remember { mutableStateOf<String?>(null) }
                val scope = rememberCoroutineScope()
                var eksporId by remember { mutableStateOf<Long?>(null) }
                var splashTampak by remember { mutableStateOf(true) }

                SplashOverlay(tampak = splashTampak, onSelesai = { splashTampak = false })

                var eksporProgress by remember { mutableStateOf<Pair<Int,Int>?>(null) }

                val simpanPdf = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("application/pdf")
                ) { uri ->
                    val id = eksporId
                    if (uri != null && id != null) {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                runCatching {
                                    val file = if (kueri.isBlank()) {
                                        repo.pdfDari(id).takeIf { it.exists() }
                                            ?: repo.bangunPdf(id, kualitasJpeg = pengaturan.kualitasJpeg, onProgress = { cur, tot -> eksporProgress = cur to tot })
                                    } else {
                                        repo.bangunPdf(id, kueri, pengaturan.kualitasJpeg, onProgress = { cur, tot -> eksporProgress = cur to tot })
                                    } ?: return@runCatching false
                                    tulis(this@MainActivity, uri) { out -> file.inputStream().use { it.copyTo(out) } }
                                }.getOrDefault(false)
                            }
                            eksporProgress = null
                            Toast.makeText(this@MainActivity, if (ok) "PDF diekspor" else "Ekspor PDF gagal", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                val simpanZip = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("application/zip")
                ) { uri ->
                    if (uri != null) {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { repo.backupDbZip(uri) }
                            Toast.makeText(this@MainActivity, if (ok) "Backup zip diekspor" else "Backup gagal", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                val simpanTxt = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("text/plain")
                ) { uri ->
                    val id = eksporId
                    if (uri != null && id != null) {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                runCatching {
                                    val teks = repo.bangunTxt(id)
                                    tulis(this@MainActivity, uri) { out -> out.write(teks.toByteArray()) }
                                }.getOrDefault(false)
                            }
                            Toast.makeText(this@MainActivity, if (ok) "TXT diekspor" else "Ekspor TXT gagal", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                LaunchedEffect(layar, kueri) {
                    when (val aktif = layar) {
                        is Layar.Menu -> {
                            daftar = withContext(Dispatchers.IO) { repo.dokumen() }
                            // Prewarm PdfBox di background saat Menu tampil: init pertama
                            // butuh ~1 detik (ekstrak aset font). Kalau nunggu sampai
                            // simpan pertama, tombol Simpan terasa macet.
                            prewarmPdf()
                        }
                        is Layar.Arsip -> daftar = withContext(Dispatchers.IO) { repo.cari(kueri) }
                        is Layar.Dokumen -> withContext(Dispatchers.IO) {
                            dokumen = repo.dokumenById(aktif.id)
                            halaman = repo.halaman(aktif.id)
                        }
                        else -> Unit
                    }
                }

                BackHandler(enabled = layar !is Layar.Menu && layar !is Layar.Proses) {
                    if (layar is Layar.Petunjuk) pengaturan.tandaiPanduan()
                    layar = when (val aktif = layar) {
                        is Layar.Dokumen -> Layar.Arsip
                        is Layar.Hasil -> Layar.Kamera(aktif.target, aktif.let { 2 })
                        else -> Layar.Menu
                    }
                }

                // Transisi layar: crossfade 180ms. Tanpa slide — PreviewView
                // dan foto full-res berat, slide bikin jank di HP kentang.
                AnimatedContent(
                    targetState = layar,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(180)) },
                    label = "layar",
                ) { layarAktif ->
                    when (layarAktif) {
                        is Layar.Menu -> MenuScreen(
                            jumlahDokumen = daftar.size,
                            jumlahHalaman = daftar.sumOf { it.jumlahHalaman },
                            totalUkuran = ukuranSimpan,
                            versi = versi,
                            terbaru = daftar.take(3),
                            onPindai = { layar = Layar.Kamera(null) },
                            onBukaDokumen = { d -> layar = Layar.Dokumen(d.id) },
                            onArsip = { layar = Layar.Arsip },
                            onPetunjuk = { layar = Layar.Petunjuk },
                            onTentang = { layar = Layar.Tentang },
                            onSetelan = { layar = Layar.Setelan },
                        )
                        is Layar.Petunjuk -> PetunjukScreen(
                            onKembali = {
                                pengaturan.tandaiPanduan()
                                layar = Layar.Menu
                            },
                        )
                        is Layar.Tentang -> TentangScreen(
                            versi = versi,
                            code = buildCode,
                            ukuranPenyimpanan = ukuranSimpan,
                            onKembali = { layar = Layar.Menu },
                            onBersihkanCache = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { bersihkanCache(this@MainActivity) }
                                    ukuranSimpan = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val t = hitungUkuranSimpan(this@MainActivity)
                                            if (t < 1024*1024) "${t/1024} KB" else "%.1f MB".format(t/1048576.0)
                                        }.getOrDefault("—")
                                    }
                                    Toast.makeText(this@MainActivity, "Cache dibersihkan", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onBackup = { simpanZip.launch("docscan-backup-${System.currentTimeMillis()}.zip") },
                        )
                        // Izin kamera baru diminta saat pengguna membuka pemindai.
                        is Layar.Kamera -> if (!izinDiberikan) {
                            IzinKamera(onGranted = { izinDiberikan = true })
                        } else {
                            KameraScreen(
                                sudutMaks = pengaturan.sudutMaks,
                                modeSenter = pengaturan.modeSenter,
                                autoCapture = pengaturan.autoCapture == 1,
                                getarSiap = pengaturan.getarSiap == 1,
                                modeBuku = pengaturan.modeBuku == 1,
                                sisiBuku = pengaturan.sisiBuku,
                                onModeSenter = pengaturan::ubahSenter,
                                onFoto = { file, quad -> layar = Layar.Proses(file, layarAktif.target, quad, pengaturan.modeBuku == 1, pengaturan.sisiBuku) },
                                onArsip = { layar = Layar.Arsip },
                                onKembali = { layar = Layar.Menu },
                            )
                        }

                        is Layar.Proses -> {
                            var batalDialog by remember { mutableStateOf(false) }
                            BackHandler(enabled = true) { batalDialog = true }
                            ProsesScreen(
                                file = layarAktif.file,
                                previewQuad = layarAktif.previewQuad,
                                modeBuku = layarAktif.modeBuku,
                                sisiBuku = layarAktif.sisiBuku,
                                onSelesai = { asli, sudut, ditemukan ->
                                    layar = Layar.Hasil(asli, sudut, ditemukan, layarAktif.target)
                                },
                                onGagal = {
                                    Toast.makeText(this@MainActivity, "Foto gagal dibaca", Toast.LENGTH_SHORT).show()
                                    layar = Layar.Kamera(layarAktif.target, layarAktif.sisiBuku)
                                },
                                onBatal = { batalDialog = true },
                            )
                            if (batalDialog) {
                                AlertDialog(
                                    onDismissRequest = { batalDialog = false },
                                    title = { Text("Batalkan pemrosesan?") },
                                    text = { Text("Foto masih diproses. Yakin ingin kembali ke kamera?") },
                                    confirmButton = {
                                        TextButton(onClick = { batalDialog = false; layar = Layar.Kamera(layarAktif.target, layarAktif.sisiBuku) }) { Text("Ya, batal") }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { batalDialog = false }) { Text("Lanjut") }
                                    },
                                )
                            }
                        }

                        is Layar.Hasil -> HasilScreen(
                            asli = layarAktif.asli,
                            sudutAwal = layarAktif.sudut,
                            ditemukan = layarAktif.ditemukan,
                            menyimpan = menyimpan,
                            modeBuku = pengaturan.modeBuku == 1,
                            sisiBuku = pengaturan.sisiBuku,
                            onSimpan = { bitmap ->
                                menyimpan = true
                                scope.launch {
                                    val hasil = runCatching {
                                        withContext(Dispatchers.IO) {
                                            val id = layarAktif.target
                                                ?: repo.buatDokumen(namaBaru())
                                            repo.tambahHalaman(
                                                id,
                                                bitmap,
                                                BahasaOcr.dari(pengaturan.bahasaOcr),
                                                pengaturan.kualitasJpeg,
                                            )
                                            bersihkanCache(this@MainActivity)
                                            id
                                        }
                                    }
                                    menyimpan = false
                                    hasil.onSuccess { id ->
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Halaman tersimpan",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                        layar = Layar.Dokumen(id)
                                    }.onFailure {
                                        Log.e("DocScanAR", "gagal simpan halaman", it)
                                        val jejak = it.stackTraceToString()
                                        runCatching {
                                            File(getExternalFilesDir(null), "last-error.txt")
                                                .writeText(jejak)
                                        }
                                        galat = jejak
                                    }
                                }
                            },
                            onSimpanDanLanjut = { bitmap ->
                                // Simpan lalu otomatis scan sisi lawan (kiri<->kanan) jika buku aktif.
                                val sisiLawan = when (pengaturan.sisiBuku) { 0 -> 1; 1 -> 0; else -> 0 }
                                menyimpan = true
                                scope.launch {
                                    val hasil = runCatching {
                                        withContext(Dispatchers.IO) {
                                            val id = layarAktif.target
                                                ?: repo.buatDokumen(namaBaru())
                                            repo.tambahHalaman(
                                                id,
                                                bitmap,
                                                BahasaOcr.dari(pengaturan.bahasaOcr),
                                                pengaturan.kualitasJpeg,
                                            )
                                            bersihkanCache(this@MainActivity)
                                            id
                                        }
                                    }
                                    menyimpan = false
                                    hasil.onSuccess { id ->
                                        Toast.makeText(this@MainActivity, "Tersimpan, scan sisi lain", Toast.LENGTH_SHORT).show()
                                        pengaturan.ubahSisiBuku(sisiLawan)
                                        layar = Layar.Kamera(id, sisiLawan)
                                    }.onFailure {
                                        Log.e("DocScanAR", "gagal simpan halaman", it)
                                        galat = it.stackTraceToString()
                                    }
                                }
                            },
                            onScanUlang = { layar = Layar.Kamera(layarAktif.target) },
                        )

                        is Layar.Arsip -> ArsipScreen(
                            dokumen = daftar,
                            kueri = kueri,
                            onKueri = { kueri = it },
                            onBuka = { layar = Layar.Dokumen(it.id) },
                            onHapus = { d ->
                                scope.launch {
                                    withContext(Dispatchers.IO) { repo.hapusDokumen(d.id) }
                                    daftar = withContext(Dispatchers.IO) { repo.cari(kueri) }
                                }
                            },
                            onHapusBanyak = { target ->
                                scope.launch {
                                    withContext(Dispatchers.IO) { repo.hapusBanyak(target.map { it.id }) }
                                    daftar = withContext(Dispatchers.IO) { repo.cari(kueri) }
                                }
                            },
                            onKembali = { layar = Layar.Menu },
                        )

                        is Layar.Setelan -> PengaturanScreen(
                            sudutMaks = pengaturan.sudutMaks,
                            modeSenter = pengaturan.modeSenter,
                            bahasaOcr = pengaturan.bahasaOcr,
                            autoCapture = pengaturan.autoCapture,
                            kualitasJpeg = pengaturan.kualitasJpeg,
                            modeBuku = pengaturan.modeBuku,
                            sisiBuku = pengaturan.sisiBuku,
                            getarSiap = pengaturan.getarSiap,
                            pdfOtomatis = pengaturan.simpanOtomatisPdf,
                            onSudut = pengaturan::ubahSudut,
                            onSenter = pengaturan::ubahSenter,
                            onBahasa = pengaturan::ubahBahasa,
                            onSiapkanModel = {
                                scope.launch {
                                    val bahasa = BahasaOcr.dari(pengaturan.bahasaOcr)
                                    val ok = withContext(Dispatchers.IO) {
                                        OcrEngine.siapkanModel(bahasa)
                                    }
                                    Toast.makeText(
                                        this@MainActivity,
                                        if (ok) "Model ${bahasa.label} siap"
                                        else "Model ${bahasa.label} gagal diunduh",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            onAuto = pengaturan::ubahAuto,
                            onJpeg = pengaturan::ubahJpeg,
                            onModeBuku = pengaturan::ubahModeBuku,
                            onSisiBuku = pengaturan::ubahSisiBuku,
                            onGetar = pengaturan::ubahGetar,
                            onPdfOtomatis = pengaturan::ubahPdfOtomatis,
                            onReset = { pengaturan.resetDefault() },
                            onKembali = { layar = Layar.Menu },
                        )

                        is Layar.Dokumen -> {
                            val d = dokumen
                            if (d == null) {
                                LaunchedEffect(layarAktif.id) { layar = Layar.Arsip }
                            } else {
                                DokumenScreen(
                                    dokumen = d,
                                    halaman = halaman,
                                    sorot = kueri,
                                    onKembali = { layar = Layar.Arsip },
                                    onTambahHalaman = { layar = Layar.Kamera(d.id) },
                                    onHapusHalaman = { h ->
                                        scope.launch {
                                            withContext(Dispatchers.IO) { repo.hapusHalaman(h) }
                                            halaman = withContext(Dispatchers.IO) { repo.halaman(d.id) }
                                        }
                                    },
                                    onNaik = { h ->
                                        scope.launch {
                                            val baru = naik(halaman, h)
                                            withContext(Dispatchers.IO) { repo.urutkanUlang(d.id, baru) }
                                            halaman = withContext(Dispatchers.IO) { repo.halaman(d.id) }
                                        }
                                    },
                                    onTurun = { h ->
                                        scope.launch {
                                            val baru = turun(halaman, h)
                                            withContext(Dispatchers.IO) { repo.urutkanUlang(d.id, baru) }
                                            halaman = withContext(Dispatchers.IO) { repo.halaman(d.id) }
                                        }
                                    },
                                    onBukaPdf = {
                                        scope.launch {
                                            val file = withContext(Dispatchers.IO) { repo.pdfDari(d.id) }
                                            bukaPdf(this@MainActivity, file)
                                        }
                                    },
                                    onEksporPdf = {
                                        eksporId = d.id
                                        simpanPdf.launch(namaBerkas(d.nama) + ".pdf")
                                    },
                                    onEksporTxt = {
                                        eksporId = d.id
                                        simpanTxt.launch(namaBerkas(d.nama) + ".txt")
                                    },
                                )
                            }
                        }
                    }
                }

                eksporProgress?.let { (cur, tot) ->
                    AlertDialog(
                        onDismissRequest = {},
                        title = { Text("Mengekspor $cur/$tot") },
                        text = { Text("Membuat PDF…", style = MaterialTheme.typography.bodySmall) },
                        confirmButton = {},
                    )
                }

                galat?.let { teks ->
                    AlertDialog(
                        onDismissRequest = { galat = null },
                        title = { Text("Gagal menyimpan") },
                        text = { Text(text = teks.take(1500), style = MaterialTheme.typography.bodySmall) },
                        confirmButton = { TextButton(onClick = { galat = null }) { Text("Tutup") } },
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        OcrEngine.tutup()
    }
}

private fun namaBaru(): String =
    "Scan " + SimpleDateFormat("d MMM yyyy HH.mm", Locale("id", "ID")).format(Date())

private fun naik(daftar: List<Halaman>, halaman: Halaman): List<Long> =
    naikUtil(daftar, halaman).map { it.id }

private fun turun(daftar: List<Halaman>, halaman: Halaman): List<Long> =
    turunUtil(daftar, halaman).map { it.id }

private fun namaBerkas(nama: String): String =
    nama.replace(Regex("[^\\p{L}\\p{N} _.-]"), "_").trim().ifEmpty { "dokumen" }
