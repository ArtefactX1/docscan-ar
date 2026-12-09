package com.zacky.docar.sensor

import kotlin.math.acos
import kotlin.math.sqrt

object SudutHitung {
    /**
     * Sudut (derajat) antara vektor gravitasi dan arah layar, dilipat ke [0..90].
     * Jadi 0° dan 180° sama-sama berarti HP sejajar kertas (layar ke bawah maupun
     * ke atas), hanya arah kamera yang beda — keduanya boleh memotret.
     */
    fun kemiringan(ax: Float, ay: Float, az: Float): Float {
        val panjang = sqrt(ax * ax + ay * ay + az * az)
        if (panjang < 0.1f) return 0f
        val cos = (az / panjang).coerceIn(-1f, 1f)
        val derajat = Math.toDegrees(acos(cos.toDouble())).toFloat()
        return minOf(derajat, 180f - derajat)
    }

    /** Sejauh mana kertas sedang diam: jarak antar posisi quad (0..1). */
    fun jarakMaksKotak(a: List<Float>, b: List<Float>): Float {
        if (a.size != b.size) return Float.MAX_VALUE
        var m = 0f
        for (i in a.indices) {
            val d = Math.abs(a[i] - b[i])
            if (d > m) m = d
        }
        return m
    }
}
