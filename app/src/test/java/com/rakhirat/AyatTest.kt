package com.rakhirat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AyatTest {
    @Test fun daftarTidakKosongDanSumberValid() {
        assertTrue(Ayat.daftar.size >= 5)
        for (a in Ayat.daftar) {
            assertTrue(a.arab.isNotBlank()); assertTrue(a.arti.isNotBlank())
            assertTrue(a.sumber.startsWith("QS."))
        }
    }

    @Test fun hariSamaMenghasilkanAyatSama() {
        val c = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 25, 8, 0) }
        val a = Ayat.hariIni(c.timeInMillis)
        c.set(Calendar.HOUR_OF_DAY, 23)
        assertEquals(a, Ayat.hariIni(c.timeInMillis))
    }

    @Test fun bergantiDiHariBerikutnya() {
        val c = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 25, 23, 59) }
        val a = Ayat.hariIni(c.timeInMillis)
        c.add(Calendar.DAY_OF_YEAR, 1); c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 1)
        assertTrue(a != Ayat.hariIni(c.timeInMillis))
    }
}
