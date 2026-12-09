package com.zacky.docar.sensor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThrottleTest {
    @Test
    fun jeda_belum_lewat_ditolak() {
        assertFalse(Throttle.boleh(1000L, 1050L, 100L))
    }

    @Test
    fun jeda_pas_diterima() {
        assertTrue(Throttle.boleh(1000L, 1100L, 100L))
    }

    @Test
    fun jeda_lewat_diterima() {
        assertTrue(Throttle.boleh(1000L, 1250L, 100L))
    }

    @Test
    fun awal_nol_langsung_diterima() {
        assertTrue(Throttle.boleh(0L, 500L, 100L))
    }
}
