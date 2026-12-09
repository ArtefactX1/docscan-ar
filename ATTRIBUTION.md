# Atribusi

## pdfcraft-android

- Sumber: https://github.com/bearcraft-studios/pdfcraft-android
- Lisensi: MIT + Apache-2.0 (dual)
- Bagian yang dipakai: `crates/engine/src/camera_edges.rs` — algoritma
  `detect_document`: shrink, binomial blur, Sobel + NMS + threshold p98,
  Hough yang vote sesuai arah gradient (±6°), split sisi terang/gelap,
  peak clearance, `best_quad` + `refine`. Port Kotlin murni tanpa OpenCV
  pada jalur deteksi preview. Lihat `NOTICE` untuk teks lisensi lengkap.
