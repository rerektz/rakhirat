package com.rakhirat

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class HijriTest {
    @Test fun awalTahun1445() {
        val t = Hijri.dariGregorian(2023, 7, 19)
        assertEquals(Hijri.Tanggal(1445, 1, 1), t)
    }

    @Test fun ramadhan1447() {
        val t = Hijri.dariGregorian(2026, 2, 18)
        assertEquals(Hijri.Tanggal(1447, 9, 1), t)
    }

    @Test fun roundTrip() {
        val t = Hijri.Tanggal(1448, 7, 15)
        val g = Hijri.keGregorian(t)
        assertEquals(t, Hijri.dariGregorian(g.tahun, g.bulan, g.hari))
    }

    @Test fun panjangBulan29atau30() {
        for (m in 1..12) {
            val len = Hijri.panjangBulan(1448, m)
            assert(len == 29 || len == 30) { "bulan $m panjang $len" }
        }
        assertEquals(29, Hijri.panjangBulan(1448, 2))
        assertEquals(30, Hijri.panjangBulan(1448, 9))
    }

    @Test fun hariPekanCocokDenganGregorian() {
        val t = Hijri.Tanggal(1448, 7, 15)
        val g = Hijri.keGregorian(t)
        val cal = Calendar.getInstance().apply { set(g.tahun, g.bulan - 1, g.hari, 12, 0, 0) }
        val expected = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1; Calendar.TUESDAY -> 2; Calendar.WEDNESDAY -> 3; Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5; Calendar.SATURDAY -> 6; else -> 7
        }
        assertEquals(expected, Hijri.hariPekan(t))
    }

    @Test fun selisihHari() {
        assertEquals(1, Hijri.selisihHari(Hijri.Tanggal(1448, 7, 15), Hijri.Tanggal(1448, 7, 16)))
        assertEquals(29, Hijri.selisihHari(Hijri.Tanggal(1448, 8, 1), Hijri.Tanggal(1448, 9, 1)))
        assertEquals(0, Hijri.selisihHari(Hijri.Tanggal(1448, 7, 15), Hijri.Tanggal(1448, 7, 15)))
    }

    @Test fun peristiwaTerdekatLewatTengahMalam() {
        val t = Hijri.Tanggal(1448, 9, 1)
        val next = (t.tahun..t.tahun + 1).flatMap { Hijri.peristiwa(it) }
            .map { it to Hijri.selisihHari(t, it.first) }.filter { it.second >= 0 }.minByOrNull { it.second }!!
        assertEquals("Awal Ramadhan", next.first.second)
        assertEquals(0, next.second)
    }
}
