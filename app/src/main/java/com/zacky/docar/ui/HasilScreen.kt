package com.zacky.docar.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.zacky.docar.gambar.ModeWarna
import com.zacky.docar.gambar.Pemindai
import com.zacky.docar.gambar.Titik
import com.zacky.docar.ui.theme.Aksen
import com.zacky.docar.ui.theme.Latar
import com.zacky.docar.ui.theme.Peringatan
import com.zacky.docar.ui.theme.Permukaan
import com.zacky.docar.ui.theme.PermukaanNaik
import com.zacky.docar.ui.theme.R1
import com.zacky.docar.ui.theme.R2
import com.zacky.docar.ui.theme.S1
import com.zacky.docar.ui.theme.S2
import com.zacky.docar.ui.theme.S3
import com.zacky.docar.ui.theme.S4
import com.zacky.docar.ui.theme.S5
import com.zacky.docar.ui.theme.Siap
import com.zacky.docar.ui.theme.Teks
import com.zacky.docar.ui.theme.TeksRedup
import com.zacky.docar.ui.theme.Garis
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ProsesScreen(
    file: File,
    previewQuad: List<Titik>? = null,
    modeBuku: Boolean = false,
    sisiBuku: Int = 2,
    onSelesai: (Bitmap, List<Titik>, List<Titik>?) -> Unit,
    onGagal: () -> Unit,
    onBatal: () -> Unit = {},
) {
    var tahap by remember { mutableIntStateOf(0) }

    LaunchedEffect(file) {
        val asli = withContext(Dispatchers.Default) { Pemindai.bacaGambar(file) }
        if (asli == null) {
            onGagal()
            return@LaunchedEffect
        }
        val ditemukan: List<Titik>? = withContext(Dispatchers.Default) {
            // Quad preview sudah tepat di posisi pengguna (ternormalisasi 0..1,
            // ruang analyzer), tapi foto hasil bisa beda ukuran dari frame preview.
            // Paksa lewat penguat agar skala/orientasi selalu sama.
            val dariPreview = previewQuad
                ?.takeIf { it.size == 4 && it.none { t -> t.x.isNaN() || t.y.isNaN() } }
                ?.map {
                    Titik(
                        (it.x * asli.width).coerceIn(0f, asli.width.toFloat()),
                        (it.y * asli.height).coerceIn(0f, asli.height.toFloat()),
                    )
                }
                ?.let { Pemindai.validasiKeAsli(it, asli.width, asli.height) }
            dariPreview ?: Pemindai.cariTepi(asli)
        }
        tahap = 1
        val sudut = ditemukan ?: Pemindai.sudutCadangan(asli.width, asli.height)
        tahap = 2
        withContext(Dispatchers.Default) { Pemindai.rapikan(asli, sudut, ModeWarna.ABU) }
        tahap = 3
        onSelesai(asli, sudut, ditemukan)
    }

    val sisiLabel = when (sisiBuku) { 0 -> "kiri"; 1 -> "kanan"; else -> "tengah" }
    val langkah = if (modeBuku) listOf("Memotong tepi", "Deteksi punggung buku", "Potong sisi $sisiLabel", "Memperjelas")
    else listOf("Memotong tepi", "Meluruskan perspektif", "Memperjelas teks", "Membaca teks")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Latar)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(S5))
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(S2)) {
            Text("Memproses", style = MaterialTheme.typography.headlineMedium, color = Teks, modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(R2))
                    .clickable(onClickLabel = "Batal memproses") { onBatal() }
                    .semantics { role = Role.Button }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Batal", style = MaterialTheme.typography.labelMedium, color = TeksRedup)
            }
        }
        Spacer(Modifier.height(S2))
        Text(
            text = if (modeBuku) "Mode buku: ${if (sisiBuku == 0) "kiri" else if (sisiBuku == 1) "kanan" else "tengah"}" else "Tetap di halaman ini sampai selesai.",
            style = MaterialTheme.typography.bodySmall,
            color = TeksRedup,
        )
        Spacer(Modifier.height(32.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(210f / 297f)
                .clip(RoundedCornerShape(R2))
                .background(PermukaanNaik),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (tahap == 0) "Mencari tepi kertas…" else "Tahap $tahap dari ${langkah.size}",
                style = MaterialTheme.typography.labelMedium,
                color = TeksRedup,
            )
        }

        Spacer(Modifier.height(28.dp))
        // Stepper animasi: lingkaran memakai animateColorAsState supaya transisi
        // tahap tidak kedip; baris aktif sedikit membesar via animateFloatAsState.
        langkah.forEachIndexed { i, nama ->
            val selesai = i < tahap
            val aktif = i == tahap
            val warnaGaris by androidx.compose.animation.animateColorAsState(
                targetValue = if (selesai || aktif) Peringatan else Garis,
                animationSpec = tween(250),
                label = "step_garis",
            )
            val warnaTeks by androidx.compose.animation.animateColorAsState(
                targetValue = if (selesai || aktif) Peringatan else TeksRedup,
                animationSpec = tween(250),
                label = "step_teks",
            )
            val skalaBaris by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (aktif) 1.03f else 1f,
                animationSpec = tween(250),
                label = "step_skala",
            )
            Row(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .graphicsLayer {
                        scaleX = skalaBaris
                        scaleY = skalaBaris
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(S3),
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .border(1.5.dp, warnaGaris, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = if (selesai) "✓" else "${i + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = warnaTeks,
                    )
                }
                Text(
                    text = nama,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selesai || aktif) Teks else TeksRedup,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HasilScreen(
    asli: Bitmap,
    sudutAwal: List<Titik>,
    ditemukan: List<Titik>?,
    menyimpan: Boolean = false,
    modeBuku: Boolean = false,
    sisiBuku: Int = 2,
    onSimpan: (Bitmap) -> Unit,
    onSimpanDanLanjut: ((Bitmap) -> Unit)? = null,
    onScanUlang: () -> Unit,
) {
    var sudut by remember { mutableStateOf(sudutAwal) }
    var saranUsang by remember { mutableStateOf(false) }
    // Saran deteksi hanya valid untuk posisi awal. Sekali pengguna menggeser
    // titik atau memakai saran lain, saran usang dan tidak boleh ditawarkan lagi
    // sampai deteksi diulang — kalau tidak, satu tap bisa menukar halaman kanan
    // dengan halaman kiri seperti di buku terbuka.
    LaunchedEffect(sudutAwal) {
        sudut = sudutAwal
        saranUsang = false
    }
    var ubahSudut by remember { mutableStateOf(false) }
    var warna by remember { mutableStateOf(ModeWarna.ABU) }
    var hasil by remember { mutableStateOf<Bitmap?>(null) }
    var memproses by remember { mutableStateOf(false) }
    var sheetMode by remember { mutableStateOf(false) }
    var sisiAktif by remember { mutableIntStateOf(sisiBuku) }
    var punggungAda by remember { mutableStateOf<Boolean?>(null) }

    // Undo stack sudut: simpan max 10 history agar bisa kembali.
    val riwayatSudut = remember { androidx.compose.runtime.mutableStateListOf<List<Titik>>() }
    fun pushSudut(s: List<Titik>) {
        if (riwayatSudut.size >= 10) riwayatSudut.removeAt(0)
        riwayatSudut.add(s)
    }

    // Cache hasil luruskan per sudut; ganti warna/sisi cukup perjelas ulang.
    var dasar by remember { mutableStateOf<Pair<List<Titik>, Bitmap?>?>(null) }
    LaunchedEffect(sudut) {
        val baru = withContext(Dispatchers.Default) { Pemindai.luruskanSaja(asli, sudut) }
        val lama = dasar?.second
        if (lama != null && lama !== asli && lama !== baru) lama.recycle()
        dasar = sudut to baru
    }

    // Quad buku konsisten: crop di A4 lalu remap ke koordinat asli agar editor sudut tidak meleset.
    var sudutEfektif by remember { mutableStateOf(sudutAwal) }
    LaunchedEffect(sudutAwal) { sudutEfektif = sudutAwal }
    LaunchedEffect(sudut, warna, sisiAktif, modeBuku, dasar) {
        val info = dasar ?: return@LaunchedEffect
        if (info.first != sudut) return@LaunchedEffect
        memproses = true
        val prev = hasil
        val keluaran = withContext(Dispatchers.Default) {
            val dasarLurus = info.second
            val base = if (dasarLurus == null) asli else Pemindai.perjelas(dasarLurus, warna)
            if (!modeBuku) return@withContext Triple(base, sudut, false)
            val spine = Pemindai.deteksiPunggung(base)
            val cropped = Pemindai.potongSisiBuku(base, spine, sisiAktif)
            val quadA4 = Pemindai.quadCropSisiBuku(base.width, base.height, spine, sisiAktif)
            val sudutBaru = Pemindai.remapKeAsli(quadA4, sudut, base.width, base.height)
            // base 8MB tidak perlu lagi setelah dipotong (jangan recycle foto asli)
            if (cropped !== base && base !== asli) base.recycle()
            Triple(cropped, sudutBaru, spine != null)
        }
        // recycle hasil sebelumnya kalau berganti warna/sisi
        if (prev != null && prev !== keluaran.first && prev !== asli) prev.recycle()
        hasil = keluaran.first
        if (modeBuku) {
            sudutEfektif = keluaran.second
            punggungAda = keluaran.third
        }
        memproses = false
    }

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
            IkonKotak(Ikon.Kembali, "Kembali", onClick = onScanUlang)
            Text(
                text = "Hasil",
                style = MaterialTheme.typography.headlineMedium,
                color = Teks,
                modifier = Modifier.weight(1f),
            )
            TombolMode(warna = warna, onClick = { sheetMode = true })
            IkonKotak(
                ikon = Ikon.Sudut,
                label = if (ubahSudut) "Selesai" else "Ubah sudut",
                aktif = ubahSudut,
                onClick = { ubahSudut = !ubahSudut },
            )
        }

        Spacer(Modifier.height(S3))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(asli.width.toFloat() / asli.height.toFloat())
                    .clip(RoundedCornerShape(R1)),
            ) {
                // Reveal: hasil fade+scale 250ms saat bitmap jadi. Ulangi tiap
                // bitmap baru (key = hasil) supaya ganti warna/sisi ikut animasi.
                androidx.compose.animation.AnimatedContent(
                    targetState = if (ubahSudut) asli else hasil ?: asli,
                    transitionSpec = {
                        androidx.compose.animation.fadeIn(tween(250)) +
                            androidx.compose.animation.scaleIn(tween(250), initialScale = 0.97f) togetherWith
                            androidx.compose.animation.fadeOut(tween(150))
                    },
                    label = "hasil_reveal",
                ) { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Halaman hasil pemindaian",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (ubahSudut) {
                    SudutEditor(
                        asli = asli,
                        sudut = if (modeBuku) sudutEfektif else sudut,
                        onSudut = { baru ->
                            if (baru != sudut) pushSudut(sudut)
                            sudut = baru
                            sudutEfektif = baru
                        },
                    )
                }
            }

            if (memproses) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(S3)
                        .size(20.dp),
                    color = Siap,
                    strokeWidth = 2.dp,
                )
            }
        }

        if (ubahSudut) {
            Spacer(Modifier.height(S2))
            Text(
                text = "Geser titik ke sudut kertas. Quad cekung ditolak otomatis.",
                style = MaterialTheme.typography.labelSmall,
                color = TeksRedup,
            )
            Spacer(Modifier.height(S1))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(S4),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                // Saran deteksi bisa menunjuk halaman lain (buku terbuka).
                // bedaBesar = saran jauh dari quad aktif -> tampilkan titik penanda.
                val bedaBesar = ditemukan
                    ?.takeIf { !saranUsang }
                    ?.let { jarakQuad(it, sudut, asli.width, asli.height) > 0.05f }
                    ?: false
                TeksAksi(
                    teks = if (bedaBesar) "Auto-detect \u2022" else "Auto-detect",
                    aktifkan = ditemukan != null,
                ) {
                    ditemukan?.let { pushSudut(sudut); sudut = it; sudutEfektif = it; saranUsang = true }
                }
                TeksAksi("Ulangi deteksi", aktifkan = saranUsang) {
                    ditemukan?.let {
                        pushSudut(sudut)
                        sudut = it
                        sudutEfektif = it
                        saranUsang = false
                    }
                }
                TeksAksi("Seluruh foto") {
                    pushSudut(sudut)
                    val semua = listOf(
                        Titik(0f, 0f),
                        Titik(asli.width.toFloat(), 0f),
                        Titik(asli.width.toFloat(), asli.height.toFloat()),
                        Titik(0f, asli.height.toFloat()),
                    )
                    sudut = semua
                    sudutEfektif = semua
                    saranUsang = true
                }
                if (riwayatSudut.isNotEmpty()) {
                    TeksAksi("Undo", aktifkan = true) {
                        val prev = riwayatSudut.removeLastOrNull()
                        if (prev != null) { sudut = prev; sudutEfektif = prev }
                    }
                }
            }
        }

        if (modeBuku) {
            Spacer(Modifier.height(S3))
            Row(horizontalArrangement = Arrangement.spacedBy(S2)) {
                listOf(0 to "Kiri buku", 1 to "Kanan buku", 2 to "Tengah").forEach { (idx, lbl) ->
                    val aktif = sisiAktif == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(R2))
                            .background(if (aktif) Aksen else Permukaan)
                            .border(1.dp, if (aktif) Aksen else Garis, RoundedCornerShape(R2))
                            .clickable(onClickLabel = lbl) { sisiAktif = idx }
                            .semantics { role = Role.Button; selected = aktif },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (aktif) Latar else Teks)
                    }
                }
            }
            if (sisiAktif != 2 && punggungAda == false) {
                Spacer(Modifier.height(S1))
                Text(
                    "Punggung tidak terdeteksi — potong tengah dipakai",
                    style = MaterialTheme.typography.labelSmall,
                    color = Peringatan,
                )
            }
        }

        Spacer(Modifier.height(S4))

        // ponytail: 2 tombol berurutan rawan salah tap di layar kecil → pakai Column spacedBy + semantics Role.Button
        val tombolEnabled = !memproses && !menyimpan
        Column(verticalArrangement = Arrangement.spacedBy(S2), modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(R2))
                    .background(Aksen)
                    .clickable(enabled = tombolEnabled, onClickLabel = "Simpan PDF", onClick = { onSimpan(hasil ?: asli) })
                    .semantics { role = Role.Button },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (menyimpan) "Menyimpan…" else "Simpan PDF",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Latar,
                )
            }

            if (modeBuku && onSimpanDanLanjut != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(R2))
                        .border(1.dp, Garis, RoundedCornerShape(R2))
                        .background(Permukaan)
                        .clickable(enabled = tombolEnabled, onClickLabel = "Simpan dan scan sisi lain", onClick = { onSimpanDanLanjut(hasil ?: asli) })
                        .semantics { role = Role.Button },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (menyimpan) "Menyimpan…" else "Simpan & scan sisi lain",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Teks,
                    )
                }
            }
        }

        Spacer(Modifier.height(S3))
    }

    if (sheetMode) {
        ModalBottomSheet(
            onDismissRequest = { sheetMode = false },
            containerColor = Permukaan,
            dragHandle = null,
        ) {
            Column(
                Modifier
                    .padding(horizontal = S4)
                    .padding(bottom = S5),
            ) {
                Text(
                    text = "Mode hasil",
                    style = MaterialTheme.typography.titleMedium,
                    color = TeksRedup,
                    modifier = Modifier.padding(vertical = S3),
                )
                ModeWarna.entries.forEach { mode ->
                    BarisMode(
                        label = labelMode(mode),
                        aktif = warna == mode,
                        onClick = {
                            warna = mode
                            sheetMode = false
                        },
                    )
                }
            }
        }
    }
}

private fun labelMode(mode: ModeWarna): String = when (mode) {
    ModeWarna.ASLI -> "Asli"
    ModeWarna.ABU -> "Abu"
    ModeWarna.HITAM_PUTIH -> "Hitam"
    ModeWarna.LINEAR -> "Linear"
}

@Composable
private fun TombolMode(warna: ModeWarna, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(R2))
            .background(Permukaan)
            .clickable(onClickLabel = "Pilih mode", onClick = onClick)
            .semantics { role = Role.Button }
            .padding(horizontal = S3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(S1),
    ) {
        Text(
            text = labelMode(warna),
            style = MaterialTheme.typography.labelMedium,
            color = Teks,
        )
        IkonGambar(Ikon.Turun, TeksRedup, ukuran = 16.dp, tebal = 1.6.dp)
    }
}

@Composable
private fun BarisMode(label: String, aktif: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .semantics { role = Role.Button; selected = aktif },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (aktif) Teks else TeksRedup,
        )
        if (aktif) IkonGambar(Ikon.Centang, Siap, ukuran = 18.dp)
    }
}

/**
 * Kaca pembesar 3x di pojok terjauh dari titik aktif, supaya tepi kertas yang
 * sedang digeser tetap terlihat.
 */
@Composable
private fun SudutEditor(
    asli: Bitmap,
    sudut: List<Titik>,
    onSudut: (List<Titik>) -> Unit,
) {
    val density = LocalDensity.current
    val radiusTitik = with(density) { 12.dp.toPx() }
    val ukuranKaca = with(density) { 120.dp.toPx() }
    val pembesaran = 3f
    val gambar = remember(asli) { asli.asImageBitmap() }

    val sudutKini by rememberUpdatedState(sudut)
    val onSudutKini by rememberUpdatedState(onSudut)
    var seret by remember { mutableStateOf(-1) }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(asli) {
                detectDragGestures(
                    onDragStart = { posisi ->
                        val jarak = sudutKini.map { t ->
                            val p = Offset(t.x * size.width / asli.width, t.y * size.width / asli.width)
                            val dx = p.x - posisi.x
                            val dy = p.y - posisi.y
                            dx * dx + dy * dy
                        }
                        seret = jarak.indices.minByOrNull { jarak[it] } ?: -1
                    },
                    onDragEnd = { seret = -1 },
                    onDragCancel = { seret = -1 },
                    onDrag = { perubahan, jarak ->
                        perubahan.consume()
                        val i = seret
                        if (i < 0) return@detectDragGestures
                        val skala = size.width.toFloat() / asli.width
                        val lama = sudutKini[i]
                        val baru = Titik(
                            (lama.x + jarak.x / skala).coerceIn(0f, asli.width.toFloat()),
                            (lama.y + jarak.y / skala).coerceIn(0f, asli.height.toFloat()),
                        )
                        val usulan = sudutKini.toMutableList().also { it[i] = baru }
                        if (Pemindai.konveks(usulan)) onSudutKini(usulan)
                    },
                )
            },
    ) {
        val skala = size.width / asli.width
        val titik = sudut.map { Offset(it.x * skala, it.y * skala) }

        for (i in titik.indices) {
            drawLine(
                color = Siap,
                start = titik[i],
                end = titik[(i + 1) % titik.size],
                strokeWidth = 2.dp.toPx(),
            )
        }

        titik.forEach { p ->
            drawCircle(Latar, radiusTitik + 3.dp.toPx(), p)
            drawCircle(Siap, radiusTitik, p)
            drawCircle(Latar, radiusTitik * 0.35f, p)
        }

        val aktif = seret
        if (aktif < 0 || aktif >= titik.size) return@Canvas

        val fokus = titik[aktif]

        // Kaca ditaruh di pojok yang paling jauh dari titik aktif.
        val kanan = fokus.x < size.width / 2f
        val bawah = fokus.y < size.height / 2f
        val kacaKiri = if (kanan) size.width - ukuranKaca - 12.dp.toPx() else 12.dp.toPx()
        val kacaAtas = if (bawah) size.height - ukuranKaca - 12.dp.toPx() else 12.dp.toPx()
        val pusatKaca = Offset(kacaKiri + ukuranKaca / 2f, kacaAtas + ukuranKaca / 2f)

        clipRect(
            left = kacaKiri,
            top = kacaAtas,
            right = kacaKiri + ukuranKaca,
            bottom = kacaAtas + ukuranKaca,
        ) {
            drawRect(Permukaan, Offset(kacaKiri, kacaAtas), Size(ukuranKaca, ukuranKaca))

            // Bidang sumber: lebar kaca dibagi pembesaran, diubah ke koordinat bitmap.
            val sisiSumber = (ukuranKaca / (pembesaran * skala)).toInt().coerceAtLeast(1)
            val pusatSumberX = (fokus.x / skala).toInt()
            val pusatSumberY = (fokus.y / skala).toInt()
            val srcX = (pusatSumberX - sisiSumber / 2).coerceIn(0, maxOf(0, asli.width - sisiSumber))
            val srcY = (pusatSumberY - sisiSumber / 2).coerceIn(0, maxOf(0, asli.height - sisiSumber))

            drawImage(
                image = gambar,
                srcOffset = IntOffset(srcX, srcY),
                srcSize = IntSize(sisiSumber, sisiSumber),
                dstOffset = IntOffset(kacaKiri.toInt(), kacaAtas.toInt()),
                dstSize = IntSize(ukuranKaca.toInt(), ukuranKaca.toInt()),
            )
        }

        drawRect(
            color = Siap,
            topLeft = Offset(kacaKiri, kacaAtas),
            size = Size(ukuranKaca, ukuranKaca),
            style = Stroke(width = 2.dp.toPx()),
        )

        // Garis bidik di tengah kaca.
        val setengahKaca = ukuranKaca * 0.18f
        drawLine(
            color = Siap.copy(alpha = 0.8f),
            start = Offset(pusatKaca.x - setengahKaca, pusatKaca.y),
            end = Offset(pusatKaca.x + setengahKaca, pusatKaca.y),
            strokeWidth = 1.dp.toPx(),
        )
        drawLine(
            color = Siap.copy(alpha = 0.8f),
            start = Offset(pusatKaca.x, pusatKaca.y - setengahKaca),
            end = Offset(pusatKaca.x, pusatKaca.y + setengahKaca),
            strokeWidth = 1.dp.toPx(),
        )

        // Pena tipis yang menghubungkan titik aktif ke kaca.
        drawLine(
            color = Siap.copy(alpha = 0.35f),
            start = fokus,
            end = pusatKaca,
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)),
        )
    }
}

/** Jarak quad ternormalisasi: rata-rata pergeseran titik dibagi ukuran. */
private fun jarakQuad(a: List<Titik>, b: List<Titik>, w: Int, h: Int): Float {
    if (a.size != b.size || a.size != 4) return Float.MAX_VALUE
    if (w <= 0 || h <= 0) return Float.MAX_VALUE
    var jumlah = 0f
    for (i in a.indices) {
        jumlah += kotlin.math.abs(a[i].x - b[i].x) / w
        jumlah += kotlin.math.abs(a[i].y - b[i].y) / h
    }
    return jumlah / (a.size * 2)
}
