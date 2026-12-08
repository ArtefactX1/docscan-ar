package com.zacky.docar.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.io.File
import java.io.OutputStream

fun namaBaru(): String = "Scan ${System.currentTimeMillis()}"

fun bukaPdf(ctx: Context, file: File) {
    if (!file.exists()) {
        android.widget.Toast.makeText(ctx, "PDF belum dibuat", android.widget.Toast.LENGTH_SHORT).show()
        return
    }
    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/pdf")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { ctx.startActivity(intent) }.onFailure {
        android.widget.Toast.makeText(ctx, "Tidak ada aplikasi pembaca PDF", android.widget.Toast.LENGTH_SHORT).show()
    }
}

fun hitungUkuranSimpan(ctx: Context): Long {
    fun folderSize(f: File): Long = if (f.isFile) f.length() else f.listFiles()?.sumOf { folderSize(it) } ?: 0L
    return folderSize(ctx.filesDir) + folderSize(ctx.cacheDir)
}

fun hitungUkuranSimpanRinci(ctx: Context): Triple<Long, Long, Long> {
    fun folderSize(f: File): Long = if (f.isFile) f.length() else f.listFiles()?.sumOf { folderSize(it) } ?: 0L
    val files = folderSize(ctx.filesDir)
    val cache = folderSize(ctx.cacheDir)
    val dbSize = ctx.getDatabasePath("docscan.db").length().coerceAtLeast(0L)
    return Triple(files, cache, dbSize)
}

fun bersihkanCache(ctx: Context) {
    ctx.cacheDir.listFiles()?.forEach { f ->
        if (f.name.startsWith("scan_") || f.name.endsWith(".jpg") || f.name.contains("sorot")) runCatching { f.delete() }
    }
    // hapus file sorot PDF temp di filesDir/pdf
    File(ctx.filesDir, "pdf").listFiles()?.filter { it.name.contains("_sorot") }?.forEach { runCatching { it.delete() } }
}

fun tulis(ctx: Context, uri: Uri, blok: (OutputStream) -> Unit): Boolean = runCatching {
    ctx.contentResolver.openOutputStream(uri)?.use { out ->
        blok(out); true
    } ?: false
}.getOrDefault(false)

fun naik(list: List<Halaman>, h: Halaman): List<Halaman> {
    val idx = list.indexOf(h); if (idx <= 0) return list
    return list.toMutableList().also { it[idx] = it[idx - 1]; it[idx - 1] = h }
}

fun turun(list: List<Halaman>, h: Halaman): List<Halaman> {
    val idx = list.indexOf(h); if (idx < 0 || idx >= list.lastIndex) return list
    return list.toMutableList().also { it[idx] = it[idx + 1]; it[idx + 1] = h }
}
