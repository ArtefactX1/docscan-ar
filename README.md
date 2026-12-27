# DocScan AR

[![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white)](#kebutuhan)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.x-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![OpenCV](https://img.shields.io/badge/OpenCV-4.12%20custom-5C3EE8?logo=opencv&logoColor=white)](https://opencv.org/)
[![ML Kit](https://img.shields.io/badge/OCR-ML%20Kit%20unbundled-34A853?logo=google&logoColor=white)](https://developers.google.com/ml-kit)
[![License](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

> Pemindai dokumen Android native: kamera → panduan kerataan → auto-capture → koreksi perspektif → OCR → PDF searchable.

Semua pemrosesan berjalan **di perangkat**. Tidak ada gambar, teks, atau PDF yang dikirim ke server.

---

## Daftar Isi

- [Kenapa DocScan AR](#kenapa-docscan-ar)
- [Fitur](#fitur)
  - [Pemindaian](#pemindaian)
  - [Mode buku](#mode-buku)
  - [Hasil & editor](#hasil--editor)
  - [Arsip & dokumen](#arsip--dokumen)
  - [Ekspor & backup](#ekspor--backup)
  - [Pengaturan](#pengaturan)
- [Kebutuhan](#kebutuhan)
- [Build & pasang](#build--pasang)
- [Cara kerja](#cara-kerja)
- [Ukuran APK & keputusan](#ukuran-apk--keputusan)
- [Uji](#uji)
- [Struktur proyek](#struktur-proyek)
- [Aturan pengembangan](#aturan-pengembangan)
- [Lisensi](#lisensi)

---

## Kenapa DocScan AR

- **Cepat di lapangan** — cincin di sekitar tombol jepret mengisi saat posisi stabil; foto diambil otomatis tanpa menekan tombol.
- **Privasi penuh** — OCR, PDF, database, dan pencarian teks berjalan lokal.
- **Mode buku** — punggung buku dideteksi otomatis, sisi kiri/kanan dipotong terpisah lalu digabung ke satu dokumen.
- **PDF yang bisa dicari** — teks OCR ditanam sebagai lapisan tak terlihat di atas halaman A4.

## Fitur

### Pemindaian

- Preview **CameraX** (`FIT_CENTER`) dengan overlay panduan kerataan.
- Sensor fusion untuk sudut, guncangan, cahaya, dan getaran siap.
- **Auto-capture** mengikuti kestabilan quad; bisa dimatikan di Pengaturan.
- Deteksi tepi kertas **OpenCV** (Canny + kontur + threshold kecerahan) dengan validasi quad.
- Senter otomatis di ruangan redup, mode manual, dan hint kedip.

### Mode buku

- Deteksi punggung buku dengan **Sobel X adaptif** (mean + 0.8·stddev).
- Pilihan sisi: **Kiri buku**, **Kanan buku**, atau **Tengah**.
- Tombol **Simpan & scan sisi lain** otomatis berpindah ke sisi lawan.
- Peringatan jika punggung tidak terdeteksi (memakai potong tengah).

### Hasil & editor

- Mode warna: **Asli**, **Abu** (bayangan dibuang + CLAHE), **Hitam-putih**, dan **Linear**.
- Koreksi perspektif ke A4 `1240×1754`.
- Editor 4 titik sudut dengan kaca pembesar 3× dan penolakan quad cekung.
- Undo riwayat sudut (maks. 10 langkah).
- Cache hasil warp per sudut; ganti warna tidak mengulang warp.

### Arsip & dokumen

- SQLite + **FTS4** untuk pencarian isi teks, aman terhadap karakter khusus FTS.
- Thumbnail di-decode dengan `inSampleSize` di thread IO.
- Swipe kiri **atau** tombol hapus per baris, keduanya dengan aksi **Urung**.
- Pratinjau halaman (tap atau tekan lama), urutkan naik/turun, hapus halaman.
- Nama dokumen otomatis mengikuti jenis (struk, faktur, KTP, resi) dari kata kunci halaman pertama.
- Lima bahasa OCR: Latin, Tionghoa, Jepang, Korea, Devanagari.

### Ekspor & backup

- **PDF** searchable dengan progress saat dibangun ulang.
- **TXT** dengan header dokumen/halaman/tanggal.
- Ekspor PDF dengan sorotan kata kunci pencarian (file terpisah, arsip tetap bersih).
- Backup **zip** via SAF berisi database, gambar halaman, dan manifest.

### Pengaturan

- Ambang sudut, auto-capture, getar saat siap.
- Mode senter: Otomatis / Nyala / Mati.
- Kualitas JPEG 70–100%, PDF otomatis, mode buku + sisi.
- Bahasa OCR dan tombol siapkan model.
- Reset ke default.

## Kebutuhan

- Android 8.0 (API 26) ke atas, kamera belakang, akselerometer.
- **JDK 17** atau lebih baru.
- Android SDK: `platforms;android-35`, `build-tools;35.0.0`.

## Build & pasang

```bash
# APK debug
./gradlew assembleDebug

# APK rilis (R8 + resource shrinking)
./gradlew assembleRelease
```

Hasil:

- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release.apk`

Pasang ke perangkat:

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

Lokasi SDK kalau belum terbaca, tulis di `local.properties`:

```properties
sdk.dir=C\:\\Android\\sdk
```

> **Catatan rilis:** build rilis masih ditandatangani kunci debug supaya bisa dipasang sendiri. Ganti `signingConfig` sebelum dibagikan.

## Cara kerja

1. **Sensor & frame** — `Kesiapan` menilai sudut, guncangan, rotasi, dan cahaya; `AnalisDokumen` mendeteksi quad kertas di frame kamera (640 px).
2. **Auto-capture** — `MesinCapture` meminta syarat stabil bertahan beberapa frame, lalu cincin penuh dan JPEG diambil.
3. **Deteksi tepi** — `Pemindai.cariTepi` memilih kandidat segi empat valid dari Canny + Otsu, di-resize ke 900 px untuk kecepatan.
4. **Perspektif** — empat sudut diurutkan, di-warp ke `1240×1754`, lalu `perjelas` membuang bayangan (`divide` + median blur + CLAHE).
5. **Mode buku** — `deteksiPunggung` mencari garis gelap vertikal; sisi dipotong dan quad di-remap balik ke koordinat foto asli.
6. **OCR** — teks dibaca `OcrEngine`; orientasi diperbaiki bila teks awal tipis.
7. **PDF** — `PdfBuat` menggambar halaman JPEG dan menanam teks tak terlihat (`RenderingMode.NEITHER`).

## Ukuran APK & keputusan

APK rilis sekitar **9–10 MB**:

| Bagian | Ukuran |
|---|---|
| OpenCV (`libopencv_java4.so`, build kustom) | ~6,2 MB |
| dex setelah R8 | ~2,2 MB |
| aset PdfBox (AFM, glyphlist) | ~0,5 MB |

Keputusan yang sengaja diambil:

- **OpenCV build kustom** — hanya modul `core` + `imgproc`, statis, `-Os`, `--gc-sections`. `.so` ada di `app/src/main/jniLibs/arm64-v8a/`, Java jar di `app/libs/`. Jangan pindah ke dependensi Maven (menambah ~16 MB).
- **ML Kit unbundled** — model diunduh sekali lewat Play Services saat pemindaian pertama, setelah itu offline. Menghemat ~16 MB.
- **PdfBox tanpa BouncyCastle** — PDF yang dibuat tidak pernah terenkripsi.
- **`abiFilters` hanya `arm64-v8a`** — menambah ABI lain menggandakan ukuran native.

## Uji

```bash
./gradlew testDebugUnitTest
./gradlew testDebugUnitTest assembleDebug   # verifikasi lengkap sebelum kirim PR
```

Unit test JVM mencakup logika murni: sudut, guncangan, kesiapan, urutan sudut, orientasi, dan sanitasi remap.

## Struktur proyek

```
app/src/main/java/com/zacky/docar/
├── MainActivity.kt           navigasi utama + state + izin + ekspor
├── kamera/
│   ├── KameraPreview.kt      CameraX preview/capture, senter, auto-capture
│   └── AnalisDokumen.kt      analisis frame realtime (quad, cahaya, mode buku)
├── sensor/                   sudut, guncangan, kesiapan, pembacaan sensor
├── gambar/
│   ├── Pemindai.kt           deteksi tepi, warp, perjelas, punggung buku
│   ├── UrutSudut.kt          urutan & validasi quad
│   ├── Stabilkan.kt          smoothing & penahan flicker
│   └── Orientasi.kt          pilih rotasi terbaik
├── ocr/OcrEngine.kt          ML Kit text recognition (5 bahasa)
├── pdf/PdfBuat.kt            PDF A4 + text layer tak terlihat
├── data/
│   ├── DokumenDb.kt          SQLite + FTS4
│   ├── Repositori.kt         CRUD dokumen/halaman, bangun PDF, backup
│   ├── Pengaturan.kt         SharedPreferences
│   ├── DokumenState.kt       holder state ringan
│   └── PenyimpananUtil.kt    buka PDF, tulis SAF, hitung ukuran, cache
└── ui/
    ├── Navigasi.kt           sealed Layar
    ├── SplashScreen.kt       overlay splash fade tanpa dependensi
    ├── MenuScreen.kt         hero CTA, statistik, dokumen terbaru
    ├── KameraScreen.kt       preview, telemetri, kontrol senter/shutter
    ├── HasilScreen.kt        ProsesScreen (indikator tahap) + editor sudut, mode warna, mode buku
    ├── DokumenScreen.kt      daftar halaman, pratinjau, aksi
    ├── ArsipScreen.kt        daftar dokumen, pencarian, hapus + undo
    ├── PetunjukScreen.kt     panduan 6 langkah + FAQ
    ├── PengaturanScreen.kt   pengaturan bergrup
    ├── TentangScreen.kt      build info, izin, lisensi, backup
    ├── Komponen.kt           komponen UI bersama
    ├── Ikon.kt               ikon Canvas/vektor
    └── theme/Theme.kt        token warna, tipografi, spacing
mockup/index.html             mockup HTML statis (referensi visual)
```

## Aturan pengembangan

- **Kotlin + Compose saja** — tanpa XML layout, tanpa fragment.
- **Logika murni dipisah dari Android** agar mudah diuji JVM.
- **Pemrosesan berat di `Dispatchers.Default`/`IO`**, bukan main thread.
- **Jangan tambah dependensi** kalau stdlib atau API Android cukup.
- **Komentar hanya untuk alasan**, bukan mengulang kode. Bahasa Indonesia.
- **Token warna & font** di `ui/theme/Theme.kt`; font minimal 13sp; target sentuh minimal 48dp; hormati `WindowInsets.safeDrawing`.
- **Ikon tidak memakai emoji** — digambar dengan `Canvas` atau vektor.
- Sebelum kirim perubahan: `./gradlew testDebugUnitTest assembleDebug` harus lulus.

## Lisensi

MIT — lihat [LICENSE](LICENSE).

Dibangun dengan [CameraX](https://developer.android.com/media/camera/camerax), [OpenCV](https://opencv.org/), [ML Kit](https://developers.google.com/ml-kit), [PdfBox-Android](https://github.com/TomRoush/PdfBox-Android), dan [Jetpack Compose](https://developer.android.com/jetpack/compose).
