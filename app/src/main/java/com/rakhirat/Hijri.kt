package com.rakhirat

import java.util.Calendar

/** Kalender Hijriah tabular (hisab) — offline, tanpa jaringan. Bisa beda ±1 hari dari ketetapan pemerintah. */
object Hijri {
    val bulan = listOf("Muharram", "Safar", "Rabiul Awal", "Rabiul Akhir", "Jumadil Awal",
        "Jumadil Akhir", "Rajab", "Syaban", "Ramadhan", "Syawal", "Dzulqa'dah", "Dzulhijjah")
    val hari = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")

    data class Tanggal(val tahun: Int, val bulan: Int, val hari: Int)

    /** JDN dari tanggal Gregorian (proleptic). */
    fun keJdn(y: Int, m: Int, d: Int): Int {
        val a = (14 - m) / 12; val y2 = y + 4800 - a; val m2 = m + 12 * a - 3
        return d + (153 * m2 + 2) / 5 + 365 * y2 + y2 / 4 - y2 / 100 + y2 / 400 - 32045
    }

    fun jdnKeGregorian(jdn: Int): Tanggal {
        val a = jdn + 32044
        val b = (4 * a + 3) / 146097
        val c = a - 146097 * b / 4
        val d2 = (4 * c + 3) / 1461
        val e = c - 1461 * d2 / 4
        val m = (5 * e + 2) / 153
        return Tanggal(100 * b + d2 - 4800 + m / 10, m + 3 - 12 * (m / 10), e - (153 * m + 2) / 5 + 1)
    }

    /** Tanggal Hijriah → JDN (epoch Kamis, kalender tabular sipil). */
    fun hijriKeJdn(y: Int, m: Int, d: Int): Int =
        (11 * y + 3) / 30 + 354 * y + 30 * m - (m - 1) / 2 + d + 1948440 - 385

    fun jdnKeHijri(jdn: Int): Tanggal {
        val l = jdn - 1948440 + 10632
        val n = (l - 1) / 10631
        val l2 = l - 10631 * n + 354
        val j = (10985 - l2) / 5316 * (50 * l2 / 17719) + l2 / 5670 * (43 * l2 / 15238)
        val l3 = l2 - (30 - j) / 15 * (17719 * j / 50) - j / 16 * (15238 * j / 43)
        val m = 24 * l3 / 709
        val d = l3 - 709 * m / 24
        return Tanggal(30 * n + j - 30, m + 1, d)
    }

    /** Dari tanggal Masehi ke Hijriah. bulan 0-based → dikembalikan 1-based. */
    fun dariGregorian(y: Int, m: Int, d: Int): Tanggal = jdnKeHijri(keJdn(y, m, d))

    fun keGregorian(t: Tanggal): Tanggal = jdnKeGregorian(hijriKeJdn(t.tahun, t.bulan, t.hari))

    fun hariIni(now: Long = System.currentTimeMillis()): Tanggal {
        val c = Calendar.getInstance().apply { timeInMillis = now }
        return dariGregorian(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    /** Jumlah hari dalam satu bulan Hijriah: 29 atau 30. */
    fun panjangBulan(y: Int, m: Int): Int =
        hijriKeJdn(y, m + 1, 1).let { if (m == 12) hijriKeJdn(y + 1, 1, 1) - hijriKeJdn(y, m, 1) else it - hijriKeJdn(y, m, 1) }

    /** 1=Senin … 7=Minggu. */
    fun hariPekan(t: Tanggal): Int {
        val jdn = hijriKeJdn(t.tahun, t.bulan, t.hari)
        return ((jdn + 1) % 7).let { if (it == 0) 7 else it }
    }

    fun label(t: Tanggal): String = "${t.hari} ${bulan[t.bulan - 1]} ${t.tahun} H"
    fun labelLengkap(t: Tanggal): String = "${hari[hariPekan(t) - 1]}, ${label(t)}"

    /** Jarak hari dari tanggal A ke B (positif = B di kemudian hari). */
    fun selisihHari(a: Tanggal, b: Tanggal): Int =
        hijriKeJdn(b.tahun, b.bulan, b.hari) - hijriKeJdn(a.tahun, a.bulan, a.hari)

    /** Peristiwa penting tahun Hijriah berjalan, urut tanggal. */
    fun peristiwa(tahun: Int): List<Pair<Tanggal, String>> = listOf(
        Tanggal(tahun, 1, 1) to "Tahun Baru Hijriah",
        Tanggal(tahun, 1, 10) to "Hari Asyura",
        Tanggal(tahun, 3, 12) to "Maulid Nabi",
        Tanggal(tahun, 7, 27) to "Isra Miraj",
        Tanggal(tahun, 8, 15) to "Nisfu Syaban",
        Tanggal(tahun, 9, 1) to "Awal Ramadhan",
        Tanggal(tahun, 10, 1) to "Idul Fitri",
        Tanggal(tahun, 12, 10) to "Idul Adha"
    )
}
