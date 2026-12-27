@file:OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.zacky.docar.ui

import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import com.zacky.docar.data.Dokumen
import com.zacky.docar.ui.theme.Aksen
import com.zacky.docar.ui.theme.Kertas
import com.zacky.docar.ui.theme.Latar
import com.zacky.docar.ui.theme.Permukaan
import com.zacky.docar.ui.theme.Teks
import com.zacky.docar.ui.theme.TeksRedup
import com.zacky.docar.ui.theme.R1
import com.zacky.docar.ui.theme.R2
import com.zacky.docar.ui.theme.S1
import com.zacky.docar.ui.theme.S2
import com.zacky.docar.ui.theme.S3
import com.zacky.docar.ui.theme.S4
import com.zacky.docar.ui.theme.S5
import com.zacky.docar.ui.theme.Peringatan
import com.zacky.docar.ui.theme.Garis
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ArsipScreen(
    dokumen: List<Dokumen>,
    kueri: String,
    onKueri: (String) -> Unit,
    onBuka: (Dokumen) -> Unit,
    onHapus: ((Dokumen) -> Unit)? = null,
    onHapusBanyak: ((List<Dokumen>) -> Unit)? = null,
    onKembali: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // Mode pilih: tekan lama satu baris untuk mulai, ketuk untuk tambah/kurang.
    var dipilih by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var dialogHapus by remember { mutableStateOf<List<Dokumen>?>(null) }
    val modePilih = dipilih.isNotEmpty()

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
            IkonKotak(Ikon.Kembali, "Kembali", onClick = {
                if (modePilih) dipilih = emptySet() else onKembali()
            })
            Text(
                text = if (modePilih) "${dipilih.size} dipilih" else "Arsip",
                style = MaterialTheme.typography.headlineMedium,
                color = Teks,
                modifier = Modifier.weight(1f),
            )
            if (modePilih) {
                TeksAksi("Semua", aktifkan = dipilih.size < dokumen.size) {
                    dipilih = dokumen.map { it.id }.toSet()
                }
                IkonKotak(Ikon.Hapus, "Hapus yang dipilih", onClick = {
                    dialogHapus = dokumen.filter { it.id in dipilih }
                })
            } else {
                Text(
                    text = "${dokumen.size} dokumen",
                    style = MaterialTheme.typography.labelSmall,
                    color = TeksRedup,
                )
            }
        }

        Spacer(Modifier.height(S3))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(R2))
                .background(Permukaan)
                .padding(horizontal = S3, vertical = S3)
                .semantics { contentDescription = "Cari isi dokumen" },
            contentAlignment = Alignment.CenterStart,
        ) {
            if (kueri.isEmpty()) {
                Text(
                    text = "Cari isi dokumen",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TeksRedup,
                )
            }
            BasicTextField(
                value = kueri,
                onValueChange = onKueri,
                singleLine = true,
                textStyle = TextStyle(
                    color = Teks,
                    fontSize = 14.sp,
                    fontFamily = MaterialTheme.typography.bodyMedium.fontFamily,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(S3))

        if (modePilih) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(S2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TombolPrimer(
                    teks = "Hapus (${dipilih.size})",
                    modifier = Modifier.weight(1f),
                    onClick = { dialogHapus = dokumen.filter { it.id in dipilih } },
                )
                TeksAksi("Batal", onClick = { dipilih = emptySet() })
            }
            Spacer(Modifier.height(S2))
        }

        if (dokumen.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier.size(88.dp).clip(RoundedCornerShape(R2)).background(Permukaan),
                    contentAlignment = Alignment.Center,
                ) { IkonGambar(Ikon.Arsip, TeksRedup, ukuran = 32.dp, tebal = 1.6.dp) }
                Spacer(Modifier.height(S3))
                Text(
                    text = if (kueri.isEmpty()) "Belum ada dokumen" else "Tidak ada yang cocok",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Teks,
                )
                Spacer(Modifier.height(S1))
                Text(
                    text = if (kueri.isEmpty()) "Pindai dari menu untuk mulai" else "Coba kata kunci lain",
                    style = MaterialTheme.typography.labelSmall,
                    color = TeksRedup,
                )
            }
            return@Column
        }

        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(S2),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(dokumen, key = { it.id }) { d ->
                    val sedangDipilih = d.id in dipilih
                    if (modePilih) {
                        // Mode pilih: tanpa swipe, ketuk toggle. Tahan state tampil.
                        BarisDokumen(
                            dokumen = d,
                            dipilih = true,
                            dicentang = sedangDipilih,
                            onBuka = {
                                dipilih = if (sedangDipilih) dipilih - d.id else dipilih + d.id
                            },
                            onPilihLama = { dipilih = dipilih - d.id },
                        )
                    } else {
                        // Mode normal: swipe kiri = dialog hapus. confirmValueChange
                        // harus true supaya baris tidak macet di posisi kuning:
                        // false menahan baris terbuka padahal dialog sudah muncul.
                        // State di-reset saat dialog ditutup (lihat dialogHapus).
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { v ->
                                if (v == SwipeToDismissBoxValue.EndToStart) {
                                    dialogHapus = listOf(d)
                                    true
                                } else false
                            },
                        )
                        LaunchedEffect(dialogHapus) {
                            if (dialogHapus == null) dismissState.reset()
                        }
                        SwipeToDismissBox(
                            modifier = Modifier.animateItem(),
                            state = dismissState,
                            enableDismissFromStartToEnd = false,
                            backgroundContent = {
                                Box(
                                    Modifier.fillMaxSize().background(Peringatan, RoundedCornerShape(R2)).padding(horizontal = S4),
                                    contentAlignment = Alignment.CenterEnd,
                                ) { IkonGambar(Ikon.Hapus, Latar, ukuran = 20.dp) }
                            },
                        ) {
                            BarisDokumen(
                                dokumen = d,
                                dipilih = false,
                                dicentang = false,
                                onBuka = { onBuka(d) },
                                onPilihLama = {
                                    dipilih = setOf(d.id)
                                },
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(S5)) }
            }
            SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = S4))
        }
    }

    // Konfirmasi hapus: swipe/tekan hapus tidak langsung mengeksekusi.
    dialogHapus?.let { target ->
        val judul = if (target.size == 1) "Hapus \"${target.first().nama}\"?"
            else "Hapus ${target.size} dokumen?"
        AlertDialog(
            onDismissRequest = { dialogHapus = null },
            title = { Text(judul) },
            text = { Text("Halaman dan PDF ikut terhapus permanen.") },
            confirmButton = {
                TextButton(onClick = {
                    dialogHapus = null
                    val hapus = target
                    if (hapus.size == 1) onHapus?.invoke(hapus.first())
                    else onHapusBanyak?.invoke(hapus) ?: hapus.forEach { onHapus?.invoke(it) }
                    dipilih = emptySet()
                    // Info saja, tanpa Urung: file sudah terhapus permanen.
                    scope.launch {
                        val label = if (hapus.size == 1) hapus.first().nama else "${hapus.size} dokumen"
                        snackbar.showSnackbar("$label dihapus")
                    }
                }) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { dialogHapus = null }) { Text("Batal") }
            },
        )
    }
}

@Composable
private fun BarisDokumen(
    dokumen: Dokumen,
    dipilih: Boolean,
    dicentang: Boolean,
    onBuka: (Dokumen) -> Unit,
    onPilihLama: () -> Unit,
) {
    val gambar by produceState<ImageBitmap?>(initialValue = null, key1 = dokumen.thumb) {
        value = withContext(Dispatchers.IO) { muatThumb(dokumen.thumb) }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(R2))
            .background(if (dicentang) Aksen.copy(alpha = 0.16f) else Permukaan)
            .combinedClickable(
                onClickLabel = if (dipilih) "Pilih ${dokumen.nama}" else "Buka ${dokumen.nama}",
                onClick = { onBuka(dokumen) },
                onLongClickLabel = "Pilih ${dokumen.nama}",
                onLongClick = onPilihLama,
            )
            .semantics { role = Role.Button }
            .padding(S3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (dipilih) {
            // Kotak centang kiri saat mode pilih.
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (dicentang) Aksen else Garis)
                    .padding(2.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (dicentang) IkonGambar(Ikon.Centang, Latar, ukuran = 16.dp)
            }
        }
        Box(
            modifier = Modifier
                .size(width = 44.dp, height = 58.dp)
                .clip(RoundedCornerShape(R1))
                .background(Kertas),
            contentAlignment = Alignment.Center,
        ) {
            val g = gambar
            if (g != null) {
                Image(
                    bitmap = g,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Column(Modifier.weight(1f)) {
            Text(
                text = dokumen.nama,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                color = if (dicentang) Aksen else Teks,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(S1))
            Text(
                text = "${dokumen.jumlahHalaman} halaman · ${tanggal(dokumen.dibuat)}",
                style = MaterialTheme.typography.labelSmall,
                color = TeksRedup,
            )
        }
    }
}

private fun tanggal(milidetik: Long): String =
    SimpleDateFormat("d MMM yyyy · HH:mm", Locale("id", "ID")).format(Date(milidetik))
