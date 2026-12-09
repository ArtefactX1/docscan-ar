package com.zacky.docar.sensor

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Keputusan throttle sensor murni (jam sebagai parameter) supaya bisa diuji JVM:
 * listener hardware boleh secepat apa pun, state Compose yang dibaca dibatasi.
 */
object Throttle {
    /** true kalau [sekarang]-[terakhir] sudah melewati [jedaMs]. */
    fun boleh(terakhir: Long, sekarang: Long, jedaMs: Long = 100L): Boolean =
        sekarang - terakhir >= jedaMs
}

/**
 * Selisih magnitudo sesaat dengan rata-rata bergerak (low-pass); di atas ambang
 * berarti tangan goyah.
 */
class Guncangan(
    private val ambang: Float = 2.0f,
    private val alpha: Float = 0.1f,
) {
    private var dasar = 9.81f

    fun perbarui(ax: Float, ay: Float, az: Float): Boolean {
        val magnitudo = sqrt(ax * ax + ay * ay + az * az)
        dasar += (magnitudo - dasar) * alpha
        return abs(magnitudo - dasar) > ambang
    }
}
